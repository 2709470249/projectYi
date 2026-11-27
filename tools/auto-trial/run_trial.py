#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""自动试录工作流入口。

输入可以是公开笔记 URL、已保存截图或可见文本；输出试录草稿行，
并可写入待审核登记表与对照表。官方页面打不开时，不绕过登录墙或反爬，
只使用已经拿到的可见文案（包括公开搜索结果摘录），看不见的字段留空
或填「未见」「未展示」。
"""
from __future__ import annotations

import argparse
import json
import sys
from collections import defaultdict
from datetime import date, datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT))

from lib.align_fields import align, follower_tier_from_count  # noqa: E402
from lib.extract_fields import extract_fields  # noqa: E402
from lib.fetch_public import fetch_public_url  # noqa: E402
from lib.ocr_input import ocr_image  # noqa: E402
from lib.write_workbook import (  # noqa: E402
    PREFIX_BY_PLATFORM,
    parse_date,
    save_correspondence,
    save_register,
)

RAW_DIR = ROOT / "raw"
LOG_DIR = ROOT / "logs"
OUT_DIR = ROOT / "out"


def load_items(path: Path) -> dict:
    data = json.loads(path.read_text(encoding="utf-8"))
    if isinstance(data, list):
        return {"items": data, "header": {}}
    return data


def merge_visible(parts: list[str]) -> str:
    chunks = []
    seen = set()
    for part in parts:
        text = (part or "").strip()
        if not text or text in seen:
            continue
        seen.add(text)
        chunks.append(text)
    return "\n\n".join(chunks)


def collect_source(item: dict, log: dict) -> str:
    parts: list[str] = []
    url = (item.get("url") or "").strip()
    if url and not item.get("skip_fetch"):
        fetched = fetch_public_url(url)
        log["fetch"] = fetched
        if fetched.get("ok"):
            for key in ("title", "description", "visible_text"):
                if fetched.get(key):
                    parts.append(str(fetched[key]))
        else:
            log["fetch_failed"] = {
                "http_status": fetched.get("http_status"),
                "final_url": fetched.get("final_url"),
                "block_reason": fetched.get("block_reason") or fetched.get("error"),
                "bytes": fetched.get("bytes"),
            }
    screenshot = item.get("screenshot") or item.get("image")
    if screenshot:
        ocr = ocr_image(screenshot)
        log["ocr"] = {k: ocr.get(k) for k in ("ok", "error", "charCount", "lineCount", "engine") if k in ocr or k == "error"}
        if ocr.get("ok") and ocr.get("text"):
            parts.append(ocr["text"])
            log["ocr_text"] = ocr["text"]
        else:
            log["ocr_failed"] = ocr.get("error") or "OCR 未得到文字"
    provided = item.get("visible_text") or item.get("search_snippet") or ""
    if provided.strip():
        parts.append(provided.strip())
        log["provided_source"] = item.get("visible_text_source") or "input.visible_text"
    merged = merge_visible(parts)
    log["merged_visible_chars"] = len(merged)
    return merged


def model_draft(visible: str, platform: str, log: dict) -> dict:
    result = extract_fields(visible, platform)
    log["model"] = {
        "ok": result.get("ok"),
        "model": result.get("model"),
        "http_status": result.get("http_status"),
        "eval_count": result.get("eval_count"),
        "prompt_eval_count": result.get("prompt_eval_count"),
        "total_duration_ns": result.get("total_duration_ns"),
        "content": result.get("content"),
    }
    return result.get("parsed") or {}


def prefer_title(item: dict, parsed: dict, visible: str) -> str:
    for candidate in (
        item.get("visible_title"),
        parsed.get("title"),
    ):
        text = (candidate or "").strip()
        if text:
            return text[:200]
    # fall back to first non-empty line of visible text
    for line in (visible or "").splitlines():
        line = line.strip()
        if line and not line.startswith("来源") and not line.startswith("发布时间"):
            return line[:200]
    return ""


def visible_or_model(item_key: str, parsed_key: str, item: dict, parsed: dict):
    """Prefer a value already observed in the input; otherwise take the model draft."""
    observed = item.get(item_key)
    if observed not in (None, ""):
        return observed, "可见原文"
    value = parsed.get(parsed_key)
    if value not in (None, ""):
        return value, "模型草稿"
    return "", ""


def build_remark(item: dict, log: dict, field_sources: dict, align_notes: list[str], parsed: dict) -> str:
    bits = ["待审核", "自动草稿"]
    src = item.get("visible_text_source") or "可见文本"
    bits.append(f"可见文案来源：{src}")
    fetch = log.get("fetch") or {}
    if log.get("fetch_failed"):
        reason = log["fetch_failed"].get("block_reason") or "官方页面未取到可见文案"
        status = log["fetch_failed"].get("http_status")
        bits.append(f"官方页面获取失败（HTTP {status}，{reason}），未绕过拦截")
    elif fetch.get("ok"):
        bits.append("官方页面取到可见文案")
    if log.get("ocr_failed"):
        bits.append("截图 OCR 失败：" + str(log["ocr_failed"]))
    elif log.get("ocr"):
        bits.append("已使用截图 OCR")
    drafted = [name for name, src in field_sources.items() if src == "模型草稿"]
    observed = [name for name, src in field_sources.items() if src == "可见原文"]
    if observed:
        bits.append("据可见原文抄录：" + "、".join(observed))
    if drafted:
        bits.append("模型草稿字段：" + "、".join(drafted))
    empty = [name for name, src in field_sources.items() if not src]
    if empty:
        bits.append("留空或未见/未展示：" + "、".join(empty))
    bits.extend(align_notes)
    extra = item.get("extra_remark")
    if extra:
        bits.append(extra)
    return "；".join(bits)


def assign_ids(records: list[dict]) -> None:
    counters = defaultdict(int)
    for rec in records:
        prefix = PREFIX_BY_PLATFORM[rec["platform"]]
        counters[prefix] += 1
        rec["id"] = f"{prefix}-{counters[prefix]:03d}"


def assign_aliases(records: list[dict]) -> None:
    """One internal code per distinct account key; max 2 notes already enforced earlier."""
    mapping: dict[str, str] = {}
    n = 0
    for rec in records:
        key = rec.get("account_key") or rec["id"]
        if key not in mapping:
            n += 1
            mapping[key] = f"A{n:02d}"
        rec["alias"] = mapping[key]


def enforce_account_limit(items: list[dict]) -> list[dict]:
    counts: dict[str, int] = defaultdict(int)
    kept = []
    for item in items:
        key = item.get("account_key") or item.get("url") or json.dumps(item, ensure_ascii=False)
        if counts[key] >= 2:
            item["_skipped"] = "同一账号已达 2 条上限，本条未写入"
            kept.append(item)  # keep in log, filter later
            continue
        counts[key] += 1
        kept.append(item)
    return kept


def to_record(item: dict, parsed: dict, visible: str, log: dict, collect_day: date) -> dict:
    field_sources: dict[str, str] = {}

    title, src = prefer_title(item, parsed, visible), ""
    if item.get("visible_title"):
        src = "可见原文"
    elif parsed.get("title"):
        src = "模型草稿"
    else:
        src = "可见原文" if title else ""
    title = prefer_title(item, parsed, visible)
    field_sources["标题或封面主文案"] = src if title else ""

    publish_raw, pub_src = visible_or_model("publish_date_text", "publishDateText", item, parsed)
    publish = parse_date(publish_raw) if publish_raw else "未见"
    if publish is None or publish == "":
        publish = "未见"
        pub_src = ""
    field_sources["笔记发布日期"] = pub_src if publish != "未见" else ""

    likes, like_src = visible_or_model("likes", "likeCount", item, parsed)
    collects, col_src = visible_or_model("collects", "collectCount", item, parsed)
    comments, com_src = visible_or_model("comments", "commentCount", item, parsed)
    followers, fan_src = visible_or_model("followers", "followerCount", item, parsed)
    field_sources["点赞"] = like_src
    field_sources["收藏"] = col_src
    field_sources["评论"] = com_src
    field_sources["粉丝量"] = fan_src

    category, cat_src = visible_or_model("category", "category", item, parsed)
    scene, scene_src = visible_or_model("scene", "scene", item, parsed)
    hook, hook_src = visible_or_model("hook", "hook", item, parsed)
    persona, persona_src = visible_or_model("persona", "persona", item, parsed)
    selling, sell_src = visible_or_model("selling_point", "sellingPoint", item, parsed)
    field_sources["品类"] = cat_src
    field_sources["内容场景"] = scene_src
    field_sources["人设"] = persona_src
    field_sources["钩子类型"] = hook_src
    field_sources["核心卖点"] = sell_src

    account_label = item.get("account_label") or parsed.get("accountLabel") or ""
    if item.get("account_label"):
        # only for correspondence table
        pass

    align_notes = []
    for kind, raw, name in (
        ("CATEGORY", category, "品类"),
        ("SCENE", scene, "内容场景"),
        ("HOOK", hook, "钩子类型"),
    ):
        result = align(kind, raw)
        note = result.note(name)
        if note:
            align_notes.append(note)

    if followers not in (None, "", "未见") and str(followers).replace(",", "").isdigit():
        n = int(str(followers).replace(",", ""))
        if n >= 100000:
            align_notes.append("可见粉丝量已达10万及以上，按规则本应不收录，本条仍标待审核供人工决定")
    tier = follower_tier_from_count(followers) if fan_src else ""

    rec = {
        "platform": item["platform"],
        "collect_date": collect_day,
        "publish_date": publish if publish != "" else "未见",
        "alias": "",
        "followers": followers if fan_src else "未见",
        "follower_tier": tier,
        "category": category,
        "scene": scene,
        "persona": persona,
        "hook": hook,
        "selling_point": selling,
        "title": title,
        "likes": likes if like_src else "未展示",
        "collects": collects if col_src else "未展示",
        "comments": comments if com_src else "未展示",
        "account_label": account_label or "未见",
        "account_key": item.get("account_key") or (account_label.strip() if account_label else item.get("url") or title),
        "url": item.get("url") or "",
        "field_sources": field_sources,
        "parsed": parsed,
        "visible": visible,
    }
    rec["remark"] = build_remark(item, log, field_sources, align_notes, parsed)
    rec["corr_remark"] = "待审核；自动草稿；账号名与链接仅写入对照表"
    return rec


def main() -> int:
    parser = argparse.ArgumentParser(description="公开笔记自动试录工作流")
    parser.add_argument("--input", required=True, help="JSON 输入（items 列表）")
    parser.add_argument("--register", default="", help="待审核登记表 xlsx 路径（工作副本）")
    parser.add_argument("--correspondence", default="", help="待审核对照表 xlsx 路径（工作副本）")
    parser.add_argument("--skip-fetch", action="store_true", help="不再请求 URL，只使用已提供的可见文本或截图")
    parser.add_argument("--out", default=str(OUT_DIR / "drafts.json"))
    args = parser.parse_args()

    RAW_DIR.mkdir(parents=True, exist_ok=True)
    LOG_DIR.mkdir(parents=True, exist_ok=True)
    OUT_DIR.mkdir(parents=True, exist_ok=True)

    payload = load_items(Path(args.input))
    header_in = payload.get("header") or {}
    collect_day = parse_date(header_in.get("collect_day") or date.today())
    if not isinstance(collect_day, date):
        collect_day = date.today()
    sample_start = parse_date(header_in.get("sample_start") or collect_day)
    sample_end = parse_date(header_in.get("sample_end") or collect_day)
    filler = header_in.get("filler") or "易汉辉"

    items = payload.get("items") or []
    run_log = {
        "started_at": datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
        "timezone": "Asia/Shanghai",
        "input": str(Path(args.input).resolve()),
        "items": [],
        "success": [],
        "failed": [],
    }

    records = []
    for index, item in enumerate(items, start=1):
        entry_log: dict = {"index": index, "platform": item.get("platform"), "url": item.get("url")}
        if args.skip_fetch:
            item = dict(item)
            item["skip_fetch"] = True
        if item.get("_skipped"):
            entry_log["skipped"] = item["_skipped"]
            run_log["items"].append(entry_log)
            continue
        try:
            visible = collect_source(item, entry_log)
            raw_path = RAW_DIR / f"item_{index:02d}_visible.txt"
            raw_path.write_text(visible or "（无可见文案）", encoding="utf-8")
            entry_log["raw_path"] = str(raw_path)
            if not visible.strip():
                entry_log["error"] = "没有可用的可见文案，未编造字段"
                run_log["failed"].append(entry_log)
                run_log["items"].append(entry_log)
                continue
            parsed = model_draft(visible, item.get("platform") or "", entry_log)
            rec = to_record(item, parsed, visible, entry_log, collect_day)
            records.append(rec)
            entry_log["draft_id_pending"] = True
            entry_log["title"] = rec["title"]
            run_log["success"].append({"index": index, "title": rec["title"], "platform": rec["platform"]})
        except Exception as exc:  # noqa: BLE001
            entry_log["error"] = f"{type(exc).__name__}: {exc}"
            run_log["failed"].append(entry_log)
        run_log["items"].append(entry_log)

    # Drop skipped-by-account-limit after source collection; enforce now on records.
    limited = []
    counts: dict[str, int] = defaultdict(int)
    for rec in records:
        key = rec.get("account_key") or rec["url"]
        if counts[key] >= 2:
            rec["skipped"] = "同一账号已达 2 条上限"
            continue
        counts[key] += 1
        limited.append(rec)
    records = limited
    assign_ids(records)
    assign_aliases(records)

    out_path = Path(args.out)
    out_payload = {
        "header": {
            "sample_start": str(sample_start),
            "sample_end": str(sample_end),
            "collect_day": str(collect_day),
            "filler": filler,
            "status": "待审核",
        },
        "records": records,
        "failed_count": len(run_log["failed"]),
        "success_count": len(records),
    }
    out_path.write_text(json.dumps(out_payload, ensure_ascii=False, indent=2, default=str), encoding="utf-8")

    if records and args.register:
        save_register(
            args.register,
            records,
            {
                "sample_start": sample_start,
                "sample_end": sample_end,
                "collect_day": collect_day,
                "filler": filler,
            },
        )
    if records and args.correspondence:
        save_correspondence(args.correspondence, records)

    run_log["finished_at"] = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
    run_log["out"] = str(out_path)
    run_log["register"] = args.register
    run_log["correspondence"] = args.correspondence
    run_log["assigned"] = [{"id": r["id"], "platform": r["platform"], "title": r["title"]} for r in records]
    log_path = LOG_DIR / f"run_{collect_day.isoformat()}.json"
    log_path.write_text(json.dumps(run_log, ensure_ascii=False, indent=2, default=str), encoding="utf-8")
    print(json.dumps({"ok": True, "written": len(records), "failed": len(run_log["failed"]), "log": str(log_path), "out": str(out_path)}, ensure_ascii=False, indent=2))
    return 0 if records else 1


if __name__ == "__main__":
    raise SystemExit(main())
