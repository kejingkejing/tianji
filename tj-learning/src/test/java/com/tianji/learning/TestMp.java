package com.tianji.learning;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.mapper.LearningLessonMapper;
import com.tianji.learning.service.ILearningLessonService;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Slf4j
public class TestMp {
    @Autowired
    private ILearningLessonService lessonService;

    @Autowired
    private LearningLessonMapper lessonMapper;

    @Test
    public void test(){
        Page<LearningLesson> page = new Page<>(1,10);
        //lessonService.lambdaQuery().page(page);

        Page<LearningLesson> pageResult = lessonMapper.testPage(page);
        log.info("pageResult:{}",pageResult);
    }
}
