package com.yihanhui.topic.controller;

import com.yihanhui.topic.common.ApiResponse;
import com.yihanhui.topic.dto.DashboardSummaryVO;
import com.yihanhui.topic.dto.DistributionVO;
import com.yihanhui.topic.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public ApiResponse<DashboardSummaryVO> summary() {
        return ApiResponse.ok(dashboardService.summary());
    }

    @GetMapping("/distribution")
    public ApiResponse<DistributionVO> distribution(@RequestParam(required = false) String platform,
                                                    @RequestParam(required = false) String category,
                                                    @RequestParam(required = false) String followerTier,
                                                    @RequestParam(required = false) Long batchId) {
        return ApiResponse.ok(dashboardService.distribution(platform, category, followerTier, batchId));
    }
}
