package com.tianji.learning.mq;


import com.tianji.api.dto.trade.OrderBasicDTO;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.JsonUtils;
import com.tianji.learning.service.ILearningLessonService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class LessonChangeListener {

    private final ILearningLessonService lessonService;

    /**
     * 消费的方法
     * @param dto
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "learning.lesson.pay.queue",durable = "true"),
            exchange = @Exchange(value = MqConstants.Exchange.ORDER_EXCHANGE,type = ExchangeTypes.TOPIC),
            key = MqConstants.Key.ORDER_PAY_KEY))
    public void addLesson(OrderBasicDTO dto){
        //如果这里面出现异常，他会重试三次，然后扔到死信队列：error.topic
        log.info("购买课程接收到mq消息：{}",dto);
        //校验dto
        if(dto==null||dto.getUserId()==null|| CollUtils.isEmpty(dto.getCourseIds())){
            //说明参数有问题
            log.error("添加课表收到的消息有问题：{}",dto);
            return;
        }
        lessonService.addLesson(dto.getUserId(),dto.getCourseIds());
    }

    /**
     * 收到退款成功消息，要去删除课程
     * @param dto
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "learning.lesson.refund.queue",durable = "true"),
            exchange = @Exchange(value = MqConstants.Exchange.ORDER_EXCHANGE,type = ExchangeTypes.TOPIC),
            key = MqConstants.Key.ORDER_REFUND_KEY
    ))
    public void deleteLessons(OrderBasicDTO dto){
        log.debug("LessonChangeListener::deleteLessons,消费到消息:{}", JsonUtils.toJsonStr(dto));
        if(dto==null||dto.getUserId()==null|| CollUtils.isEmpty(dto.getCourseIds())){
            log.error("LessonChangeListener::deleteLessons,消费到消息的参数有问题:{}",JsonUtils.toJsonStr(dto));
            return;
        }
        lessonService.deleteLessons(dto.getUserId(),dto.getCourseIds());
    }

}
