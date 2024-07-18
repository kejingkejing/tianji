package com.tianji.learning.service;

import com.tianji.learning.domain.po.PointsRecord;
import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.learning.domain.vo.PointsStatisticsVO;

import java.util.List;

/**
 * <p>
 * 学习积分记录，每个月底清零 服务类
 * </p>
 *
 * @author wutong
 * @since 2024-07-17
 */
public interface IPointsRecordService extends IService<PointsRecord> {

    /**
     * 查询今日积分情况
     * @return
     */
    List<PointsStatisticsVO> queryMyPointsToday();
}
