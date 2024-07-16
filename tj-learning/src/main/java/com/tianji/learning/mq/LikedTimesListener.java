package com.tianji.learning.mq;

import com.tianji.api.dto.remark.LikedTimesDTO;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.utils.CollUtils;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.service.IInteractionReplyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Component
@Slf4j
@RequiredArgsConstructor
public class LikedTimesListener {

    private final IInteractionReplyService replyService;

    /**
     * 专门处理QA也就是问答的点赞数量的
     * @param dto
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "qa.liked.times.queue",durable = "true"),
            exchange = @Exchange(value = MqConstants.Exchange.LIKE_RECORD_EXCHANGE,type = ExchangeTypes.TOPIC),
            key = MqConstants.Key.QA_LIKED_TIMES_KEY))
    public void likeTimesChange(List<LikedTimesDTO> dtoList){
        log.info("问答点赞数量的消费者消费到消息：{}",dtoList);
        //校验
        if(CollUtils.isEmpty(dtoList)){
            log.error("问答点赞数量的消费者消费到消息有问题：{}",dtoList);
            return;
        }
        //处理业务：为了修改那个评论或回答的点赞数量
        //sql：update reply set liked_times = ? where id = 1
        //sql：update reply set liked_times = ? where id = 2
        //sql：update reply set liked_times = ? where id = 3
        //sql：update reply set liked_times = ? where id = 4
        //批量修改
        List<InteractionReply> replyList = dtoList.stream().map(dto -> {
            InteractionReply reply = new InteractionReply();
            reply.setLikedTimes(dto.getLikedTimes());
            reply.setId(dto.getBizId());
            return reply;
        }).collect(Collectors.toList());
        replyService.updateBatchById(replyList);
    }
}
