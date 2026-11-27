# -*- coding: utf-8 -*-
"""本机截图文字识别：调用已安装的 rapidocr_onnxruntime（中文 PP-OCRv4 ONNX）。

用法：
    python ocr_extract.py <图片路径>

只向 stdout 打印一行 JSON，不访问网络、不写库。
"""
from __future__ import annotations

import json
import sys
import time
from pathlib import Path


def configure_stdio() -> None:
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8")
        except Exception:
            pass


def fail(message: str, code: int = 1) -> None:
    sys.stdout.write(json.dumps({"ok": False, "error": message}, ensure_ascii=False))
    sys.stdout.write("\n")
    sys.stdout.flush()
    sys.exit(code)


def lines_from_result(result) -> list[dict]:
    lines: list[dict] = []
    if not result:
        return lines
    for item in result:
        if item is None:
            continue
        text = ""
        score = None
        if isinstance(item, (list, tuple)):
            if len(item) >= 2:
                text = item[1] if not isinstance(item[1], (int, float)) else ""
            if len(item) >= 3 and isinstance(item[2], (int, float)):
                score = float(item[2])
            # some versions: (box, (text, score))
            if len(item) >= 2 and isinstance(item[1], (list, tuple)) and item[1]:
                text = str(item[1][0])
                if len(item[1]) > 1 and isinstance(item[1][1], (int, float)):
                    score = float(item[1][1])
        elif isinstance(item, dict):
            text = str(item.get("text") or item.get("rec_txt") or "")
            score = item.get("score") or item.get("confidence")
            if score is not None:
                score = float(score)
        text = (text or "").strip()
        if text:
            entry = {"text": text}
            if score is not None:
                entry["score"] = round(score, 4)
            lines.append(entry)
    return lines


def main() -> None:
    configure_stdio()
    if len(sys.argv) < 2:
        fail("缺少图片路径参数")
    image_path = Path(sys.argv[1])
    if not image_path.is_file():
        fail(f"找不到图片文件：{image_path}")

    try:
        from rapidocr_onnxruntime import RapidOCR
    except Exception as exc:  # pragma: no cover
        fail(f"未能导入 rapidocr_onnxruntime：{exc}。请确认本机该包可用，且不要另装新软件。")

    started = time.perf_counter()
    try:
        engine = RapidOCR()
        output = engine(str(image_path))
    except Exception as exc:
        fail(f"OCR 识别失败：{exc}")

    result = output[0] if isinstance(output, tuple) else output
    elapse = None
    if isinstance(output, tuple) and len(output) > 1:
        elapse = output[1]

    lines = lines_from_result(result)
    text = "\n".join(line["text"] for line in lines)
    payload = {
        "ok": True,
        "engine": "rapidocr_onnxruntime",
        "text": text,
        "lines": lines,
        "lineCount": len(lines),
        "charCount": len(text),
        "elapse": elapse,
        "tookMs": int((time.perf_counter() - started) * 1000),
    }
    sys.stdout.write(json.dumps(payload, ensure_ascii=False))
    sys.stdout.write("\n")
    sys.stdout.flush()


if __name__ == "__main__":
    main()
