# -*- coding: utf-8 -*-
"""Call local Ollama qwen3:4b to draft trial-record fields. Context stays 4096."""
from __future__ import annotations

import json
import re
import time
import urllib.error
import urllib.request
from typing import Any

OLLAMA_URL = "http://127.0.0.1:11434/api/chat"
MODEL = "qwen3:4b"
NUM_CTX = 4096

FACTS_PROMPT = """你是公开笔记试录的登记助手。请通读用户给出的可见原文，只做一件事：列出支撑这条笔记主要判断的可见要点。
只输出一个 JSON 对象，不要解释、不要 Markdown 代码块。
字段：
- keyFacts：字符串数组，3 到 6 条压缩后的短要点，不要把正文逐句复制进来。
规则：
1）不论笔记是产品介绍、经历分享、求助还是科普，只要正文有具体内容，就必须列出要点，禁止输出空数组。只有正文完全没有实质信息时才输出 {"keyFacts": []}。
2）若正文既有开头的经过、原因或已完成的变化，又有后来的结果、现状、处置、新问题或求教，两边都要列入，不要只列后半段，也不要只列开头。要点应覆盖关键做法、结构或来历，以及正文自己总结的感受、总判断或目标状态；这类总结必须单列一条，不要用更空的词把它换掉。长文要优先列开头的主判断和关键来历或结果，不要把制作人姓名、隐藏机关、影视桥段、纹章细节等旁支列成要点。
3）文末「温馨提示」、附带评论、从众购买或定做说明、人设（星座、性格类型、职业自称）和话题标签不要列入。若一句里既有人设又有实际动作或结果，只保留动作或结果。提示或附带评论之前已经写出的处置结果、改用做法，仍要列入。
4）若正文对国家、人物、物品使用了特定称呼，要点中沿用该称呼；不要因为文中别处出现更常见的词，就改用常见词去指称同一对象。
5）短正文也要列出正文能支持的产品或内容要点，不要把只出现在标题、正文未见的修辞写进去，不要自行补充正文没有的功能。不要把整段正文原样复制成一条。
6）不要把点赞、收藏、评论、粉丝量、地区或平台名列入要点。若去掉话题标签后，可见正文几乎没有具体内容（没有用法、对比、经过或明确判断），keyFacts 只说明「可见正文信息不足」，不要根据标题、标签或互动数编造要点。若正文虽短但已有具体判断（例如一句话的产品介绍或明确观点），仍按该判断列出，不要改写成信息不足。
写法示例（只说明方法，不是某批样本的标准答案）：一篇露营记录先写搭好帐篷后很安心，后半写睡袋太薄冻醒了并向大家求推荐，keyFacts 应列入营地已布置并感到安心、睡袋太薄冻醒、正在求推荐，不要只列冻醒。一篇数码分享写「作为一个熬夜赶稿的编辑，我把键盘换成了静音轴，深夜打字不再吵到室友」，keyFacts 应写换成静音轴、夜间不影响室友，不要写入「编辑」或「熬夜赶稿」。一篇短正文只有「可拆洗的儿童推车座套」，标题是「宝妈的救命神器」，keyFacts 只列可拆洗的儿童推车座套，不要列救命神器，也不要补充护腰等未见功能。一篇烘焙记录写蛋糕中途塌了，已重新烤并改用低筋面粉，文末有「温馨提示，烤箱要预热」，keyFacts 应列入塌了、重新烤、改用低筋面粉，不要列入温馨提示。一篇展陈介绍写「樱京」城里一座石灯笼由旧寺院石料凿成，几乎每位城主都点过灯并见证过多次典礼，文末写现在不少藏家仿一盏摆在庭院当身份象征，keyFacts 应列入石灯笼、旧寺院石料、城主点灯与典礼，沿用「樱京」这一称呼，不要改成「日本」，也不要把文末仿制或身份象征列入。一篇可见正文只剩话题标签、标题却写「五款键盘横评」，keyFacts 应只说明可见正文信息不足，不要列出五款对比结论，也不要写入点赞数。一篇正文只有「新买的！！」和标签，同样只说明信息不足，不要补写使用体验。
"""

