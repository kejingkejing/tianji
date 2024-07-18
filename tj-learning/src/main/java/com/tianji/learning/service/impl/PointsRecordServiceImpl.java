package com.tianji.learning.service.impl;

import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.po.PointsRecord;
import com.tianji.learning.domain.vo.PointsStatisticsVO;
import com.tianji.learning.enums.PointsRecordType;
import com.tianji.learning.mapper.PointsRecordMapper;
import com.tianji.learning.service.IPointsRecordService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 学习积分记录，每个月底清零 服务实现类
 * </p>
 *
 * @author wutong
 * @since 2024-07-17
 */
@Service
public class PointsRecordServiceImpl extends ServiceImpl<PointsRecordMapper, PointsRecord> implements IPointsRecordService {

    /**
     * 新增积分
     *
     * @param userId
     * @param point
     * @param type
     */
    public void addPoint(Long userId, Integer point, PointsRecordType type) {
        //主题:根据不同情况向points_record数据库中添加数据

        int maxPoints = type.getMaxPoints();
        LocalDateTime dayStartTime = DateUtils.getDayStartTime(LocalDateTime.now());
        LocalDateTime dayEndTime = DateUtils.getDayEndTime(LocalDateTime.now());
        if (maxPoints > 0) {
            //说明有积分限制
            //1，有积分限制 select sum(points) from points_record where user_id=? and point=? and between ? and  ?
            Integer count = getBaseMapper().queryPoint(userId, point, dayStartTime, dayEndTime);
            if(count==null){//有可能位null，设置成0
                count = 0;
            }
            if (count > maxPoints) {
                //超出当前积分了
                return;
            }
            if (count + point > maxPoints) {
                //再多加积分就超了
                point = maxPoints - count;
            }
        }
        PointsRecord pointsRecord = new PointsRecord();
        pointsRecord.setUserId(userId);
        pointsRecord.setPoints(point);
        pointsRecord.setType(type);
        save(pointsRecord);


    }

    /**
     * 查询今日积分情况
     * @return
     */
    @Override
    public List<PointsStatisticsVO> queryMyPointsToday() {
        //1,写sql  select sum(points),type from  points_record where user_id=?  and create_time between ? and  ? group by type
        LocalDateTime dayStartTime = DateUtils.getDayStartTime(LocalDateTime.now());
        LocalDateTime dayEndTime = DateUtils.getDayEndTime(LocalDateTime.now());
        Long userId = UserContext.getUser();
        List<PointsRecord> pointsRecordList=getBaseMapper().check(userId,dayStartTime,dayEndTime);
        if (CollUtils.isEmpty(pointsRecordList)){
            return new ArrayList<>();
        }
        List<PointsStatisticsVO> voList = pointsRecordList.stream().map(record -> {
            PointsStatisticsVO vo = new PointsStatisticsVO();
            vo.setType(record.getType().getDesc());
            vo.setMaxPoints(record.getType().getMaxPoints());
            vo.setPoints(record.getPoints());
            return vo;
        }).collect(Collectors.toList());
        return voList;
    }
}
