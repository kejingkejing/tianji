package com.tianji.learning.service;

import com.tianji.api.dto.leanring.LearningLessonDTO;
import com.tianji.learning.domain.dto.LearningRecordFormDTO;
import com.tianji.learning.domain.po.LearningRecord;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 学习记录表 服务类
 * </p>
 *
 * @author wutong
 * @since 2024-07-11
 */
public interface ILearningRecordService extends IService<LearningRecord> {

    LearningLessonDTO queryLearningRecordByCourse(Long courseId);

    void addRecords(LearningRecordFormDTO dto);

    @Transactional
    void addLearningRecord(LearningRecordFormDTO recordDTO);
}
