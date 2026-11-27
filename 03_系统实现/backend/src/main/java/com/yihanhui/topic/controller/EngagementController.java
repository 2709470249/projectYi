package com.yihanhui.topic.controller;

import com.yihanhui.topic.common.ApiResponse;
import com.yihanhui.topic.dto.EngagementRequest;
import com.yihanhui.topic.dto.EngagementSaveResponse;
import com.yihanhui.topic.dto.EngagementSummaryVO;
import com.yihanhui.topic.dto.PendingVO;
import com.yihanhui.topic.service.EngagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class EngagementController {
    private final EngagementService engagementService;

    @GetMapping("/engagements/pending")
    public ApiResponse<List<PendingVO>> pending() {
        return ApiResponse.ok(engagementService.pending());
    }

    @GetMapping("/engagements/summary")
    public ApiResponse<EngagementSummaryVO> summary() {
        return ApiResponse.ok(engagementService.summary());
    }

    @PutMapping("/topics/{id}/engagement")
    public ApiResponse<EngagementSaveResponse> save(@PathVariable Long id,
                                                    @Valid @RequestBody EngagementRequest request) {
        return ApiResponse.ok(engagementService.save(id, request));
    }
}
