package com.yihanhui.topic.controller;

import com.yihanhui.topic.agent.AgentService;
import com.yihanhui.topic.agent.OcrService;
import com.yihanhui.topic.common.ApiResponse;
import com.yihanhui.topic.dto.AgentStatusVO;
import com.yihanhui.topic.dto.AgentTextRequest;
import com.yihanhui.topic.dto.OcrResultVO;
import com.yihanhui.topic.dto.RetrievalDraftVO;
import com.yihanhui.topic.dto.TopicDraftVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 智能解析接口。
 * 只产出草稿，不写库：登记仍需用户确认后走 POST /topics，调取仍走 /retrieval/search。
 * 截图识别只返回 OCR 原文，再复用 draft-topic，不会自动入库。
 */
@RestController
@RequestMapping("/api/v1/agent")
@RequiredArgsConstructor
public class AgentController {
    private final AgentService agentService;
    private final OcrService ocrService;

    @GetMapping("/status")
    public ApiResponse<AgentStatusVO> status() {
        return ApiResponse.ok(agentService.status());
    }

    @PostMapping("/draft-topic")
    public ApiResponse<TopicDraftVO> draftTopic(@Valid @RequestBody AgentTextRequest request) {
        return ApiResponse.ok(agentService.draftTopic(request.getText(), Boolean.TRUE.equals(request.getFromOcr())));
    }

    @PostMapping(value = "/ocr-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<OcrResultVO> ocrImage(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(ocrService.recognize(file));
    }

    @PostMapping("/parse-retrieval")
    public ApiResponse<RetrievalDraftVO> parseRetrieval(@Valid @RequestBody AgentTextRequest request) {
        return ApiResponse.ok(agentService.parseRetrieval(request.getText()));
    }
}
