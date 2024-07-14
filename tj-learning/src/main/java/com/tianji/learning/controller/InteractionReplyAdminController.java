package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.ReplyDTO;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.service.IInteractionReplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 互动问题的回答或评论管理端 前端控制器
 * </p>
 *
 * @author wutong
 * @since 2023-06-03
 */
@RestController
@RequestMapping("/admin/replies")
@RequiredArgsConstructor
public class InteractionReplyAdminController {
    private final IInteractionReplyService replyService;

    @GetMapping("page")
    public PageDTO<ReplyVO> queryAdminReplyPage(ReplyPageQuery query){
        //有点区别
        //1.不匿名了
        //2.不隐藏了
        return replyService.queryReplyPage(query,true);
    }

    /**
     * 隐藏回答或评论
     * @param id
     * @param hidden
     */
    @PutMapping("/{id}/hidden/{hidden}")
    public void hiddenReply(@PathVariable("id") Long id,
                            @PathVariable("hidden") Boolean hidden){
        replyService.hiddenReply(id, hidden);
    }
}