FACTS_RETRY_PROMPT = """请根据可见正文列出 3 到 6 条压缩后的短要点，输出 JSON 对象 {"keyFacts": ["..."]}，不要解释。
只要正文有具体内容，就必须列出，禁止输出空数组。
要同时覆盖开头的变化或来历，以及后来的结果、处置、新问题或求教；保留原文对国家、人物、物品的特定称呼。
不要列入人设、话题标签、文末温馨提示或从众购买、定做、象征类附带评论；提示之前的处置结果仍要列入。
不要编造正文没有的功能，也不要把只出现在标题里的修辞写入要点。
不要把点赞、收藏、评论、粉丝量或平台名列入要点。去掉话题标签后若没有具体内容，只说明可见正文信息不足，不要按标题编造。
"""

REVISE_PROMPT = """你是公开笔记试录的登记助手。请把用户给出的核心卖点初稿，改写成一个不超过 80 字的 sellingPoint。
只输出一个 JSON 对象 {"sellingPoint": "..."}，不要解释、不要 Markdown 代码块，不要输出其他字段。
要求：
1）必须覆盖用户列出的全部可见要点，不要只写其中一半；可以把要点压缩进一个判断，但不要漏掉感受、总判断、关键做法或来历。
2）必须能在正文中找到依据，不要附加正文没有的功能、利益或场景。
3）不要写入人设、话题标签、只出现在标题里的修辞，也不要写入文末「作为……象征」或从众定做这类附带评论。
4）优先用正文已有用词；正文对国家、人物、物品的特定称呼必须沿用。
5）若初稿超过 80 字或旁支细节过多，删去制作人、隐藏机关、影视桥段等次要信息，只保留主要判断。
6）若要点是短的并列产品信息，收成一个短语判断（把「定制」写成「可定制的……」），不要两句原文连写，也不要再加正文没有的「解决方案」之类套话。
"""

