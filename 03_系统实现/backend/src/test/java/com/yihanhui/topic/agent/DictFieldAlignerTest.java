package com.yihanhui.topic.agent;

import com.yihanhui.topic.entity.SysDictItem;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DictFieldAlignerTest {

    private static final String SAMPLE = """
            小红书·笔记详情
            冬季加绒卫衣通勤不臃肿
            卖点：加绒保暖却不显臃肿，适合日常通勤穿搭
            平台：小红书
            品类：服装配饰
            粉丝量级：1万-10万粉
            场景：通勤穿搭
            钩子：痛点开场
            发布：2026年11月15日
            点赞1280
            收藏356
            评论 89
            """;

    @Test
    void mapsPainPointOpeningAliasToHook() {
        var result = DictFieldAligner.align("HOOK", "痛点开场", SAMPLE, hookItems());
        assertEquals(DictFieldAligner.Kind.MAPPED, result.kind());
        assertEquals("PAIN_POINT", result.code());
        assertEquals("痛点", result.label());
        assertNull(result.note("钩子类型"));
    }

    @Test
    void mapsApparelAccessoriesAliasToCategory() {
        var result = DictFieldAligner.align("CATEGORY", "服装配饰", SAMPLE, categoryItems());
        assertEquals("APPAREL", result.code());
        assertEquals("服饰", result.label());
    }

    @Test
    void keepsApparelWhenModelAlreadyOutputCanonicalLabel() {
        var result = DictFieldAligner.align("CATEGORY", "服饰", SAMPLE, categoryItems());
        assertEquals("APPAREL", result.code());
        assertEquals("服饰", result.label());
    }

    @Test
    void leavesUnknownSceneEmptyInsteadOfSubstitutingSeedItem() {
        var unmapped = DictFieldAligner.align("SCENE", "通勤穿搭", SAMPLE, sceneItems());
        assertEquals(DictFieldAligner.Kind.UNMAPPED, unmapped.kind());
        assertNull(unmapped.code());
        assertEquals("识别的内容场景「通勤穿搭」不在词表，已留空待确认", unmapped.note("内容场景"));

        var substituted = DictFieldAligner.align("SCENE", "场景种草", SAMPLE, sceneItems());
        assertEquals(DictFieldAligner.Kind.UNGROUNDED, substituted.kind());
        assertNull(substituted.code());
        assertEquals("识别的内容场景「场景种草」与原文对不上，已留空待确认", substituted.note("内容场景"));
    }

    @Test
    void acceptsSceneWhenLabelIsActuallyInSource() {
        String source = "这是一篇场景种草，钩子是痛点开场。";
        var result = DictFieldAligner.align("SCENE", "场景种草", source, sceneItems());
        assertEquals("SCENARIO", result.code());
        assertEquals("场景种草", result.label());
    }

    @Test
    void mapsFollowerTierDespiteDashAndSuffix() {
        var result = DictFieldAligner.align("FOLLOWER_TIER", "1万-10万粉", SAMPLE, tierItems());
        assertEquals("T10K_100K", result.code());
        assertEquals("1万–10万", result.label());
    }

    @Test
    void ruleFallbackMapsAliasesInTextAndDoesNotInventScene() {
        var hook = DictFieldAligner.findInText("HOOK", SAMPLE, hookItems());
        assertEquals("PAIN_POINT", hook.code());
        var category = DictFieldAligner.findInText("CATEGORY", SAMPLE, categoryItems());
        assertEquals("APPAREL", category.code());
        var scene = DictFieldAligner.findInText("SCENE", SAMPLE, sceneItems());
        assertNull(scene.code());
    }

    @Test
    void doesNotAddCommuteOutfitToSceneVocabulary() {
        var aliases = DictFieldAligner.aliases().getOrDefault("SCENE", java.util.Map.of());
        assertNull(aliases.get(DictFieldAligner.normalizeForMatch("通勤穿搭")));
    }

    private List<SysDictItem> hookItems() {
        return List.of(
                item("QUESTION", "提问"),
                item("CONTRAST", "反差"),
                item("PAIN_POINT", "痛点"),
                item("BENEFIT", "利益点"),
                item("SUSPENSE", "悬念"),
                item("COMPARISON", "对比"),
                item("OTHER", "其他")
        );
    }

    private List<SysDictItem> categoryItems() {
        return List.of(
                item("APPAREL", "服饰"),
                item("FOOD", "食品饮料"),
                item("HOME", "家居日用"),
                item("BEAUTY", "美妆个护"),
                item("BABY", "母婴")
        );
    }

    private List<SysDictItem> sceneItems() {
        return List.of(
                item("REVIEW", "测评"),
                item("TUTORIAL", "教程"),
                item("SCENARIO", "场景种草"),
                item("STORY", "故事"),
                item("UNBOXING", "开箱"),
                item("LIST", "清单"),
                item("OTHER", "其他")
        );
    }

    private List<SysDictItem> tierItems() {
        return List.of(
                item("LT1K", "1千以下"),
                item("T1K_10K", "1千–1万"),
                item("T10K_100K", "1万–10万"),
                item("GT100K", "10万以上")
        );
    }

    private SysDictItem item(String code, String label) {
        SysDictItem item = new SysDictItem();
        item.setItemCode(code);
        item.setItemLabel(label);
        item.setEnabled(1);
        return item;
    }
}
