# -*- coding: utf-8 -*-
"""Evaluate sellingPoint extraction for the desk 5-note gold set. Not a formal entry."""
from __future__ import annotations

import importlib
import json
import sys
import time
from pathlib import Path

ROOT = Path("/workspace/07_本地模型字段抽取/tools/auto-trial")
sys.path.insert(0, str(ROOT))

VISIBLE_DIR = Path("/workspace/xhs-collect-bangongzhuo/visible-text")
OUT_DIR = Path("/workspace/07_本地模型字段抽取/tools/auto-trial/selling-iter")

GOLD = {
    "XHS-006": "自习桌以半围合隔断和组团式布局，让备考人一起自习却互不打扰，满足安静又不孤单的学习状态",
    "XHS-007": "白宫“坚毅号”办公桌由退役军舰木料制成，几乎每一位漂亮国总统都曾使用，并见证过许多重大决定",
    "XHS-008": "工位从冷冰冰的样板间改成治愈系布置后幸福感上升，却因东西增多陷入无效收纳，桌面被挤占，正向大家求教",
    "XHS-009": "可定制的带床屏风工位",
    "XHS-010": "工位布置才六成，植物种下后不久翻了盆，已重新布置并改用大花瓶水培",
}

# Auto-check hints only. Final pass/fail is decided in the report after human review.
POINT_CHECKS = {
    "XHS-006": [
        ("半围合隔断", ("半围合隔断", "半围合")),
        ("组团式布局", ("组团式布局", "组团布局", "组团式")),
        ("一起自习却互不打扰", ("互不打扰", "避免干扰", "不被打扰")),
        ("安静又不孤单", ("安静又不孤单", "不孤单", "既安静又不孤单")),
    ],
    "XHS-007": [
        ("白宫坚毅号", ("坚毅号",)),
        ("白宫", ("白宫",)),
        ("退役军舰木料", ("退役",)),
        ("军舰/木料", ("军舰", "橡木", "红木", "木料")),
        ("漂亮国总统使用", ("漂亮国",)),
        ("见证重大决定", ("重要决定", "重大决定", "重要决策", "重大决策")),
    ],
    "XHS-008": [
        ("样板间改成治愈系", ("样板间", "治愈系")),
        ("幸福感上升", ("幸福感", "幸福")),
        ("无效收纳/桌面被挤占", ("无效收纳", "桌面")),
        ("求教", ("求教", "指教", "求推荐", "求大神")),
    ],
    "XHS-009": [
        ("可定制", ("定制", "可定制")),
        ("带床屏风工位", ("带床", "屏风工位")),
    ],
    "XHS-010": [
        ("布置才六成", ("百分之六十", "60%", "六成", "百分之60")),
        ("翻盆", ("翻了", "翻倒", "翻盆")),
        ("重新布置", ("重新布置", "重新整理")),
        ("大花瓶水培", ("水培",)),
    ],
}

AVOID_HINTS = {
    "XHS-006": [],
    "XHS-007": [("文末富人/权利象征", ("权利的象征", "权利象征", "富人喜欢定做", "富人用作")), ("写成美国总统", ("美国总统",))],
    "XHS-008": [],
    "XHS-009": [("标题硬拼", ("员工第二个家", "第二个家")), ("编造功能?", ())],
    "XHS-010": [("温馨提示当主判断", ("温馨提示", "多大的植物种多大的盆")), ("人设写入卖点", ("ENFJ", "处女座"))],
}


def _han_len(text: str) -> int:
    cleaned = "".join(ch for ch in (text or "") if not ch.isspace() and ch not in "，。、；：,.!！?？\"“”‘’…—-—·《》【】()（）[]")
    return len(cleaned)


def _hit(text: str, variants: tuple[str, ...]) -> bool:
    return any(v and v in text for v in variants)


