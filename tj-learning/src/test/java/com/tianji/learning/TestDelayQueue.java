package com.tianji.learning;


import com.tianji.learning.utils.DelayTask;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.DelayQueue;

@Slf4j
public class TestDelayQueue {

    @Test
    public void testDelay() throws InterruptedException {
        //延迟消息
        DelayTask<String> task1 = new DelayTask<>("火箭1号", Duration.ofSeconds(10));
        DelayTask<String> task2 = new DelayTask<>("火箭2号", Duration.ofSeconds(5));
        DelayTask<String> task3 = new DelayTask<>("火箭3号", Duration.ofSeconds(1));
        DelayTask<String> task4 = new DelayTask<>("火箭4号", Duration.ofSeconds(8));
        //需要一个延迟队列
        DelayQueue<DelayTask<String>> queue = new DelayQueue<>();
//        log.info("开始消费");
//        queue.take();
        log.info("开始放消息");
        queue.add(task1);
        queue.add(task2);
        queue.add(task3);
        queue.add(task4);
        //还需要消费
        while(true){
            DelayTask<String> task = queue.take();
            log.info(task.getData()+"发射");
        }
    }
}
