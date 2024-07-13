package com.tianji.learning.utils;

import com.tianji.common.utils.JsonUtils;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.po.LearningRecord;
import com.tianji.learning.mapper.LearningLessonMapper;
import com.tianji.learning.mapper.LearningRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.DelayQueue;

/**
 * 工具类提供方法：
 * 1.添加到缓存并且发送一个延迟消息
 * 2.查询缓存
 * 3.清理缓存
 * 4.消费消息
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class RecordCacheUtil {

    private final StringRedisTemplate redisTemplate;
    private static final String RECORD_CACHE_PREFIX = "record:cache:";
    private final DelayQueue<DelayTask<LearningRecord>> queue = new DelayQueue<>();
    private final LearningRecordMapper recordMapper;
    private final LearningLessonMapper lessonMapper;
    private static volatile boolean startConsume = true;

    @PostConstruct//这个注解是bean的生命周期（初始化），钩子函数
    public void init(){
        log.info("工具类开始消费");
        //new Thread(this::consumeQueue).start(); 太low了
        //搞一个线程池
        CompletableFuture.runAsync(this::consumeQueue);//JDK8自带的线程池的使用方法
    }

    @PreDestroy//bean销毁之前执行的方法，优雅停止
    public void destroy(){
        log.info("开始销毁");
        startConsume = false;
    }

    /**
     * 消费延迟消息，项目已启动就直接调用
     */
    public void consumeQueue(){
        while(startConsume){//为了能一直消费里面的消息，所以要死循环
            try {
                DelayTask<LearningRecord> task = queue.take();
                LearningRecord message = task.getData();
                if(message==null){
                    //说明消息是空的，直接不要了
                    continue;
                }
                //查询缓存
                LearningRecord cache = readCache(message.getLessonId(), message.getSectionId());
                if(cache==null){
                    //说明缓存没东西
                    continue;
                }
                //对比缓存的moment和message的moment
                if(Objects.equals(cache.getMoment(),message.getMoment())){
                    //说明看完了
                    //更新record---》moment
                    //sql：update learning_record set moment = ? where id = ?
                    LearningRecord updateRecord = new LearningRecord();
                    updateRecord.setMoment(cache.getMoment());
                    updateRecord.setId(cache.getId());
                    recordMapper.updateById(updateRecord);
                    //更新lesson--》最近学习时间和小节
                    //sql：update learning_lesson set latest_learn_time = ? ,latest_learn_id = ? where id = ?
                    LearningLesson updateLesson = new LearningLesson();
                    updateLesson.setId(cache.getLessonId());
                    updateLesson.setLatestLearnTime(LocalDateTime.now().minusSeconds(20));
                    updateLesson.setLatestSectionId(cache.getSectionId());
                    lessonMapper.updateById(updateLesson);
                }
                //如果代码走到这，说明没看完，继续消费
            } catch (Exception e) {//捕获所有异常，并且不能抛异常，否则这个循环消费的方法就断了
                log.error("消费延迟队列出现异常",e);
            }
        }
    }


    /**
     * 添加record到缓存并且添加到延迟队列
     * @param record
     */
    public void add2Cache(LearningRecord record){
        //1。添加到缓存
        writeCache(record);
        //2.添加任务到延迟队列
        DelayTask<LearningRecord> task = new DelayTask<>(record,Duration.ofSeconds(20));
        queue.add(task);
    }

    public void writeCache(LearningRecord record) {
        //存redis的时候，第一步永远想一下用的什么数据结构？---hash
        //使用redis存储的时候，key设计最好加一个头
        String key = RECORD_CACHE_PREFIX + record.getLessonId().toString();
        String hashKey = record.getSectionId().toString();
        String value = JsonUtils.toJsonStr(record);
        redisTemplate.opsForHash().put(key,hashKey,value);
        redisTemplate.expire(key, Duration.ofMinutes(5));
    }

    /**
     * 专门查缓存
     * @param lessonId
     * @param sectionId
     * @return
     */
    public LearningRecord readCache(Long lessonId,Long sectionId){
        String key = RECORD_CACHE_PREFIX +lessonId.toString();
        String hashKey = sectionId.toString();
        String obj = (String) redisTemplate.opsForHash().get(key, hashKey);
        if(obj==null){
            //缓存没有
            return null;
        }
        return JsonUtils.toBean(obj,LearningRecord.class);
    }

    /**
     * 清空缓存
     * @param lessonId
     * @param sectionId
     */
    public void cleanCache(Long lessonId,Long sectionId){
        String key = RECORD_CACHE_PREFIX +lessonId.toString();
        String hashKey = sectionId.toString();
        redisTemplate.opsForHash().delete(key,hashKey);
    }


}
