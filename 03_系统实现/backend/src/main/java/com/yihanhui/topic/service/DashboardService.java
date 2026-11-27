package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yihanhui.topic.dto.DashboardSummaryVO;
import com.yihanhui.topic.dto.DistributionVO;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {
    private final TopicMapper topicMapper;
    private final EngagementMapper engagementMapper;
    private final ScoringService scoringService;
    private final EngagementService engagementService;

    public DashboardSummaryVO summary() {
        UserPrincipal current = SecurityUtils.currentUser();
        LambdaQueryWrapper<Topic> wrapper = new LambdaQueryWrapper<Topic>().eq(Topic::getDeleted, 0);
        if (!current.isAdmin()) {
            wrapper.eq(Topic::getSource, "SELF").eq(Topic::getOwnerUserId, current.id());
        }
        List<Topic> topics = topicMapper.selectList(wrapper);
        long topicTotal = topics.size();
        long activeTotal = topics.stream().filter(t -> "ACTIVE".equals(t.getStatus())).count();
        long sampleTotal = topicMapper.selectCount(new LambdaQueryWrapper<Topic>()
                .eq(Topic::getDeleted, 0).eq(Topic::getSource, "SAMPLE"));
        var engagementSummary = engagementService.summary();
        Map<Long, TopicScore> latestScores = scoringService.latestScores();
        Set<Long> ids = topics.stream().map(Topic::getId).collect(Collectors.toSet());
        long undetermined = latestScores.values().stream()
                .filter(s -> ids.contains(s.getTopicId()))
                .filter(s -> "UNDETERMINED".equals(s.getState()))
                .count();
        ScoreBatch batch = scoringService.latestBatch();
        return DashboardSummaryVO.builder()
                .topicTotal(topicTotal)
                .activeTotal(activeTotal)
                .sampleTotal(sampleTotal)
                .returnedComplete(engagementSummary.getComplete())
                .returnedPartial(engagementSummary.getPartial())
                .pendingReturn(engagementSummary.getPending())
                .undetermined(undetermined)
                .lastBatchAt(batch == null ? null : batch.getComputedAt())
                .build();
    }

    public DistributionVO distribution(String platform, String category, String followerTier, Long batchId) {
        UserPrincipal current = SecurityUtils.currentUser();
        ScoreBatch batch = batchId == null ? scoringService.latestBatch() : scoringService.batchById(batchId);
        if (batch == null) {
            return emptyDistribution();
        }
        List<TopicScore> scores = scoringService.scoresOfBatch(batch.getId());
        Map<Long, Topic> topics = topicMapper.selectList(new LambdaQueryWrapper<Topic>()
                        .eq(Topic::getDeleted, 0))
                .stream().collect(Collectors.toMap(Topic::getId, Function.identity()));

        List<TopicScore> ranked = scores.stream()
                .filter(s -> "RANKED".equals(s.getState()))
                .toList();
        Map<String, List<TopicScore>> byGroup = new LinkedHashMap<>();
        for (TopicScore score : ranked) {
            byGroup.computeIfAbsent(score.getGroupKey(), k -> new ArrayList<>()).add(score);
        }

        String selectedKey = selectGroup(byGroup, topics, current, platform, category, followerTier);
        if (selectedKey == null) {
            return emptyDistribution();
        }
        List<TopicScore> groupScores = byGroup.get(selectedKey);
        TopicScore first = groupScores.get(0);
        String[] keyParts = selectedKey.split("\\|", 3);
        String groupPlatform = keyParts[0];
        String groupCategory = keyParts.length > 1 ? keyParts[1] : "";
        Set<String> tierCodes = new LinkedHashSet<>(List.of(
                (keyParts.length > 2 ? keyParts[2] : "").split("\\+")));

        int undetermined = (int) scores.stream()
                .filter(s -> "UNDETERMINED".equals(s.getState()))
                .filter(s -> s.getGroupKey().startsWith(groupPlatform + "|" + groupCategory + "|"))
                .filter(s -> {
                    String[] parts = s.getGroupKey().split("\\|", 3);
                    if (parts.length < 3) return false;
                    for (String code : parts[2].split("\\+")) {
                        if (tierCodes.contains(code)) return true;
                    }
                    return false;
                })
                .count();

        int[] bucketCounts = new int[5];
        for (TopicScore score : groupScores) {
            int ei = score.getEi() == null ? 0 : score.getEi();
            int idx;
            if (ei <= 20) idx = 0;
            else if (ei <= 40) idx = 1;
            else if (ei <= 60) idx = 2;
            else if (ei <= 80) idx = 3;
            else idx = 4;
            bucketCounts[idx]++;
        }
        List<DistributionVO.Bucket> buckets = List.of(
                new DistributionVO.Bucket("0–20", bucketCounts[0]),
                new DistributionVO.Bucket("21–40", bucketCounts[1]),
                new DistributionVO.Bucket("41–60", bucketCounts[2]),
                new DistributionVO.Bucket("61–80", bucketCounts[3]),
                new DistributionVO.Bucket("81–100", bucketCounts[4])
        );

        List<DistributionVO.Item> items = new ArrayList<>();
        for (TopicScore score : groupScores) {
            Topic topic = topics.get(score.getTopicId());
            if (topic == null) {
                continue;
            }
            boolean mine = topic.getOwnerUserId() != null && topic.getOwnerUserId().equals(current.id());
            boolean visible = current.isAdmin() || mine || "SAMPLE".equals(topic.getSource());
            if (!visible) {
                continue;
            }
            items.add(DistributionVO.Item.builder()
                    .id(topic.getId()).code(topic.getCode()).title(topic.getTitle())
                    .ei(score.getEi()).rawE(score.getRawE()).rankR(score.getRankR())
                    .state(score.getState()).publishDate(topic.getPublishDate()).mine(mine)
                    .build());
        }
        items.sort(Comparator.comparing((DistributionVO.Item i) -> i.getEi() == null ? -1 : i.getEi()).reversed());

        return DistributionVO.builder()
                .batchId(batch.getId())
                .groupKey(selectedKey)
                .groupDesc(first.getGroupDesc())
                .groupN(first.getGroupN())
                .undetermined(undetermined)
                .buckets(buckets)
                .items(items)
                .build();
    }

    private String selectGroup(Map<String, List<TopicScore>> byGroup, Map<Long, Topic> topics,
                               UserPrincipal current, String platform, String category, String followerTier) {
        List<Map.Entry<String, List<TopicScore>>> entries = new ArrayList<>(byGroup.entrySet());
        if (hasText(platform) && hasText(category)) {
            String prefix = platform + "|" + category + "|";
            entries = entries.stream()
                    .filter(e -> e.getKey().startsWith(prefix))
                    .filter(e -> {
                        if (!hasText(followerTier)) return true;
                        String tiers = e.getKey().substring(prefix.length());
                        for (String code : tiers.split("\\+")) {
                            if (code.equals(followerTier)) return true;
                        }
                        return false;
                    })
                    .toList();
        }
        if (entries.isEmpty()) {
            return null;
        }
        if (current.isAdmin()) {
            return entries.stream()
                    .max(Comparator.comparingInt(e -> e.getValue().size()))
                    .map(Map.Entry::getKey).orElse(null);
        }
        return entries.stream()
                .max(Comparator.comparingInt(e -> (int) e.getValue().stream()
                        .filter(s -> {
                            Topic topic = topics.get(s.getTopicId());
                            return topic != null && current.id().equals(topic.getOwnerUserId());
                        }).count()))
                .filter(e -> e.getValue().stream().anyMatch(s -> {
                    Topic topic = topics.get(s.getTopicId());
                    return topic != null && current.id().equals(topic.getOwnerUserId());
                }))
                .map(Map.Entry::getKey).orElse(null);
    }

    private DistributionVO emptyDistribution() {
        return DistributionVO.builder()
                .groupN(0)
                .undetermined(0)
                .buckets(List.of(
                        new DistributionVO.Bucket("0–20", 0),
                        new DistributionVO.Bucket("21–40", 0),
                        new DistributionVO.Bucket("41–60", 0),
                        new DistributionVO.Bucket("61–80", 0),
                        new DistributionVO.Bucket("81–100", 0)))
                .items(List.of())
                .build();
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
