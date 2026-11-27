package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.dto.HotTopicRequest;
import com.yihanhui.topic.dto.HotTopicVO;
import com.yihanhui.topic.entity.HotTopic;
import com.yihanhui.topic.mapper.HotTopicMapper;
import com.yihanhui.topic.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HotTopicService {
    private final HotTopicMapper mapper;
    private final DictService dictService;
    private final OperationLogService operationLogService;

    public List<HotTopicVO> publicList(String platform, String category) {
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<HotTopic> wrapper = new LambdaQueryWrapper<HotTopic>()
                .eq(HotTopic::getStatus, "ENABLED")
                .and(w -> w.isNull(HotTopic::getValidFrom).or().le(HotTopic::getValidFrom, today))
                .and(w -> w.isNull(HotTopic::getValidTo).or().ge(HotTopic::getValidTo, today));
        if (platform != null && !platform.isBlank()) {
            wrapper.and(w -> w.isNull(HotTopic::getPlatform).or().eq(HotTopic::getPlatform, platform));
        }
        if (category != null && !category.isBlank()) {
            wrapper.and(w -> w.isNull(HotTopic::getCategory).or().eq(HotTopic::getCategory, category));
        }
        wrapper.orderByDesc(HotTopic::getUpdatedAt);
        return mapper.selectList(wrapper).stream().map(this::toVO).toList();
    }

    public List<HotTopicVO> adminList() {
        return mapper.selectList(new LambdaQueryWrapper<HotTopic>().orderByDesc(HotTopic::getId))
                .stream().map(this::toVO).toList();
    }

    @Transactional
    public HotTopicVO create(HotTopicRequest request) {
        HotTopic item = new HotTopic();
        apply(item, request);
        item.setUpdatedBy(SecurityUtils.currentUserId());
        item.setCreatedAt(LocalDateTime.now());
        item.setUpdatedAt(LocalDateTime.now());
        mapper.insert(item);
        operationLogService.log("HOT_CREATE", "HOT_TOPIC", String.valueOf(item.getId()), "新增热点参考");
        return toVO(item);
    }

    @Transactional
    public HotTopicVO update(Long id, HotTopicRequest request) {
        HotTopic item = mapper.selectById(id);
        if (item == null) {
            throw BizException.notFound("热点参考不存在");
        }
        apply(item, request);
        item.setUpdatedBy(SecurityUtils.currentUserId());
        item.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(item);
        operationLogService.log("HOT_UPDATE", "HOT_TOPIC", String.valueOf(id), "修改热点参考");
        return toVO(item);
    }

    @Transactional
    public void disable(Long id) {
        HotTopic item = mapper.selectById(id);
        if (item == null) {
            throw BizException.notFound("热点参考不存在");
        }
        item.setStatus("DISABLED");
        item.setUpdatedBy(SecurityUtils.currentUserId());
        item.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(item);
        operationLogService.log("HOT_DISABLE", "HOT_TOPIC", String.valueOf(id), "停用热点参考");
    }

    private void apply(HotTopic item, HotTopicRequest request) {
        if (request.getValidFrom() != null && request.getValidTo() != null
                && request.getValidFrom().isAfter(request.getValidTo())) {
            throw BizException.badRequest("生效日期不能晚于失效日期");
        }
        item.setTitle(request.getTitle().trim());
        item.setPlatform(blankToNull(request.getPlatform()));
        item.setCategory(blankToNull(request.getCategory()));
        item.setAngle(request.getAngle());
        item.setSourceUrl(request.getSourceUrl());
        item.setValidFrom(request.getValidFrom());
        item.setValidTo(request.getValidTo());
        item.setStatus("DISABLED".equals(request.getStatus()) ? "DISABLED" : "ENABLED");
    }

    private HotTopicVO toVO(HotTopic item) {
        return HotTopicVO.builder()
                .id(item.getId())
                .title(item.getTitle())
                .platform(item.getPlatform())
                .platformLabel(item.getPlatform() == null ? "通用" : dictService.label("PLATFORM", item.getPlatform()))
                .category(item.getCategory())
                .categoryLabel(item.getCategory() == null ? "通用" : dictService.label("CATEGORY", item.getCategory()))
                .angle(item.getAngle())
                .sourceUrl(item.getSourceUrl())
                .validFrom(item.getValidFrom())
                .validTo(item.getValidTo())
                .status(item.getStatus())
                .updatedAt(item.getUpdatedAt())
                .build();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
