package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.query.QuestionPageQuery;
import com.tianji.learning.domain.vo.QuestionVO;
import com.tianji.learning.service.IInteractionQuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 互动提问的问题表 前端控制器
 * </p>
 *
 * @author wutong
 * @since 2024-07-14
 */
@RestController
@RequestMapping("/questions")
@RequiredArgsConstructor
public class InteractionQuestionController {
    private final IInteractionQuestionService questionService;

    @PostMapping
    public void addQuestion(@RequestBody QuestionFormDTO dto){
        questionService.addQuestion(dto);
    }

    @GetMapping("/page")
    public PageDTO<QuestionVO> pageQueryQuestion(QuestionPageQuery query){
        return questionService.pageQueryQuestion(query);
    }

    @GetMapping("/{id}")
    public QuestionVO getQuestionById(@PathVariable("id")Long id){
        return questionService.getQuestionById(id);
    }
}
