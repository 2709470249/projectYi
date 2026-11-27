package com.yihanhui.topic.agent;

import com.yihanhui.topic.entity.SysDictItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 选题草稿的词表对齐。只做两件事：
 * 1. 把明确别名对到当前启用词表项（如「痛点开场」→「痛点」，「服装配饰」→「服饰」）；
 * 2. 没有明确对应时留空，交给人工在登记页确认。
 * 不把原文里没有依据的词表项留下来，例如不得把「通勤穿搭」改写成「场景种草」。
 * 也不扩种种子词表。
 */
public final class DictFieldAligner {
    private static final Map<String, Map<String, String>> ALIASES = buildAliases();

    private DictFieldAligner() {
    }

    public enum Kind {
        EMPTY,
        MAPPED,
        UNMAPPED,
        UNGROUNDED
    }

    public record AlignResult(String code, String label, Kind kind, String raw) {
        public static AlignResult empty() {
            return new AlignResult(null, null, Kind.EMPTY, null);
        }

        public String note(String fieldName) {
            if (kind == Kind.UNMAPPED) {
                return "识别的" + fieldName + "「" + shortRaw() + "」不在词表，已留空待确认";
            }
            if (kind == Kind.UNGROUNDED) {
                return "识别的" + fieldName + "「" + shortRaw() + "」与原文对不上，已留空待确认";
            }
            return null;
        }

        private String shortRaw() {
            if (raw == null) {
                return "";
            }
            String cleaned = raw.trim();
            return cleaned.length() <= 20 ? cleaned : cleaned.substring(0, 20);
        }
    }

    public static AlignResult align(String type, String raw, String sourceText, List<SysDictItem> items) {
        if (raw == null || raw.isBlank()) {
            return AlignResult.empty();
        }
        String value = raw.trim();
        SysDictItem item = matchItem(type, value, items);
        if (item == null) {
            return new AlignResult(null, null, Kind.UNMAPPED, value);
        }
        if (!groundedInSource(type, item, sourceText)) {
            return new AlignResult(null, null, Kind.UNGROUNDED, value);
        }
        return new AlignResult(item.getItemCode(), item.getItemLabel(), Kind.MAPPED, value);
    }

    /**
     * 规则降级：只在原文中出现的词表标签或明确别名里取项，长词优先，避免短词误伤。
     */
    public static CodeLabel findInText(String type, String text, List<SysDictItem> items) {
        if (text == null || text.isBlank() || items == null || items.isEmpty()) {
            return CodeLabel.empty();
        }
        String normalizedText = normalizeForMatch(text);
        List<Phrase> phrases = new ArrayList<>();
        for (SysDictItem item : items) {
            if (item == null || item.getItemLabel() == null || item.getItemLabel().isBlank()) {
                continue;
            }
            phrases.add(new Phrase(item.getItemLabel(), item));
        }
        Map<String, String> aliases = ALIASES.getOrDefault(type, Map.of());
        for (Map.Entry<String, String> alias : aliases.entrySet()) {
            SysDictItem item = findByLabelOrCode(items, alias.getValue());
            if (item != null) {
                phrases.add(new Phrase(alias.getKey(), item));
            }
        }
        phrases.sort(Comparator.comparingInt((Phrase p) -> normalizeForMatch(p.phrase()).length()).reversed());
        for (Phrase phrase : phrases) {
            String token = normalizeForMatch(phrase.phrase());
            if (token.length() >= 2 && normalizedText.contains(token)) {
                return new CodeLabel(phrase.item().getItemCode(), phrase.item().getItemLabel());
            }
        }
        return CodeLabel.empty();
    }

    /** 本轮启用的明确别名：别名 → 词表标签。不含「通勤穿搭」等尚未收录的说法。 */
    static Map<String, Map<String, String>> aliases() {
        return ALIASES;
    }

    private static SysDictItem matchItem(String type, String raw, List<SysDictItem> items) {
        if (items == null || items.isEmpty()) {
            return null;
        }
        String canonical = applyAlias(type, raw);
        for (SysDictItem item : items) {
            if (equalsIgnoreCase(item.getItemCode(), raw) || equalsIgnoreCase(item.getItemCode(), canonical)
                    || equalsLabel(item.getItemLabel(), raw) || equalsLabel(item.getItemLabel(), canonical)) {
                return item;
            }
        }
        String normalizedRaw = normalizeForMatch(raw);
        String normalizedCanonical = normalizeForMatch(canonical);
        for (SysDictItem item : items) {
            String normalizedLabel = normalizeForMatch(item.getItemLabel());
            String normalizedCode = normalizeForMatch(item.getItemCode());
            if (normalizedLabel.equals(normalizedRaw) || normalizedLabel.equals(normalizedCanonical)
                    || normalizedCode.equalsIgnoreCase(normalizedRaw)
                    || normalizedCode.equalsIgnoreCase(normalizedCanonical)) {
                return item;
            }
        }
        return null;
    }

