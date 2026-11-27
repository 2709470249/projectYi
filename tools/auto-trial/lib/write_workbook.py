# -*- coding: utf-8 -*-
"""Write trial-record drafts into copies of the official empty workbooks."""
from __future__ import annotations

from datetime import date, datetime
from pathlib import Path
from typing import Any

from openpyxl import load_workbook

SHEET_BY_PLATFORM = {
    "小红书": "小红书试录",
    "抖音": "抖音试录",
    "视频号": "视频号试录",
}
PREFIX_BY_PLATFORM = {
    "小红书": "XHS",
    "抖音": "DY",
    "视频号": "WH",
}
# Data rows start at 8 in the empty template.
FIRST_DATA_ROW = 8


def parse_date(value) -> date | str | None:
    if value in (None, "", "未见", "未展示"):
        return value if value in ("未见", "未展示") else None
    if isinstance(value, datetime):
        return value.date()
    if isinstance(value, date):
        return value
    text = str(value).strip()
    if text in ("未见", "未展示"):
        return text
    for fmt in ("%Y-%m-%d", "%Y/%m/%d", "%Y-%m-%d %H:%M:%S", "%Y-%m-%d %H:%M", "%Y年%m月%d日"):
        try:
            return datetime.strptime(text, fmt).date()
        except ValueError:
            continue
    return None


def write_header(ws, sample_start: date, sample_end: date, collect_day: date, filler: str) -> None:
    ws["B3"] = sample_start
    ws["B3"].number_format = "YYYY-MM-DD"
    ws["D3"] = sample_end
    ws["D3"].number_format = "YYYY-MM-DD"
    ws["F3"] = collect_day
    ws["F3"].number_format = "YYYY-MM-DD"
    ws["H3"] = filler


def next_empty_row(ws) -> int:
    row = FIRST_DATA_ROW
    while row <= 67 and ws.cell(row, 1).value not in (None, ""):
        row += 1
    if row > 67:
        raise ValueError(f"工作表 {ws.title} 已没有空行")
    return row


def write_register_row(ws, row: int, record: dict[str, Any]) -> None:
    collect_day = parse_date(record["collect_date"])
    publish = parse_date(record.get("publish_date") or "未见")
    if publish is None:
        publish = "未见"

    ws.cell(row, 1, record["id"])
    cell_b = ws.cell(row, 2, collect_day)
    if isinstance(collect_day, date):
        cell_b.number_format = "YYYY-MM-DD"
    # col 3 platform is prefilled; keep it
    if record.get("platform"):
        ws.cell(row, 3, record["platform"])
    cell_d = ws.cell(row, 4, publish)
    if isinstance(publish, date):
        cell_d.number_format = "YYYY-MM-DD"
    # col 5 is a formula; leave it
    ws.cell(row, 6, record.get("alias") or "")
    fans = record.get("followers")
    ws.cell(row, 7, fans if fans not in (None, "") else "未见")
    if record.get("follower_tier"):
        ws.cell(row, 8, record["follower_tier"])
    ws.cell(row, 9, record.get("category") or "")
    ws.cell(row, 10, record.get("scene") or "")
    ws.cell(row, 11, record.get("persona") or "")
    ws.cell(row, 12, record.get("hook") or "")
    ws.cell(row, 13, record.get("selling_point") or "")
    ws.cell(row, 14, record.get("title") or "")
    ws.cell(row, 15, _engagement(record.get("likes")))
    ws.cell(row, 16, _engagement(record.get("collects")))
    ws.cell(row, 17, _engagement(record.get("comments")))
    # col 18 is a formula; leave it
    ws.cell(row, 19, record.get("remark") or "")


def _engagement(value):
    if value in (None, "", "未见"):
        return "未展示"
    if value == "未展示":
        return "未展示"
    # numeric string
    text = str(value).strip()
    if text.isdigit():
        return int(text)
    return "未展示"


def write_correspondence_row(ws, row: int, record: dict[str, Any]) -> None:
    # Header is at row 5; data from 6.
    collect_day = parse_date(record["collect_date"])
    ws.cell(row, 1, record["id"])
    ws.cell(row, 2, record.get("alias") or "")
    ws.cell(row, 3, record.get("platform") or "")
    ws.cell(row, 4, record.get("account_label") or "未见")
    ws.cell(row, 5, record.get("url") or "")
    cell_f = ws.cell(row, 6, collect_day)
    if isinstance(collect_day, date):
        cell_f.number_format = "YYYY-MM-DD"
    ws.cell(row, 7, record.get("corr_remark") or "")


def next_correspondence_row(ws) -> int:
    row = 6
    while row <= 85 and ws.cell(row, 1).value not in (None, ""):
        row += 1
    return row


def save_register(path: str | Path, records: list[dict[str, Any]], header: dict[str, Any]) -> None:
    path = Path(path)
    wb = load_workbook(path)
    started = set()
    for rec in records:
        platform = rec["platform"]
        sheet_name = SHEET_BY_PLATFORM[platform]
        ws = wb[sheet_name]
        if sheet_name not in started:
            write_header(
                ws,
                header["sample_start"],
                header["sample_end"],
                header["collect_day"],
                header["filler"],
            )
            started.add(sheet_name)
        row = next_empty_row(ws)
        write_register_row(ws, row, rec)
    wb.save(path)


def save_correspondence(path: str | Path, records: list[dict[str, Any]]) -> None:
    path = Path(path)
    wb = load_workbook(path)
    ws = wb["对照表（不提交）"]
    row = next_correspondence_row(ws)
    for rec in records:
        write_correspondence_row(ws, row, rec)
        row += 1
    wb.save(path)
