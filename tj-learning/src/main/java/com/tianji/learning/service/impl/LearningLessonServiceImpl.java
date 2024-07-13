package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.course.CatalogueClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.IdAndNumDTO;
import com.tianji.api.dto.course.CataSimpleInfoDTO;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.LearningPlanDTO;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.po.LearningRecord;
import com.tianji.learning.domain.vo.LearningLessonVO;
import com.tianji.learning.domain.vo.LearningPlanPageVO;
import com.tianji.learning.domain.vo.LearningPlanVO;
import com.tianji.learning.enums.LessonStatus;
import com.tianji.learning.enums.PlanStatus;
import com.tianji.learning.mapper.LearningLessonMapper;
import com.tianji.learning.mapper.LearningRecordMapper;
import com.tianji.learning.service.ILearningLessonService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.learning.service.ILearningRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * <p>
 * 学生课程表 服务实现类
 * </p>
 *
 * @author wutong
 * @since 2024-07-10
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LearningLessonServiceImpl extends ServiceImpl<LearningLessonMapper, LearningLesson> implements ILearningLessonService {

    private final CourseClient courseClient;
    private final CatalogueClient catalogueClient;
    //构造器方式注入，如果循环依赖了，这个没办法通过lazy或者配置解决的
    private final LearningRecordMapper recordMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addLesson(Long userId, List<Long> courseIds) {
        //校验是不是买过，写sql
        //select * from learning_lesson where user_id = ?（已经买过的课程）
        //one、count、list、page
        List<Long> alreadIdList = lambdaQuery()
                .eq(LearningLesson::getUserId, userId)
                .list().stream().map(LearningLesson::getCourseId).collect(Collectors.toList());
        //取差集
        if(CollUtils.isNotEmpty(alreadIdList)){
            courseIds.removeAll(alreadIdList);
        }
        if (CollUtils.isEmpty(courseIds)) {
            //说明买过了
            return;
        }
        //主线：保存到数据库
        //填充字段---》userId、courseId、expireTime
        List<CourseSimpleInfoDTO> courseList = courseClient.getSimpleInfoList(courseIds);
        if (CollUtils.isEmpty(courseList)) {
            //你要买的课程，可能已经被删除了
            log.error("用户要购买的课程不存在，请检查：id：{}",courseIds);
            return;
        }
        //map---》转换
        List<LearningLesson> insertList = courseList.stream().map(course -> {
            LearningLesson lesson = new LearningLesson();
            lesson.setUserId(userId);
            lesson.setCourseId(course.getId());
            if (course.getValidDuration() != null) {
                lesson.setExpireTime(LocalDateTime.now().plusMonths(course.getValidDuration()));//这个得通过course
            }
            return lesson;
        }).collect(Collectors.toList());
//        for (CourseSimpleInfoDTO course : courseList) {
//            LearningLesson lesson = new LearningLesson();
//            insertList.add(lesson);
//            lesson.setUserId(userId);
//            lesson.setCourseId(course.getId());
//            if(course.getValidDuration() != null){
//                lesson.setExpireTime(LocalDateTime.now().plusMonths(course.getValidDuration()));//这个得通过course
//            }
//        }
        saveBatch(insertList);
    }


    @Override
    public PageDTO<LearningLessonVO> pageQuery(PageQuery query) {
        //分页接口固定套路
        //1.写sql查po
        //sql：select * from learning_lesson where user_id = ? order by ? limit
        //count one list page
        Long userId = UserContext.getUser();
        Page<LearningLesson> pageResult = lambdaQuery()
                .eq(LearningLesson::getUserId, userId)
                .page(query.toMpPage("latest_learn_time", false));
        //2.校验po的list结果
        List<LearningLesson> records = pageResult.getRecords();
        if (CollUtils.isEmpty(records)) {
            //说明当前这一页没查到数据
            return PageDTO.empty(pageResult);
        }
        //3.把po转成VO（把VO多出来的哪些字段给填充进去）
        //多了courseName、courseUrl、sections----》从course表里----》调用courseClinet
        //先找到VO多出来的字段
        //需要new一个vo的list
        //批量查询course，需要courseId的集合
        Set<Long> courseIdSet = records.stream().map(LearningLesson::getCourseId).collect(Collectors.toSet());
        List<CourseSimpleInfoDTO> courseList = courseClient.getSimpleInfoList(courseIdSet);
        //文艺青年---》转成map，要注意保证这个key不能重复
        Map<Long, CourseSimpleInfoDTO> courseMap = courseList.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, c -> c));
        List<LearningLessonVO> voList = new ArrayList<>();
        for (LearningLesson record : records) {
            LearningLessonVO vo = BeanUtils.toBean(record,LearningLessonVO.class);
            voList.add(vo);
            CourseSimpleInfoDTO course = courseMap.getOrDefault(record.getCourseId(),new CourseSimpleInfoDTO());//第一个参数还是key，第二个参数是如果取出来的是个null，就用第二个参数
            vo.setCourseCoverUrl(course.getCoverUrl());
            vo.setCourseName(course.getName());
            vo.setSections(course.getSectionNum());

            //普通青年
//            for (CourseSimpleInfoDTO course : courseList) {
//                if(course.getId().equals(record.getCourseId())){
//                    //说明匹配上了
//                    vo.setCourseCoverUrl(course.getCoverUrl());
//                    vo.setCourseName(course.getName());
//                    vo.setSections(course.getSectionNum());
//                }
//            }
        }
        return PageDTO.of(pageResult,voList);//of本质上就是帮我们把PageDTO给new出来
    }

    @Override
    public void deleteLessons(Long userId, List<Long> courseIds) {
        //sql：delete from learning_lesson where user_id = ? and course_id in (?)
        this.remove(new LambdaQueryWrapper<LearningLesson>()
                .eq(LearningLesson::getUserId, userId)
                .in(LearningLesson::getCourseId, courseIds));
    }

    @Override
    public Long isLessonValid(Long courseId) {
        Long userId = UserContext.getUser();
        //sql:select * from learning_lesson where user_id = ? and course_id = ? and status <> 3
        LearningLesson lesson = lambdaQuery()
                .eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getCourseId, courseId)
                .ne(LearningLesson::getStatus, LessonStatus.EXPIRED)
                .one();
        if (lesson == null) {
            return null;
        }
        return lesson.getId();
    }

    @Override
    public LearningLessonVO getLessonByCourseId(Long courseId) {
        Long userId = UserContext.getUser();
        //查询PO
        //select * from learning_lesson where user_id = ? and course_id = ?
        LearningLesson lesson = lambdaQuery()
                .eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getCourseId, courseId)
                .one();
        //判断
        if (lesson == null) {
            return null;
        }
        //处理VO
        return BeanUtils.copyBean(lesson, LearningLessonVO.class);
    }

    @Override
    public Integer countLearningLessonByCourse(Long courseId) {
        //sql:select count(*) from learning_lesson where course_id = ? AND status <> 3
        return lambdaQuery()
                .eq(LearningLesson::getCourseId, courseId)
                .ne(LearningLesson::getStatus, LessonStatus.EXPIRED)
                .count();
    }

    @Override
    public LearningLessonVO queryNowLesson() {
        //主线：查询单条数据
        Long userId = UserContext.getUser();
        //1.写sql
        //sql：select * from learning_lesson where user_id = ?
        // and status = 1 order by latest_learn_time desc limit 1
        LearningLesson lesson = lambdaQuery()
                .eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getStatus, LessonStatus.LEARNING)
                .orderByDesc(LearningLesson::getLatestLearnTime)
                .last("limit 1")
                .one();
        //2.校验
        if(lesson==null){
            return null;
        }
        //3.转VO
        LearningLessonVO vo = BeanUtils.copyBean(lesson,LearningLessonVO.class);
        //课程信息courseName、url、sections-----》从course来
        CourseFullInfoDTO course = courseClient.getCourseInfoById(lesson.getCourseId(), false, false);
        if(course!=null){
            vo.setCourseName(course.getName());
            vo.setCourseCoverUrl(course.getCoverUrl());
            vo.setSections(course.getSectionNum());
        }
        //总报名课程数
        //sql：select count(*) from learning_leasson where user_id = ?
        Integer count = lambdaQuery()
                .eq(LearningLesson::getUserId, userId)
                .count();
        vo.setCourseAmount(count);

        //小节的index和名字
        List<CataSimpleInfoDTO> cataList = catalogueClient.batchQueryCatalogue(CollUtils.newArrayList(lesson.getLatestSectionId()));
        if (CollUtils.isNotEmpty(cataList)) {
            CataSimpleInfoDTO cata = cataList.get(0);
            vo.setLatestSectionName(cata.getName());
            vo.setLatestSectionIndex(cata.getCIndex());
        }
        return vo;
    }

    @Override
    public void addPlans(LearningPlanDTO dto) {
        //主线：修改lesson表的week_freq和plan_status
        //先校验一下。先查一下lesson有没有
        //sql：select * from learning_lesson where course_id = ? and user_id = ?
        Long userId = UserContext.getUser();
        LearningLesson lesson = lambdaQuery()
                .eq(LearningLesson::getUserId, userId)
                .eq(LearningLesson::getCourseId, dto.getCourseId())
                .one();
        if(lesson==null){
            throw new BizIllegalException("您的课表不存在，请检查");
        }
        //修改
        //update learning_lesson set week_freq = ?, plan_status = ? where id = ?
        lambdaUpdate()
                .set(LearningLesson::getWeekFreq,dto.getFreq())
                .set(LearningLesson::getPlanStatus, PlanStatus.PLAN_RUNNING)
                .eq(LearningLesson::getId,lesson.getId())
                .update();

//        LearningLesson updateLesson = new LearningLesson();
//        updateLesson.setWeekFreq(dto.getFreq());
//        updateLesson.setPlanStatus(PlanStatus.PLAN_RUNNING);
//        updateLesson.setId(lesson.getId());
//        updateById(lesson);
    }

    @Override
    public LearningPlanPageVO queryPagePlans(PageQuery query) {
        //0.查询统计数据
        LearningPlanPageVO vo = new LearningPlanPageVO();
        Long userId = UserContext.getUser();
        //sql：select count(*) from learning_record where user_id = ? and finish_time between ? and ?
        LocalDateTime begin = DateUtils.getWeekBeginTime(LocalDate.now());
        LocalDateTime end = DateUtils.getWeekEndTime(LocalDate.now());
        LambdaQueryWrapper<LearningRecord> lqw = new LambdaQueryWrapper<>();
        lqw.eq(LearningRecord::getUserId,userId);
        lqw.between(LearningRecord::getFinishTime,begin,end);
        Integer weekFinished = recordMapper.selectCount(lqw);
        vo.setWeekFinished(weekFinished);//本周完成的小节数
        //TODO vo.setWeekPoints(); 积分以后再说
        //sql：select sum(week_freq) from learning_lesson where user_id = ? and plan_status = 1
        Integer totalPlan = getBaseMapper().selectSumByUser(userId,PlanStatus.PLAN_RUNNING);//getBaseMapper就是当前Service对应的哪个mapper
        vo.setWeekTotalPlan(totalPlan);//总的计划数量
        //1.写sql查PO
        //sql：select  * from learning_lesson where user_id = ? and plan_status = 1
        Page<LearningLesson> lessonPage = lambdaQuery()
                .eq(LearningLesson::getUserId,userId)
                .eq(LearningLesson::getPlanStatus,PlanStatus.PLAN_RUNNING)
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        //2.校验list
        vo.setPages(lessonPage.getPages());
        vo.setTotal(lessonPage.getTotal());
        List<LearningLesson> records = lessonPage.getRecords();
        if(CollUtils.isEmpty(records)){
            return vo;
        }
        //3.转VO
        //缺了courseName、sections、weekLearnedSections
        List<LearningPlanVO> voList = new ArrayList<>();
        vo.setList(voList);
        Set<Long> courseIdSet = records.stream().map(LearningLesson::getCourseId).collect(Collectors.toSet());
        List<CourseSimpleInfoDTO> courseList = courseClient.getSimpleInfoList(courseIdSet);
        Map<Long, CourseSimpleInfoDTO> courseMap = courseList.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, c -> c));
        //分别查询每个课程的每周完成小节数
        //sql:select lesson_id as id ,count(*) as num from learning_record where user_id = ? and finish_time between ? and ? group by lesson_id
        List<IdAndNumDTO> courseFinishList = recordMapper.selectCountGroupByLesson(userId,begin,end);
        Map<Long, Integer> map = IdAndNumDTO.toMap(courseFinishList);
        for (LearningLesson record : records) {
            LearningPlanVO planVO = BeanUtils.copyBean(record,LearningPlanVO.class);
            voList.add(planVO);
            CourseSimpleInfoDTO course = courseMap.getOrDefault(record.getCourseId(), new CourseSimpleInfoDTO());
            planVO.setCourseName(course.getName());
            planVO.setSections(course.getSectionNum());
            planVO.setWeekLearnedSections(map.getOrDefault(record.getId(),0));//本周已学习的小节数
        }
        return vo;
    }

}