    private static boolean groundedInSource(String type, SysDictItem item, String sourceText) {
        if (sourceText == null || sourceText.isBlank()) {
            // 没有原文时无法核验，宁可不采用，避免把模型改写留下来
            return false;
        }
        String normalizedSource = normalizeForMatch(sourceText);
        if (containsToken(normalizedSource, item.getItemLabel())
                || containsToken(normalizedSource, item.getItemCode())) {
            return true;
        }
        Map<String, String> aliases = ALIASES.getOrDefault(type, Map.of());
        String label = item.getItemLabel();
        String code = item.getItemCode();
        for (Map.Entry<String, String> alias : aliases.entrySet()) {
            if (sameTarget(alias.getValue(), label, code)
                    && containsToken(normalizedSource, alias.getKey())) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsToken(String normalizedSource, String phrase) {
        String token = normalizeForMatch(phrase);
        return token.length() >= 2 && normalizedSource.contains(token);
    }

    private static boolean sameTarget(String aliasTarget, String label, String code) {
        if (aliasTarget == null) {
            return false;
        }
        return aliasTarget.equals(label) || aliasTarget.equalsIgnoreCase(code)
                || normalizeForMatch(aliasTarget).equals(normalizeForMatch(label));
    }

    private static String applyAlias(String type, String raw) {
        Map<String, String> aliases = ALIASES.get(type);
        if (aliases == null) {
            return raw;
        }
        String mapped = aliases.get(normalizeForMatch(raw));
        return mapped == null || mapped.isBlank() ? raw : mapped;
    }

    private static SysDictItem findByLabelOrCode(List<SysDictItem> items, String target) {
        for (SysDictItem item : items) {
            if (equalsLabel(item.getItemLabel(), target) || equalsIgnoreCase(item.getItemCode(), target)
                    || normalizeForMatch(item.getItemLabel()).equals(normalizeForMatch(target))) {
                return item;
            }
        }
        return null;
    }

    static String normalizeForMatch(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replaceAll("[\\s\\u3000]", "")
                .replace('–', '-')
                .replace('—', '-')
                .replace('－', '-')
                .replace('~', '-')
                .trim();
        if (cleaned.endsWith("粉丝")) {
            cleaned = cleaned.substring(0, cleaned.length() - 2);
        } else if (cleaned.endsWith("粉")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        return cleaned;
    }

    private static boolean equalsLabel(String label, String raw) {
        return label != null && raw != null && label.equals(raw.trim());
    }

    private static boolean equalsIgnoreCase(String left, String right) {
        return left != null && right != null && left.equalsIgnoreCase(right.trim());
    }

    private static Map<String, Map<String, String>> buildAliases() {
        Map<String, Map<String, String>> all = new LinkedHashMap<>();
        all.put("HOOK", aliasMap(
                "痛点开场", "痛点",
                "痛点钩子", "痛点",
                "痛点切入", "痛点",
                "痛点型开场", "痛点",
                "痛点型", "痛点",
                "利益点开场", "利益点",
                "利益钩子", "利益点",
                "利益点钩子", "利益点",
                "提问开场", "提问",
                "提问钩子", "提问",
                "反差开场", "反差",
                "反差钩子", "反差",
                "悬念开场", "悬念",
                "悬念钩子", "悬念",
                "对比开场", "对比",
                "对比钩子", "对比",
                "对比型开场", "对比"
        ));
        all.put("CATEGORY", aliasMap(
                "服装配饰", "服饰",
                "服装饰品", "服饰",
                "服饰配件", "服饰",
                "服装服饰", "服饰",
                "服装", "服饰",
                "食品", "食品饮料",
                "饮料", "食品饮料",
                "家居", "家居日用",
                "日用品", "家居日用",
                "家居用品", "家居日用",
                "美妆", "美妆个护",
                "护肤", "美妆个护",
                "美妆护肤", "美妆个护",
                "化妆品", "美妆个护",
                "母婴用品", "母婴"
        ));
        all.put("SCENE", aliasMap(
                "使用教程", "教程",
                "教程分享", "教程",
                "产品测评", "测评",
                "测评体验", "测评",
                "开箱视频", "开箱",
                "开箱分享", "开箱",
                "好物清单", "清单",
                "购物清单", "清单",
                "品牌故事", "故事",
                "故事分享", "故事"
        ));
        all.put("PLATFORM", aliasMap(
                "小红书平台", "小红书",
                "小红书笔记", "小红书",
                "抖音平台", "抖音",
                "抖音短视频", "抖音",
                "微信视频号", "视频号",
                "视频号平台", "视频号"
        ));
        return Map.copyOf(all);
    }

    private static Map<String, String> aliasMap(String... pairs) {
        if (pairs.length % 2 != 0) {
            throw new IllegalArgumentException("别名必须成对出现");
        }
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(normalizeForMatch(pairs[i]), pairs[i + 1]);
        }
        return Map.copyOf(map);
    }

    private record Phrase(String phrase, SysDictItem item) {
    }

    public record CodeLabel(String code, String label) {
        public static CodeLabel empty() {
            return new CodeLabel(null, null);
        }
    }
}
