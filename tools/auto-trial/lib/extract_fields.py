# -*- coding: utf-8 -*-
"""Call local Ollama qwen3:4b to draft trial-record fields. Context stays 4096."""
from __future__ import annotations

import json
import re
import urllib.error
import urllib.request
from typing import Any

OLLAMA_URL = "http://127.0.0.1:11434/api/chat"
MODEL = "qwen3:4b"
NUM_CTX = 4096

SYSTEM_PROMPT = """你是公开笔记试录的登记助手。用户会给你一段当时页面或公开搜索结果上可见的原文，请抽取成试录草稿字段。
只输出一个 JSON 对象，不要解释、不要 Markdown 代码块。
字段与规则：
- title：标题或封面主文案。必须从可见原文中抄录短标题，不要改写、不要补全看不见的内容。没有可见标题填 ""。
- sellingPoint：核心卖点，不超过 80 字，必须能在原文中找到依据；没有填 ""。
- persona：人设（如学生、宝妈、成分党），原文没有依据填 ""。
- category：品类，据实用原文用词或一个简短判断；无法判断填 ""。不要编造。
- scene：内容场景，据实填写（如测评、教程、探店、清单等）；无法判断填 ""。
  原文是「通勤穿搭」且没有更合适依据时不要改写成「场景种草」，填 ""。
- hook：钩子类型，据实填写。明确同义：痛点开场/痛点钩子/痛点切入 → 痛点。无法判断填 ""。
- publishDateText：原文里出现的发布日期原样抄出（如 2026-03-15、3月15日）。没有就填 ""。不要估计，不要用活动日期冒充发布日期。
- likeCount、collectCount、commentCount：仅当原文明确写出对应数字时填数字字符串。看不见填 ""。绝对不要填 0 来充数，不要把未展示写成 0。
- followerCount：仅当原文明确写出粉丝量时填写数字字符串，否则 ""。
- accountLabel：仅当原文明确写出账号名时抄录，否则 ""。不要猜测。
所有无法判断的字段一律输出空字符串，绝对不要猜测或编造互动数、粉丝数或日期。
"""


def extract_fields(visible_text: str, platform: str = "") -> dict[str, Any]:
    user_prompt = "平台：" + (platform or "未标明") + "\n可见原文：\n" + (visible_text or "")[:3000]
    payload = {
        "model": MODEL,
        "stream": False,
        "format": "json",
        "think": False,
        "options": {"temperature": 0, "num_predict": 450, "num_ctx": NUM_CTX},
        "messages": [
            {"role": "system", "content": SYSTEM_PROMPT},
            {"role": "user", "content": user_prompt},
        ],
    }
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(
        OLLAMA_URL,
        data=body,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=180) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            http_status = resp.status
    except urllib.error.HTTPError as exc:
        # Older Ollama may reject "think"; retry once without it.
        if exc.code == 400 and "think" in payload:
            payload.pop("think", None)
            body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
            req = urllib.request.Request(
                OLLAMA_URL,
                data=body,
                headers={"Content-Type": "application/json"},
                method="POST",
            )
            with urllib.request.urlopen(req, timeout=180) as resp:
                raw = resp.read().decode("utf-8", errors="replace")
                http_status = resp.status
        else:
            raise
    envelope = json.loads(raw)
    content = envelope.get("message", {}).get("content") or ""
    parsed = _parse_json_object(content)
    return {
        "ok": bool(parsed),
        "model": MODEL,
        "http_status": http_status,
        "content": content,
        "parsed": parsed,
        "eval_count": envelope.get("eval_count"),
        "prompt_eval_count": envelope.get("prompt_eval_count"),
        "total_duration_ns": envelope.get("total_duration"),
    }


def _parse_json_object(content: str) -> dict[str, Any]:
    text = (content or "").strip()
    text = re.sub(r"<think>[\s\S]*?</think>", "", text).strip()
    if text.startswith("```"):
        text = re.sub(r"^```(?:json)?", "", text).strip()
        text = re.sub(r"```$", "", text).strip()
    try:
        data = json.loads(text)
        return data if isinstance(data, dict) else {}
    except json.JSONDecodeError:
        m = re.search(r"\{[\s\S]*\}", text)
        if not m:
            return {}
        try:
            data = json.loads(m.group(0))
            return data if isinstance(data, dict) else {}
        except json.JSONDecodeError:
            return {}
