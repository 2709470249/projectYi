package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.common.PageResult;
import com.yihanhui.topic.dto.EngagementVO;
import com.yihanhui.topic.dto.ScoreVO;
import com.yihanhui.topic.dto.TopicCreateResponse;
import com.yihanhui.topic.dto.TopicQuery;
import com.yihanhui.topic.dto.TopicRequest;
import com.yihanhui.topic.dto.TopicVO;
import com.yihanhui.topic.entity.Engagement;
import com.yihanhui.topic.entity.ScoreBatch;
import com.yihanhui.topic.entity.SysDictItem;
import com.yihanhui.topic.entity.Topic;
import com.yihanhui.topic.entity.TopicScore;
import com.yihanhui.topic.mapper.EngagementMapper;
import com.yihanhui.topic.mapper.SysDictItemMapper;
import com.yihanhui.topic.mapper.TopicMapper;
import com.yihanhui.topic.security.SecurityUtils;
import com.yihanhui.topic.security.UserPrincipal;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TopicService {
    private final TopicMapper topicMapper;
    private final EngagementMapper engagementMapper;
    private final SysDictItemMapper dictItemMapper;
    private final DictService dictService;
    private final ScoringService scoringService;
    private final OperationLogService operationLogService;

    public PageResult<TopicVO> page(TopicQuery query) {
        UserPrincipal current = SecurityUtils.currentUser();
        LambdaQueryWrapper<Topic> wrapper = baseWrapper(query, current);
        applyFilters(wrapper, query);
        wrapper.orderBy(true, isAsc(query.getSort()), Topic::getPublishDate)
                .orderByDesc(Topic::getId);
        int page = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int size = query.getSize() == null || query.getSize() < 1 ? 20 : Math.min(query.getSize(), 100);
        Page<Topic> result = topicMapper.selectPage(new Page<>(page, size), wrapper);
        return new PageResult<>(result.getCurrent(), result.getSize(), result.getTotal(),
                enrich(result.getRecords(), current));
    }

    public PageResult<TopicVO> samplePage(TopicQuery query) {
        UserPrincipal current = SecurityUtils.currentUser();
        LambdaQueryWrapper<Topic> wrapper = new LambdaQueryWrapper<Topic>().eq(Topic::getDeleted, 0)
                .eq(Topic::getSource, "SAMPLE");
        applyFilters(wrapper, query);
        wrapper.orderByDesc(Topic::getPublishDate).orderByDesc(Topic::getId);
        int page = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int size = query.getSize() == null || query.getSize() < 1 ? 20 : Math.min(query.getSize(), 100);
        Page<Topic> result = topicMapper.selectPage(new Page<>(page, size), wrapper);
        return new PageResult<>(result.getCurrent(), result.getSize(), result.getTotal(),
                enrich(result.getRecords(), current));
    }

    public TopicVO detail(Long id) {
        UserPrincipal current = SecurityUtils.currentUser();
        Topic topic = requireAccess(id, current);
        Engagement engagement = latestEngagement(id);
        TopicScore score = scoringService.latestFor(id);
        ScoreBatch batch = score == null ? null : scoringService.batchById(score.getBatchId());
        return toVO(topic, engagement, score, batch, current);
    }

    @Transactional
    public TopicCreateResponse createSelf(TopicRequest request) {
        UserPrincipal current = SecurityUtils.currentUser();
        validateRequest(request, false);
        if (request.getPublishDate().isAfter(LocalDate.now())) {
            throw BizException.badRequest("发布时间不能晚于今天");
        }
        Topic topic = buildTopic(request);
        topic.setSource("SELF");
        topic.setOwnerUserId(current.id());
        topic.setCreatedBy(current.id());
        topic.setStatus("ACTIVE");
        topic.setCreatedAt(LocalDateTime.now());
        topic.setUpdatedAt(LocalDateTime.now());
        topic.setDeleted(0);
        topic.setCode(nextCode(request.getPlatform()));
        topicMapper.insert(topic);
        operationLogService.log("TOPIC_CREATE", "TOPIC", topic.getCode(), "新建选题 " + topic.getTitle());
        return TopicCreateResponse.builder()
                .id(topic.getId()).code(topic.getCode()).status(topic.getStatus())
                .source(topic.getSource()).createdAt(topic.getCreatedAt()).build();
    }

    @Transactional
    public TopicCreateResponse createSample(TopicRequest request) {
        UserPrincipal current = SecurityUtils.currentUser();
        validateRequest(request, true);
        Topic topic = buildTopic(request);
        topic.setSource("SAMPLE");
        topic.setOwnerUserId(null);
        topic.setCreatedBy(current.id());
        topic.setStatus("ACTIVE");
        topic.setCreatedAt(LocalDateTime.now());
        topic.setUpdatedAt(LocalDateTime.now());
        topic.setDeleted(0);
        topic.setAccountRef(request.getAccountRef());
        topic.setCollectDate(request.getCollectDate());
        topic.setCode(nextCode(request.getPlatform()));
        topicMapper.insert(topic);
        operationLogService.log("SAMPLE_CREATE", "TOPIC", topic.getCode(), "录入样本 " + topic.getTitle());
        return TopicCreateResponse.builder()
                .id(topic.getId()).code(topic.getCode()).status(topic.getStatus())
                .source(topic.getSource()).createdAt(topic.getCreatedAt()).build();
    }

    @Transactional
    public TopicVO update(Long id, TopicRequest request) {
        UserPrincipal current = SecurityUtils.currentUser();
        Topic topic = requireWritable(id, current);
        validateRequest(request, "SAMPLE".equals(topic.getSource()));
        boolean groupChanged = !topic.getPlatform().equals(request.getPlatform())
                || !topic.getCategory().equals(request.getCategory())
                || !topic.getFollowerTier().equals(request.getFollowerTier());
        topic.setTitle(request.getTitle());
        topic.setPlatform(request.getPlatform());
        topic.setCategory(request.getCategory());
        topic.setFollowerTier(request.getFollowerTier());
        topic.setScene(request.getScene());
        topic.setHook(request.getHook());
        topic.setSellingPoint(request.getSellingPoint());
        topic.setPublishDate(request.getPublishDate());
        topic.setShootPlan(request.getShootPlan());
        topic.setMemo(request.getMemo());
        if ("SAMPLE".equals(topic.getSource())) {
            topic.setAccountRef(request.getAccountRef());
            topic.setCollectDate(request.getCollectDate());
        }
        topic.setUpdatedAt(LocalDateTime.now());
        topicMapper.updateById(topic);
        if (groupChanged) {
            scoringService.recompute("AUTO", current.id(), "选题字段变更触发重算");
        }
        operationLogService.log("TOPIC_UPDATE", "TOPIC", topic.getCode(), "修改选题 " + topic.getTitle());
        return detail(id);
    }

    @Transactional
    public void archive(Long id) {
        UserPrincipal current = SecurityUtils.currentUser();
        Topic topic = requireWritable(id, current);
        if (!"ARCHIVED".equals(topic.getStatus())) {
            topic.setStatus("ARCHIVED");
            topic.setUpdatedAt(LocalDateTime.now());
            topicMapper.updateById(topic);
            operationLogService.log("TOPIC_ARCHIVE", "TOPIC", topic.getCode(), "归档选题 " + topic.getTitle());
        }
    }

    public void exportCsv(TopicQuery query, HttpServletResponse response) throws IOException {
        UserPrincipal current = SecurityUtils.currentUser();
        LambdaQueryWrapper<Topic> wrapper = baseWrapper(query, current);
        applyFilters(wrapper, query);
        wrapper.orderByDesc(Topic::getPublishDate).orderByDesc(Topic::getId);
        List<Topic> topics = topicMapper.selectList(wrapper);
        List<TopicVO> vos = enrich(topics, current);
        Map<Long, Engagement> engagements = latestEngagements(topics.stream().map(Topic::getId).toList());

        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv; charset=utf-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"topics.csv\"");
        PrintWriter writer = response.getWriter();
        writer.write('\uFEFF');
        writer.println("选题编号,标题,平台,品类,粉丝量级,内容场景,钩子类型,核心卖点,发布时间,点赞,收藏,评论,采集日期,效果值,效果指数,组内名次,组内条数,分组,状态");
        for (TopicVO vo : vos) {
            Engagement engagement = engagements.get(vo.getId());
            ScoreVO score = vo.getLatestScore();
            List<String> cells = new ArrayList<>();
            cells.add(vo.getCode());
            cells.add(vo.getTitle());
            cells.add(vo.getPlatformLabel());
            cells.add(vo.getCategoryLabel());
            cells.add(vo.getFollowerTierLabel());
            cells.add(vo.getSceneLabel());
            cells.add(vo.getHookLabel());
            cells.add(vo.getSellingPoint());
            cells.add(String.valueOf(vo.getPublishDate()));
            cells.add(engagement == null || engagement.getLikes() == null ? "" : String.valueOf(engagement.getLikes()));
            cells.add(engagement == null || engagement.getCollects() == null ? "" : String.valueOf(engagement.getCollects()));
            cells.add(engagement == null || engagement.getComments() == null ? "" : String.valueOf(engagement.getComments()));
            cells.add(engagement == null || engagement.getCollectedOn() == null ? "" : String.valueOf(engagement.getCollectedOn()));
            cells.add(score == null || score.getRawE() == null ? "" : String.valueOf(score.getRawE()));
            cells.add(score == null || score.getEi() == null ? "" : String.valueOf(score.getEi()));
            cells.add(score == null || score.getRankR() == null ? "" : score.getRankR().toPlainString());
            cells.add(score == null || score.getGroupN() == null ? "" : String.valueOf(score.getGroupN()));
            cells.add(score == null ? "" : score.getGroupDesc());
            cells.add("ACTIVE".equals(vo.getStatus()) ? "正常" : "已归档");
            writer.println(cells.stream().map(this::csvCell).collect(Collectors.joining(",")));
        }
        writer.flush();
    }

    public Topic requireAccess(Long id, UserPrincipal current) {
        Topic topic = topicMapper.selectById(id);
        if (topic == null || (topic.getDeleted() != null && topic.getDeleted() == 1)) {
            throw BizException.notFound("选题不存在");
        }
        if (!current.isAdmin() && "SELF".equals(topic.getSource())
                && !current.id().equals(topic.getOwnerUserId())) {
            throw BizException.forbidden("无权访问他人的自建选题");
        }
        return topic;
    }

    public Topic requireWritable(Long id, UserPrincipal current) {
        Topic topic = requireAccess(id, current);
        if ("SAMPLE".equals(topic.getSource()) && !current.isAdmin()) {
            throw BizException.forbidden("公开样本只读，仅管理员可维护");
        }
        return topic;
    }

    public String nextCode(String platform) {
        String prefix = dictItemMapper.selectOne(new LambdaQueryWrapper<SysDictItem>()
                        .eq(SysDictItem::getDictType, "PLATFORM")
                        .eq(SysDictItem::getItemCode, platform))
                .getExtraValue();
        if (prefix == null || prefix.isBlank()) {
            prefix = platform;
        }
        String like = prefix + "-";
        Topic last = topicMapper.selectOne(new LambdaQueryWrapper<Topic>()
                .likeRight(Topic::getCode, like)
                .orderByDesc(Topic::getCode)
                .last("limit 1"));
        int next = 1;
        if (last != null) {
            String suffix = last.getCode().substring(last.getCode().lastIndexOf('-') + 1);
            try {
                next = Integer.parseInt(suffix) + 1;
            } catch (NumberFormatException ignored) {
                next = 1;
            }
        }
        return prefix + "-" + String.format("%04d", next);
    }

    private LambdaQueryWrapper<Topic> baseWrapper(TopicQuery query, UserPrincipal current) {
        LambdaQueryWrapper<Topic> wrapper = new LambdaQueryWrapper<Topic>().eq(Topic::getDeleted, 0);
        if (!current.isAdmin()) {
            wrapper.and(w -> w.eq(Topic::getSource, "SAMPLE")
                    .or().eq(Topic::getOwnerUserId, current.id()));
        }
        if (Boolean.TRUE.equals(query.getMine())) {
            wrapper.eq(Topic::getOwnerUserId, current.id());
        }
        return wrapper;
    }

    private void applyFilters(LambdaQueryWrapper<Topic> wrapper, TopicQuery query) {
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(Topic::getTitle, keyword)
                    .or().like(Topic::getSellingPoint, keyword));
        }
        if (notBlank(query.getPlatform())) wrapper.eq(Topic::getPlatform, query.getPlatform());
        if (notBlank(query.getCategory())) wrapper.eq(Topic::getCategory, query.getCategory());
        if (notBlank(query.getFollowerTier())) wrapper.eq(Topic::getFollowerTier, query.getFollowerTier());
        if (notBlank(query.getScene())) wrapper.eq(Topic::getScene, query.getScene());
        if (notBlank(query.getHook())) wrapper.eq(Topic::getHook, query.getHook());
        if (notBlank(query.getSource())) wrapper.eq(Topic::getSource, query.getSource());
        if (notBlank(query.getStatus())) wrapper.eq(Topic::getStatus, query.getStatus());
    }

    private void validateRequest(TopicRequest request, boolean sample) {
        dictService.requireEnabled("PLATFORM", request.getPlatform(), "平台");
        dictService.requireEnabled("CATEGORY", request.getCategory(), "品类");
        dictService.requireEnabled("FOLLOWER_TIER", request.getFollowerTier(), "粉丝量级");
        dictService.requireEnabled("SCENE", request.getScene(), "内容场景");
        dictService.requireEnabled("HOOK", request.getHook(), "钩子类型");
        if (request.getPublishDate().isAfter(LocalDate.now())) {
            throw BizException.badRequest("发布时间不能晚于今天");
        }
    }

    private Topic buildTopic(TopicRequest request) {
        Topic topic = new Topic();
        topic.setTitle(request.getTitle().trim());
        topic.setPlatform(request.getPlatform());
        topic.setCategory(request.getCategory());
        topic.setFollowerTier(request.getFollowerTier());
        topic.setScene(request.getScene());
        topic.setHook(request.getHook());
        topic.setSellingPoint(request.getSellingPoint().trim());
        topic.setPublishDate(request.getPublishDate());
        topic.setShootPlan(request.getShootPlan());
        topic.setMemo(request.getMemo());
        return topic;
    }

    private List<TopicVO> enrich(List<Topic> topics, UserPrincipal current) {
        if (topics.isEmpty()) {
            return List.of();
        }
        Map<Long, TopicScore> scores = scoringService.latestScores();
        Map<Long, ScoreBatch> batches = scoringService.batchMap();
        Map<Long, Engagement> engagements = latestEngagements(topics.stream().map(Topic::getId).toList());
        List<TopicVO> result = new ArrayList<>();
        for (Topic topic : topics) {
            TopicScore score = scores.get(topic.getId());
            result.add(toVO(topic, engagements.get(topic.getId()), score,
                    score == null ? null : batches.get(score.getBatchId()), current));
        }
        return result;
    }

    private Map<Long, Engagement> latestEngagements(List<Long> topicIds) {
        if (topicIds.isEmpty()) {
            return Map.of();
        }
        List<Engagement> list = engagementMapper.selectList(new LambdaQueryWrapper<Engagement>()
                .in(Engagement::getTopicId, topicIds)
                .orderByDesc(Engagement::getId));
        Map<Long, Engagement> map = new HashMap<>();
        for (Engagement engagement : list) {
            map.putIfAbsent(engagement.getTopicId(), engagement);
        }
        return map;
    }

    private Engagement latestEngagement(Long topicId) {
        return engagementMapper.selectOne(new LambdaQueryWrapper<Engagement>()
                .eq(Engagement::getTopicId, topicId)
                .orderByDesc(Engagement::getId)
                .last("limit 1"));
    }

    private TopicVO toVO(Topic topic, Engagement engagement, TopicScore score, ScoreBatch batch,
                         UserPrincipal current) {
        boolean hasCurrentComplete = engagement != null && "COMPLETE".equals(engagement.getState());
        TopicScore effectiveScore = hasCurrentComplete ? score : null;
        ScoreBatch effectiveBatch = effectiveScore == null ? null : batch;
        return TopicVO.builder()
                .id(topic.getId())
                .code(topic.getCode())
                .source(topic.getSource())
                .title(topic.getTitle())
                .platform(topic.getPlatform())
                .platformLabel(dictService.label("PLATFORM", topic.getPlatform()))
                .category(topic.getCategory())
                .categoryLabel(dictService.label("CATEGORY", topic.getCategory()))
                .followerTier(topic.getFollowerTier())
                .followerTierLabel(dictService.label("FOLLOWER_TIER", topic.getFollowerTier()))
                .scene(topic.getScene())
                .sceneLabel(dictService.label("SCENE", topic.getScene()))
                .hook(topic.getHook())
                .hookLabel(dictService.label("HOOK", topic.getHook()))
                .sellingPoint(topic.getSellingPoint())
                .publishDate(topic.getPublishDate())
                .shootPlan(topic.getShootPlan())
                .memo(topic.getMemo())
                .status(topic.getStatus())
                .mine("SELF".equals(topic.getSource()) && current.id().equals(topic.getOwnerUserId()))
                .createdAt(topic.getCreatedAt())
                .accountRef(current.isAdmin() ? topic.getAccountRef() : null)
                .collectDate(current.isAdmin() ? topic.getCollectDate() : null)
                .engagementState(engagement == null ? null : engagement.getState())
                .engagement(engagement == null ? null : EngagementVO.builder()
                        .collectedOn(engagement.getCollectedOn())
                        .likes(engagement.getLikes())
                        .collects(engagement.getCollects())
                        .comments(engagement.getComments())
                        .state(engagement.getState())
                        .missingFields(engagement.getMissingFields() == null || engagement.getMissingFields().isBlank()
                                ? List.of() : List.of(engagement.getMissingFields().split(",")))
                        .build())
                .latestScore(scoringService.toVO(effectiveScore, effectiveBatch))
                .build();
    }

    private boolean isAsc(String sort) {
        return sort != null && sort.toLowerCase().endsWith(",asc");
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private String csvCell(String value) {
        if (value == null) {
            return "";
        }
        String text = value.replace("\"", "\"\"");
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text + "\"";
        }
        return text;
    }
}