def main() -> None:
    if len(sys.argv) < 2:
        raise SystemExit("usage: run_eval.py <round_id>")
    round_id = sys.argv[1]
    # Reload extract_fields from disk each run
    if "lib.extract_fields" in sys.modules:
        importlib.reload(sys.modules["lib.extract_fields"])
    elif "lib" in sys.modules:
        importlib.reload(sys.modules["lib"])
    from lib.extract_fields import NUM_CTX, extract_fields

    if NUM_CTX != 4096:
        raise SystemExit(f"NUM_CTX must stay 4096, got {NUM_CTX}")

    rows = []
    ids = ["XHS-006", "XHS-007", "XHS-008", "XHS-009", "XHS-010"]
    started = time.strftime("%Y-%m-%d %H:%M:%S")
    print(f"round={round_id} start={started} NUM_CTX={NUM_CTX}", flush=True)
    for note_id in ids:
        path = VISIBLE_DIR / f"{note_id}.md"
        visible = path.read_text(encoding="utf-8")
        t0 = time.time()
        try:
            result = extract_fields(visible, platform="小红书")
            err = None
        except Exception as exc:  # noqa: BLE001
            result = {"ok": False, "error": repr(exc), "parsed": {}, "content": "", "key_facts": []}
            err = repr(exc)
        elapsed = time.time() - t0
        parsed = result.get("parsed") or {}
        sp = parsed.get("sellingPoint") or ""
        gold = GOLD[note_id]
        point_hits = []
        for name, variants in POINT_CHECKS[note_id]:
            point_hits.append({"name": name, "hit": _hit(sp, variants)})
        avoid_hits = []
        for name, variants in AVOID_HINTS[note_id]:
            if variants:
                avoid_hits.append({"name": name, "hit": _hit(sp, variants)})
        # 009 near-verbatim body copy heuristic (body product lines without hashtags)
        if note_id == "XHS-009":
            compact_sp = "".join(sp.split())
            avoid_hits.append({
                "name": "短正文几乎原样拼接",
                "hit": ("屏风工位定制" in compact_sp and "带床屏风工位" in compact_sp and "可定制" not in compact_sp),
            })
        if note_id == "XHS-010":
            avoid_hits.append({
                "name": "提到大花瓶/花瓶水培",
                "hit": ("花瓶" in sp and "水培" in sp) or ("大花瓶" in sp),
            })
        if note_id == "XHS-006":
            avoid_hits.append({"name": "写到一起自习", "hit": "一起自习" in sp or "一起学习" in sp})
        row = {
            "id": note_id,
            "elapsed_sec": round(elapsed, 1),
            "ok": result.get("ok"),
            "error": err,
            "sellingPoint": sp,
            "literal_match": sp == gold,
            "char_count": _han_len(sp),
            "over_80": _han_len(sp) > 80,
            "point_hits": point_hits,
            "points_hit": sum(1 for p in point_hits if p["hit"]),
            "points_total": len(point_hits),
            "avoid_hits": avoid_hits,
            "key_facts": result.get("key_facts") or [],
            "facts_content": result.get("facts_content") or "",
            "title": parsed.get("title") or "",
            "persona": parsed.get("persona") or "",
            "raw_content": result.get("content") or "",
            "eval_count": result.get("eval_count"),
            "total_duration_ns": result.get("total_duration_ns"),
        }
        rows.append(row)
        print(
            f"{note_id} {elapsed:.1f}s points={row['points_hit']}/{row['points_total']} "
            f"len={row['char_count']} sp={sp!r}",
            flush=True,
        )
        print(f"  key_facts={row['key_facts']}", flush=True)

    finished = time.strftime("%Y-%m-%d %H:%M:%S")
    out = {
        "round_id": round_id,
        "started": started,
        "finished": finished,
        "tz": "Asia/Shanghai",
        "model": "qwen3:4b",
        "num_ctx": 4096,
        "rows": rows,
    }
    out_path = OUT_DIR / f"round_{round_id}.json"
    out_path.write_text(json.dumps(out, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"wrote {out_path} finished={finished}", flush=True)


if __name__ == "__main__":
    main()
