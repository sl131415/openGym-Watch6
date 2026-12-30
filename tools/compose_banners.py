"""Compose keynote-grade showcase images for openGym-Watch6 (SLZ Edition).
Generates:
  - docs/images/app-icon.png (512x512)
  - docs/images/hero-banner.png (1600x840)
  - docs/images/screens-showcase.png (1680x560)
"""
import os
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "images"
OUT.mkdir(parents=True, exist_ok=True)

PREVIEW_PNG = ROOT / "dist" / "opengym-watch6-preview.png"
ICON_SRC = ROOT / "outputs" / "brand" / "app-icon-1024.png"
BG_SRC = Path(os.environ.get("OPENGYM_BG_IMAGE", "")) if os.environ.get("OPENGYM_BG_IMAGE") else (ROOT / "outputs" / "brand" / "keynote-bg.jpg")

FONT_BOLD_CANDIDATES = [
    r"C:\Windows\Fonts\msyhbd.ttc",
    r"C:\Windows\Fonts\simhei.ttf",
    r"C:\Windows\Fonts\msyh.ttc",
]
FONT_REG_CANDIDATES = [
    r"C:\Windows\Fonts\msyh.ttc",
    r"C:\Windows\Fonts\simhei.ttf",
]


def load_font(candidates, size):
    for p in candidates:
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def extract_watch_screens(preview_path: Path):
    """Crop the 4 watch bezels (448x530 each) from preview-watch6.cjs screenshot."""
    im = Image.open(preview_path).convert("RGBA")
    arr = np.array(im)
    # Locate the first row where the watch bezel background (#1b1f26) appears
    # preview layout: body padding 28px 32px, h1+sub above <main>, gap 24px between 4 watches
    # Detect bright/non-body columns/rows robustly using dark background #090c12 (9,12,18)
    bg = np.array([9, 12, 18], dtype=np.int16)
    diff = np.abs(arr[:, :, :3].astype(np.int16) - bg).sum(axis=2)
    # Watch bezels start after the subtitle (below y=90) and before captions (height ~530)
    sub_mask = diff[95:, :] > 20
    row_density = sub_mask.sum(axis=1)
    # Find contiguous block with high density (> 800 px)
    active_rows = np.where(row_density > 800)[0]
    y0 = 95 + int(active_rows[0])
    y1 = y0 + 530
    y1 = min(y1, im.height)

    # Detect 4 horizontal watch segments
    col_active = (diff[y0:y1, :] > 20).sum(axis=0) > 150
    segs = []
    in_seg = False
    sx = 0
    for x, val in enumerate(col_active):
        if val and not in_seg:
            in_seg = True
            sx = x
        elif not val and in_seg:
            in_seg = False
            if x - sx > 300:
                segs.append((sx, x))
    if in_seg and len(col_active) - sx > 300:
        segs.append((sx, len(col_active)))

    # Fallback to fixed grid matching preview CSS if detection didn't yield 4
    if len(segs) != 4:
        segs = [(32 + i * (448 + 24), 32 + i * (448 + 24) + 448) for i in range(4)]

    screens = []
    for x0, x1 in segs[:4]:
        crop = im.crop((x0, y0, x1, y1)).resize((448, 530), Image.Resampling.LANCZOS)
        # Apply rounded bezel alpha mask
        mask = Image.new("L", (448, 530), 0)
        md = ImageDraw.Draw(mask)
        md.rounded_rectangle((0, 0, 447, 529), radius=64, fill=255)
        crop.putalpha(mask)
        screens.append(crop)
    return screens


def make_drop_shadow(size, radius=64, blur=28, alpha=170):
    pad = blur * 2
    s = Image.new("RGBA", (size[0] + pad * 2, size[1] + pad * 2), (0, 0, 0, 0))
    d = ImageDraw.Draw(s)
    d.rounded_rectangle((pad, pad + 14, pad + size[0], pad + size[1] + 14), radius=radius, fill=(0, 0, 0, alpha))
    return s.filter(ImageFilter.GaussianBlur(blur)), pad


