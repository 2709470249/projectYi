package com.yihanhui.topic.controller;

import com.yihanhui.topic.common.ApiResponse;
import com.yihanhui.topic.common.PageResult;
import com.yihanhui.topic.dto.RetrievalResponse;
import com.yihanhui.topic.dto.TopicCreateResponse;
import com.yihanhui.topic.dto.TopicQuery;
import com.yihanhui.topic.dto.TopicRequest;
import com.yihanhui.topic.dto.TopicVO;
import com.yihanhui.topic.service.RetrievalService;
import com.yihanhui.topic.service.TopicService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/topics")
@RequiredArgsConstructor
public class TopicController {
    private final TopicService topicService;
    private final RetrievalService retrievalService;

    @GetMapping
    public ApiResponse<PageResult<TopicVO>> page(@ModelAttribute TopicQuery query) {
        return ApiResponse.ok(topicService.page(query));
    }

    @GetMapping("/export")
    public void export(@ModelAttribute TopicQuery query, HttpServletResponse response) throws IOException {
        topicService.exportCsv(query, response);
    }

    @PostMapping
    public ApiResponse<TopicCreateResponse> create(@Valid @RequestBody TopicRequest request) {
        return ApiResponse.ok(topicService.createSelf(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<TopicVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(topicService.detail(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<TopicVO> update(@PathVariable Long id, @Valid @RequestBody TopicRequest request) {
        return ApiResponse.ok(topicService.update(id, request));
    }

    @PostMapping("/{id}/archive")
    public ApiResponse<Void> archive(@PathVariable Long id) {
        topicService.archive(id);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/similar")
    public ApiResponse<RetrievalResponse> similar(@PathVariable Long id,
                                                  @RequestParam(defaultValue = "5") int limit) {
        topicService.requireAccess(id, com.yihanhui.topic.security.SecurityUtils.currentUser());
        return ApiResponse.ok(retrievalService.similar(id, Math.max(1, Math.min(limit, 10))));
    }
}
