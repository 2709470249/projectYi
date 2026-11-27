package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.dto.EngagementRequest;
import com.yihanhui.topic.dto.EngagementSaveResponse;
import com.yihanhui.topic.dto.EngagementSummaryVO;
import com.yihanhui.topic.dto.EngagementVO;
import com.yihanhui.topic.dto.PendingVO;
import com.yihanhui.topic.dto.ScoreVO;
import com.yihanhui.topic.entity.Engagement;
import com.yihanhui.topic.entity.ScoreBatch;
import com.yihanhui.topic.entity.Topic;
import com.yihanhui.topic.entity.TopicScore;
import com.yihanhui.topic.mapper.EngagementMapper;
import com.yihanhui.topic.mapper.TopicMapper;
import com.yihanhui.topic.security.SecurityUtils;
import com.yihanhui.topic.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EngagementService {
    private final EngagementMapper engagementMapper;
    private final TopicMapper topicMapper;
    private final TopicService topicService;
    private final ScoringService scoringService;
    private final DictService dictService;
    private final OperationLogService operationLogService;

    public List<PendingVO> pending() {
        UserPrincipal current = SecurityUtils.currentUser();
        List<Topic> topics = accessibleTopics(current, true);
        Map<Long, Engagement> latest = latestEngagements(topics.stream().map(Topic::getId).toList());
        LocalDate today = LocalDate.now();
        List<PendingVO> result = new ArrayList<>();
        for (Topic topic : topics) {
            if (topic.getPublishDate() == null) {
                continue;
            }
            if (topic.getPublishDate().plusDays(7).isAfter(today)) {
                continue;
            }
            Engagement engagement = latest.get(topic.getId());
            if (engagement != null && "COMPLETE".equals(engagement.getState())) {
                continue;
            }
            result.add(PendingVO.builder()
                    .topicId(topic.getId())
                    .code(topic.getCode())
                    .title(topic.getTitle())
                    .platformLabel(dictService.label("PLATFORM", topic.getPlatform()))
                    .categoryLabel(dictService.label("CATEGORY", topic.getCategory()))
                    .publishDate(topic.getPublishDate())
                    .daysSincePublish(ChronoUnit.DAYS.between(topic.getPublishDate(), today))
                    .engagementState(engagement == null ? null : engagement.getState())
                    .build());
        }
        result.sort((a, b) -> a.getPublishDate().compareTo(b.getPublishDate()));
        return result;
    }

    public EngagementSummaryVO summary() {
        UserPrincipal current = SecurityUtils.currentUser();
        List<Topic> topics = accessibleTopics(current, false);
        Map<Long, Engagement> latest = latestEngagements(topics.stream().map(Topic::getId).toList());
        long complete = 0, partial = 0, unavailable = 0, pending = 0;
        LocalDate today = LocalDate.now();
        for (Topic topic : topics) {
            Engagement engagement = latest.get(topic.getId());
            if (engagement != null && "COMPLETE".equals(engagement.getState())) {
                complete++;
            } else if (engagement != null && "PARTIAL".equals(engagement.getState())) {
                partial++;
            } else if (engagement != null && "UNAVAILABLE".equals(engagement.getState())) {
                unavailable++;
            }
            if (topic.getPublishDate() != null && !topic.getPublishDate().plusDays(7).isAfter(today)
                    && (engagement == null || !"COMPLETE".equals(engagement.getState()))) {
                pending++;
            }
        }
        return EngagementSummaryVO.builder()
                .complete(complete).partial(partial).unavailable(unavailable).pending(pending).build();
    }

    @Transactional
    public EngagementSaveResponse save(Long topicId, EngagementRequest request) {
        UserPrincipal current = SecurityUtils.currentUser();
        Topic topic = topicService.requireAccess(topicId, current);
        if ("SAMPLE".equals(topic.getSource()) && !current.isAdmin()) {
            throw BizException.forbidden("公开样本只读，不能登记回流");
        }
        boolean unavailable = Boolean.TRUE.equals(request.getUnavailable());
        Integer likes = request.getLikes();
        Integer collects = request.getCollects();
        Integer comments = request.getComments();

        if (unavailable) {
            if (likes != null || collects != null || comments != null) {
                throw BizException.badRequest("整条不可见时，三项数字都必须为空");
            }
        } else if (likes == null && collects == null && comments == null) {
            throw BizException.badRequest("至少填写一项互动数据，或勾选“整条不可见”");
        }

        String state;
        String missing = "";
        if (unavailable) {
            state = "UNAVAILABLE";
            missing = "likes,collects,comments";
        } else {
            List<String> missingFields = new ArrayList<>();
            if (likes == null) missingFields.add("likes");
            if (collects == null) missingFields.add("collects");
            if (comments == null) missingFields.add("comments");
            state = missingFields.isEmpty() ? "COMPLETE" : "PARTIAL";
            missing = String.join(",", missingFields);
        }

        int dayOffset = request.getDayOffset() == null ? 7 : request.getDayOffset();
        if (dayOffset != 7) {
            throw BizException.badRequest("v1 只采集发布后第 7 天的数据");
        }
        Engagement engagement = engagementMapper.selectOne(new LambdaQueryWrapper<Engagement>()
                .eq(Engagement::getTopicId, topicId).eq(Engagement::getDayOffset, dayOffset));
        LocalDateTime now = LocalDateTime.now();
        if (engagement == null) {
            engagement = new Engagement();
            engagement.setTopicId(topicId);
            engagement.setDayOffset(dayOffset);
            engagement.setCreatedAt(now);
        }
        engagement.setCollectedOn(request.getCollectedOn() == null ? LocalDate.now() : request.getCollectedOn());
        engagement.setLikes(likes);
        engagement.setCollects(collects);
        engagement.setComments(comments);
        engagement.setState(state);
        engagement.setMissingFields(missing);
        engagement.setRecordedBy(current.id());
        engagement.setUpdatedAt(now);
        if (engagement.getId() == null) {
            engagementMapper.insert(engagement);
        } else {
            engagementMapper.updateById(engagement);
        }

        if ("COMPLETE".equals(state)) {
            scoringService.recompute("AUTO", current.id(), "回流登记 " + topic.getCode());
        }

        TopicScore score = "COMPLETE".equals(state) ? scoringService.latestFor(topicId) : null;
        ScoreBatch batch = score == null ? null : scoringService.batchById(score.getBatchId());
        ScoreVO scoreVO = scoringService.toVO(score, batch);
        String reason = null;
        if (!"COMPLETE".equals(state)) {
            reason = "互动数据不完整，暂不进入评分；补齐后可再次保存";
        } else if (scoreVO == null) {
            reason = "已保存，等待下次计算";
        } else if ("UNDETERMINED".equals(scoreVO.getState())) {
            reason = scoreVO.getReason();
        }
        operationLogService.log("ENGAGEMENT_SAVE", "TOPIC", topic.getCode(),
                "登记第 7 天互动数据：" + state);
        return EngagementSaveResponse.builder()
                .engagement(EngagementVO.builder()
                        .collectedOn(engagement.getCollectedOn())
                        .likes(engagement.getLikes())
                        .collects(engagement.getCollects())
                        .comments(engagement.getComments())
                        .state(engagement.getState())
                        .missingFields(engagement.getMissingFields() == null || engagement.getMissingFields().isBlank()
                                ? List.of() : List.of(engagement.getMissingFields().split(",")))
                        .build())
                .score(scoreVO)
                .reason(reason)
                .build();
    }

    private List<Topic> accessibleTopics(UserPrincipal current, boolean pendingOnly) {
        LambdaQueryWrapper<Topic> wrapper = new LambdaQueryWrapper<Topic>().eq(Topic::getDeleted, 0)
                .eq(Topic::getStatus, "ACTIVE");
        if (current.isAdmin()) {
            // 管理员看全部
        } else {
            wrapper.eq(Topic::getSource, "SELF").eq(Topic::getOwnerUserId, current.id());
        }
        return topicMapper.selectList(wrapper);
    }

    private Map<Long, Engagement> latestEngagements(List<Long> topicIds) {
        if (topicIds.isEmpty()) {
            return Map.of();
        }
        List<Engagement> list = engagementMapper.selectList(new LambdaQueryWrapper<Engagement>()
                .in(Engagement::getTopicId, topicIds)
                .orderByDesc(Engagement::getId));
        Map<Long, Engagement> map = new LinkedHashMap<>();
        for (Engagement engagement : list) {
            map.putIfAbsent(engagement.getTopicId(), engagement);
        }
        return map;
    }
}
