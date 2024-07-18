package com.tianji.learning.service.impl;

import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.*;
import com.tianji.learning.constants.RecordConstants;
import com.tianji.learning.domain.vo.SignResultVO;
import com.tianji.learning.enums.PointsRecordType;
import com.tianji.learning.mq.dto.SignInMessage;
import com.tianji.learning.service.SignRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.BitFieldSubCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static net.sf.jsqlparser.parser.feature.Feature.offset;

@Service
@RequiredArgsConstructor
@Slf4j
public class SignRecordServiceImpl implements SignRecordService {

    private final StringRedisTemplate redisTemplate;

    private final RabbitMqHelper mqHelper;

    /**
     * 签到
     * @return
     */
    @Override
    public SignResultVO sign() {
        Long userId = UserContext.getUser();
        LocalDate now = LocalDate.now();
        String dateFormat = DateUtils.format(LocalDate.now(), "yyyyMM");
        String key = RecordConstants.SIGN_RECORDS + userId + ":" + dateFormat;
        int dayOfMonth = now.getDayOfMonth();
        Boolean result = redisTemplate.opsForValue().setBit(key, dayOfMonth - 1, true);
        if (BooleanUtils.isTrue(result)) {
            //说明签到过了
            throw new BizIllegalException("已经签到过了");
        }
        //统计连续签到奖励积分
        int signDays = countDays(key, dayOfMonth);
        int  score=0;
        switch (signDays){
            case 7:
              score=10;
              break;
            case 14:
                score=20;
                break;
            case 28:
                score=40;
                break;
            default:
                score=0;
                break;
        }
        mqHelper.send(MqConstants.Exchange.LEARNING_EXCHANGE,MqConstants.Key.SIGN_IN, SignInMessage.of(userId,score+1));

        SignResultVO vo = new SignResultVO();
        vo.setSignDays(dayOfMonth);
        vo.setSignPoints(score+1);

        return vo;
    }

    private int countDays(String key, int len) {
        List<Long> result = redisTemplate.opsForValue()
                .bitField(key, BitFieldSubCommands.create().get(
                        BitFieldSubCommands.BitFieldType.unsigned(len)).valueAt(0));
        if (CollUtils.isEmpty(result)) {
            return 0;
        }
        int num = result.get(0).intValue();
        int count = 0;
        String binaryString = Long.toBinaryString(num);
        for (int i = binaryString.length()-1; i >0 ; i--) {
            if (binaryString.charAt(i)=='1'){
                count++;
            }else {
                break;
            }
        }
        return count;
    }


}
