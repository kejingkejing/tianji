package com.tianji.learning.mapper;

import com.tianji.api.dto.IdAndNumDTO;
import com.tianji.learning.domain.po.LearningRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 学习记录表 Mapper 接口
 * </p>
 *
 * @author wutong
 * @since 2024-07-11
 */
public interface LearningRecordMapper extends BaseMapper<LearningRecord> {

    @Select("select lesson_id as id ,count(*) as num from learning_record where user_id = #{userId} and finish_time between #{begin} and #{end} group by lesson_id")
    List<IdAndNumDTO> selectCountGroupByLesson(Long userId, LocalDateTime begin, LocalDateTime end);
}
