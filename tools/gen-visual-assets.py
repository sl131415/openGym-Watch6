"""Procedural Liquid Glass OLED flagship visual assets for openGym-Watch6 (SLZ Edition).
Generates:
  - outputs/brand/app-icon-1024.png (faceted sapphire/emerald fitness pulse emblem)
  - wearable/src/common/icon.png (192x192) & brand_badge.png (120x120)
  - android/app/src/main/res/mipmap-*/ic_launcher{,_round}.png
  - wearable/src/common/cards/card_{train,rest,ready_green,ready_amber,ready_red,rhythm,mind}.png (396x320)
  - wearable/src/common/icons/tab_{gym,bio,rhythm,mind}{,_on}.png (64x64, 8x supersampled)
  - wearable/src/common/icons/{imu_on,imu_off,sync_ok,sync_warn,nap,drop,pill,moon,breath,kegel}.png (64x64)
"""
import os
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
BRAND_DIR = os.path.join(ROOT, "outputs", "brand")
WEAR_COMMON = os.path.join(ROOT, "wearable", "src", "common")
CARDS_DIR = os.path.join(WEAR_COMMON, "cards")
ICONS_DIR = os.path.join(WEAR_COMMON, "icons")
ANDROID_RES = os.path.join(ROOT, "android", "app", "src", "main", "res")


def ensure_dirs():
    for d in [BRAND_DIR, WEAR_COMMON, CARDS_DIR, ICONS_DIR]:
        os.makedirs(d, exist_ok=True)


def make_squircle_mask(size, radius):
    s = 4
    big = Image.new("L", (size[0] * s, size[1] * s), 0)
    ImageDraw.Draw(big).rounded_rectangle(
        [0, 0, size[0] * s - 1, size[1] * s - 1], radius=radius * s, fill=255
    )
    return big.resize(size, Image.Resampling.LANCZOS)


def generate_app_icon():
    S = 1024
    y, x = np.mgrid[0:S, 0:S].astype(np.float32)
    nx, ny = (x - S / 2) / (S / 2), (y - S / 2) / (S / 2)
    r = np.sqrt(nx * nx + ny * ny)

    # Rich deep obsidian-midnight radial backdrop with emerald & sapphire aurora glow
    glow_em = np.exp(-((nx + 0.35) ** 2 + (ny + 0.25) ** 2) / 0.55)
    glow_bl = np.exp(-((nx - 0.38) ** 2 + (ny - 0.32) ** 2) / 0.60)
    bg_r = np.clip(6 + 10 * glow_bl + 4 * glow_em, 0, 255)
    bg_g = np.clip(10 + 48 * glow_em + 32 * glow_bl, 0, 255)
    bg_b = np.clip(18 + 86 * glow_bl + 34 * glow_em, 0, 255)
    # Subtle vignette
    vig = np.clip(1.0 - 0.22 * (r ** 2), 0.72, 1.0)
    bg = np.dstack([bg_r * vig, bg_g * vig, bg_b * vig]).astype(np.uint8)
    img = Image.fromarray(bg, "RGB").convert("RGBA")

    # Energy dual-ring arcs (inspired by Apple Activity x WHOOP recovery)
    ring_layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    rd = ImageDraw.Draw(ring_layer)
    # Subtle full track
    rd.arc([136, 136, S - 136, S - 136], start=0, end=360, fill=(255, 255, 255, 22), width=32)
    # Outer emerald recovery arc
    rd.arc([136, 136, S - 136, S - 136], start=130, end=36, fill=(48, 209, 88, 235), width=32)
    # Inner sapphire strain arc
    rd.arc([192, 192, S - 192, S - 192], start=210, end=95, fill=(10, 132, 255, 215), width=20)
    glow = ring_layer.filter(ImageFilter.GaussianBlur(24))
    img = Image.alpha_composite(img, glow)
    img = Image.alpha_composite(img, ring_layer)

    # Geometric titanium dumbbell + vitality ECG pulse emblem at center
    em = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ed = ImageDraw.Draw(em)
    # Horizontal bar
    ed.rounded_rectangle([326, 488, 698, 536], radius=22, fill=(238, 246, 255, 250))
    # Left weight plates (beveled look)
    ed.rounded_rectangle([294, 386, 344, 638], radius=22, fill=(214, 234, 252, 250))
    ed.rounded_rectangle([244, 422, 290, 602], radius=18, fill=(100, 210, 255, 245))
    # Right weight plates
    ed.rounded_rectangle([680, 386, 730, 638], radius=22, fill=(214, 234, 252, 250))
    ed.rounded_rectangle([734, 422, 780, 602], radius=18, fill=(48, 209, 88, 245))
    # Central dark cutout + crisp luminous ECG pulse line
    ed.rounded_rectangle([388, 434, 636, 590], radius=34, fill=(8, 16, 26, 255), outline=(120, 215, 255, 130), width=4)
    pulse = [(412, 514), (456, 514), (478, 466), (510, 560), (542, 456), (566, 514), (612, 514)]
    ed.line(pulse, fill=(48, 209, 88, 255), width=14, joint="curve")
    p_glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(p_glow).line(pulse, fill=(48, 209, 88, 180), width=26, joint="curve")
    p_glow = p_glow.filter(ImageFilter.GaussianBlur(14))
    img = Image.alpha_composite(img, p_glow)
    img = Image.alpha_composite(img, em)

    # Top subtle glass specular rim
    rim = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(rim).rounded_rectangle([8, 8, S - 9, S - 9], radius=216, outline=(255, 255, 255, 55), width=6)
    img = Image.alpha_composite(img, rim)

    p1024 = os.path.join(BRAND_DIR, "app-icon-1024.png")
    img.save(p1024, "PNG", optimize=True)

    # Watch icon (192x192 full square for Watch OS mask)
    img.resize((192, 192), Image.Resampling.LANCZOS).save(os.path.join(WEAR_COMMON, "icon.png"), "PNG", optimize=True)
    # Brand badge (rounded squircle transparent)
    b = img.resize((120, 120), Image.Resampling.LANCZOS)
    bmask = make_squircle_mask((120, 120), 28)
    badge = Image.new("RGBA", (120, 120), (0, 0, 0, 0))
    badge.paste(b, (0, 0), bmask)
    badge.save(os.path.join(WEAR_COMMON, "brand_badge.png"), "PNG", optimize=True)

    # Android mipmap icons
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for name, px in densities.items():
        mdir = os.path.join(ANDROID_RES, f"mipmap-{name}")
        os.makedirs(mdir, exist_ok=True)
        sq = img.resize((px, px), Image.Resampling.LANCZOS)
        sq.save(os.path.join(mdir, "ic_launcher.png"), "PNG", optimize=True)
        cmask = Image.new("L", (px * 4, px * 4), 0)
        ImageDraw.Draw(cmask).ellipse([0, 0, px * 4 - 1, px * 4 - 1], fill=255)
        cmask = cmask.resize((px, px), Image.Resampling.LANCZOS)
        rnd = Image.new("RGBA", (px, px), (0, 0, 0, 0))
        rnd.paste(sq, (0, 0), cmask)
        rnd.save(os.path.join(mdir, "ic_launcher_round.png"), "PNG", optimize=True)
    print("Generated app icon & mipmaps.")


