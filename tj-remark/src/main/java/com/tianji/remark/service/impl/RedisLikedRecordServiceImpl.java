package com.tianji.remark.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.dto.remark.LikedTimesDTO;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.utils.*;
import com.tianji.remark.constants.RedisConstants;
import com.tianji.remark.domain.dto.LikeRecordFormDTO;
import com.tianji.remark.domain.po.LikedRecord;
import com.tianji.remark.mapper.LikedRecordMapper;
import com.tianji.remark.service.ILikedRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.StringRedisConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * <p>
 * 点赞记录表 服务实现类
 * </p>
 *
 * @author wutong
 * @since 2024-07-16
 */
@Service
@RequiredArgsConstructor
public class RedisLikedRecordServiceImpl extends ServiceImpl<LikedRecordMapper, LikedRecord> implements ILikedRecordService {
    private final RabbitMqHelper mqHelper;
    private final StringRedisTemplate redisTemplate;

    @Override
    public void addLikeRecord(LikeRecordFormDTO dto) {

        Long userId = UserContext.getUser();
        String key = RedisConstants.LIKED_RECORDS + dto.getBizId().toString();
        String value = userId.toString();
        Long result = 0L;
        //1.判断是点赞还是取消点赞
        if(dto.getLiked()){
            //点赞：sadd
            result = redisTemplate.opsForSet().add(key, value);
        }else{
            //取消点赞：srem
            result = redisTemplate.opsForSet().remove(key, value);
        }
        if(result==null||result==0){
            return;
        }
        //统计点赞的数量 scard
        Long size = redisTemplate.opsForSet().size(key);
        if(size==null){
            return;
        }
        //存到zset zadd
        key = RedisConstants.LIKED_TIMES + dto.getBizType();
        value = dto.getBizId().toString();

        redisTemplate.opsForZSet().add(key,value,size.doubleValue());
    }

    @Override
    public List<Long> queryLikedList(List<Long> bizIds) {
        //判断用户是否点赞过：sIsMember：但是这个命令只能单个执行，但是我们批量执行，所以使用管道技术
        String value = UserContext.getUser().toString();
        //redis的管道技术，用于批量发送多个命令，可以减少网络IO
        //代码使用起来比较复杂，不需要记，只需要理解
        //这个resultList里面放的是，回调里方法执行的命令的结果
        List<Object> resultList = redisTemplate.executePipelined((RedisCallback<?>) conn -> {
            StringRedisConnection src = (StringRedisConnection) conn;
            for (Long bizId : bizIds) {
                String key = RedisConstants.LIKED_RECORDS + bizId.toString();
                src.sIsMember(key, value);
            }
            return null;//不关键
        });
        //返回resultList里是true的对应的id
        List<Long> resultIdList = new ArrayList<>();
        for (int i = 0; i < resultList.size(); i++) {
            Boolean result = (Boolean) resultList.get(i);
            if (BooleanUtils.isTrue(result)) {
                resultIdList.add(bizIds.get(i));
            }
        }
        List<Long> collect = IntStream.range(0, resultList.size())//为了设定流水线上数字的范围
                .filter(i -> BooleanUtils.isTrue((Boolean) resultList.get(i)))//过滤，过滤结果里为true的索引下标
                .mapToObj(bizIds::get)//把下标转换成bizIds里面的id
                .collect(Collectors.toList());
        return resultIdList;
    }
}
