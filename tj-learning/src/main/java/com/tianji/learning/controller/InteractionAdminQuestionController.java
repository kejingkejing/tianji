package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.query.QuestionAdminPageQuery;
import com.tianji.learning.domain.query.QuestionPageQuery;
import com.tianji.learning.domain.vo.QuestionAdminVO;
import com.tianji.learning.domain.vo.QuestionVO;
import com.tianji.learning.service.IInteractionQuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 互动提问的问题表 前端控制器(管理端)
 * </p>
 *
 * @author wutong
 * @since 2024-07-14
 */
@RestController
@RequestMapping("/admin/questions")
@RequiredArgsConstructor
public class InteractionAdminQuestionController {
    private final IInteractionQuestionService questionService;

    @GetMapping("/page")
    public PageDTO<QuestionAdminVO> pageQueryAdmin(QuestionAdminPageQuery query){
        return questionService.pageQueryAdmin(query);
    }

    /**
     * 隐藏问题（隐藏或显示问题）
     * @param id
     * @param hidden
     */
    @PutMapping("/{id}/hidden/{hidden}")
    public void hiddenQuestionById(@PathVariable("id") Long id,
                                   @PathVariable("hidden") Boolean hidden){
        questionService.hiddenQuestionById(id, hidden);
    }

    /**
     * 管理端查看问题
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public QuestionAdminVO queryQuestionByIdAdmin(@PathVariable("id") Long id){
        return questionService.queryQuestionByIdAdmin(id);
    }
}
