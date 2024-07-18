package com.tianji.remark.task;

import com.tianji.api.dto.remark.LikedTimesDTO;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.remark.constants.RedisConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
@Slf4j
@RequiredArgsConstructor
public class LikeTimesTask {

    //定义需要处理的类型
    private static final List<String> LIKED_TYPES = CollUtils.newArrayList("QA","NOTE");
    private final StringRedisTemplate redisTemplate;
    private final static int POP_COUNT = 30;
    private final RabbitMqHelper mqHelper;

    /**
     * 定时任务的执行间隔，执行周期
     */
    @Scheduled(fixedDelay = 1000*5L)//间隔多少秒执行一次
    public void likeTimesChange(){
        System.out.println("///////");
        log.info("5");
        //首先取出对应的类型的数据，然后发送对应的mq消息
        for (String type : LIKED_TYPES) {
            String key = RedisConstants.LIKED_TIMES + type;
            Set<ZSetOperations.TypedTuple<String>> typedTuples = redisTemplate.opsForZSet().popMin(key, POP_COUNT);//批量读取并移出：zpop
            if(CollUtils.isEmpty(typedTuples)){
                continue; //是空的，说明zset里压根没数据
            }
            List<LikedTimesDTO> dtoList = new ArrayList<>();
            for (ZSetOperations.TypedTuple<String> tuple : typedTuples) {
                String value = tuple.getValue();//业务id
                Double score = tuple.getScore();//点赞次数
                if(value==null||score==null){
                    continue;
                }
                LikedTimesDTO dto = new LikedTimesDTO();
                dtoList.add(dto);
                dto.setLikedTimes(score.intValue());
                dto.setBizId(Long.parseLong(value));
            }
            if (CollUtils.isNotEmpty(dtoList)) {
                //发送mq消息，发送的是批量list的消息
                String exchange = MqConstants.Exchange.LIKE_RECORD_EXCHANGE;
                key = StringUtils.format(MqConstants.Key.LIKED_TIMES_KEY_TEMPLATE,type);
                mqHelper.send(exchange,key,dtoList);
            }
        }
    }
}
