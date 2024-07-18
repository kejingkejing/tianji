package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.cache.CategoryCache;
import com.tianji.api.client.course.CatalogueClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.client.search.SearchClient;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.course.CataSimpleInfoDTO;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.*;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.domain.query.QuestionAdminPageQuery;
import com.tianji.learning.domain.query.QuestionPageQuery;
import com.tianji.learning.domain.vo.QuestionAdminVO;
import com.tianji.learning.domain.vo.QuestionVO;
import com.tianji.learning.enums.QuestionStatus;
import com.tianji.learning.mapper.InteractionQuestionMapper;
import com.tianji.learning.mapper.InteractionReplyMapper;
import com.tianji.learning.service.IInteractionQuestionService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 互动提问的问题表 服务实现类
 * </p>
 *
 * @author wutong
 * @since 2024-07-14
 */
@Service
@RequiredArgsConstructor
public class InteractionQuestionServiceImpl extends ServiceImpl<InteractionQuestionMapper, InteractionQuestion> implements IInteractionQuestionService {
    private final UserClient userClient;
    private final InteractionReplyMapper replyMapper;
    private final SearchClient searchClient;
    private final CourseClient courseClient;
    private final CatalogueClient catalogueClient;
    private final CategoryCache categoryCache;

    @Override
    public void addQuestion( QuestionFormDTO dto) {
        //保存到数据库，对字段
        InteractionQuestion question = BeanUtils.copyBean(dto,InteractionQuestion.class);
        question.setUserId(UserContext.getUser());
        save(question);
    }

    @Override
    public PageDTO<QuestionVO> pageQueryQuestion(QuestionPageQuery query) {
        //0.校验
        if(query.getSectionId()==null&&query.getCourseId()==null){
            throw new BizIllegalException("参数不正确");
        }
        //1.先写sql查PO
        //sql：select  * from question where course_id = ? and sectionId = ? and user_id = ? and hidden = false order by create_time desc
        Long userId = UserContext.getUser();
        Page<InteractionQuestion> page = lambdaQuery()
                .select(InteractionQuestion.class, q -> !"description".equals(q.getProperty()))//不查询description字段
                .eq(query.getCourseId() != null, InteractionQuestion::getCourseId, query.getCourseId())
                .eq(query.getSectionId() != null, InteractionQuestion::getSectionId, query.getSectionId())
                .eq(BooleanUtils.isTrue(query.getOnlyMine()), InteractionQuestion::getUserId, userId)
                .eq(InteractionQuestion::getHidden, false)
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        //2.校验list
        List<InteractionQuestion> records = page.getRecords();
        if (CollUtils.isEmpty(records)) {
            return PageDTO.empty(page);
        }
        //3.转vo
        Set<Long> userIdSet = records.stream().map(InteractionQuestion::getUserId)
                .collect(Collectors.toSet());
        //根据latest_answer_id去查询latestReply的内容和用户名
        //sql：select  * from reply where id in()
        Set<Long> answerIdSet = records.stream()
                .map(InteractionQuestion::getLatestAnswerId)
                .filter(Objects::nonNull)//filter过滤，需要的是个boolean类型
                .collect(Collectors.toSet());
        Map<Long, InteractionReply> answerMap = new HashMap<>();
        if (CollUtils.isNotEmpty(answerIdSet)) {
            List<InteractionReply> answerList = replyMapper.selectBatchIds(answerIdSet);
            answerMap = answerList.stream().collect(Collectors.toMap(InteractionReply::getId, i -> i));
            Set<Long> answerUserIdSet = answerList.stream().map(InteractionReply::getUserId).collect(Collectors.toSet());
            userIdSet.addAll(answerUserIdSet);
        }
        List<UserDTO> userList = userClient.queryUserByIds(userIdSet);
        Map<Long, UserDTO> userMap = userList.stream().collect(Collectors.toMap(UserDTO::getId, u -> u));
        List<QuestionVO> voList = new ArrayList<>();
        for (InteractionQuestion record : records) {
            QuestionVO vo = BeanUtils.copyBean(record,QuestionVO.class);
            voList.add(vo);
            if(BooleanUtils.isFalse(record.getAnonymity())){//判断是否匿名，使用BooleanUtils放空指针
                UserDTO user = userMap.getOrDefault(record.getUserId(), new UserDTO());
                vo.setUserName(user.getName());
                vo.setUserIcon(user.getIcon());
            }
            InteractionReply reply = answerMap.getOrDefault(record.getLatestAnswerId(), new InteractionReply());
            vo.setLatestReplyContent(reply.getContent());//问题下最新的回答的内容（得通过latest_answer_id去reply表里找）
            if(BooleanUtils.isFalse(reply.getAnonymity())){//判断评论是不是匿名的
                UserDTO replyUser = userMap.getOrDefault(reply.getUserId(), new UserDTO());
                vo.setLatestReplyUser(replyUser.getName());//最新回答的用户的名称（先找到最新的回答，通过回答的userId再去userClient去找）
            }
        }
        return PageDTO.of(page,voList);
    }