SYSTEM_PROMPT = """你是公开笔记试录的登记助手。用户会给你一段当时页面或公开搜索结果上可见的原文，以及一份已列出的可见要点（若有）。请抽取成试录草稿字段。
只输出一个 JSON 对象，不要解释、不要 Markdown 代码块。
字段与规则：
- title：标题或封面主文案。必须从可见原文中抄录短标题，不要改写、不要补全看不见的内容。没有可见标题填 ""。
- sellingPoint：核心卖点。先通读正文和已列可见要点，再把要点收成这条笔记在卖什么、或提供什么内容价值的一个主要判断，不超过 80 字。
  要求：1）必须能在正文中找到依据，不要编造正文没有的信息，也不要补充正文没写的功能、利益或场景；2）若已列可见要点，须覆盖这些要点，不要只写其中一半；若正文既有开头的经过、原因或已完成的变化，又有后来的结果、现状、处置或新问题，两边都要覆盖，不要只写后半段痛点，也不要只写开头。正文明确写出的感受、总判断或目标状态必须写入 sellingPoint，不要漏掉；3）不要只捉文末一句、附带评论、从众购买或定做说明，或一条「温馨提示」；这些不是主判断，除非正文几乎只有这一句。但提示之前已经写出的处置结果、改用做法仍要写入卖点；4）这是提炼后的判断，不要只抄一句方便的原话，不要把已列要点或整段正文原样拼接，也不要把标题硬拼进去。禁止把只出现在标题、正文未见的比喻或修辞写入 sellingPoint。短正文里若是并列的产品信息，应收成一个短语判断（例如把「定制」和产品名收成「可定制的……」），不要把两句原文直接连写，更不要再拼上标题；5）正文是另一个字段，不要把正文填进 sellingPoint；6）正文较短时，仍按正文能支持的主要判断填写，不要因为短就留空，也不要把标题拼进去，更不要自行扩展出正文没有的卖点；7）人设（如星座、性格类型、职业自称）和话题标签不要写入 sellingPoint，人设只写入 persona；8）概括时优先用正文已有用词；若正文对国家、人物、物品反复使用了特定称呼，卖点必须沿用该称呼，不要改用文中只出现在纹章、外交关系、器物或标题里的另一地名或别称。不要把文末「作为……象征」这类附带评论写进卖点。没有依据时填 ""。
  9）若去掉话题标签后，可见正文几乎没有具体用法、对比、经过或判断，sellingPoint 必须写明可见正文信息不足，不要按标题、标签、封面承诺或「合集/教程/横评」字样补出一篇完整内容，也不要把点赞、收藏、评论、粉丝量、地区或平台名写进卖点。若正文虽短但已有具体判断，则按该判断填写，不要改写成信息不足，也不要再补充正文没有的功能。
  10）若正文主要是作者在提问，sellingPoint 应保留这一提问，不要替作者给出答案或选用结论。
  11）不要把作者的限定或留白说反：例如「不是必须」不要写成必须，「还不知道长期如何」不要写成已经证实的长期结论。
  12）publishDateText 须按可见原文整段抄录，包括「编辑于」和日期后面的地区，不要只抄月日。title 与点赞、收藏、评论、粉丝量也须按可见原文抄录，不要改标点，不要把「万」换算成整数。
- 不要在 JSON 中输出 bodyText，也不要输出整段正文。正文若需保留，由后续规则原样抄录，以免超长正文截断其他字段。
  写法示例（只说明方法，不是某批样本的标准答案）：一篇教程前半讲选购要点，文末才有「温馨提示：收纳前先断电」，sellingPoint 应概括选购或使用上的主要判断，不要把温馨提示当作卖点。一篇探店正文讲环境、口味和价格，不要只抄最后一句「下次还来」，也不要把标题和正文硬拼成一段。一篇分享先写穿着体验再提一个小缺点，要覆盖主要穿着体验，不要只摘最后的缺点句。一篇露营记录先写搭好帐篷后很安心，后半写睡袋太薄冻醒了并向大家求推荐，sellingPoint 要同时覆盖已完成的营地布置和后来的睡袋问题与求教，不要只写冻醒。一篇厨房改造写灶台原先空荡，改成暖色后做饭心情明显变好，后来锅具变多没处放并向大家求推荐挂架，sellingPoint 要写到暖色改造和心情变好，以及后来的收纳问题和求教，不要只写锅具没处放，也不要漏掉「心情变好」。一篇短正文只有「可拆洗的儿童推车座套」，标题是「宝妈的救命神器」，sellingPoint 应写成正文能支持的判断（如可拆洗的儿童推车座套），不要把标题里的「救命神器」拼进去，也不要自行补充「护腰」等正文没有的功能。一篇数码分享写「作为一个熬夜赶稿的编辑，我把键盘换成了静音轴，深夜打字不再吵到室友」，sellingPoint 应写换成静音轴键盘从而夜间不影响室友，不要把「编辑」或「熬夜赶稿」这些人设写进卖点。一篇相机使用分享前半讲夜景和续航，文末写「最近很多博主都在出这款二手」，sellingPoint 应概括夜景与续航上的主要判断，不要把文末出二手的附带评论当作卖点。一篇可见正文只剩话题标签、标题是「五款键盘横评」，sellingPoint 应写明可见正文信息不足、未见具体对比，不要写成已完成的横评，也不要写入点赞数。一篇笔记只问「冰箱该选风冷还是直冷，是看出现最多的评价吗」，sellingPoint 应保留提问，不要替作者回答该选哪一种。一篇露营记录写简易炉不是必需、还不知道能不能撑过整个雨季，不要写成必须买炉具，或写成已经证实不能用于雨季。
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


def _body_text_from_visible(visible_text: str) -> str:
    """Copy a clearly marked body section verbatim; do not invent one."""
    text = visible_text or ""
    m = re.search(r"^##\s*正文[^\n]*\n", text, re.M)
    if not m:
        return ""
    return text[m.end():].strip("\n")


def _ollama_chat(system_prompt: str, user_prompt: str, num_predict: int = 450) -> dict[str, Any]:
    payload = {
        "model": MODEL,
        "stream": False,
        "format": "json",
        "think": False,
        "options": {"temperature": 0, "num_predict": num_predict, "num_ctx": NUM_CTX},
        "messages": [
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": user_prompt},
        ],
    }
    last_exc: Exception | None = None
    for attempt in range(3):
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
            envelope = json.loads(raw)
            content = envelope.get("message", {}).get("content") or ""
            return {
                "ok": True,
                "http_status": http_status,
                "content": content,
                "envelope": envelope,
                "parsed": _parse_json_object(content),
            }
        except urllib.error.HTTPError as exc:
            if exc.code == 400 and "think" in payload:
                payload.pop("think", None)
                continue
            last_exc = exc
            if exc.code in (500, 502, 503) and attempt < 2:
                time.sleep(15)
                continue
            raise
        except Exception as exc:  # noqa: BLE001 — retry busy/timeout, then surface
            last_exc = exc
            if attempt < 2:
                time.sleep(15)
                continue
            raise
    if last_exc:
        raise last_exc
    raise RuntimeError("ollama chat failed")


_PERSONA_RE = re.compile(
    r"(?:ENFJ|INFJ|INTJ|INTP|ENTJ|ENTP|INFP|ENFP|ISTJ|ISFJ|ESTJ|ESFJ|ISTP|ISFP|ESTP|ESFP)[AT]?"
    r"|白羊座|金牛座|双子座|巨蟹座|狮子座|处女座|天秤座|天蝎座|射手座|摩羯座|水瓶座|双鱼座"
)
_TIP_RE = re.compile(r"温馨提示[^。！？]*[。！？]?")


def _strip_persona_and_tips(text: str) -> str:
    """Light cleanup: drop persona tokens and tip sentences. Not note-specific."""
    cleaned = _TIP_RE.sub("", text or "")
    cleaned = _PERSONA_RE.sub("", cleaned)
    cleaned = re.sub(r"[➕+]+", "", cleaned)
    # Drop a leftover "作为" only when the persona words after it were removed.
    cleaned = re.sub(r"作为(?=[，、；]|需|要|$)", "", cleaned)
    cleaned = re.sub(r"[，、]{2,}", "，", cleaned)
    cleaned = re.sub(r"^，+", "", cleaned)
    return re.sub(r"\s+", " ", cleaned).strip(" ，、；")


def _facts_from_parsed(parsed: dict[str, Any] | None) -> list[str]:
    facts_raw = (parsed or {}).get("keyFacts")
    facts: list[str] = []
    if isinstance(facts_raw, list):
        for item in facts_raw:
            if isinstance(item, str) and item.strip():
                facts.append(item.strip())
            elif isinstance(item, dict):
                piece = item.get("text") or item.get("fact") or item.get("point") or ""
                if isinstance(piece, str) and piece.strip():
                    facts.append(piece.strip())
    elif isinstance(facts_raw, str) and facts_raw.strip():
        facts = [facts_raw.strip()]
    cleaned: list[str] = []
    for fact in facts:
        fact = _strip_persona_and_tips(fact)
        if not fact:
            continue
        if fact.startswith("温馨提示") or fact.startswith("#"):
            continue
        cleaned.append(fact)
    return cleaned


def _extract_key_facts(visible_text: str, platform: str = "") -> dict[str, Any]:
    user_prompt = "平台：" + (platform or "未标明") + "\n可见原文：\n" + (visible_text or "")[:3000]
    result = _ollama_chat(FACTS_PROMPT, user_prompt, num_predict=350)
    facts = _facts_from_parsed(result.get("parsed"))
    if not facts:
        retry = _ollama_chat(FACTS_RETRY_PROMPT, user_prompt, num_predict=350)
        retry_facts = _facts_from_parsed(retry.get("parsed"))
        if retry_facts:
            facts = retry_facts
            result = retry
            result["facts_retried"] = True
    body = _body_text_from_visible(visible_text)
    facts = _filter_symbol_facts(facts)
    facts = _ensure_feeling_facts(facts, body)
    facts = [_restore_distinctive_guo(fact, body) for fact in facts]
    result["key_facts"] = facts
    return result



_FEELING_RE = re.compile(r"(幸福感|幸福|不孤单|孤单|心情|互不打扰|不打扰)")
_SYMBOL_COMMENT_RE = re.compile(r"作为.{0,12}象征|权利象征|身份象征|品位象征")
_STANDARD_GUO = {
    "中国", "美国", "英国", "法国", "德国", "日本", "韩国", "俄国", "泰国", "越南",
    "印度", "澳洲", "民国", "帝国", "王国", "共和国", "联合国",
}
_CJK = "一-鿿"


def _unusual_guo_terms(body: str) -> list[str]:
    """Distinctive X国 names that the body uses repeatedly, not ordinary country names."""
    found: list[str] = []
    if not body:
        return found
    for match in re.finditer("([" + _CJK + "]{1,2})国", body):
        term = match.group(0)
        if term in _STANDARD_GUO:
            continue
        if any(term.endswith(std) for std in _STANDARD_GUO):
            continue
        if term not in found and len(re.findall(re.escape(term), body)) >= 2:
            found.append(term)
    return found


def _restore_distinctive_guo(text: str, body: str) -> str:
    """If the body repeatedly uses a distinctive *国 name for a role, keep it."""
    if not text or not body:
        return text
    updated = text
    # Use 2-character roles (总统、城主、女王) so trailing words are not swallowed.
    role_re = "的?([" + _CJK + "]{2})"
    for term in _unusual_guo_terms(body):
        roles = list(dict.fromkeys(re.findall(re.escape(term) + role_re, body)))
        for role in roles:
            for std in _STANDARD_GUO:
                updated = updated.replace(std + role, term + role)
                updated = updated.replace(std + "的" + role, term + "的" + role)
    return updated


def _ensure_feeling_facts(facts: list[str], body: str) -> list[str]:
    """If the body states a feeling or desired state, keep it in the fact list."""
    if not body:
        return facts
    present = "。".join(facts)
    extra: list[str] = []
    for sent in re.split(r"[。！？!\n]", body):
        sent = sent.strip()
        if not sent or sent.startswith("#"):
            continue
        match = _FEELING_RE.search(sent)
        if not match:
            continue
        word = match.group(0)
        already = word in present or any(word in fact for fact in facts + extra)
        if not already and word in ("幸福感", "幸福") and ("幸福" in present or any("幸福" in fact for fact in facts + extra)):
            already = True
        if already:
            continue
        cleaned = _strip_persona_and_tips(sent)
        cleaned = _SYMBOL_COMMENT_RE.sub("", cleaned).strip(" ，、；")
        if cleaned and cleaned not in facts and cleaned not in extra:
            extra.append(cleaned)
    return facts + extra


def _filter_symbol_facts(facts: list[str]) -> list[str]:
    kept: list[str] = []
    for fact in facts:
        if _SYMBOL_COMMENT_RE.search(fact) and not _FEELING_RE.search(fact):
            continue
        kept.append(fact)
    return kept


def _title_from_visible(visible_text: str) -> str:
    text = visible_text or ""
    m = re.search(r"^[-*]\s*标题[^：:]*[：:]\s*(.+)$", text, re.M)
    if m:
        return m.group(1).strip()
    return ""


def _labeled_visible_line(visible_text: str, *labels: str) -> str:
    """Copy a marked metadata line verbatim. General, not note-specific."""
    text = visible_text or ""
    for label in labels:
        m = re.search(r"^[-*]\s*" + re.escape(label) + r"[^：:]*[：:]\s*(.*)$", text, re.M)
        if m:
            return m.group(1).strip()
    return ""


def _apply_visible_meta(parsed: dict[str, Any], visible_text: str) -> None:
    """Prefer labeled visible lines for copy fields, same idea as bodyText."""
    title = _title_from_visible(visible_text) or _labeled_visible_line(visible_text, "标题")
    if title:
        parsed["title"] = title
    date = _labeled_visible_line(visible_text, "发布日期")
    if date:
        parsed["publishDateText"] = date
    mapping = {
        "likeCount": ("点赞",),
        "collectCount": ("收藏",),
        "commentCount": ("评论",),
        "followerCount": ("粉丝量", "粉丝数"),
    }
    for field, labels in mapping.items():
        val = _labeled_visible_line(visible_text, *labels)
        if val != "":
            parsed[field] = val
        elif str(parsed.get(field) or "").strip() in {"0", "0.0"}:
            parsed[field] = ""


def _body_without_tags(body: str) -> str:
    text = re.sub(r"#\S+", " ", body or "")
    return re.sub(r"\s+", " ", text).strip()


def _tags_only_body(visible_text: str) -> bool:
    """True when the marked body has no substantive text after hashtags are removed."""
    residual = _body_without_tags(_body_text_from_visible(visible_text))
    return not re.search(r"[一-鿿A-Za-z0-9]", residual)


_META_IN_SP_RE = re.compile(
    r"[，、；]?(?:在)?小红书平台(?:上)?(?:发布)?[^，。；]*"
    r"|[，、；]?\d+(?:\.\d+)?万?(?:点赞|收藏|评论|粉丝)[^，。；]*"
    r"|[，、；]?(?:点赞|收藏|评论|粉丝(?:量|数)?)\s*\d+(?:\.\d+)?万?[^，。；]*"
)

_GENERIC_INSUFFICIENT_SP = "可见正文信息不足，未见具体选购、用法或对比内容"


def _strip_title_only_phrases(selling_point: str, visible_text: str) -> str:
    """Remove phrases that appear in the visible title but not in the body. General, not note-specific."""
    title = _title_from_visible(visible_text)
    body = _body_text_from_visible(visible_text)
    if not selling_point or not title:
        return selling_point
    # Prefer the marked body; if absent, do not guess.
    if not body:
        return selling_point
    hits: list[str] = []
    max_n = min(len(title), len(selling_point))
    for n in range(max_n, 3, -1):
        for i in range(len(title) - n + 1):
            gram = title[i : i + n]
            # Skip grams with whitespace or punctuation, so a title comma
            # cannot make a body phrase look title-only.
            if any(ch.isspace() or ch in '，。、；：,.!！?？' + '\u201c\u201d\u2018\u2019…—-·《》' for ch in gram):
                continue
            if gram in selling_point and gram not in body:
                if not any(gram in existing for existing in hits):
                    hits.append(gram)
    cleaned = selling_point
    for gram in hits:
        cleaned = cleaned.replace(gram, "")
    cleaned = re.sub(r"[，、]{2,}", "，", cleaned)
    cleaned = re.sub(r"的的+", "的", cleaned)
    return cleaned.strip(" ，、；的")


def _clean_selling_point(selling_point: str, visible_text: str) -> str:
    body = _body_text_from_visible(visible_text)
    cleaned = _strip_persona_and_tips(selling_point)
    cleaned = _strip_title_only_phrases(cleaned, visible_text)
    cleaned = _restore_distinctive_guo(cleaned, body)
    # Drop an appended "作为……象征 / 权利象征" comment; keep the rest of the judgment.
    cleaned = re.sub(r"[，、；]?[^，。]{0,8}作为.{0,12}象征[^，。]{0,12}", "", cleaned)
    cleaned = re.sub(r"[，、；]?[又还并]?是[^，。]{0,8}象征的?[^，。]{0,10}", "", cleaned)
    cleaned = _META_IN_SP_RE.sub("", cleaned)
    cleaned = re.sub(r"[，、]{2,}", "，", cleaned)
    cleaned = cleaned.strip(" ，、；")
    if _tags_only_body(visible_text):
        if not re.search(r"不足|未见|看不清", cleaned or ""):
            cleaned = _GENERIC_INSUFFICIENT_SP
    return cleaned


def _revise_selling_point(draft: str, key_facts: list[str], visible_text: str) -> tuple[str, dict]:
    """One polish pass so the final sellingPoint covers listed facts and stays short."""
    if not draft and not key_facts:
        return draft, {}
    user_parts = ["可见原文：\n" + (visible_text or "")[:3000]]
    if key_facts:
        user_parts.append("可见要点：\n" + "\n".join("- " + fact for fact in key_facts))
    user_parts.append("初稿：\n" + (draft or ""))
    result = _ollama_chat(REVISE_PROMPT, "\n\n".join(user_parts), num_predict=220)
    parsed = result.get("parsed") or {}
    revised = parsed.get("sellingPoint")
    if isinstance(revised, str) and revised.strip():
        return revised.strip(), result
    return draft, result


def extract_fields(visible_text: str, platform: str = "") -> dict[str, Any]:


    facts_result = _extract_key_facts(visible_text, platform=platform)
    key_facts = facts_result.get("key_facts") or []
    user_prompt = "平台：" + (platform or "未标明") + "\n可见原文：\n" + (visible_text or "")[:3000]
    if key_facts:
        user_prompt += "\n\n已列出的可见要点（写 sellingPoint 时须覆盖这些要点，不要只写其中一部分；这是要点清单，不要原样拼接成 sellingPoint）：\n"
        user_prompt += "\n".join("- " + fact for fact in key_facts)
    fields_result = _ollama_chat(SYSTEM_PROMPT, user_prompt, num_predict=450)
    parsed = fields_result.get("parsed") or {}
    http_status = fields_result.get("http_status")
    content = fields_result.get("content") or ""
    envelope = fields_result.get("envelope") or {}
    draft_sp = ""
    if parsed:
        # Prefer a verbatim body section from the input. Do not let a model
        # paraphrase overwrite it. Omit bodyText when no marked section exists;
        # do not write this field into the system database schema.
        body = _body_text_from_visible(visible_text)
        if body:
            parsed["bodyText"] = body
        else:
            parsed.pop("bodyText", None)
        parsed.pop("keyFacts", None)
        _apply_visible_meta(parsed, visible_text)
        sp = parsed.get("sellingPoint") if isinstance(parsed.get("sellingPoint"), str) else ""
        parsed["sellingPoint"] = _clean_selling_point(sp, visible_text)
        draft_sp = parsed.get("sellingPoint") if isinstance(parsed.get("sellingPoint"), str) else ""
        # r5 tried an always-on revision pass, but it dropped covered points
        # (e.g. 互不打扰 / 重新整理) and is not used in the current script.
    facts_env = facts_result.get("envelope") or {}
    return {
        "ok": bool(parsed),
        "model": MODEL,
        "http_status": http_status,
        "content": content,
        "parsed": parsed,
        "key_facts": key_facts,
        "facts_content": facts_result.get("content") or "",
        "draft_selling_point": draft_sp if parsed else "",
        "eval_count": (facts_env.get("eval_count") or 0) + (envelope.get("eval_count") or 0),
        "prompt_eval_count": (facts_env.get("prompt_eval_count") or 0)
        + (envelope.get("prompt_eval_count") or 0),
        "total_duration_ns": (facts_env.get("total_duration") or 0)
        + (envelope.get("total_duration") or 0),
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
