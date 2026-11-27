package com.yihanhui.topic.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.common.ErrorCode;
import com.yihanhui.topic.dto.AgentStatusVO;
import com.yihanhui.topic.dto.RetrievalDraftVO;
import com.yihanhui.topic.dto.TopicDraftVO;
import com.yihanhui.topic.entity.AgentLog;
import com.yihanhui.topic.entity.SysDictItem;
import com.yihanhui.topic.mapper.AgentLogMapper;
import com.yihanhui.topic.security.SecurityUtils;
import com.yihanhui.topic.security.UserPrincipal;
import com.yihanhui.topic.service.DictService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 智能解析服务。
 * 边界：只把自然语言转成结构化字段，不写库、不参与评分与检索排序。
 * 模型不可用时自动退到规则解析，保证答辩现场没有本地模型也能用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {
    private static final Pattern FENCE = Pattern.compile("^```[a-zA-Z]*\\s*|```\\s*$");

    private final AgentProperties properties;
    private final LocalModelClient modelClient;
    private final AgentPrompts prompts;
    private final DictService dictService;
    private final DatePhraseResolver dateResolver;
    private final AgentLogMapper logMapper;
    private final ObjectMapper objectMapper;

    private final Map<Long, Deque<Long>> callWindows = new ConcurrentHashMap<>();

    public AgentStatusVO status() {
        boolean enabled = modelClient.isEnabled();
        boolean reachable = enabled && modelClient.reachable();
        String message;
        if (!enabled) {
            message = "智能解析已在配置中关闭";
        } else if (reachable) {
            message = "本地模型在线，可智能解析";
        } else {
            message = "本地模型未连接，将自动使用规则解析";
        }
        return AgentStatusVO.builder()
                .enabled(enabled)
                .reachable(reachable)
                .model(modelClient.modelName())
                .message(message)
                .build();
    }

    public TopicDraftVO draftTopic(String text) {
        return draftTopic(text, false);
    }

    /**
     * @param fromOcr 文本来自截图识别时为 true。长度校验仍按原文，不把前缀计入 1000 字上限。
     */
    public TopicDraftVO draftTopic(String text, boolean fromOcr) {
        UserPrincipal current = prepare(text);
        long start = System.currentTimeMillis();
        String modelInput = fromOcr ? ocrUserMessage(text) : text;

        if (modelClient.isEnabled()) {
            try {
                String raw = modelClient.chatJson(prompts.topicSystemPrompt(), modelInput);
                long took = System.currentTimeMillis() - start;
                TopicDraftVO vo = topicDraftFromModel(raw, took);
                record(current, "DRAFT_TOPIC", "MODEL", text, raw, took, 1, null);
                return annotateOcrDraft(vo, fromOcr);
            } catch (Exception e) {
                log.warn("智能登记模型解析失败，转规则解析: {}", e.getMessage());
                record(current, "DRAFT_TOPIC", "MODEL", text, null,
                        System.currentTimeMillis() - start, 0, trim(e.getMessage(), 300));
            }
        }

        long took = System.currentTimeMillis() - start;
        TopicDraftVO vo = ruleTopicDraft(text, took);
        record(current, "DRAFT_TOPIC", "RULE", text, null, took, 1, null);
        return annotateOcrDraft(vo, fromOcr);
    }

    private static String ocrUserMessage(String text) {
        return "以下文字由营销内容截图经 OCR 识别得到，可能有错字或漏字。"
                + "请只抽取选题字段；无法判断的字段留空，不要编造，不要把未展示的数字写成 0。"
                + "点赞、收藏、评论不是选题字段。\n\n" + text;
    }

    private static TopicDraftVO annotateOcrDraft(TopicDraftVO vo, boolean fromOcr) {
        if (!fromOcr || vo == null) {
            return vo;
        }
        List<String> notes = vo.getNotes() == null ? new ArrayList<>() : new ArrayList<>(vo.getNotes());
        notes.add("来自截图识别。截图上的点赞、收藏、评论只供核对，不会作为第 7 天回流写入系统。选题编号仍由系统生成。");
        vo.setNotes(notes);
        return vo;
    }

    public RetrievalDraftVO parseRetrieval(String text) {
        UserPrincipal current = prepare(text);
        long start = System.currentTimeMillis();

        if (modelClient.isEnabled()) {
            try {
                String raw = modelClient.chatJson(prompts.retrievalSystemPrompt(), text);
                long took = System.currentTimeMillis() - start;
                RetrievalDraftVO vo = retrievalDraftFromModel(raw, text, took);
                record(current, "PARSE_RETRIEVAL", "MODEL", text, raw, took, 1, null);
                return vo;
            } catch (Exception e) {
                log.warn("智能调取模型解析失败，转规则解析: {}", e.getMessage());
                record(current, "PARSE_RETRIEVAL", "MODEL", text, null,
                        System.currentTimeMillis() - start, 0, trim(e.getMessage(), 300));
            }
        }

        long took = System.currentTimeMillis() - start;
        RetrievalDraftVO vo = ruleRetrievalDraft(text, took);
        record(current, "PARSE_RETRIEVAL", "RULE", text, null, took, 1, null);
        return vo;
    }

    // ---------------- 模型结果 -> 草稿 ----------------

    private TopicDraftVO topicDraftFromModel(String raw, long took) throws Exception {
        JsonNode json = parseModelJson(raw);
        List<String> notes = new ArrayList<>();
        LocalDate today = LocalDate.now();

        String title = trim(textOf(json, "title"), 120);
        String selling = trim(textOf(json, "sellingPoint"), 200);
        if (title.isEmpty()) {
            notes.add("未识别出标题，请手动填写");
        }
        if (selling.isEmpty()) {
            notes.add("未识别出核心卖点，请手动填写");
        }

        CodeLabel platform = pick("PLATFORM", textOf(json, "platform"));
        CodeLabel category = pick("CATEGORY", textOf(json, "category"));
        CodeLabel tier = pick("FOLLOWER_TIER", textOf(json, "followerTier"));
        CodeLabel scene = pick("SCENE", textOf(json, "scene"));
        CodeLabel hook = pick("HOOK", textOf(json, "hook"));
        noteUnmapped(notes, "平台", textOf(json, "platform"), platform);
        noteUnmapped(notes, "品类", textOf(json, "category"), category);
        noteUnmapped(notes, "粉丝量级", textOf(json, "followerTier"), tier);
        noteUnmapped(notes, "内容场景", textOf(json, "scene"), scene);
        noteUnmapped(notes, "钩子类型", textOf(json, "hook"), hook);

        String dateText = textOf(json, "publishDateText");
        LocalDate publishDate = dateResolver.resolve(dateText, today);
        if (publishDate != null && publishDate.isAfter(today)) {
            notes.add("原文时间在 " + publishDate + "，晚于今天，发布时间已留空，请按实际发布日选择");
            publishDate = null;
        } else if (publishDate == null && !dateText.isBlank()) {
            notes.add("无法换算发布时间「" + trim(dateText, 20) + "」，请手动选择");
        }

        return TopicDraftVO.builder()
                .title(title.isEmpty() ? null : title)
                .sellingPoint(selling.isEmpty() ? null : selling)
                .platform(platform.code())
                .platformLabel(platform.label())
                .category(category.code())
                .categoryLabel(category.label())
                .followerTier(tier.code())
                .followerTierLabel(tier.label())
                .scene(scene.code())
                .sceneLabel(scene.label())
                .hook(hook.code())
                .hookLabel(hook.label())
                .publishDate(publishDate)
                .publishDateText(dateText.isBlank() ? null : dateText)
                .notes(notes)
                .source("MODEL")
                .model(modelClient.modelName())
                .tookMs(took)
                .build();
    }

    private RetrievalDraftVO retrievalDraftFromModel(String raw, String original, long took) throws Exception {
        JsonNode json = parseModelJson(raw);
        List<String> notes = new ArrayList<>();

        String mode = "NEW_CATEGORY".equalsIgnoreCase(textOf(json, "mode"))
                ? "NEW_CATEGORY" : "SAME_CATEGORY";
        CodeLabel platform = pick("PLATFORM", textOf(json, "platform"));
        CodeLabel category = pick("CATEGORY", textOf(json, "category"));
        CodeLabel scene = pick("SCENE", textOf(json, "scene"));
        CodeLabel hook = pick("HOOK", textOf(json, "hook"));
        noteUnmapped(notes, "平台", textOf(json, "platform"), platform);
        noteUnmapped(notes, "品类", textOf(json, "category"), category);
        noteUnmapped(notes, "内容场景", textOf(json, "scene"), scene);
        noteUnmapped(notes, "钩子类型", textOf(json, "hook"), hook);
        String selling = trim(textOf(json, "sellingPoint"), 120);
        String keyword = trim(textOf(json, "keyword"), 80);

        if ("SAME_CATEGORY".equals(mode) && category.code() == null) {
            mode = "NEW_CATEGORY";
            notes.add("没识别出品类，已改为跨品类检索");
        }
        if (scene.code() == null && hook.code() == null && selling.isEmpty() && keyword.isEmpty()) {
            keyword = trim(original, 60);
            notes.add("没识别出结构化条件，已把原描述作为关键词");
        }

        return RetrievalDraftVO.builder()
                .mode(mode)
                .platform(platform.code())
                .platformLabel(platform.label())
                .category(category.code())
                .categoryLabel(category.label())
                .scene(scene.code())
                .sceneLabel(scene.label())
                .hook(hook.code())
                .hookLabel(hook.label())
                .sellingPoint(selling.isEmpty() ? null : selling)
                .keyword(keyword.isEmpty() ? null : keyword)
                .notes(notes)
                .source("MODEL")
                .model(modelClient.modelName())
                .tookMs(took)
                .build();
    }

    // ---------------- 规则降级 ----------------

    private TopicDraftVO ruleTopicDraft(String text, long took) {
        List<String> notes = new ArrayList<>();
        notes.add("本地模型未响应，已用规则解析，请重点核对下面各项");
        LocalDate today = LocalDate.now();

        CodeLabel platform = pickByKeyword("PLATFORM", text);
        CodeLabel category = pickByKeyword("CATEGORY", text);
        CodeLabel tier = pickByKeyword("FOLLOWER_TIER", text);
        CodeLabel scene = pickByKeyword("SCENE", text);
        CodeLabel hook = pickByKeyword("HOOK", text);

        String title = trim(firstSentence(text), 40).replaceAll("[，,、；;：:\\s]+$", "");
        LocalDate date = dateResolver.resolveFromText(text, today);
        if (date != null && date.isAfter(today)) {
            date = null;
            notes.add("识别到的时间晚于今天，发布时间已留空");
        }

        return TopicDraftVO.builder()
                .title(title.isEmpty() ? null : title)
                .sellingPoint(null)
                .platform(platform.code())
                .platformLabel(platform.label())
                .category(category.code())
                .categoryLabel(category.label())
                .followerTier(tier.code())
                .followerTierLabel(tier.label())
                .scene(scene.code())
                .sceneLabel(scene.label())
                .hook(hook.code())
                .hookLabel(hook.label())
                .publishDate(date)
                .publishDateText(null)
                .notes(notes)
                .source("RULE")
                .model(null)
                .tookMs(took)
                .build();
    }

    private RetrievalDraftVO ruleRetrievalDraft(String text, long took) {
        List<String> notes = new ArrayList<>();
        notes.add("本地模型未响应，已用规则解析，请确认条件是否准确");

        boolean crossCategory = text.contains("跨品类") || text.contains("灵感") || text.contains("不限品类");
        CodeLabel platform = pickByKeyword("PLATFORM", text);
        CodeLabel category = pickByKeyword("CATEGORY", text);
        CodeLabel scene = pickByKeyword("SCENE", text);
        CodeLabel hook = pickByKeyword("HOOK", text);

        String mode = "SAME_CATEGORY";
        if (crossCategory || category.code() == null) {
            mode = "NEW_CATEGORY";
            if (category.code() == null && !crossCategory) {
                notes.add("没识别出品类，已改为跨品类检索");
            }
        }

        return RetrievalDraftVO.builder()
                .mode(mode)
                .platform(platform.code())
                .platformLabel(platform.label())
                .category(category.code())
                .categoryLabel(category.label())
                .scene(scene.code())
                .sceneLabel(scene.label())
                .hook(hook.code())
                .hookLabel(hook.label())
                .sellingPoint(trim(text, 120))
                .keyword(null)
                .notes(notes)
                .source("RULE")
                .model(null)
                .tookMs(took)
                .build();
    }

    // ---------------- 工具方法 ----------------

    private UserPrincipal prepare(String text) {
        if (text == null || text.isBlank()) {
            throw BizException.badRequest("请先输入描述");
        }
        String value = text.trim();
        if (value.length() > properties.getMaxInputChars()) {
            throw BizException.badRequest("描述不超过 " + properties.getMaxInputChars() + " 字");
        }
        UserPrincipal current = SecurityUtils.currentUser();
        checkRate(current.id());
        return current;
    }

    private void checkRate(Long userId) {
        long now = System.currentTimeMillis();
        Deque<Long> window = callWindows.computeIfAbsent(userId, key -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > 60_000L) {
                window.pollFirst();
            }
            if (window.size() >= properties.getMaxCallsPerMinute()) {
                throw new BizException(ErrorCode.TOO_MANY, "调用太频繁，请稍后再试");
            }
            window.addLast(now);
        }
    }

    /**
     * 把模型给的标签或编码换算成词表里的真实编码。
     * 不是当前启用选项的一律返回 null，绝不让模型造出词表外的值。
     */
    private CodeLabel pick(String type, String raw) {
        if (raw == null || raw.isBlank()) {
            return CodeLabel.empty();
        }
        String value = raw.trim();
        for (SysDictItem item : dictService.listByType(type, false)) {
            if (item.getItemCode().equalsIgnoreCase(value) || item.getItemLabel().equals(value)) {
                return new CodeLabel(item.getItemCode(), item.getItemLabel());
            }
        }
        // 容忍连字符/空格差异，如 1万-10万 与 1万–10万
        String normalized = normalize(value);
        for (SysDictItem item : dictService.listByType(type, false)) {
            if (normalize(item.getItemLabel()).equals(normalized)
                    || normalize(item.getItemLabel()).contains(normalized) && normalized.length() >= 2) {
                return new CodeLabel(item.getItemCode(), item.getItemLabel());
            }
        }
        return CodeLabel.empty();
    }

    /** 模型给了值但不在启用词表里：明确提示，而不是悄悄丢掉 */
    private void noteUnmapped(List<String> notes, String fieldName, String raw, CodeLabel picked) {
        if (raw != null && !raw.isBlank() && picked.code() == null) {
            notes.add("识别的" + fieldName + "「" + trim(raw, 20) + "」不在词表，请手动选择");
        }
    }

    private CodeLabel pickByKeyword(String type, String text) {        if (text == null) {
            return CodeLabel.empty();
        }
        String normalizedText = normalize(text);
        for (SysDictItem item : dictService.listByType(type, false)) {
            String label = normalize(item.getItemLabel());
            if (!label.isEmpty() && normalizedText.contains(label)) {
                return new CodeLabel(item.getItemCode(), item.getItemLabel());
            }
        }
        return CodeLabel.empty();
    }

    private String normalize(String value) {
        return value == null ? "" : value.replaceAll("[\\s\\u3000]", "")
                .replace('–', '-').replace('—', '-').replace('－', '-').replace('~', '-');
    }

    private JsonNode parseModelJson(String raw) throws Exception {
        String cleaned = FENCE.matcher(raw == null ? "" : raw.trim()).replaceAll("");
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalStateException("模型没有返回 JSON 对象");
        }
        return objectMapper.readTree(cleaned.substring(start, end + 1));
    }

    private String textOf(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? "" : value.asText("").trim();
    }

    private void record(UserPrincipal current, String scene, String source, String input,
                        String output, long took, int success, String error) {
        try {
            AgentLog entry = new AgentLog();
            entry.setUserId(current == null ? null : current.id());
            entry.setUsername(current == null ? null : current.username());
            entry.setScene(scene);
            entry.setSource(source);
            entry.setModel(source.equals("MODEL") ? modelClient.modelName() : null);
            entry.setInputChars(input.length());
            entry.setInputSummary(trim(input, 300));
            entry.setOutputJson(output == null ? null : trim(output, 3900));
            entry.setTookMs((int) Math.min(took, Integer.MAX_VALUE));
            entry.setSuccess(success);
            entry.setErrorMessage(error);
            entry.setCreatedAt(LocalDateTime.now());
            logMapper.insert(entry);
        } catch (Exception e) {
            log.warn("记录智能解析日志失败: {}", e.getMessage());
        }
    }

    private String firstSentence(String text) {
        String value = text.trim();
        for (String split : value.split("[。！？!?\\n]")) {
            if (!split.isBlank()) {
                return split.trim().replaceAll("[，,；;、\\s]+$", "");
            }
        }
        return value;
    }

    private String trim(String value, int max) {
        if (value == null) {
            return null;
        }
        String cleaned = value.trim();
        return cleaned.length() <= max ? cleaned : cleaned.substring(0, max);
    }

    private record CodeLabel(String code, String label) {
        static CodeLabel empty() {
            return new CodeLabel(null, null);
        }
    }
}
