package com.yihanhui.topic.controller;

import com.yihanhui.topic.common.ApiResponse;
import com.yihanhui.topic.dto.OptionVO;
import com.yihanhui.topic.service.DictService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/dicts")
@RequiredArgsConstructor
public class DictController {
    private final DictService dictService;

    @GetMapping
    public ApiResponse<Map<String, List<OptionVO>>> grouped() {
        return ApiResponse.ok(dictService.grouped(false));
    }
}
