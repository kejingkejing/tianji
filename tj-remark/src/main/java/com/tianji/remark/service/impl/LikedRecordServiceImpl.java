package com.tianji.remark.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.utils.*;
import com.tianji.remark.domain.dto.LikeRecordFormDTO;
import com.tianji.api.dto.remark.LikedTimesDTO;
import com.tianji.remark.domain.po.LikedRecord;
import com.tianji.remark.mapper.LikedRecordMapper;
import com.tianji.remark.service.ILikedRecordService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 点赞记录表 服务实现类
 * </p>
 *
 * @author wutong
 * @since 2024-07-16
 */
//@Service
@RequiredArgsConstructor
public class LikedRecordServiceImpl extends ServiceImpl<LikedRecordMapper, LikedRecord> implements ILikedRecordService {
    private final RabbitMqHelper mqHelper;

    @Override
    public void addLikeRecord(LikeRecordFormDTO dto) {
        //1.判断点赞还是取消点赞
        Long userId = UserContext.getUser();
        if(BooleanUtils.isTrue(dto.getLiked())){
            //点赞
            //1.1判断是否存在点赞记录
            //sql：select count(*) from liked_record where biz_id = ? and user_id= ?
            Integer count = lambdaQuery()
                    .eq(LikedRecord::getBizId, dto.getBizId())
                    .eq(LikedRecord::getUserId, userId)
                    .count();
            if(count>0){
                //说明点赞过
                return;
            }
            //1.2代码走到这说明没点赞过
            LikedRecord record = BeanUtils.copyBean(dto,LikedRecord.class);
            record.setUserId(userId);
            save(record);
        }else{
            //取消点赞
            //可以直接删除
            //sql：delete from liked_record where biz_id = ? and user_id= ?
            LambdaQueryWrapper<LikedRecord> lqw = new LambdaQueryWrapper<LikedRecord>();
            lqw.eq(LikedRecord::getBizId, dto.getBizId())
                    .eq(LikedRecord::getUserId, userId);
            boolean success = remove(lqw);
            if(!success){
                //没有真正删除到数据
                return;
            }
        }
        //2.统计点赞数量
        //sql：select count(*) from liked_record where biz_id = ?
        Integer count = lambdaQuery()
                .eq(LikedRecord::getBizId, dto.getBizId())
                .count();
        //3.发送mq消息
        //3.1设置mq的交换机和key
        String exchange = MqConstants.Exchange.LIKE_RECORD_EXCHANGE;
        String key = StringUtils.format(MqConstants.Key.LIKED_TIMES_KEY_TEMPLATE,dto.getBizType());
        //3.2设置消息体
        LikedTimesDTO timesDTO = new LikedTimesDTO();
        timesDTO.setLikedTimes(count);
        timesDTO.setBizId(dto.getBizId());
        mqHelper.send(exchange,key,timesDTO);
    }

    @Override
    public List<Long> queryLikedList(List<Long> bizIds) {
        if (CollUtils.isEmpty(bizIds)) {
            return Collections.EMPTY_LIST;
        }
        //先查询，查询当前用户在提供的这些ids集合里，哪个点过
        //sql：select * from liked_record where user_id = ? nad biz_id in ()
        Long userId = UserContext.getUser();
        List<LikedRecord> list = lambdaQuery()
                .eq(LikedRecord::getUserId, userId)
                .in(LikedRecord::getBizId, bizIds)
                .list();
        //返回的是点过赞的id
        return list.stream()
                .map(LikedRecord::getBizId).collect(Collectors.toList());
    }
}