def make_glass_card(name, top_rgb, base_rgb, border_rgb, size=(396, 358), radius=30):
    W, H = size
    y = np.linspace(0, 1, H)[:, None]
    x = np.linspace(0, 1, W)[None, :]
    # Soft top-left aurora wash fading into deep OLED obsidian
    wash = np.exp(-((x - 0.18) ** 2) / 0.28 - (y ** 2) / 0.16)
    wash2 = np.exp(-((x - 0.85) ** 2) / 0.42 - ((y - 0.12) ** 2) / 0.22)
    r = base_rgb[0] + (top_rgb[0] - base_rgb[0]) * (wash * 0.42 + wash2 * 0.14)
    g = base_rgb[1] + (top_rgb[1] - base_rgb[1]) * (wash * 0.42 + wash2 * 0.14)
    b = base_rgb[2] + (top_rgb[2] - base_rgb[2]) * (wash * 0.42 + wash2 * 0.14)
    arr = np.clip(np.dstack([r, g, b]), 0, 255).astype(np.uint8)
    card = Image.fromarray(arr, "RGB").convert("RGBA")

    # Crisp 4x border + top specular edge
    s = 4
    ov = Image.new("RGBA", (W * s, H * s), (0, 0, 0, 0))
    od = ImageDraw.Draw(ov)
    od.rounded_rectangle([1 * s, 1 * s, (W - 2) * s, (H - 2) * s], radius=radius * s,
                         outline=(*border_rgb, 175), width=2 * s)
    od.line([(radius * s, 2 * s), ((W - radius) * s, 2 * s)], fill=(255, 255, 255, 55), width=2 * s)
    ov = ov.resize((W, H), Image.Resampling.LANCZOS)
    card = Image.alpha_composite(card, ov)

    mask = make_squircle_mask((W, H), radius)
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    out.paste(card, (0, 0), mask)
    out.save(os.path.join(CARDS_DIR, f"card_{name}.png"), "PNG", optimize=True)


def generate_cards():
    specs = [
        ("train",       (48, 209, 88),  (12, 16, 15), (42, 128, 72)),
        ("rest",        (10, 132, 255), (10, 14, 22), (32, 92, 168)),
        ("ready_green", (48, 209, 88),  (10, 18, 14), (44, 136, 76)),
        ("ready_amber", (255, 159, 10), (20, 15, 10), (156, 100, 24)),
        ("ready_red",   (255, 69, 58),  (22, 11, 12), (168, 52, 48)),
        ("rhythm",      (142, 124, 255),(14, 13, 24), (92, 78, 168)),
        ("mind",        (64, 200, 224), (10, 16, 20), (42, 126, 146)),
        ("detail",      (10, 132, 255), (10, 14, 22), (48, 118, 210)),
    ]
    for args in specs:
        make_glass_card(*args)
    print("Generated 7 Liquid Glass OLED cards.")


