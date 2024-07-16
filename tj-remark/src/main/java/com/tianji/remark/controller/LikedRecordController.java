package com.tianji.remark.controller;


import com.tianji.remark.domain.dto.LikeRecordFormDTO;
import com.tianji.remark.service.ILikedRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * <p>
 * 点赞记录表 前端控制器
 * </p>
 *
 * @author wutong
 * @since 2024-07-16
 */
@RestController
@RequestMapping("/likes")
@RequiredArgsConstructor
public class LikedRecordController {
    private final ILikedRecordService recordService;

    @PostMapping
    public void addLikeRecord(@RequestBody LikeRecordFormDTO dto){
        recordService.addLikeRecord(dto);
    }

    @GetMapping("/list")
    public List<Long> queryLikedList(@RequestParam List<Long> bizIds){
        return recordService.queryLikedList(bizIds);
    }
}
