package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.dto.DictItemRequest;
import com.yihanhui.topic.dto.OptionVO;
import com.yihanhui.topic.entity.SysDictItem;
import com.yihanhui.topic.mapper.SysDictItemMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class DictService {
    public static final List<String> TYPES = List.of("PLATFORM", "CATEGORY", "SCENE", "HOOK", "FOLLOWER_TIER");

    private final SysDictItemMapper mapper;
    private final Map<String, String> labelCache = new ConcurrentHashMap<>();
    private final Map<String, String> codeByLabelCache = new ConcurrentHashMap<>();

    public synchronized void refresh() {
        labelCache.clear();
        codeByLabelCache.clear();
        for (SysDictItem item : mapper.selectList(null)) {
            labelCache.put(item.getDictType() + "|" + item.getItemCode(), item.getItemLabel());
            codeByLabelCache.put(item.getDictType() + "|" + item.getItemLabel(), item.getItemCode());
        }
    }

    public String label(String type, String code) {
        if (code == null) {
            return null;
        }
        ensureCache();
        return labelCache.getOrDefault(type + "|" + code, code);
    }

    public String codeOf(String type, String valueOrLabel) {
        if (valueOrLabel == null || valueOrLabel.isBlank()) {
            return null;
        }
        ensureCache();
        String code = codeByLabelCache.get(type + "|" + valueOrLabel.trim());
        return code != null ? code : valueOrLabel.trim();
    }

    public void requireEnabled(String type, String code, String fieldName) {
        ensureCache();
        if (code == null || !labelCache.containsKey(type + "|" + code)) {
            throw BizException.badRequest(fieldName + "不在词表中，请先在管理端维护");
        }
        SysDictItem item = mapper.selectOne(new LambdaQueryWrapper<SysDictItem>()
                .eq(SysDictItem::getDictType, type).eq(SysDictItem::getItemCode, code));
        if (item == null || item.getEnabled() == null || item.getEnabled() != 1) {
            throw BizException.badRequest(fieldName + "已停用，请选择其他选项");
        }
    }

    public Map<String, List<OptionVO>> grouped(boolean includeDisabled) {
        Map<String, List<OptionVO>> result = new LinkedHashMap<>();
        for (String type : TYPES) {
            List<OptionVO> options = new ArrayList<>();
            for (SysDictItem item : listByType(type, includeDisabled)) {
                options.add(new OptionVO(item.getItemCode(), item.getItemLabel(), item.getExtraValue()));
            }
            result.put(type, options);
        }
        return result;
    }

    public List<SysDictItem> listByType(String type, boolean includeDisabled) {
        LambdaQueryWrapper<SysDictItem> wrapper = new LambdaQueryWrapper<SysDictItem>()
                .eq(SysDictItem::getDictType, type)
                .orderByAsc(SysDictItem::getSortNo)
                .orderByAsc(SysDictItem::getId);
        if (!includeDisabled) {
            wrapper.eq(SysDictItem::getEnabled, 1);
        }
        return mapper.selectList(wrapper);
    }

    public List<Integer> tierOrder() {
        return listByType("FOLLOWER_TIER", false).stream().map(SysDictItem::getSortNo).toList();
    }

    public List<SysDictItem> tiers() {
        return listByType("FOLLOWER_TIER", false);
    }

    @Transactional
    public SysDictItem create(DictItemRequest request) {
        if (!TYPES.contains(request.getDictType())) {
            throw BizException.badRequest("字典类型不合法");
        }
        SysDictItem exists = mapper.selectOne(new LambdaQueryWrapper<SysDictItem>()
                .eq(SysDictItem::getDictType, request.getDictType())
                .eq(SysDictItem::getItemCode, request.getItemCode()));
        if (exists != null) {
            throw BizException.conflict("同类型下编码已存在");
        }
        SysDictItem item = new SysDictItem();
        apply(item, request);
        item.setCreatedAt(LocalDateTime.now());
        item.setUpdatedAt(LocalDateTime.now());
        mapper.insert(item);
        refresh();
        return item;
    }

    @Transactional
    public SysDictItem update(Long id, DictItemRequest request) {
        SysDictItem item = mapper.selectById(id);
        if (item == null) {
            throw BizException.notFound("字典项不存在");
        }
        if (!item.getDictType().equals(request.getDictType())) {
            throw BizException.badRequest("字典类型不可修改");
        }
        apply(item, request);
        item.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(item);
        refresh();
        return item;
    }

    private void apply(SysDictItem item, DictItemRequest request) {
        item.setDictType(request.getDictType());
        item.setItemCode(request.getItemCode());
        item.setItemLabel(request.getItemLabel());
        item.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        item.setExtraValue(request.getExtraValue());
        item.setEnabled(request.getEnabled() == null ? 1 : request.getEnabled());
        item.setRemark(request.getRemark());
    }

    private void ensureCache() {
        if (labelCache.isEmpty()) {
            synchronized (this) {
                if (labelCache.isEmpty()) {
                    refresh();
                }
            }
        }
    }
}
