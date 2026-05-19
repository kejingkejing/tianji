package com.tianji.learning.utils;

import com.tianji.common.utils.BeanUtils;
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
import java.util.concurrent.Delayed;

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
public class RecordCacheUtil2 {

    private final StringRedisTemplate redisTemplate;

    private static final String RECORD_CACHE_PREFIX = "record:cache:";

    private final DelayQueue<DelayTask<LearningRecord>> queue = new DelayQueue<>();

    private final LearningRecordMapper recordMapper;

    private final LearningLessonMapper lessonMapper;
    /**
     * 添加record到缓存并且添加到延迟队列
     *
     * @param record
     */
    public void add2Cache(LearningRecord record) {
        //添加到reids缓存
        writeCache(record);
        //添加消息到延迟消息队列中
        DelayTask<LearningRecord> task = new DelayTask<>(record, Duration.ofSeconds(20));
        queue.add(task);
    }

    //写缓存
    private void writeCache(LearningRecord record) {
        String key = RECORD_CACHE_PREFIX + record.getSectionId();
        String hashkey = String.valueOf(record.getLessonId());
        String value = JsonUtils.toJsonStr(record);
        redisTemplate.opsForHash().put(key, hashkey, value);
        redisTemplate.expire(key, Duration.ofMinutes(5));
    }

    //读缓存
    public LearningRecord readCache(Long lessonId, Long sectionId) {
        String key = RECORD_CACHE_PREFIX + lessonId;
        String hashkey = String.valueOf(sectionId);
        String result = (String) redisTemplate.opsForHash().get(key, hashkey);
        if (result != null) {
            return BeanUtils.toBean(result, LearningRecord.class);
        } else {
            //说明缓存中没有，要去数据库中查询
            return null;
        }
    }

    //删除缓存
    public void deleteCache(Long lessonId, Long sectionId) {
        String key = RECORD_CACHE_PREFIX + lessonId.toString();
        String hashKey = sectionId.toString();
        redisTemplate.opsForHash().delete(key, hashKey);
    }

    //对比reids中的缓存和延迟队列中的缓存
    public void consumQueue() throws InterruptedException {
        //核心点：对比redis中的moment和延迟队列中的moment，如果两者相等，跳过，不相等，更改monent值
        while (true) {
            DelayTask<LearningRecord> take = queue.take();
            LearningRecord message = take.getData();
            if (message == null) {
                continue;
            } else {
                LearningRecord cache = readCache(message.getLessonId(), message.getSectionId());
                if (cache == null) {
                    continue;
                }

                try {
                    if (Objects.equals(message.getMoment(),cache.getMoment())){
                        //值相等说明用户没有再继续看了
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
                } catch (Exception e) {
                    log.error("消费延迟队列出现异常",e);
                }

            }
        }
    }


}