    @Override
    public QuestionVO getQuestionById(Long id) {

        //1.写sql查po
        //sql：select * from question where id = ?
        InteractionQuestion question = getById(id);
        //2.校验
        if(question==null){
            return null;
        }
        //3.转vo
        QuestionVO vo = BeanUtils.copyBean(question,QuestionVO.class);
        if(BooleanUtils.isFalse(question.getAnonymity())){
            //非匿名
            UserDTO user = userClient.queryUserById(question.getUserId());
            vo.setUserName(user.getName());
            vo.setUserIcon(user.getIcon());
        }
        return vo;
    }

    @Override
    public PageDTO<QuestionAdminVO> pageQueryAdmin(QuestionAdminPageQuery query) {
        List<Long> courseIdList = new ArrayList<>();
        if(StringUtils.isNotEmpty(query.getCourseName())){
            //只有输入这个关键字的情况下，才去查询ES
            //通过ES查出来的是ID的集合
            courseIdList = searchClient.queryCoursesIdByName(query.getCourseName());
            if(CollUtils.isEmpty(courseIdList)){
                //通过ES没查到数据
                return PageDTO.empty(0L,0L);
            }
        }
        //1.写sql查PO
        //sql：select * from question where course_id in () and status=? and update_time between ? and ?
        Page<InteractionQuestion> page = lambdaQuery()
                .in(CollUtils.isNotEmpty(courseIdList), InteractionQuestion::getCourseId, courseIdList)//in想要生效，必须是ES去查了，并且查出来东西了
                .eq(query.getStatus() != null, InteractionQuestion::getStatus, query.getStatus())
                .between(query.getBeginTime() != null && query.getEndTime() != null,
                        InteractionQuestion::getUpdateTime, query.getBeginTime(), query.getEndTime())
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        //2.校验list
        List<InteractionQuestion> records = page.getRecords();
        if(CollUtils.isEmpty(records)){
            return PageDTO.empty(page);
        }
        //3.转VO
        //查用户
        Set<Long> userIdSet = new HashSet<>();
        Set<Long> courseIdSet = new HashSet<>();
        Set<Long> cataIdSet = new HashSet<>();//章节都在catalogue里面，所以放一个set
        for (InteractionQuestion record : records) {//性能比map要更高
            userIdSet.add(record.getUserId());
            courseIdSet.add(record.getCourseId());
            cataIdSet.add(record.getChapterId());
            cataIdSet.add(record.getSectionId());
        }
        List<UserDTO> userList = userClient.queryUserByIds(userIdSet);
        Map<Long, String> userMap = userList.stream().collect(Collectors.toMap(UserDTO::getId, UserDTO::getName));
        List<CourseSimpleInfoDTO> courseList = courseClient.getSimpleInfoList(courseIdSet);
        Map<Long, CourseSimpleInfoDTO> courseMap = courseList.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, c -> c));
        List<CataSimpleInfoDTO> cataList = catalogueClient.batchQueryCatalogue(cataIdSet);
        Map<Long, String> cataMap = cataList.stream().collect(Collectors.toMap(CataSimpleInfoDTO::getId, CataSimpleInfoDTO::getName));
        List<QuestionAdminVO> voList = new ArrayList<>();
        for (InteractionQuestion record : records) {
            QuestionAdminVO vo = BeanUtils.copyBean(record,QuestionAdminVO.class);
            voList.add(vo);
            vo.setUserName(userMap.get(record.getUserId()));//用户名
            CourseSimpleInfoDTO course = courseMap.get(record.getCourseId());
            if(course!=null){
                vo.setCourseName(course.getName());//课程名
                String categoryNames = categoryCache.getCategoryNames(course.getCategoryIds());
                vo.setCategoryName(categoryNames);//课程的分类（本地缓存）
            }
            vo.setChapterName(cataMap.get(record.getChapterId()));//章名称（catalogueClient）
            vo.setSectionName(cataMap.get(record.getSectionId()));//节名称（catalogueClient）
        }
        return PageDTO.of(page,voList);
    }


    @Override
    public void hiddenQuestionById(Long id, Boolean hidden) {
        lambdaUpdate()
                .set(InteractionQuestion::getHidden,hidden)
                .eq(InteractionQuestion::getId,id)
                .update();
    }

    @Override
    public QuestionAdminVO queryQuestionByIdAdmin(Long id) {
        InteractionQuestion question = getById(id);
        if (question == null) {
            return null;
        }
        QuestionAdminVO vo = BeanUtils.copyBean(question, QuestionAdminVO.class);
        //用户信息
        UserDTO user = userClient.queryUserById(question.getUserId());
        if (user != null) {
            //管理端是不管匿名信息的
            vo.setUserName(user.getName());
            vo.setUserIcon(user.getIcon());
        }
        //课程信息
        CourseFullInfoDTO course = courseClient.getCourseInfoById(
                question.getCourseId(), false, true);
        if (course != null) {
            vo.setCourseName(course.getName());
            //分类信息，从缓存里拿
            vo.setCategoryName(categoryCache.getCategoryNames(course.getCategoryIds()));
            //教师信息，在课程里
            List<Long> teacherIds = course.getTeacherIds();
            List<UserDTO> teachers = userClient.queryUserByIds(teacherIds);
            if(CollUtils.isNotEmpty(teachers)) {
                vo.setTeacherName(teachers.stream()
                        .map(UserDTO::getName)
                        //逗号分割组成字符串
                        .collect(Collectors.joining("，")));
            }
        }
        //章节信息
        List<CataSimpleInfoDTO> catas = catalogueClient.batchQueryCatalogue(
                List.of(question.getChapterId(), question.getSectionId()));
        Map<Long, String> cataMap =  catas.stream()
                .collect(Collectors.toMap(CataSimpleInfoDTO::getId, CataSimpleInfoDTO::getName));
        vo.setChapterName(cataMap.getOrDefault(question.getChapterId(), ""));
        vo.setSectionName(cataMap.getOrDefault(question.getSectionId(), ""));
        //修改状态为已查看
        lambdaUpdate()
                .set(InteractionQuestion::getStatus, QuestionStatus.CHECKED)
                .eq(InteractionQuestion::getId,id)
                .update();
        return vo;

    }

    @Override
    public void updateQuestionById(Long id, QuestionFormDTO dto) {
        Long userId = UserContext.getUser();
        InteractionQuestion question = getById(id);
        if (question == null) {
            throw new BadRequestException("问题不存在");
        }
        //判断是否是当前用户的问题
        if (!question.getUserId().equals(userId)) {
            // 不是，抛出异常
            throw new BadRequestException("无权修改他人的问题");
        }
        //修改问题
        InteractionQuestion updateQuestion = BeanUtils.toBean(dto, InteractionQuestion.class);
        updateQuestion.setId(id);
        //根据id修改这个对象里不为null的字段

        updateQuestion.setStatus(QuestionStatus.UN_CHECK);
        updateById(updateQuestion);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteQuestionById(Long id) {
        Long userId = UserContext.getUser();
        InteractionQuestion question = getById(id);
        if (question == null) {
            return;
        }
        //判断是否是当前用户的问题
        if (!question.getUserId().equals(userId)) {
            // 不是，抛出异常
            throw new BadRequestException("无权删除他人的问题");
        }
        // 4.删除问题
        removeById(id);
        // 5.删除答案
        replyMapper.delete(new LambdaQueryWrapper<InteractionReply>()
                .eq(InteractionReply::getQuestionId, id));

    }
}
