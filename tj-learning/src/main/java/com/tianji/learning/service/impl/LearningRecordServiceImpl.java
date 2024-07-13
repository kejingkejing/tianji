package com.tianji.learning.service.impl;

import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.leanring.LearningLessonDTO;
import com.tianji.api.dto.leanring.LearningRecordDTO;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.BooleanUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.LearningRecordFormDTO;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.po.LearningRecord;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.enums.SectionType;
import com.tianji.learning.mapper.LearningRecordMapper;
import com.tianji.learning.service.ILearningLessonService;
import com.tianji.learning.service.ILearningRecordService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * <p>
 * 学习记录表 服务实现类
 * </p>
 *
 * @author wutong
 * @since 2024-07-11
 */
@Service
@RequiredArgsConstructor
public class LearningRecordServiceImpl extends ServiceImpl<LearningRecordMapper, LearningRecord> implements ILearningRecordService {
    private final ILearningLessonService lessonService;
    private final CourseClient courseClient;

    @Override
    public LearningLessonDTO queryLearningRecordByCourse(Long courseId) {
        //主线：就是构造这个DTO
        Long userId = UserContext.getUser();
        LearningLessonDTO dto = new LearningLessonDTO();
        //sql：select * from learning_lesson where user_id = ? and course_id = ?
        LearningLesson lesson = lessonService.lambdaQuery()
                .eq(LearningLesson::getCourseId, courseId)
                .eq(LearningLesson::getUserId, userId)
                .one();
        if(lesson==null){
            //说明这个用户没有这课程
            return null;
        }
        dto.setId(lesson.getId());
        dto.setLatestSectionId(lesson.getLatestSectionId());
        //处理list
        //先查po
        //sql：select * from learning_record where user_id = ? and lesson_id = ?

        List<LearningRecord> list = lambdaQuery()
                .eq(LearningRecord::getUserId, userId)
                .eq(LearningRecord::getLessonId, lesson.getId())
                .list();
        dto.setRecords(BeanUtils.copyList(list, LearningRecordDTO.class));
        return dto;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addRecords(LearningRecordFormDTO dto) {
        //判断是考试还是视频
        boolean isFirst = false;
        if(dto.getSectionType()== SectionType.EXAM){
            //考试
            isFirst = handleExam(dto);
        }else{
            //视频
            isFirst = handleVideo(dto);
        }
        //在处理lesson之前，要先知道这次是不是第一次看完
        handleLesson(isFirst,dto);
    }

    private void handleLesson(boolean isFirst, LearningRecordFormDTO dto) {
        LearningLesson lesson = lessonService.getById(dto.getLessonId());
        if(lesson==null){
            throw new BizIllegalException("课表不存在，有问题");
        }
        boolean allFinished = false;
        if(isFirst){
            //第一次看完，判断是否全部学完（课程的总小节数，和lesson的learned_sections）
            CourseFullInfoDTO course = courseClient.getCourseInfoById(lesson.getCourseId(), false, false);
            if(course==null){
                throw new BizIllegalException("课程不存在，有问题");
            }
            //对比总小节数和已经学过的数量
            if(course.getSectionNum()<=lesson.getLearnedSections() + 1){
                allFinished = true;
            }
        }
        //更新最近学习的小节和时间
        //sql：update learning_lesson set latest_learn_time = ? , latest_section_id = ? where id = ?
        lessonService.lambdaUpdate()
                .set(lesson.getStatus()==LessonStatus.NOT_BEGIN,LearningLesson::getStatus,LessonStatus.LEARNING)
                .set(allFinished,LearningLesson::getStatus, LessonStatus.FINISHED)
                .setSql(isFirst,"learned_sections = learned_sections + 1")
                .set(LearningLesson::getLatestLearnTime,dto.getCommitTime())
                .set(LearningLesson::getLatestSectionId,dto.getSectionId())
                .eq(LearningLesson::getId,lesson.getId())
                .update();
    }

    private boolean handleVideo(LearningRecordFormDTO dto) {
        //判断视频是否看过
        //查询record表
        //sql：select * from learning_record where lesson_id = ? and section_id =?
        LearningRecord old = lambdaQuery()
                .eq(LearningRecord::getLessonId, dto.getLessonId())
                .eq(LearningRecord::getSectionId, dto.getSectionId())
                .one();
        if(old==null){
            //没看过
            LearningRecord record = BeanUtils.copyBean(dto,LearningRecord.class);
            record.setUserId(UserContext.getUser());
            record.setFinished(false);
            save(record);
            return false;
        }
        //判断是否第一次看完
        //1.进度超过50% 2.原来finished得是false
        boolean isFirst = dto.getMoment()*2>=dto.getDuration() && BooleanUtils.isFalse(old.getFinished());
        //isFirst为true：update learning_record set moment = ?, finished = true,finish_time = ? where id = ?
        //isFirst为false：update learning_record set moment = ? where id = ?
        lambdaUpdate()
                .set(LearningRecord::getMoment,dto.getMoment())
                .set(isFirst,LearningRecord::getFinished,true)
                .set(isFirst,LearningRecord::getFinishTime,dto.getCommitTime())
                .eq(LearningRecord::getId,old.getId())
                .update();
        return isFirst;
    }


    private boolean handleExam(LearningRecordFormDTO dto) {
        //由于考试只能考一次，并且一定是完成，所以直接新增
        LearningRecord record = BeanUtils.copyBean(dto,LearningRecord.class);
        record.setUserId(UserContext.getUser());
        record.setFinished(true);
        record.setFinishTime(dto.getCommitTime());
        save(record);
        return true;
    }
}
