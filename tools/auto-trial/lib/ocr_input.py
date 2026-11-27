# -*- coding: utf-8 -*-
"""Run the existing RapidOCR helper on a saved screenshot."""
from __future__ import annotations

import json
import subprocess
from pathlib import Path
from typing import Any

OCR_PYTHON = Path("/home/box/venvs/topic-ocr/bin/python")
OCR_SCRIPT = Path("/workspace/07_本地模型字段抽取/03_系统实现/ocr/ocr_extract.py")


def ocr_image(image_path: str | Path) -> dict[str, Any]:
    path = Path(image_path)
    if not path.is_file():
        return {"ok": False, "error": f"找不到图片文件：{path}", "text": ""}
    if not OCR_PYTHON.is_file():
        return {"ok": False, "error": f"找不到 OCR Python：{OCR_PYTHON}", "text": ""}
    if not OCR_SCRIPT.is_file():
        return {"ok": False, "error": f"找不到 OCR 脚本：{OCR_SCRIPT}", "text": ""}
    try:
        proc = subprocess.run(
            [str(OCR_PYTHON), str(OCR_SCRIPT), str(path)],
            check=False,
            capture_output=True,
            text=True,
            timeout=120,
        )
    except Exception as exc:  # noqa: BLE001
        return {"ok": False, "error": f"OCR 进程异常：{exc}", "text": ""}
    stdout = (proc.stdout or "").strip()
    if not stdout:
        return {
            "ok": False,
            "error": f"OCR 无输出，exit={proc.returncode}，stderr={(proc.stderr or '')[:500]}",
            "text": "",
        }
    try:
        payload = json.loads(stdout.splitlines()[-1])
    except json.JSONDecodeError:
        return {"ok": False, "error": "OCR 输出不是 JSON", "text": "", "raw": stdout[:2000]}
    payload.setdefault("text", "")
    return payload
