package com.yihanhui.topic.controller;

import com.yihanhui.topic.common.ApiResponse;
import com.yihanhui.topic.common.PageResult;
import com.yihanhui.topic.dto.DictItemRequest;
import com.yihanhui.topic.dto.HotTopicRequest;
import com.yihanhui.topic.dto.HotTopicVO;
import com.yihanhui.topic.dto.ResetPasswordRequest;
import com.yihanhui.topic.dto.SampleImportResult;
import com.yihanhui.topic.dto.ScoreVO;
import com.yihanhui.topic.dto.TopicCreateResponse;
import com.yihanhui.topic.dto.TopicQuery;
import com.yihanhui.topic.dto.TopicRequest;
import com.yihanhui.topic.dto.TopicVO;
import com.yihanhui.topic.dto.UserCreateRequest;
import com.yihanhui.topic.dto.UserUpdateRequest;
import com.yihanhui.topic.dto.UserVO;
import com.yihanhui.topic.entity.OperationLog;
import com.yihanhui.topic.entity.ScoreBatch;
import com.yihanhui.topic.entity.SysDictItem;
import com.yihanhui.topic.entity.Topic;
import com.yihanhui.topic.entity.TopicScore;
import com.yihanhui.topic.mapper.SysDictItemMapper;
import com.yihanhui.topic.mapper.TopicMapper;
import com.yihanhui.topic.security.SecurityUtils;
import com.yihanhui.topic.service.DictService;
import com.yihanhui.topic.service.HotTopicService;
import com.yihanhui.topic.service.OperationLogService;
import com.yihanhui.topic.service.SampleImportService;
import com.yihanhui.topic.service.ScoringService;
import com.yihanhui.topic.service.TopicService;
import com.yihanhui.topic.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {
    private final UserService userService;
    private final DictService dictService;
    private final SysDictItemMapper dictItemMapper;
    private final HotTopicService hotTopicService;
    private final TopicService topicService;
    private final TopicMapper topicMapper;
    private final OperationLogService operationLogService;
    private final ScoringService scoringService;
    private final SampleImportService sampleImportService;

    // ---------- 账号 ----------
    @GetMapping("/users")
    public ApiResponse<PageResult<UserVO>> users(@RequestParam(required = false) String keyword,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(userService.page(keyword, page, Math.min(size, 100)));
    }

    @PostMapping("/users")
    public ApiResponse<Map<String, Object>> createUser(@Valid @RequestBody UserCreateRequest request) {
        UserVO user = userService.create(request);
        String temporaryPassword = request.getPassword() == null || request.getPassword().isBlank()
                ? "Topic@2026" : request.getPassword();
        return ApiResponse.ok(Map.of("user", user, "temporaryPassword", temporaryPassword));
    }

    @PutMapping("/users/{id}")
    public ApiResponse<UserVO> updateUser(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        return ApiResponse.ok(userService.update(id, request));
    }

    @PutMapping("/users/{id}/password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(id, request.getNewPassword());
        return ApiResponse.ok();
    }

    // ---------- 字典 ----------
    @GetMapping("/dict-items")
    public ApiResponse<List<SysDictItem>> dictItems(@RequestParam(required = false) String type) {
        if (type == null || type.isBlank()) {
            return ApiResponse.ok(dictItemMapper.selectList(null));
        }
        return ApiResponse.ok(dictService.listByType(type, true));
    }

    @PostMapping("/dict-items")
    public ApiResponse<SysDictItem> createDictItem(@Valid @RequestBody DictItemRequest request) {
        return ApiResponse.ok(dictService.create(request));
    }

    @PutMapping("/dict-items/{id}")
    public ApiResponse<SysDictItem> updateDictItem(@PathVariable Long id,
                                                   @Valid @RequestBody DictItemRequest request) {
        return ApiResponse.ok(dictService.update(id, request));
    }

    // ---------- 样本 ----------
    @GetMapping("/samples")
    public ApiResponse<PageResult<TopicVO>> samples(@RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String platform,
                                                    @RequestParam(required = false) String category,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        TopicQuery query = new TopicQuery();
        query.setKeyword(keyword);
        query.setPlatform(platform);
        query.setCategory(category);
        query.setPage(page);
        query.setSize(Math.min(size, 100));
        return ApiResponse.ok(topicService.samplePage(query));
    }

    @PostMapping("/samples")
    public ApiResponse<TopicCreateResponse> createSample(@Valid @RequestBody TopicRequest request) {
        return ApiResponse.ok(topicService.createSample(request));
    }

    @PutMapping("/samples/{id}")
    public ApiResponse<TopicVO> updateSample(@PathVariable Long id,
                                             @Valid @RequestBody TopicRequest request) {
        Topic topic = topicMapper.selectById(id);
        if (topic == null || !"SAMPLE".equals(topic.getSource())) {
            throw com.yihanhui.topic.common.BizException.notFound("样本不存在");
        }
        return ApiResponse.ok(topicService.update(id, request));
    }

    @GetMapping("/samples/template")
    public ApiResponse<Map<String, String>> template() {
        return ApiResponse.ok(Map.of("columns",
                "平台,品类,粉丝量级,标题,内容场景,钩子类型,核心卖点,发布时间,点赞,收藏,评论,采集日期,账号编号"));
    }

    @PostMapping("/samples/import")
    public ApiResponse<SampleImportResult> importSamples(@RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(sampleImportService.importCsv(file));
    }

    // ---------- 热点 ----------
    @GetMapping("/hot-topics")
    public ApiResponse<List<HotTopicVO>> hotTopics() {
        return ApiResponse.ok(hotTopicService.adminList());
    }

    @PostMapping("/hot-topics")
    public ApiResponse<HotTopicVO> createHotTopic(@Valid @RequestBody HotTopicRequest request) {
        return ApiResponse.ok(hotTopicService.create(request));
    }

    @PutMapping("/hot-topics/{id}")
    public ApiResponse<HotTopicVO> updateHotTopic(@PathVariable Long id,
                                                  @Valid @RequestBody HotTopicRequest request) {
        return ApiResponse.ok(hotTopicService.update(id, request));
    }

    @DeleteMapping("/hot-topics/{id}")
    public ApiResponse<Void> disableHotTopic(@PathVariable Long id) {
        hotTopicService.disable(id);
        return ApiResponse.ok();
    }

    // ---------- 日志与重算 ----------
    @GetMapping("/operation-logs")
    public ApiResponse<PageResult<OperationLog>> operationLogs(@RequestParam(required = false) String keyword,
                                                               @RequestParam(required = false) String action,
                                                               @RequestParam(defaultValue = "1") int page,
                                                               @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(operationLogService.page(keyword, action, page, Math.min(size, 100)));
    }

    @PostMapping("/scores/recompute")
    public ApiResponse<Map<String, Object>> recompute() {
        ScoreBatch batch = scoringService.recompute("MANUAL", SecurityUtils.currentUserId(), "管理员手动重算");
        return ApiResponse.ok(Map.of("batchId", batch.getId(), "computedAt", batch.getComputedAt()));
    }

    @GetMapping("/scores/groups")
    public ApiResponse<List<TopicScore>> scoreGroups(@RequestParam Long batchId) {
        return ApiResponse.ok(scoringService.scoresOfBatch(batchId));
    }

    @GetMapping("/scores/topics/{topicId}/latest")
    public ApiResponse<ScoreVO> latestScore(@PathVariable Long topicId) {
        TopicScore score = scoringService.latestFor(topicId);
        return ApiResponse.ok(score == null ? null : scoringService.toVO(score,
                scoringService.batchById(score.getBatchId())));
    }
}