def draw_icon_8x(name, draw_fn, color, size=64):
    S = size * 8
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    draw_fn(d, S, color)
    out = im.resize((size, size), Image.Resampling.LANCZOS)
    out.save(os.path.join(ICONS_DIR, f"{name}.png"), "PNG", optimize=True)


def ic_gym(d, S, c):
    w = int(S * 0.09)
    d.line([(S * 0.24, S * 0.5), (S * 0.76, S * 0.5)], fill=c, width=w)
    d.rounded_rectangle([S * 0.22, S * 0.26, S * 0.34, S * 0.74], radius=S * 0.05, fill=c)
    d.rounded_rectangle([S * 0.11, S * 0.35, S * 0.21, S * 0.65], radius=S * 0.04, fill=c)
    d.rounded_rectangle([S * 0.66, S * 0.26, S * 0.78, S * 0.74], radius=S * 0.05, fill=c)
    d.rounded_rectangle([S * 0.79, S * 0.35, S * 0.89, S * 0.65], radius=S * 0.04, fill=c)


def ic_bio(d, S, c):
    w = int(S * 0.085)
    d.arc([S * 0.14, S * 0.14, S * 0.86, S * 0.86], start=130, end=50, fill=c, width=w)
    pts = [(S * 0.26, S * 0.54), (S * 0.38, S * 0.54), (S * 0.45, S * 0.32), (S * 0.55, S * 0.68), (S * 0.62, S * 0.50), (S * 0.74, S * 0.50)]
    d.line(pts, fill=c, width=int(S * 0.075), joint="curve")


def ic_rhythm(d, S, c):
    w = int(S * 0.08)
    d.ellipse([S * 0.16, S * 0.16, S * 0.84, S * 0.84], outline=c, width=w)
    d.line([(S * 0.5, S * 0.30), (S * 0.5, S * 0.52), (S * 0.67, S * 0.62)], fill=c, width=w, joint="curve")


def ic_mind(d, S, c):
    w = int(S * 0.08)
    # Calm sparkle / lotus breathing emblem
    d.ellipse([S * 0.28, S * 0.28, S * 0.72, S * 0.72], outline=c, width=w)
    d.ellipse([S * 0.43, S * 0.43, S * 0.57, S * 0.57], fill=c)
    for ang in range(0, 360, 90):
        rad = math.radians(ang)
        x0 = S * 0.5 + math.cos(rad) * S * 0.30
        y0 = S * 0.5 + math.sin(rad) * S * 0.30
        x1 = S * 0.5 + math.cos(rad) * S * 0.40
        y1 = S * 0.5 + math.sin(rad) * S * 0.40
        d.line([(x0, y0), (x1, y1)], fill=c, width=w)


def ic_imu(d, S, c):
    w = int(S * 0.08)
    d.line([(S * 0.16, S * 0.68), (S * 0.32, S * 0.30), (S * 0.48, S * 0.70), (S * 0.66, S * 0.26), (S * 0.84, S * 0.52)], fill=c, width=w, joint="curve")


def ic_sun(d, S, c):
    w = int(S * 0.08)
    d.ellipse([S * 0.31, S * 0.31, S * 0.69, S * 0.69], fill=c)
    for ang in range(0, 360, 45):
        rad = math.radians(ang)
        x0 = S * 0.5 + math.cos(rad) * S * 0.28
        y0 = S * 0.5 + math.sin(rad) * S * 0.28
        x1 = S * 0.5 + math.cos(rad) * S * 0.43
        y1 = S * 0.5 + math.sin(rad) * S * 0.43
        d.line([(x0, y0), (x1, y1)], fill=c, width=w)


def generate_icons():
    off = (142, 142, 147, 255)
    tabs = [
        ("tab_gym", ic_gym, (48, 209, 88, 255)),
        ("tab_bio", ic_bio, (10, 132, 255, 255)),
        ("tab_rhythm", ic_rhythm, (162, 145, 255, 255)),
        ("tab_mind", ic_mind, (64, 200, 224, 255)),
    ]
    for name, fn, on_c in tabs:
        draw_icon_8x(name, fn, off, 64)
        draw_icon_8x(name + "_on", fn, on_c, 64)
    draw_icon_8x("imu_on", ic_imu, (48, 209, 88, 255), 48)
    draw_icon_8x("imu_off", ic_imu, off, 48)
    draw_icon_8x("sun_10m", ic_sun, (255, 196, 61, 255), 64)
    print("Generated 8x supersampled tab, IMU & sun icons.")


def main():
    ensure_dirs()
    generate_app_icon()
    generate_cards()
    generate_icons()
    print("ALL VISUAL ASSETS DONE.")


if __name__ == "__main__":
    main()
