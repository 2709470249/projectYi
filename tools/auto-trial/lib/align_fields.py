# -*- coding: utf-8 -*-
"""Lightweight port of DictFieldAligner for trial-table remarks.

Trial rows may keep the wording actually seen. Alignment is recorded in
notes only: known aliases map (痛点开场→痛点, 服装配饰→服饰); anything
outside the list, including 通勤穿搭, is left blank and not rewritten to
another list item such as 场景种草.
"""
from __future__ import annotations

from dataclasses import dataclass

ALIASES = {
    "HOOK": {
        "痛点开场": "痛点",
        "痛点钩子": "痛点",
        "痛点切入": "痛点",
        "痛点型开场": "痛点",
        "痛点型": "痛点",
    },
    "CATEGORY": {
        "服装配饰": "服饰",
        "服装饰品": "服饰",
        "服饰配件": "服饰",
        "服装服饰": "服饰",
        "服装": "服饰",
    },
}

LABELS = {
    "PLATFORM": ["小红书", "抖音", "视频号"],
    "CATEGORY": ["服饰", "食品饮料", "家居日用", "美妆个护", "母婴"],
    "SCENE": ["测评", "教程", "场景种草", "故事", "开箱", "清单", "其他"],
    "HOOK": ["提问", "反差", "痛点", "利益点", "悬念", "对比", "其他"],
}


@dataclass
class AlignResult:
    label: str | None
    kind: str  # empty / mapped / unmapped
    raw: str | None

    def note(self, field_name: str) -> str | None:
        if self.kind == "unmapped" and self.raw:
            shown = self.raw if len(self.raw) <= 20 else self.raw[:20]
            return f"识别的{field_name}「{shown}」不在词表，试录表保留原文，系统词表对齐已留空"
        if self.kind == "mapped" and self.raw and self.label and self.raw != self.label:
            return f"识别的{field_name}「{self.raw}」已对齐为「{self.label}」"
        return None


def normalize(text: str) -> str:
    return (text or "").replace(" ", "").replace("　", "").strip().lower()


def align(kind: str, raw: str | None) -> AlignResult:
    if not raw or not str(raw).strip():
        return AlignResult(None, "empty", None)
    value = str(raw).strip()
    labels = LABELS.get(kind, [])
    aliases = ALIASES.get(kind, {})
    canonical = aliases.get(value, value)
    for label in labels:
        if normalize(label) == normalize(value) or normalize(label) == normalize(canonical):
            return AlignResult(label, "mapped", value)
    # alias keys that already equal a label after mapping
    if canonical != value:
        for label in labels:
            if normalize(label) == normalize(canonical):
                return AlignResult(label, "mapped", value)
    return AlignResult(None, "unmapped", value)


def follower_tier_from_count(raw) -> str:
    """Trial-table tiers: 小于1千、1千至1万、1万至10万. Unknown -> ''."""
    if raw in (None, "", "未见", "未展示"):
        return ""
    try:
        n = int(str(raw).replace(",", "").replace("，", "").strip())
    except ValueError:
        return ""
    if n < 0:
        return ""
    if n < 1000:
        return "小于1千"
    if n < 10000:
        return "1千至1万"
    if n < 100000:
        return "1万至10万"
    return ""  # 10万及以上不套这三档，留给备注
