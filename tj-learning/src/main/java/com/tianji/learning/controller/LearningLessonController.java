package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.LearningPlanDTO;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.vo.LearningLessonVO;
import com.tianji.learning.domain.vo.LearningPlanPageVO;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.service.ILearningLessonService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * <p>
 * 学生课程表 前端控制器
 * </p>
 *
 * @author wutong
 * @since 2024-07-10
 */
@RestController
@RequestMapping("/lessons")
@RequiredArgsConstructor
public class LearningLessonController {
    private final ILearningLessonService lessonService;


    /**
     * 分页查询我的课表
     * @param query
     * @return
     */
    @GetMapping("/page")
    public PageDTO<LearningLessonVO> pageQuery(PageQuery query){
        return lessonService.pageQuery(query);
    }

    /**
     * 删除课表
     * @param courseId
     */
    @DeleteMapping("/{courseId}")
    public void deleteLessons(@PathVariable("courseId") Long courseId) {
        lessonService.deleteLessons(UserContext.getUser(), CollUtils.newArrayList(courseId));
    }

    /**
     * 校验课表是否有效
     * @param courseId
     * @return
     */
    @GetMapping("/{courseId}/valid")
    public Long isLessonValid(@PathVariable("courseId") Long courseId){
        return lessonService.isLessonValid(courseId);
    }

    /**
     * 根据课程ID查询课表信息
     * @param courseId
     * @return
     */
    @GetMapping("/{courseId}")
    public LearningLessonVO getLessonByCourseId(@PathVariable("courseId") Long courseId) {
        return lessonService.getLessonByCourseId(courseId);
    }

    /**
     * 统计课程学习人数
     * @param courseId
     * @return
     */
    @GetMapping("/{courseId}/count")
    public Integer countLearningLessonByCourse(@PathVariable("courseId") Long courseId){
        return lessonService.countLearningLessonByCourse(courseId);
    }

    /**
     * 查询正在学习的课表
     * @return
     */
    @GetMapping("/now")
    public LearningLessonVO queryNowLesson(){
        return lessonService.queryNowLesson();
    }

    /**
     * 新增学习计划
     */
    @PostMapping("/plans")
    public void addPlans(@RequestBody LearningPlanDTO dto){

        lessonService.addPlans(dto);

    }

    /**
     * 分页查询我的学习计划
     * @param query
     * @return
     */
    @GetMapping("/plans")
    public LearningPlanPageVO queryPagePlans(PageQuery query){
        return lessonService.queryPagePlans(query);
    }
}
