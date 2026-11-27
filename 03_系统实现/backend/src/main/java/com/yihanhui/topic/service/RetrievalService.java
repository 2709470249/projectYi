package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huaban.analysis.jieba.JiebaSegmenter;
import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.common.PageResult;
import com.yihanhui.topic.dto.RetrievalItemVO;
import com.yihanhui.topic.dto.RetrievalLogVO;
import com.yihanhui.topic.dto.RetrievalRequest;
import com.yihanhui.topic.dto.RetrievalResponse;
import com.yihanhui.topic.dto.ScoreVO;
import com.yihanhui.topic.entity.RetrievalHit;
import com.yihanhui.topic.entity.RetrievalLog;
import com.yihanhui.topic.entity.ScoreBatch;
import com.yihanhui.topic.entity.SysUser;
import com.yihanhui.topic.entity.Topic;
import com.yihanhui.topic.entity.TopicScore;
import com.yihanhui.topic.mapper.RetrievalHitMapper;
import com.yihanhui.topic.mapper.RetrievalLogMapper;
import com.yihanhui.topic.mapper.SysUserMapper;
import com.yihanhui.topic.mapper.TopicMapper;
import com.yihanhui.topic.security.SecurityUtils;
import com.yihanhui.topic.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RetrievalService {
    private static final JiebaSegmenter SEGMENTER = new JiebaSegmenter();
    private static final Set<String> STOP_WORDS = Set.of(
            "的", "了", "是", "我", "你", "他", "她", "在", "和", "与", "就", "都", "也", "很",
            "这", "那", "一个", "什么", "怎么", "如何", "以及", "可以", "没有", "不是", "我们",
            "这个", "那个", "一下", "还是", "但是", "因为", "所以", "如果", "然后", "比较");

    private final TopicMapper topicMapper;
    private final RetrievalLogMapper logMapper;
    private final RetrievalHitMapper hitMapper;
    private final SysUserMapper userMapper;
    private final DictService dictService;
    private final ScoringService scoringService;

    @Value("${app.retrieval.max-limit:20}")
    private int maxLimit;

    @Transactional
    public RetrievalResponse search(RetrievalRequest request) {
        return execute(request, true);
    }

    private RetrievalResponse execute(RetrievalRequest request, boolean recordLog) {
        long start = System.currentTimeMillis();
        UserPrincipal current = SecurityUtils.currentUser();
        boolean sameCategory = "SAME_CATEGORY".equals(request.getMode());
        if (!sameCategory && !"NEW_CATEGORY".equals(request.getMode())) {
            throw BizException.badRequest("调取路径只能是 SAME_CATEGORY 或 NEW_CATEGORY");
        }
        if (sameCategory && !hasText(request.getCategory())) {
            throw BizException.badRequest("同品类调取必须选择品类");
        }
        if (!hasText(request.getScene()) && !hasText(request.getHook())
                && !hasText(request.getSellingPoint()) && !hasText(request.getKeyword())) {
            throw BizException.badRequest("场景、钩子、卖点、关键词至少填写一项");
        }

        LambdaQueryWrapper<Topic> wrapper = new LambdaQueryWrapper<Topic>()
                .eq(Topic::getDeleted, 0)
                .eq(Topic::getStatus, "ACTIVE");
        if (!current.isAdmin()) {
            wrapper.and(w -> w.eq(Topic::getSource, "SAMPLE")
                    .or().eq(Topic::getOwnerUserId, current.id()));
        }
        if (hasText(request.getPlatform())) {
            wrapper.eq(Topic::getPlatform, request.getPlatform());
        }
        if (sameCategory) {
            wrapper.eq(Topic::getCategory, request.getCategory());
        }
        if (request.getExcludeTopicId() != null) {
            wrapper.ne(Topic::getId, request.getExcludeTopicId());
        }
        List<Topic> candidates = topicMapper.selectList(wrapper);

        Set<String> querySellingTokens = tokens(request.getSellingPoint());
        Set<String> queryKeywordTokens = tokens(request.getKeyword());
        String sceneLabel = hasText(request.getScene()) ? dictService.label("SCENE", request.getScene()) : null;
        String hookLabel = hasText(request.getHook()) ? dictService.label("HOOK", request.getHook()) : null;

        List<Candidate> recalled = new ArrayList<>();
        for (Topic topic : candidates) {
            Set<String> sellingTokens = tokens(topic.getSellingPoint());
            Set<String> titleTokens = tokens(topic.getTitle());
            List<String> matched = new ArrayList<>();
            if (hasText(request.getScene()) && request.getScene().equals(topic.getScene())) {
                matched.add("scene");
            }
            if (hasText(request.getHook()) && request.getHook().equals(topic.getHook())) {
                matched.add("hook");
            }
            if (!querySellingTokens.isEmpty() && intersects(querySellingTokens, sellingTokens)) {
                matched.add("sellingPoint");
            }
            if (!queryKeywordTokens.isEmpty()
                    && (intersects(queryKeywordTokens, titleTokens) || intersects(queryKeywordTokens, sellingTokens))) {
                matched.add("keyword");
            }
            if (!matched.isEmpty()) {
                recalled.add(new Candidate(topic, matched, sellingTokens, titleTokens));
            }
        }

        // idf 在全部可见候选语料上统计，避免候选集很小时权重失真
        Map<String, Integer> queryTf = termFrequency(
                joinText(request.getSellingPoint(), request.getKeyword(), sceneLabel, hookLabel));
        Map<String, Integer> df = new HashMap<>();
        Map<Long, Map<String, Integer>> docTfs = new HashMap<>();
        for (Topic topic : candidates) {
            Map<String, Integer> docTf = termFrequency(docText(topic));
            docTfs.put(topic.getId(), docTf);
            for (String token : docTf.keySet()) {
                df.merge(token, 1, Integer::sum);
            }
        }
        int n = candidates.size();
        Map<Long, Map<String, Double>> docVectors = new HashMap<>();
        Map<String, Double> queryVector = vector(queryTf, df, n);
        for (Candidate candidate : recalled) {
            docVectors.put(candidate.topic.getId(),
                    vector(docTfs.getOrDefault(candidate.topic.getId(), Map.of()), df, n));
        }

        Map<Long, TopicScore> scores = scoringService.latestScores();
        Map<Long, ScoreBatch> batches = scoringService.batchMap();

        List<Ranked> ranked = new ArrayList<>();
        for (Candidate candidate : recalled) {
            double similarity = cosine(queryVector, docVectors.get(candidate.topic.getId()));
            BigDecimal sim = BigDecimal.valueOf(similarity).setScale(4, RoundingMode.HALF_UP);
            TopicScore score = scores.get(candidate.topic.getId());
            int ei = score != null && score.getEi() != null ? score.getEi() : -1;
            ranked.add(new Ranked(candidate, sim, ei, score));
        }
        ranked.sort(Comparator
                .comparing((Ranked r) -> r.similarity).reversed()
                .thenComparing(r -> r.candidate.matchedFields.size(), Comparator.reverseOrder())
                .thenComparing(r -> r.ei, Comparator.reverseOrder())
                .thenComparing(r -> r.candidate.topic.getPublishDate(),
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(r -> r.candidate.topic.getId(), Comparator.reverseOrder()));

        int limit = request.getLimit() == null ? 10 : Math.max(1, Math.min(request.getLimit(), maxLimit));
        List<Ranked> top = ranked.stream().limit(limit).toList();
        long took = System.currentTimeMillis() - start;

        RetrievalLog log = null;
        if (recordLog) {
            log = new RetrievalLog();
            log.setUserId(current.id());
            log.setMode(request.getMode());
            log.setPlatform(emptyToNull(request.getPlatform()));
            log.setCategory(sameCategory ? emptyToNull(request.getCategory()) : null);
            log.setScene(emptyToNull(request.getScene()));
            log.setHook(emptyToNull(request.getHook()));
            log.setSellingPoint(emptyToNull(request.getSellingPoint()));
            log.setKeyword(emptyToNull(request.getKeyword()));
            log.setCandidateCount(recalled.size());
            log.setResultCount(top.size());
            log.setTookMs((int) took);
            log.setCreatedAt(LocalDateTime.now());
            logMapper.insert(log);
        }

        List<RetrievalItemVO> items = new ArrayList<>();
        int rank = 1;
        for (Ranked r : top) {
            Topic topic = r.candidate.topic;
            String reason = buildReason(request, sameCategory, r.candidate, sceneLabel, hookLabel,
                    querySellingTokens, queryKeywordTokens, r.similarity);
            ScoreVO scoreVO = scoringService.toVO(r.score,
                    r.score == null ? null : batches.get(r.score.getBatchId()));
            items.add(RetrievalItemVO.builder()
                    .rank(rank)
                    .topicId(topic.getId())
                    .code(topic.getCode())
                    .title(topic.getTitle())
                    .platform(topic.getPlatform())
                    .platformLabel(dictService.label("PLATFORM", topic.getPlatform()))
                    .category(topic.getCategory())
                    .categoryLabel(dictService.label("CATEGORY", topic.getCategory()))
                    .followerTierLabel(dictService.label("FOLLOWER_TIER", topic.getFollowerTier()))
                    .sceneLabel(dictService.label("SCENE", topic.getScene()))
                    .hookLabel(dictService.label("HOOK", topic.getHook()))
                    .sellingPoint(topic.getSellingPoint())
                    .publishDate(topic.getPublishDate())
                    .similarity(r.similarity)
                    .matchedFields(r.candidate.matchedFields)
                    .reason(reason)
                    .score(scoreVO)
                    .build());

            if (recordLog) {
                RetrievalHit hit = new RetrievalHit();
                hit.setLogId(log.getId());
                hit.setTopicId(topic.getId());
                hit.setRankNo(rank);
                hit.setSimilarity(r.similarity);
                hit.setMatchedFields(String.join(",", r.candidate.matchedFields));
                hit.setReason(reason);
                hitMapper.insert(hit);
            }
            rank++;
        }

        String suggestion = null;
        if (items.isEmpty()) {
            suggestion = sameCategory
                    ? "同品类暂无符合条件的案例，可尝试放开品类或减少条件"
                    : "暂未找到结构相近的案例，可减少条件或换一个关键词";
        }
        return RetrievalResponse.builder()
                .logId(log == null ? null : log.getId())
                .mode(request.getMode())
                .candidateCount(recalled.size())
                .resultCount(items.size())
                .tookMs(took)
                .suggestion(suggestion)
                .items(items)
                .build();
    }

    public RetrievalResponse similar(Long topicId, int limit) {
        Topic topic = topicMapper.selectById(topicId);
        if (topic == null) {
            throw BizException.notFound("选题不存在");
        }
        RetrievalRequest request = new RetrievalRequest();
        request.setMode("SAME_CATEGORY");
        request.setCategory(topic.getCategory());
        request.setScene(topic.getScene());
        request.setHook(topic.getHook());
        request.setSellingPoint(topic.getSellingPoint());
        request.setExcludeTopicId(topicId);
        request.setLimit(limit);
        return execute(request, false);
    }

    public PageResult<RetrievalLogVO> logs(int page, int size) {
        UserPrincipal current = SecurityUtils.currentUser();
        LambdaQueryWrapper<RetrievalLog> wrapper = new LambdaQueryWrapper<>();
        if (!current.isAdmin()) {
            wrapper.eq(RetrievalLog::getUserId, current.id());
        }
        wrapper.orderByDesc(RetrievalLog::getId);
        Page<RetrievalLog> result = logMapper.selectPage(new Page<>(page, size), wrapper);
        Map<Long, SysUser> users = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));
        List<RetrievalLogVO> items = result.getRecords().stream().map(log -> {
            SysUser user = users.get(log.getUserId());
            return RetrievalLogVO.builder()
                    .id(log.getId())
                    .username(user == null ? null : user.getUsername())
                    .mode(log.getMode())
                    .platformLabel(log.getPlatform() == null ? null : dictService.label("PLATFORM", log.getPlatform()))
                    .categoryLabel(log.getCategory() == null ? null : dictService.label("CATEGORY", log.getCategory()))
                    .sceneLabel(log.getScene() == null ? null : dictService.label("SCENE", log.getScene()))
                    .hookLabel(log.getHook() == null ? null : dictService.label("HOOK", log.getHook()))
                    .sellingPoint(log.getSellingPoint())
                    .keyword(log.getKeyword())
                    .candidateCount(log.getCandidateCount())
                    .resultCount(log.getResultCount())
                    .tookMs(log.getTookMs())
                    .createdAt(log.getCreatedAt())
                    .build();
        }).toList();
        return new PageResult<>(result.getCurrent(), result.getSize(), result.getTotal(), items);
    }

    private String buildReason(RetrievalRequest request, boolean sameCategory, Candidate candidate,
                               String sceneLabel, String hookLabel, Set<String> querySelling,
                               Set<String> queryKeyword, BigDecimal similarity) {
        List<String> parts = new ArrayList<>();
        if (!sameCategory) {
            parts.add("跨品类参考（原品类：" + dictService.label("CATEGORY", candidate.topic.getCategory()) + "）");
        }
        if (candidate.matchedFields.contains("scene")) {
            parts.add("场景相同（" + sceneLabel + "）");
        }
        if (candidate.matchedFields.contains("hook")) {
            parts.add("钩子相同（" + hookLabel + "）");
        }
        Set<String> commonSelling = new LinkedHashSet<>(querySelling);
        commonSelling.retainAll(candidate.sellingTokens);
        if (!commonSelling.isEmpty()) {
            parts.add("卖点关键词重合：" + String.join("、", commonSelling));
        }
        Set<String> commonKeyword = new LinkedHashSet<>(queryKeyword);
        commonKeyword.retainAll(candidate.titleTokens);
        if (!commonKeyword.isEmpty()) {
            parts.add("标题命中：" + String.join("、", commonKeyword));
        }
        parts.add("文本相似度 " + similarity.toPlainString());
        return String.join("；", parts);
    }

    private Map<String, Double> vector(Map<String, Integer> tf, Map<String, Integer> df, int n) {
        Map<String, Double> vector = new LinkedHashMap<>();
        if (tf.isEmpty()) {
            return vector;
        }
        for (Map.Entry<String, Integer> entry : tf.entrySet()) {
            int frequency = df.getOrDefault(entry.getKey(), 0);
            // 语料不足 2 篇时不具备区分度，权重记 0，排序退化为字段命中 + EI；
            // 词项出现在全部文档时平滑后的 idf 为负，按 0 处理，避免反向计分
            double idf = n <= 1 ? 0.0 : Math.max(0.0, Math.log((double) n / (1 + frequency)));
            vector.put(entry.getKey(), entry.getValue() * idf);
        }
        return vector;
    }

    private double cosine(Map<String, Double> a, Map<String, Double> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        double dot = 0;
        for (Map.Entry<String, Double> entry : a.entrySet()) {
            Double other = b.get(entry.getKey());
            if (other != null) {
                dot += entry.getValue() * other;
            }
        }
        double na = Math.sqrt(a.values().stream().mapToDouble(v -> v * v).sum());
        double nb = Math.sqrt(b.values().stream().mapToDouble(v -> v * v).sum());
        if (na == 0 || nb == 0) {
            return 0;
        }
        return Math.max(0, Math.min(1, dot / (na * nb)));
    }

    private Set<String> tokens(String text) {
        return termFrequency(text).keySet();
    }

    private Map<String, Integer> termFrequency(String text) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (text == null || text.isBlank()) {
            return result;
        }
        for (String token : SEGMENTER.sentenceProcess(text)) {
            String clean = token.trim().toLowerCase();
            if (clean.length() >= 2 && !STOP_WORDS.contains(clean) && clean.matches(".*[\\p{IsHan}a-zA-Z0-9].*")) {
                result.merge(clean, 1, Integer::sum);
            }
        }
        return result;
    }

    private boolean intersects(Set<String> a, Set<String> b) {
        for (String token : a) {
            if (b.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private String joinText(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                sb.append(part).append(' ');
            }
        }
        return sb.toString();
    }

    /** 参与文本相似度计算的选题文本：标题、卖点与结构化标签 */
    private String docText(Topic topic) {
        return joinText(topic.getTitle(), topic.getSellingPoint(),
                dictService.label("SCENE", topic.getScene()),
                dictService.label("HOOK", topic.getHook()),
                dictService.label("CATEGORY", topic.getCategory()),
                dictService.label("FOLLOWER_TIER", topic.getFollowerTier()));
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String emptyToNull(String value) {
        return hasText(value) ? value : null;
    }

    private static class Candidate {
        final Topic topic;
        final List<String> matchedFields;
        final Set<String> sellingTokens;
        final Set<String> titleTokens;

        Candidate(Topic topic, List<String> matchedFields, Set<String> sellingTokens, Set<String> titleTokens) {
            this.topic = topic;
            this.matchedFields = matchedFields;
            this.sellingTokens = sellingTokens;
            this.titleTokens = titleTokens;
        }
    }

    private static class Ranked {
        final Candidate candidate;
        final BigDecimal similarity;
        final int ei;
        final TopicScore score;

        Ranked(Candidate candidate, BigDecimal similarity, int ei, TopicScore score) {
            this.candidate = candidate;
            this.similarity = similarity;
            this.ei = ei;
            this.score = score;
        }
    }
}
