package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yihanhui.topic.dto.ScoreVO;
import com.yihanhui.topic.entity.Engagement;
import com.yihanhui.topic.entity.ScoreBatch;
import com.yihanhui.topic.entity.SysDictItem;
import com.yihanhui.topic.entity.Topic;
import com.yihanhui.topic.entity.TopicScore;
import com.yihanhui.topic.mapper.EngagementMapper;
import com.yihanhui.topic.mapper.ScoreBatchMapper;
import com.yihanhui.topic.mapper.TopicMapper;
import com.yihanhui.topic.mapper.TopicScoreMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScoringService {
    public static final String SCHEME_CODE = "INTERACTION_PERCENTILE";
    public static final String SCHEME_VERSION = "v1.0";

    private final TopicMapper topicMapper;
    private final EngagementMapper engagementMapper;
    private final ScoreBatchMapper batchMapper;
    private final TopicScoreMapper scoreMapper;
    private final DictService dictService;

    @Value("${app.scoring.threshold-n:8}")
    private int thresholdN;

    @Transactional
    public ScoreBatch recompute(String triggerType, Long operatorId, String note) {
        List<Topic> topics = topicMapper.selectList(new LambdaQueryWrapper<Topic>()
                .eq(Topic::getDeleted, 0));
        Map<Long, Topic> topicMap = topics.stream().collect(Collectors.toMap(Topic::getId, Function.identity()));

        List<Engagement> engagements = engagementMapper.selectList(new LambdaQueryWrapper<Engagement>()
                .eq(Engagement::getState, "COMPLETE")
                .eq(Engagement::getDayOffset, 7)
                .orderByAsc(Engagement::getId));
        Map<Long, Engagement> completeByTopic = new LinkedHashMap<>();
        for (Engagement engagement : engagements) {
            completeByTopic.put(engagement.getTopicId(), engagement);
        }

        List<SysDictItem> tiers = dictService.tiers();
        Map<String, Integer> tierSort = new HashMap<>();
        Map<String, String> tierLabel = new HashMap<>();
        for (SysDictItem tier : tiers) {
            tierSort.put(tier.getItemCode(), tier.getSortNo() == null ? 0 : tier.getSortNo());
            tierLabel.put(tier.getItemCode(), tier.getItemLabel());
        }
        tiers.sort(Comparator.comparingInt(t -> t.getSortNo() == null ? 0 : t.getSortNo()));

        Map<String, Map<String, List<ScoredTopic>>> baseGroups = new LinkedHashMap<>();
        for (Topic topic : topics) {
            Engagement engagement = completeByTopic.get(topic.getId());
            if (engagement == null) {
                continue;
            }
            long rawE = (long) engagement.getLikes() + engagement.getCollects() + engagement.getComments();
            ScoredTopic scored = new ScoredTopic(topic, rawE);
            String base = topic.getPlatform() + "|" + topic.getCategory();
            baseGroups.computeIfAbsent(base, k -> new LinkedHashMap<>())
                    .computeIfAbsent(topic.getFollowerTier(), k -> new ArrayList<>())
                    .add(scored);
        }

        ScoreBatch batch = new ScoreBatch();
        batch.setSchemeCode(SCHEME_CODE);
        batch.setSchemeVersion(SCHEME_VERSION);
        batch.setThresholdN(thresholdN);
        batch.setTriggerType(triggerType);
        batch.setOperatorId(operatorId);
        batch.setNote(note);
        batch.setComputedAt(LocalDateTime.now());
        batchMapper.insert(batch);

        List<TopicScore> rows = new ArrayList<>();
        for (Map.Entry<String, Map<String, List<ScoredTopic>>> baseEntry : baseGroups.entrySet()) {
            String[] baseParts = baseEntry.getKey().split("\\|", 2);
            String platform = baseParts[0];
            String category = baseParts.length > 1 ? baseParts[1] : "";
            Map<String, List<ScoredTopic>> byTier = baseEntry.getValue();

            List<Cohort> cohorts = new ArrayList<>();
            Cohort current = new Cohort();
            for (SysDictItem tier : tiers) {
                List<ScoredTopic> list = byTier.get(tier.getItemCode());
                if (list == null || list.isEmpty()) {
                    continue;
                }
                if (current.topics.isEmpty()) {
                    current.addTier(tier.getItemCode(), tier.getItemLabel());
                }
                // 相邻档可能跨多个档，保留所有档标签
                if (!current.tierCodes.contains(tier.getItemCode())) {
                    current.addTier(tier.getItemCode(), tier.getItemLabel());
                }
                current.topics.addAll(list);
                if (current.topics.size() >= thresholdN) {
                    cohorts.add(current);
                    current = new Cohort();
                }
            }

            if (!current.topics.isEmpty()) {
                if (!cohorts.isEmpty()) {
                    Cohort last = cohorts.get(cohorts.size() - 1);
                    // 余数并入上一组；补上余数档的标签
                    for (String code : current.tierCodes) {
                        if (!last.tierCodes.contains(code)) {
                            last.addTier(code, tierLabel.getOrDefault(code, code));
                        }
                    }
                    last.topics.addAll(current.topics);
                } else {
                    for (ScoredTopic st : current.topics) {
                        rows.add(undetermined(batch.getId(), st, platform, category, current, tierLabel));
                    }
                }
            }

            for (Cohort cohort : cohorts) {
                rows.addAll(rankCohort(batch.getId(), cohort, platform, category));
            }
        }

        for (TopicScore row : rows) {
            row.setCreatedAt(LocalDateTime.now());
            scoreMapper.insert(row);
        }
        log.info("Scoring batch {} finished: {} topics, {} rows", batch.getId(), topicMap.size(), rows.size());
        return batch;
    }

    private List<TopicScore> rankCohort(Long batchId, Cohort cohort, String platform, String category) {
        List<ScoredTopic> sorted = new ArrayList<>(cohort.topics);
        sorted.sort(Comparator.comparingLong((ScoredTopic s) -> s.rawE)
                .thenComparing(s -> s.topic.getId()));

        int n = sorted.size();
        BigDecimal[] ranks = new BigDecimal[n];
        int i = 0;
        while (i < n) {
            int j = i;
            while (j + 1 < n && sorted.get(j + 1).rawE == sorted.get(i).rawE) {
                j++;
            }
            BigDecimal avg = BigDecimal.valueOf(i + 1L)
                    .add(BigDecimal.valueOf(j - i).divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP));
            for (int k = i; k <= j; k++) {
                ranks[k] = avg.setScale(2, RoundingMode.HALF_UP);
            }
            i = j + 1;
        }

        String groupKey = platform + "|" + category + "|" + String.join("+", cohort.tierCodes);
        String groupDesc = dictService.label("PLATFORM", platform) + " · "
                + dictService.label("CATEGORY", category) + " · "
                + String.join(" + ", cohort.tierLabels);

        List<TopicScore> rows = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            ScoredTopic st = sorted.get(k);
            TopicScore row = new TopicScore();
            row.setBatchId(batchId);
            row.setTopicId(st.topic.getId());
            row.setGroupKey(groupKey);
            row.setGroupDesc(groupDesc);
            row.setGroupN(n);
            row.setRawE(st.rawE);
            row.setRankR(ranks[k]);
            row.setState("RANKED");
            row.setMissingFields("");
            row.setEi(eiOf(ranks[k], n));
            rows.add(row);
        }
        return rows;
    }

    private TopicScore undetermined(Long batchId, ScoredTopic st, String platform, String category,
                                    Cohort cohort, Map<String, String> tierLabel) {
        String groupKey = platform + "|" + category + "|" + String.join("+", cohort.tierCodes);
        String groupDesc = dictService.label("PLATFORM", platform) + " · "
                + dictService.label("CATEGORY", category) + " · "
                + String.join(" + ", cohort.tierLabels);
        TopicScore row = new TopicScore();
        row.setBatchId(batchId);
        row.setTopicId(st.topic.getId());
        row.setGroupKey(groupKey);
        row.setGroupDesc(groupDesc);
        row.setGroupN(cohort.topics.size());
        row.setRawE(st.rawE);
        row.setRankR(null);
        row.setEi(null);
        row.setState("UNDETERMINED");
        row.setMissingFields("组内完整数据 " + cohort.topics.size() + " 条，未达到 " + thresholdN + " 条门槛");
        return row;
    }

    private int eiOf(BigDecimal rank, int n) {
        if (n <= 1) {
            return 100;
        }
        BigDecimal value = rank.subtract(BigDecimal.ONE)
                .divide(BigDecimal.valueOf(n - 1L), 10, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP);
        return Math.max(0, Math.min(100, value.intValue()));
    }

    public Map<Long, TopicScore> latestScores() {
        List<TopicScore> all = scoreMapper.selectList(new LambdaQueryWrapper<TopicScore>()
                .orderByDesc(TopicScore::getBatchId).orderByDesc(TopicScore::getId));
        Map<Long, TopicScore> result = new LinkedHashMap<>();
        for (TopicScore score : all) {
            result.putIfAbsent(score.getTopicId(), score);
        }
        return result;
    }

    public TopicScore latestFor(Long topicId) {
        return scoreMapper.selectOne(new LambdaQueryWrapper<TopicScore>()
                .eq(TopicScore::getTopicId, topicId)
                .orderByDesc(TopicScore::getBatchId).orderByDesc(TopicScore::getId)
                .last("limit 1"));
    }

    public ScoreBatch latestBatch() {
        return batchMapper.selectOne(new LambdaQueryWrapper<ScoreBatch>()
                .orderByDesc(ScoreBatch::getId).last("limit 1"));
    }

    public ScoreBatch batchById(Long id) {
        return id == null ? null : batchMapper.selectById(id);
    }

    public Map<Long, ScoreBatch> batchMap() {
        return batchMapper.selectList(null).stream()
                .collect(Collectors.toMap(ScoreBatch::getId, Function.identity()));
    }

    public List<TopicScore> scoresOfBatch(Long batchId) {
        return scoreMapper.selectList(new LambdaQueryWrapper<TopicScore>()
                .eq(TopicScore::getBatchId, batchId)
                .orderByAsc(TopicScore::getGroupKey).orderByDesc(TopicScore::getEi));
    }

    public ScoreVO toVO(TopicScore score, ScoreBatch batch) {
        if (score == null) {
            return null;
        }
        return ScoreVO.builder()
                .batchId(score.getBatchId())
                .schemeCode(batch == null ? SCHEME_CODE : batch.getSchemeCode())
                .schemeVersion(batch == null ? SCHEME_VERSION : batch.getSchemeVersion())
                .groupKey(score.getGroupKey())
                .groupDesc(score.getGroupDesc())
                .groupN(score.getGroupN())
                .rawE(score.getRawE())
                .rankR(score.getRankR())
                .ei(score.getEi())
                .state(score.getState())
                .reason(score.getMissingFields())
                .computedAt(batch == null ? null : batch.getComputedAt())
                .build();
    }

    private static class ScoredTopic {
        final Topic topic;
        final long rawE;

        ScoredTopic(Topic topic, long rawE) {
            this.topic = topic;
            this.rawE = rawE;
        }
    }

    private static class Cohort {
        final List<ScoredTopic> topics = new ArrayList<>();
        final List<String> tierCodes = new ArrayList<>();
        final List<String> tierLabels = new ArrayList<>();

        void addTier(String code, String label) {
            tierCodes.add(code);
            tierLabels.add(label == null ? code : label);
        }
    }
}
