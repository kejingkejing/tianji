package com.tianji.learning.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.learning.domain.po.LearningLesson;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tianji.learning.enums.PlanStatus;
import org.apache.ibatis.annotations.Select;

/**
 * <p>
 * 学生课程表 Mapper 接口
 * </p>
 *
 * @author wutong
 * @since 2024-07-10
 */
public interface LearningLessonMapper extends BaseMapper<LearningLesson> {

    @Select("select * from learning_lesson")
    Page<LearningLesson> testPage(Page<LearningLesson> page);

    @Select("select sum(week_freq) from learning_lesson where user_id = #{userId} and plan_status = #{planStatus}")
    Integer selectSumByUser(Long userId, PlanStatus planStatus);
}
