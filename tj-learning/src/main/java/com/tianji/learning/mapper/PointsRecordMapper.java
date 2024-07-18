package com.tianji.learning.mapper;

import com.tianji.learning.domain.po.PointsRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 学习积分记录，每个月底清零 Mapper 接口
 * </p>
 *
 * @author wutong
 * @since 2024-07-17
 */
public interface PointsRecordMapper extends BaseMapper<PointsRecord> {

@Select("select sum(points) from points_record where user_id=#{userId} and points=#{point} and create_time between #{dayStartTime} and  #{dayEndTime}")
    Integer queryPoint(Long userId, Integer point, LocalDateTime dayStartTime, LocalDateTime dayEndTime);

@Select("select sum(points) as points ,type from  points_record where user_id=#{userId}  and create_time between #{dayStartTime} and  #{dayEndTime} group by type")
List<PointsRecord> check(Long userId, LocalDateTime dayStartTime, LocalDateTime dayEndTime);
}
