# -*- coding: utf-8 -*-
"""生成一张构造的中文营销截图，仅用于副本联调，不是真实平台数据。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont


def find_font(size: int) -> ImageFont.FreeTypeFont | ImageFont.ImageFont:
    candidates = [
        r"C:\Windows\Fonts\msyh.ttc",
        r"C:\Windows\Fonts\msyhbd.ttc",
        r"C:\Windows\Fonts\simhei.ttf",
        r"C:\Windows\Fonts\simsun.ttc",
        r"C:\Windows\Fonts\msyh.ttf",
    ]
    for path in candidates:
        p = Path(path)
        if p.is_file():
            try:
                return ImageFont.truetype(str(p), size=size)
            except OSError:
                continue
    return ImageFont.load_default()


def main() -> None:
    out_dir = Path(__file__).resolve().parent / "samples"
    out_dir.mkdir(parents=True, exist_ok=True)
    out = out_dir / "构造截图_加绒卫衣.png"

    width, height = 900, 1280
    img = Image.new("RGB", (width, height), "#f7f4ef")
    draw = ImageDraw.Draw(img)

    # top bar
    draw.rounded_rectangle((36, 28, width - 36, 110), radius=18, fill="#2c2c2c")
    title_font = find_font(36)
    body_font = find_font(30)
    small_font = find_font(26)
    draw.text((60, 48), "小红书  ·  笔记详情（构造样例）", font=title_font, fill="white")

    draw.rounded_rectangle((36, 140, width - 36, height - 36), radius=24, fill="white")

    lines = [
        (180, "冬季加绒卫衣  通勤不臃肿", "#1f1f1f", title_font),
        (250, "卖点：加绒保暖却不显臃肿，适合日常通勤穿搭", "#333333", body_font),
        (340, "平台：小红书", "#333333", body_font),
        (400, "品类：服装配饰", "#333333", body_font),
        (460, "粉丝量级：1万-10万粉", "#333333", body_font),
        (520, "场景：通勤穿搭", "#333333", body_font),
        (580, "钩子：痛点开场", "#333333", body_font),
        (640, "发布：2026年11月15日", "#333333", body_font),
        (760, "点赞 1280        收藏 356        评论 89", "#6b4f2a", body_font),
        (860, "本图为联调构造截图，不是真实平台页面。", "#888888", small_font),
        (920, "互动数字仅供核对，不能当作第7天回流。", "#888888", small_font),
    ]
    for y, text, color, font in lines:
        draw.text((80, y), text, font=font, fill=color)

    img.save(out, format="PNG")
    print(out)


if __name__ == "__main__":
    main()
