package com.yihanhui.topic.controller;

import com.yihanhui.topic.common.ApiResponse;
import com.yihanhui.topic.common.PageResult;
import com.yihanhui.topic.dto.RetrievalLogVO;
import com.yihanhui.topic.dto.RetrievalRequest;
import com.yihanhui.topic.dto.RetrievalResponse;
import com.yihanhui.topic.service.RetrievalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/retrieval")
@RequiredArgsConstructor
public class RetrievalController {
    private final RetrievalService retrievalService;

    @PostMapping("/search")
    public ApiResponse<RetrievalResponse> search(@Valid @RequestBody RetrievalRequest request) {
        return ApiResponse.ok(retrievalService.search(request));
    }

    @GetMapping("/logs")
    public ApiResponse<PageResult<RetrievalLogVO>> logs(@RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(retrievalService.logs(page, Math.min(size, 100)));
    }
}
