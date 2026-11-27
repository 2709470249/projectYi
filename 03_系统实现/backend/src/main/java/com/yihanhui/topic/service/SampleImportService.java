package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yihanhui.topic.dto.SampleImportResult;
import com.yihanhui.topic.dto.TopicCreateResponse;
import com.yihanhui.topic.dto.TopicRequest;
import com.yihanhui.topic.entity.Engagement;
import com.yihanhui.topic.entity.Topic;
import com.yihanhui.topic.mapper.EngagementMapper;
import com.yihanhui.topic.mapper.TopicMapper;
import com.yihanhui.topic.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SampleImportService {
    private static final int MAX_PER_ACCOUNT = 2;

    private final TopicService topicService;
    private final TopicMapper topicMapper;
    private final EngagementMapper engagementMapper;
    private final DictService dictService;
    private final PlatformTransactionManager transactionManager;

    // 按行独立提交：单行失败不影响已成功的行
    public SampleImportResult importCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择 CSV 文件");
        }
        SampleImportResult result = new SampleImportResult();
        List<SampleImportResult.RowError> errors = new ArrayList<>();
        Map<String, Integer> accountCount = new HashMap<>();
        int total = 0;
        int success = 0;
        int skipped = 0;
        int failed = 0;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                throw new IllegalArgumentException("文件为空");
            }
            List<String> headers = parseLine(stripBom(headerLine));
            Map<String, Integer> index = new HashMap<>();
            for (int i = 0; i < headers.size(); i++) {
                index.put(headers.get(i).trim(), i);
            }
            String[] required = {"平台", "品类", "粉丝量级", "标题", "内容场景", "钩子类型",
                    "核心卖点", "发布时间", "账号编号"};
            for (String column : required) {
                if (!index.containsKey(column)) {
                    throw new IllegalArgumentException("缺少列：" + column);
                }
            }
            String line;
            int rowNo = 1;
            while ((line = reader.readLine()) != null) {
                rowNo++;
                if (line.isBlank()) {
                    continue;
                }
                total++;
                List<String> cells = parseLine(line);
                try {
                    String accountRef = cell(cells, index, "账号编号");
                    if (accountRef == null) {
                        skipped++;
                        addError(errors, rowNo, "账号编号为空，已跳过");
                        continue;
                    }
                    int used = accountCount.getOrDefault(accountRef,
                            Math.toIntExact(topicMapper.selectCount(new LambdaQueryWrapper<Topic>()
                                    .eq(Topic::getSource, "SAMPLE")
                                    .eq(Topic::getAccountRef, accountRef))));
                    if (used >= MAX_PER_ACCOUNT) {
                        skipped++;
                        addError(errors, rowNo, "同账号样本已超过 " + MAX_PER_ACCOUNT + " 条，已跳过");
                        continue;
                    }
                    String platform = dictService.codeOf("PLATFORM", cell(cells, index, "平台"));
                    String category = dictService.codeOf("CATEGORY", cell(cells, index, "品类"));
                    String tier = dictService.codeOf("FOLLOWER_TIER", cell(cells, index, "粉丝量级"));
                    String scene = dictService.codeOf("SCENE", cell(cells, index, "内容场景"));
                    String hook = dictService.codeOf("HOOK", cell(cells, index, "钩子类型"));
                    String title = cell(cells, index, "标题");
                    LocalDate publishDate = parseDate(cell(cells, index, "发布时间"), "发布时间");
                    LocalDate collectDate = parseDate(cell(cells, index, "采集日期"), "采集日期");
                    boolean duplicate = topicMapper.selectCount(new LambdaQueryWrapper<Topic>()
                            .eq(Topic::getSource, "SAMPLE")
                            .eq(Topic::getPlatform, platform)
                            .eq(Topic::getTitle, title)
                            .eq(Topic::getPublishDate, publishDate)) > 0;
                    if (duplicate) {
                        skipped++;
                        addError(errors, rowNo, "重复样本，已跳过");
                        continue;
                    }

                    TopicRequest request = new TopicRequest();
                    request.setTitle(title);
                    request.setPlatform(platform);
                    request.setCategory(category);
                    request.setFollowerTier(tier);
                    request.setScene(scene);
                    request.setHook(hook);
                    request.setSellingPoint(cell(cells, index, "核心卖点"));
                    request.setPublishDate(publishDate);
                    request.setCollectDate(collectDate == null ? publishDate.plusDays(7) : collectDate);
                    request.setAccountRef(accountRef);

                    Integer likes = parseInt(cell(cells, index, "点赞"));
                    Integer collects = parseInt(cell(cells, index, "收藏"));
                    Integer comments = parseInt(cell(cells, index, "评论"));
                    Long operator = SecurityUtils.currentUserId();
                    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                        TopicCreateResponse created = topicService.createSample(request);
                        if (likes != null || collects != null || comments != null) {
                            saveEngagement(created.getId(), likes, collects, comments, request.getCollectDate(), operator);
                        }
                    });
                    accountCount.put(accountRef, used + 1);
                    success++;
                } catch (Exception e) {
                    failed++;
                    addError(errors, rowNo, friendlyError(e));
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("CSV 读取失败：" + e.getMessage(), e);
        }
        result.setTotal(total);
        result.setSuccess(success);
        result.setSkipped(skipped);
        result.setFailed(failed);
        result.setErrors(errors);
        return result;
    }

    private void saveEngagement(Long topicId, Integer likes, Integer collects, Integer comments,
                                LocalDate collectedOn, Long operator) {
        Engagement engagement = new Engagement();
        engagement.setTopicId(topicId);
        engagement.setDayOffset(7);
        engagement.setCollectedOn(collectedOn);
        engagement.setLikes(likes);
        engagement.setCollects(collects);
        engagement.setComments(comments);
        boolean complete = likes != null && collects != null && comments != null;
        engagement.setState(complete ? "COMPLETE" : "PARTIAL");
        List<String> missing = new ArrayList<>();
        if (likes == null) missing.add("likes");
        if (collects == null) missing.add("collects");
        if (comments == null) missing.add("comments");
        engagement.setMissingFields(String.join(",", missing));
        engagement.setRecordedBy(operator);
        engagement.setCreatedAt(LocalDateTime.now());
        engagement.setUpdatedAt(LocalDateTime.now());
        engagementMapper.insert(engagement);
    }

    private String friendlyError(Exception e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            return "该行写入失败";
        }
        if (message.contains("###") || message.contains("JdbcSQL")) {
            return "数据库写入失败，请检查该行数据";
        }
        int newline = message.indexOf('\n');
        String firstLine = newline > 0 ? message.substring(0, newline) : message;
        return firstLine.length() > 160 ? firstLine.substring(0, 160) : firstLine;
    }

    private List<String> parseLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                cells.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString().trim());
        return cells;
    }

    private String stripBom(String line) {
        return line.startsWith("\uFEFF") ? line.substring(1) : line;
    }

    private String cell(List<String> cells, Map<String, Integer> index, String column) {
        Integer position = index.get(column);
        if (position == null || position >= cells.size()) {
            return null;
        }
        String value = cells.get(position).trim();
        return value.isEmpty() ? null : value;
    }

    private Integer parseInt(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(value.replace(",", "").trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("互动数据必须是整数：" + value);
        }
    }

    private LocalDate parseDate(String value, String field) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + "格式应为 yyyy-MM-dd：" + value);
        }
    }

    private void addError(List<SampleImportResult.RowError> errors, int row, String reason) {
        if (errors.size() < 50) {
            errors.add(new SampleImportResult.RowError(row, reason));
        }
    }
}
