package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.leanring.LearningLessonDTO;
import com.tianji.api.dto.leanring.LearningRecordDTO;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.exceptions.DbException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.LearningRecordFormDTO;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.po.LearningRecord;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.enums.SectionType;
import com.tianji.learning.mapper.LearningRecordMapper;
import com.tianji.learning.service.ILearningLessonService;
import com.tianji.learning.service.ILearningRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 学习记录表 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2022-12-10
 */
@Service
@RequiredArgsConstructor
public class LearningRecordServiceImpl extends ServiceImpl<LearningRecordMapper, LearningRecord> implements ILearningRecordService {

    private final ILearningLessonService lessonService;

    private final CourseClient courseClient;

    private final LearningRecordDelayTaskHandler taskHandler;
    private final RedisTemplate<Object, Object> redisTemplate;

    @Override
    public LearningLessonDTO queryLearningRecordByCourse(Long courseId) {
        // 1.获取登录用户
        Long userId = UserContext.getUser();
        // 2.查询课表
        LearningLesson lesson = lessonService.queryByUserAndCourseId(userId, courseId);
        // 3.查询学习记录
        // select * from xx where lesson_id = #{lessonId}
        List<LearningRecord> records = lambdaQuery().eq(LearningRecord::getLessonId, lesson.getId()).list();
        // 4.封装结果
        LearningLessonDTO dto = new LearningLessonDTO();
        dto.setId(lesson.getId());
        dto.setLatestSectionId(lesson.getLatestSectionId());
        dto.setRecords(BeanUtils.copyList(records, LearningRecordDTO.class));
        return dto;
    }

    @Override
    @Transactional
    public void addRecords(LearningRecordFormDTO recordFormDTO) {
        //1,获取登录用户

    }

    /**
     *  增加学习记录
     * @param recordDTO recordDTO
     */
    @Override
    @Transactional
    public void addLearningRecord(LearningRecordFormDTO recordDTO) {
        //1,获取登录用户
        Long userId = UserContext.getUser();
        //2,处理学习记录
        boolean finished =false;
        if (recordDTO.getSectionType() ==SectionType.VIDEO){
            //2,1 处理视频
            finished = handleVideoRecord(userId,recordDTO);
        }else {
            //2,2 处理考试
             finished = handlerExamRecord(userId, recordDTO);
        }
        if (!finished){
            //没有新完成的小节，无需更新课表中的学习任务
            return;
        }
        //3,处理课表数据
        handleLearningLessionsChanges(recordDTO);
    }

    /**
     * 学习课程变更
     * @param recordDTO recordDTO
     */
    private void handleLearningLessionsChanges(LearningRecordFormDTO recordDTO) {
        //1,查询课表
        LearningLesson lesson = lessonService.getById(recordDTO.getLessonId());
        if (lesson == null){
            throw new BizIllegalException("该课程不存在");
        }
        //2,查询是否有新完成的小节
        boolean allLearned  =false;
        //3，如果有新完成的小节，则需要查询课程数据
        CourseFullInfoDTO cInfo =
                courseClient.getCourseInfoById(lesson.getCourseId(),
                        false, false);
        //4，比较课程是否全部学完：已学习小节>=课程总小节
      allLearned =lesson.getLearnedSections()+1>=cInfo.getSectionNum();
        //5，更新课表
        //set(条件，字段，值)
        lessonService.lambdaUpdate()
                .set(lesson.getLearnedSections()==0,LearningLesson::getStatus,LessonStatus.LEARNING.getValue())
                .set(allLearned,LearningLesson::getStatus,LessonStatus.FINISHED.getValue())
                .set(allLearned,LearningLesson::getLatestLearnTime,LocalDateTime.now())
                .setSql("learned_sections = learned_sections + 1")
                .eq(LearningLesson::getId,lesson.getId())
                .update();
    }

    /**
     * 处理考试数据
     * @param userId userId
     * @param recordDTO recordDTO
     */
    private boolean handlerExamRecord(Long userId, LearningRecordFormDTO recordDTO) {
        //1,转换DTO为PO
        LearningRecord record = BeanUtils.copyBean(recordDTO, LearningRecord.class);
        //2，填充数据
        record.setUserId(userId);
        record.setFinished(true);
        record.setFinishTime(recordDTO.getCommitTime());
        //3，写入数据库
        boolean success = save(record);
        if (!success){
            throw new DbException("新增考试记录失败");
        }
        return true;
    }

    /**
     *  查询学习记录
     * @param userId userId
     * @param recordDTO recordDTO
     * @return return
     */
    private boolean handleVideoRecord(Long userId, LearningRecordFormDTO recordDTO) {
        //1,查询旧的学习记录
        LearningRecord old = queryOldRecord(recordDTO.getLessonId(), recordDTO.getSectionId());
        //2，判断是否存在
        if (old == null){
            //3，不存在就新增
            //3，1 转换po
            LearningRecord record = BeanUtils.copyBean(recordDTO, LearningRecord.class);
            //3,2 填充数据
            record.setUserId(userId);
            //3,3 写入数据库
            boolean success = save(record);
            if (!success){
                throw new DbException("新增学习任务失败！");
            }
            return false;
        }

        //4,存在，则更新
        //4，1.判断是否是第一次完成
        boolean finished = !old.getFinished() && recordDTO.getMoment() * 2 >= recordDTO.getDuration();
    }


    /**
     *  查询老数据
     * @param lessonId 课程id
     * @param sectionId 小节id
     */
    private LearningRecord queryOldRecord(@NotNull(message = "课表id不能为空") Long lessonId,
                                @NotNull(message = "节的id不能为空") Long sectionId) {
        //1,查询缓存
        LearningRecord record = taskHandler.readRecordCache(lessonId, sectionId);
        //2,如果命中，直接返回
        if (record!=null){
            return record;
        }
        //3,未命中，去数据库中查询
         record = lambdaQuery().eq(LearningRecord::getLessonId, lessonId)
                .eq(LearningRecord::getSectionId, sectionId)
                .one();
        //4,写入缓存
        if (record!=null){
            taskHandler.writeRecordCache(record);
        }
        return record;
    }
}