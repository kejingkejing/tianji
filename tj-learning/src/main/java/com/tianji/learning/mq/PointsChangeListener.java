package com.tianji.learning.mq;

import com.tianji.common.constants.MqConstants;
import com.tianji.learning.enums.PointsRecordType;
import com.tianji.learning.mq.dto.SignInMessage;
import com.tianji.learning.service.impl.PointsRecordServiceImpl;
import com.tianji.learning.service.impl.SignRecordServiceImpl;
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
public class PointsChangeListener {

    private final PointsRecordServiceImpl recordService;

    /**
     * 积分
     * @param message
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "sign.points.queue",durable = "true"),
            exchange = @Exchange(value = MqConstants.Exchange.LEARNING_EXCHANGE,type = ExchangeTypes.TOPIC),
            key = MqConstants.Key.SIGN_IN))
    public void signInpoint(SignInMessage message){
        log.info("积分消费到了,{}",message);
        if (message==null ||message.getPoint()==null ||message.getUserId()==null){
            log.info("积分签到签到消费者消费的消息体有问题,{}",message);
            return;
        }
        //新增积分
        recordService.addPoint(message.getUserId(),message.getPoint(), PointsRecordType.SIGN);
    }

    /**
     * 视频
     * @param userId
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "learning.points.queue",durable = "true"),
            exchange = @Exchange(value = MqConstants.Exchange.LEARNING_EXCHANGE,type = ExchangeTypes.TOPIC),
            key = MqConstants.Key.LEARN_SECTION))
    public void signInpoint(Long userId){
        log.info("视频消费到了,{}",userId);
        if (userId==null ){
            log.info("视频签到签到消费者消费的消息体有问题,{}",userId);
            return;
        }
        //新增积分
        recordService.addPoint(userId,10, PointsRecordType.LEARNING);
    }

}