def paste_watch(canvas, watch_img, center_xy, scale=1.0, angle=0.0):
    w = int(watch_img.width * scale)
    h = int(watch_img.height * scale)
    scaled = watch_img.resize((w, h), Image.Resampling.LANCZOS)
    shadow, pad = make_drop_shadow((w, h), radius=int(64 * scale), blur=26, alpha=165)
    # Merge shadow and watch on transparent layer so rotation keeps shadow aligned
    layer = Image.new("RGBA", shadow.size, (0, 0, 0, 0))
    layer.alpha_composite(shadow, (0, 0))
    layer.alpha_composite(scaled, (pad, pad))
    if abs(angle) > 0.01:
        layer = layer.rotate(angle, resample=Image.Resampling.BICUBIC, expand=True)
    cx, cy = center_xy
    canvas.alpha_composite(layer, (cx - layer.width // 2, cy - layer.height // 2))


def draw_pill(draw, xy, text, font, fill, border, text_color):
    x, y = xy
    bb = draw.textbbox((0, 0), text, font=font)
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    pw, ph = tw + 30, th + 18
    draw.rounded_rectangle((x, y, x + pw, y + ph), radius=ph // 2, fill=fill, outline=border, width=2)
    draw.text((x + 15, y + 7 - bb[1]), text, font=font, fill=text_color)
    return pw


def main():
    # 1. App Icon 512x512
    icon = Image.open(ICON_SRC).convert("RGBA").resize((512, 512), Image.Resampling.LANCZOS)
    icon.save(OUT / "app-icon.png", optimize=True)

    screens = extract_watch_screens(PREVIEW_PNG)

    # 2. Hero Banner 1600x840
    if BG_SRC.exists():
        bg = Image.open(BG_SRC).convert("RGBA").resize((1600, 840), Image.Resampling.LANCZOS)
    else:
        bg = Image.new("RGBA", (1600, 840), (7, 11, 18, 255))
    # Subtle dark scrim on left for razor-sharp typography
    scrim = Image.new("RGBA", (1600, 840), (0, 0, 0, 0))
    sd = ImageDraw.Draw(scrim)
    for x in range(1100):
        a = int(170 * max(0.0, 1.0 - x / 1080.0))
        sd.line([(x, 0), (x, 840)], fill=(5, 8, 14, a))
    bg.alpha_composite(scrim)

    # Fan out 3 key screens on the right: Tab 0 (left back), Tab 2 (right back), Tab 1 (center hero)
    paste_watch(bg, screens[0], (1080, 455), scale=0.68, angle=10)
    paste_watch(bg, screens[2], (1425, 465), scale=0.68, angle=-10)
    paste_watch(bg, screens[1], (1252, 425), scale=0.80, angle=0)

    d = ImageDraw.Draw(bg)
    f_badge = load_font(FONT_BOLD_CANDIDATES, 22)
    f_title = load_font(FONT_BOLD_CANDIDATES, 66)
    f_sub = load_font(FONT_BOLD_CANDIDATES, 30)
    f_desc = load_font(FONT_REG_CANDIDATES, 24)
    f_pill = load_font(FONT_BOLD_CANDIDATES, 21)

    # Brand mini icon + SLZ tag
    mini = icon.resize((68, 68), Image.Resampling.LANCZOS)
    mask = Image.new("L", (68, 68), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, 67, 67), radius=16, fill=255)
    bg.paste(mini, (72, 138), mask)
    draw_pill(d, (158, 150), "SLZ EDITION · v0.1.0-rw6", f_badge, (16, 40, 68, 220), (50, 130, 235, 220), (140, 200, 255, 255))

    # Main Chinese Title (search-friendly & bold)
    d.text((72, 246), "红米手表 6", font=f_title, fill=(248, 250, 255, 255))
    d.text((72, 326), "openGym 全能终端", font=f_title, fill=(76, 228, 138, 255))
    d.text((74, 418), "openGym-Watch6 · 科学训练与生理准备度", font=f_sub, fill=(196, 208, 226, 255))
    d.text((74, 474), "50Hz IMU 动作计数掉速  ·  证据分级 A / B+ / B", font=f_desc, fill=(152, 166, 188, 255))
    d.text((74, 512), "全天节律规程防冲突  ·  3秒情绪自评与呼吸急救", font=f_desc, fill=(152, 166, 188, 255))

    # Feature pills
    px = 72
    px += draw_pill(d, (px, 592), "432×514 原生 1:1", f_pill, (20, 48, 30, 230), (48, 209, 88, 220), (118, 242, 152, 255)) + 16
    px += draw_pill(d, (px, 592), "Vela 4.0 + Android", f_pill, (16, 36, 62, 230), (10, 132, 255, 220), (132, 198, 255, 255)) + 16
    draw_pill(d, (px, 592), "MIT 开源零广告", f_pill, (42, 28, 66, 230), (162, 145, 255, 220), (206, 196, 255, 255))

    d.text((74, 718), "Crafted by SLZ  ·  3179382863@qq.com  ·  Redmi Watch 6", font=load_font(FONT_REG_CANDIDATES, 20), fill=(120, 132, 152, 255))

    bg.convert("RGB").save(OUT / "hero-banner.png", optimize=True)

    # 3. Screens Showcase 1680x560 (all 4 tabs side by side)
    sc = Image.new("RGBA", (1680, 560), (9, 13, 20, 255))
    sd = ImageDraw.Draw(sc)
    sd.rounded_rectangle((12, 12, 1668, 548), radius=28, fill=(13, 18, 28, 255), outline=(36, 46, 64, 255), width=2)
    labels = [
        ("力量训练 · 50Hz IMU 掉速", (48, 209, 88)),
        ("科学准备度 · A / B+ / B 分级", (10, 132, 255)),
        ("节律规程 · 钙铁防冲突打卡", (162, 145, 255)),
        ("3秒状态 · 呼吸急救与盲练", (64, 200, 224)),
    ]
    f_cap = load_font(FONT_BOLD_CANDIDATES, 22)
    xs = [228, 636, 1044, 1452]
    for i, (cx, (cap, col)) in enumerate(zip(xs, labels)):
        paste_watch(sc, screens[i], (cx, 254), scale=0.77, angle=0)
        bb = sd.textbbox((0, 0), cap, font=f_cap)
        tw = bb[2] - bb[0]
        sd.ellipse((cx - tw // 2 - 20, 500, cx - tw // 2 - 10, 510), fill=col + (255,))
        sd.text((cx - tw // 2, 491), cap, font=f_cap, fill=(228, 234, 245, 255))

    sc.convert("RGB").save(OUT / "screens-showcase.png", optimize=True)
    print("Generated docs/images/app-icon.png, hero-banner.png, screens-showcase.png")


if __name__ == "__main__":
    main()
