# -*- coding: utf-8 -*-
"""Fetch a public page with a normal HTTP GET and extract visible text.

This module does not call unofficial APIs, forge signatures or device
parameters, reuse other people's cookies, or try to bypass a login wall,
captcha, or anti-bot interstitial. If the page is blocked, it records the
status and returns whatever visible text (if any) was in the response.
"""
from __future__ import annotations

import re
import ssl
from html import unescape
from typing import Any
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

USER_AGENT = (
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
)
TIMEOUT = 25

LOGIN_HINTS = ("redirectPath", "/login", "请先登录", "先登录")
CAPTCHA_HINTS = ("验证码", "captcha", "recaptcha", "verifyMsg")
XHS_BLOCK_HINTS = ("error_code=300031", "当前笔记暂时无法浏览", "你访问的页面不见了")


def fetch_public_url(url: str) -> dict[str, Any]:
    result: dict[str, Any] = {
        "ok": False,
        "url": url,
        "final_url": "",
        "http_status": None,
        "blocked": False,
        "block_reason": "",
        "title": "",
        "description": "",
        "visible_text": "",
        "error": "",
        "redirects_to_login": False,
        "bytes": 0,
    }
    try:
        req = Request(url, headers={"User-Agent": USER_AGENT, "Accept-Language": "zh-CN,zh;q=0.9,en;q=0.8"})
        ctx = ssl.create_default_context()
        with urlopen(req, timeout=TIMEOUT, context=ctx) as resp:
            raw = resp.read()
            result["http_status"] = getattr(resp, "status", None) or resp.getcode()
            result["final_url"] = resp.geturl()
            result["bytes"] = len(raw)
            content_type = (resp.headers.get("Content-Type") or "").lower()
    except HTTPError as exc:
        raw = exc.read() if exc.fp else b""
        result["http_status"] = exc.code
        result["final_url"] = exc.geturl() if hasattr(exc, "geturl") else url
        result["bytes"] = len(raw)
        result["error"] = f"HTTPError {exc.code}: {exc.reason}"
        content_type = (exc.headers.get("Content-Type") if exc.headers else "") or ""
        content_type = content_type.lower()
    except URLError as exc:
        result["error"] = f"URLError: {exc.reason}"
        return result
    except Exception as exc:  # noqa: BLE001
        result["error"] = f"{type(exc).__name__}: {exc}"
        return result

    html = raw.decode("utf-8", errors="replace") if raw else ""
    final = result["final_url"] or ""
    blocked, reason = _detect_block(html, final, result.get("http_status"))
    result["blocked"] = blocked
    result["block_reason"] = reason
    result["redirects_to_login"] = "login" in final.lower() or any(h in (final + html) for h in LOGIN_HINTS)

    result["title"] = _meta_or_title(html, "og:title") or _html_title(html)
    result["description"] = _meta_or_title(html, "og:description") or _meta_or_title(html, "description")
    result["visible_text"] = _visible_text(html)

    # Treat an empty JS shell (no title, no visible copy) as a block.
    if not blocked and not result["title"] and not result["description"] and not result["visible_text"].strip():
        result["blocked"] = True
        result["block_reason"] = "页面无可见文案（多为脚本壳或反爬拦截）"
        if result["http_status"] is None:
            pass
    result["ok"] = (not result["blocked"]) and bool(
        result["title"] or result["description"] or result["visible_text"].strip()
    )
    return result


def _detect_block(html: str, final_url: str, status: int | None) -> tuple[bool, str]:
    blob = (final_url or "") + "\n" + (html or "")
    if status in (401, 403, 429):
        return True, f"HTTP {status}"
    for hint in XHS_BLOCK_HINTS:
        if hint in blob:
            return True, "小红书拦截：当前笔记暂时无法浏览（error_code=300031 或 404 占位页）"
    if "/login" in (final_url or "").lower():
        return True, "重定向到登录页"
    for hint in CAPTCHA_HINTS:
        if hint.lower() in blob.lower() and ("verify" in blob.lower() or "验证码" in blob or "captcha" in blob.lower()):
            # Only flag when it looks like a challenge, not a random word.
            if "captcha" in blob.lower() or "验证码" in blob or "verifyMsg" in blob:
                return True, "验证码或安全验证页"
    return False, ""


def _html_title(html: str) -> str:
    m = re.search(r"<title[^>]*>(.*?)</title>", html or "", flags=re.I | re.S)
    if not m:
        return ""
    return _clean(m.group(1))


def _meta_or_title(html: str, name: str) -> str:
    patterns = [
        rf'<meta[^>]+(?:property|name)=["\']{re.escape(name)}["\'][^>]+content=["\'](.*?)["\']',
        rf'<meta[^>]+content=["\'](.*?)["\'][^>]+(?:property|name)=["\']{re.escape(name)}["\']',
    ]
    for pat in patterns:
        m = re.search(pat, html or "", flags=re.I | re.S)
        if m:
            return _clean(m.group(1))
    return ""


def _visible_text(html: str) -> str:
    text = re.sub(r"<script[\s\S]*?</script>", " ", html or "", flags=re.I)
    text = re.sub(r"<style[\s\S]*?</style>", " ", text, flags=re.I)
    text = re.sub(r"<noscript[\s\S]*?</noscript>", " ", text, flags=re.I)
    text = re.sub(r"<[^>]+>", " ", text)
    text = _clean(text)
    # Drop obvious chrome if the page was mostly a shell.
    if len(text) < 40:
        return text
    return text[:8000]


def _clean(value: str) -> str:
    value = unescape(value or "")
    value = value.replace("\xa0", " ")
    value = re.sub(r"\s+", " ", value).strip()
    return value
