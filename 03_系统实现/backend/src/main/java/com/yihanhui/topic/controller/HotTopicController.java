package com.yihanhui.topic.controller;

import com.yihanhui.topic.common.ApiResponse;
import com.yihanhui.topic.dto.HotTopicVO;
import com.yihanhui.topic.service.HotTopicService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/hot-topics")
@RequiredArgsConstructor
public class HotTopicController {
    private final HotTopicService hotTopicService;

    @GetMapping
    public ApiResponse<List<HotTopicVO>> list(@RequestParam(required = false) String platform,
                                              @RequestParam(required = false) String category) {
        return ApiResponse.ok(hotTopicService.publicList(platform, category));
    }
}
