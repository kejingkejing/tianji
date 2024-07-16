package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.remark.RemarkClient;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.ReplyDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.enums.QuestionStatus;
import com.tianji.learning.mapper.InteractionReplyMapper;
import com.tianji.learning.service.IInteractionQuestionService;
import com.tianji.learning.service.IInteractionReplyService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 互动问题的回答或评论 服务实现类
 * </p>
 *
 * @author wutong
 * @since 2024-07-14
 */
@Service
@RequiredArgsConstructor
public class InteractionReplyServiceImpl extends ServiceImpl<InteractionReplyMapper, InteractionReply> implements IInteractionReplyService {
    private final IInteractionQuestionService questionService;
    private final UserClient userClient;
    private final RemarkClient remarkClient;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addReply(ReplyDTO dto) {
        //先把dto转换成PO

        InteractionReply reply = BeanUtils.copyBean(dto, InteractionReply.class);
        //考虑一下缺的字段
        reply.setUserId(UserContext.getUser());
        //判断是否是问题的回答
        boolean isAnswer = false;

        if (dto.getAnswerId() == null) {
            //回答问题
            isAnswer = true;
        } else {
            //评论
            this.lambdaUpdate()
                    .setSql("reply_times = reply_times + 1")
                    .eq(InteractionReply::getId, dto.getAnswerId()).update();
        }
        this.save(reply);
        if(isAnswer||dto.getIsStudent()){
            //管理端也有可能评论
            questionService.lambdaUpdate()
                    .setSql(isAnswer, "answer_times = answer_times + 1")
                    .set(isAnswer, InteractionQuestion::getLatestAnswerId, reply.getId())
                    .set(dto.getIsStudent(),InteractionQuestion::getStatus, QuestionStatus.UN_CHECK)
                    .eq(InteractionQuestion::getId, dto.getQuestionId())
                    .update();
        }
    }


    @Override
    public PageDTO<ReplyVO> queryReplyPage(ReplyPageQuery query,boolean isAdmin) {
        if(query.getQuestionId()==null&&query.getAnswerId()==null){
            throw new BadRequestException("问题id和回答id不能同时为null");
        }
        //查询的时候主要区分是回答还是评论，questionId和answerId
        Page<InteractionReply> page = lambdaQuery()
                //questionId不为空代表是查回答
                .eq(query.getQuestionId() != null, InteractionReply::getQuestionId, query.getQuestionId())
                //查询回答还要加上answerId为0才可以
                .eq(query.getQuestionId() != null, InteractionReply::getAnswerId, 0)
                //answerId不为null表示查询回答下的评论
                .eq(query.getAnswerId() != null, InteractionReply::getAnswerId, query.getAnswerId())
                //默认只查询不隐藏的
                .eq(!isAdmin,InteractionReply::getHidden, false)
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<InteractionReply> records = page.getRecords();
        if(CollUtils.isEmpty(records)){
            return PageDTO.empty(page);
        }

        //用户相关信息
        Set<Long> userIdSet = records.stream().map(InteractionReply::getUserId).collect(Collectors.toSet());
        //反正都是从userclient查，所以两次合并成一次
        Set<Long> targetUserIdSet = records.stream().map(InteractionReply::getTargetUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        userIdSet.addAll(targetUserIdSet);
        List<UserDTO> userList = userClient.queryUserByIds(userIdSet);
        Map<Long, UserDTO> userMap = userList.stream().collect(Collectors.toMap(UserDTO::getId, u -> u));


        Set<Long> targetReplyIdSet = records.stream().map(InteractionReply::getTargetReplyId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long,InteractionReply> replyMap = new HashMap<>();
        if(CollUtils.isNotEmpty(targetReplyIdSet)){
            List<InteractionReply> replyList = listByIds(targetReplyIdSet);
            replyMap = replyList.stream().collect(Collectors.toMap(InteractionReply::getId,r->r));
        }

        //处理点赞
        List<Long> replyIds = records.stream().map(InteractionReply::getId).collect(Collectors.toList());
        List<Long> likedList = remarkClient.queryLikedList(replyIds);
        //转成vo
        //转换的过程中最复杂的就是要考虑评论回复的那个评论是否匿名
        List<ReplyVO> voList = new ArrayList<>(records.size());
        for (InteractionReply record : records) {
            ReplyVO vo = BeanUtils.copyBean(record,ReplyVO.class);
            voList.add(vo);
            //需要填充5个字段，userName、userIcon、userType、liked、targetUserName
            //userName、userIcon、userType从用户信息里找
            UserDTO user = userMap.get(record.getUserId());
            if(user!=null && !record.getAnonymity()){
                vo.setUserName(user.getName());
                vo.setUserIcon(user.getIcon());
                vo.setUserType(user.getType());
            }
            //liked点赞内容先不管
            //点赞
            boolean liked = likedList.contains(record.getId());//包含
            vo.setLiked(liked);
            //只有targetReplyId不为空才证明是回复评论的评论
            if(record.getTargetReplyId()!=null){
                //用户名，得从targetUserId里找
                //但是还要判断是否匿名，这个匿名只能从回复的那个评论里找，就是通过targetReplyId找到对应的评论
                UserDTO replyUser = userMap.get(record.getTargetUserId());
                InteractionReply reply = replyMap.get(record.getTargetReplyId());
                if(reply!=null && replyUser!=null && !reply.getAnonymity()){
                    vo.setTargetUserName(replyUser.getName());
                }
            }
        }

        return PageDTO.of(page,voList);
    }

    @Override
    public void hiddenReply(Long id, Boolean hidden) {
        InteractionReply reply = getById(id);
        if (reply == null) {
            return;
        }
        lambdaUpdate()
                .set(InteractionReply::getHidden,hidden)
                .eq(InteractionReply::getId,id)
                .update();
    }
}
