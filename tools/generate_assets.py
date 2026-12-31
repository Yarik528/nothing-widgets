#!/usr/bin/env python3
"""Generates static assets for Nothing Widgets: widget provider XML, vector icons,
adaptive launcher icon and launcher previews (drawn with the same 5x7 dot glyphs).

Run from the repository root:  python3 tools/generate_assets.py
"""
import math
import re
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"
KOTLIN_FONT = ROOT / "app" / "src" / "main" / "java" / "dev" / "nothingwidgets" / "app" / "dot" / "DotFont.kt"

DARK_BG = (22, 22, 22)
LIGHT_FG = (242, 242, 242)
SECONDARY = (154, 154, 154)
RED = (215, 25, 33)

# --------------------------------------------------------------------------------------
# Dot glyphs (shared with the Kotlin DotFont so previews match the real widgets)
# --------------------------------------------------------------------------------------
GLYPHS = {}
for key, rows in re.findall(r"'(.)' to \"([01 ]{7,})\"", KOTLIN_FONT.read_text(encoding="utf-8")):
    GLYPHS[key.upper()] = rows.split()
GLYPHS["\u00b0"] = GLYPHS.get("\u00b0") or GLYPHS["?"]


def dot_text(draw, text, x, y, cell, color):
    r = cell * 0.35
    for i, ch in enumerate(text):
        rows = GLYPHS.get(ch.upper(), GLYPHS["?"])
        for row, bits in enumerate(rows):
            for col, bit in enumerate(bits):
                if bit == "1":
                    cx = x + (i * 6 + col) * cell + r
                    cy = y + row * cell + r
                    draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)


def dot_width(text, cell):
    return (len(text) * 6 - 1) * cell


def dot_text_centered(draw, text, cx, y, cell, color):
    dot_text(draw, text, cx - dot_width(text, cell) / 2, y, cell, color)


def mono(size):
    return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf", size)


def sans(size):
    return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", size)


def tile(w, h, radius=None):
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=radius or 44, fill=DARK_BG)
    return img, d


def label(d, xy, text, size, color=SECONDARY, font=None, anchor="la"):
    d.text(xy, text, font=font or mono(size), fill=color, anchor=anchor)


def battery_art(d, x, y, h, level=75):
    w = int(h * 0.52)
    fg = LIGHT_FG
    d.rounded_rectangle([x + w * 0.36, y, x + w * 0.64, y + h * 0.12], radius=6, fill=fg)
    d.rounded_rectangle([x, y + h * 0.1, x + w, y + h], radius=w * 0.22, outline=fg, width=max(2, int(h * 0.035)))
    fill_h = (h * 0.9) * level / 100
    d.rounded_rectangle([x + 6, y + h - 6 - fill_h, x + w - 6, y + h - 6], radius=w * 0.15, fill=RED)
    ey = y + h * 0.55
    d.ellipse([x + w * 0.3, ey, x + w * 0.3 + h * 0.03, ey + h * 0.03], fill=fg)
    d.ellipse([x + w * 0.62, ey, x + w * 0.62 + h * 0.03, ey + h * 0.03], fill=fg)
    d.arc([x + w * 0.36, ey, x + w * 0.64, ey + h * 0.09], 20, 160, fill=fg, width=max(2, int(h * 0.016)))


def analog(d, cx, cy, r):
    for i in range(60):
        a = i / 60 * 2 * math.pi - math.pi / 2
        major = i % 5 == 0
        rr = r * (0.046 if major else 0.02)
        color = RED if i % 15 == 0 else LIGHT_FG
        px, py = cx + math.cos(a) * r, cy + math.sin(a) * r
        d.ellipse([px - rr, py - rr, px + rr, py + rr], fill=color)
    hands = [(10.17, 0.5, r * 0.05), (2.5, 0.78, r * 0.035)]
    for hours, length, width in hands:
        a = hours / 12 * 2 * math.pi - math.pi / 2
        d.line([cx - math.cos(a) * r * 0.1, cy - math.sin(a) * r * 0.1, cx + math.cos(a) * r * length, cy + math.sin(a) * r * length], fill=LIGHT_FG, width=int(width))
    a = 2.5 / 60 * 2 * math.pi - math.pi / 2
    d.line([cx, cy, cx + math.cos(a) * r * 0.88, cy + math.sin(a) * r * 0.88], fill=RED, width=3)
    d.ellipse([cx - 5, cy - 5, cx + 5, cy + 5], fill=RED)


# --------------------------------------------------------------------------------------
# Widget provider descriptors
# --------------------------------------------------------------------------------------
PROVIDERS = {
    # name: (minW, minH, minResizeW, minResizeH, cells W, cells H)
    "clock": (110, 110, 110, 110, 2, 2),
    "analog": (110, 110, 110, 110, 2, 2),
    "weather": (110, 110, 110, 110, 4, 2),
    "battery": (110, 110, 110, 110, 2, 2),
    "list": (110, 110, 110, 110, 4, 2),
    "quote": (110, 110, 110, 110, 2, 2),
    "steps": (110, 110, 110, 110, 2, 2),
    "photo": (110, 110, 110, 110, 2, 2),
    "toggles": (110, 40, 110, 40, 4, 1),
}


def write_providers():
    xml_dir = RES / "xml"
    xml_dir.mkdir(parents=True, exist_ok=True)
    for name, (w, h, rw, rh, cw, ch) in PROVIDERS.items():
        body = f"""<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:minWidth="{w}dp"
    android:minHeight="{h}dp"
    android:minResizeWidth="{rw}dp"
    android:minResizeHeight="{rh}dp"
    android:targetCellWidth="{cw}"
    android:targetCellHeight="{ch}"
    android:updatePeriodMillis="1800000"
    android:initialLayout="@layout/glance_default_loading_layout"
    android:previewImage="@drawable/preview_{name}"
    android:configure="dev.nothingwidgets.app.MainActivity"
    android:resizeMode="horizontal|vertical"
    android:widgetCategory="home_screen"
    android:widgetFeatures="reconfigurable|configuration_optional"
    android:description="@string/widget_{name}_desc" />
"""
        (xml_dir / f"widget_{name}_info.xml").write_text(body, encoding="utf-8")


# --------------------------------------------------------------------------------------
# Vector icons (24dp Material-style paths)
# --------------------------------------------------------------------------------------
ICONS = {
    "ic_bluetooth": ("FFFFFF", "M14.24,12.01l2.32,2.32c0.28,-0.72 0.44,-1.51 0.44,-2.33 0,-0.82 -0.16,-1.59 -0.43,-2.31l-2.33,2.32zM19.53,6.71l-1.26,1.26c0.63,1.21 0.98,2.57 0.98,4.02s-0.36,2.82 -0.98,4.02l1.2,1.2c0.97,-1.54 1.54,-3.36 1.54,-5.31 -0.01,-1.89 -0.55,-3.67 -1.48,-5.19zM15.71,7.71L10,2L9,2v7.59L4.41,5 3,6.41 8.59,12 3,17.59 4.41,19 9,14.41L9,22h1l5.71,-5.71 -4.3,-4.29 4.3,-4.29zM11,5.83l1.88,1.88L11,9.59L11,5.83zM12.88,16.29L11,18.17v-3.76l1.88,1.88z"),
    "ic_wifi": ("FFFFFF", "M1,9l2,2c4.97,-4.97 13.03,-4.97 18,0l2,-2C16.93,2.93 7.08,2.93 1,9zM9,17l3,3 3,-3c-1.65,-1.66 -4.34,-1.66 -6,0zM5,13l2,2c2.76,-2.76 7.24,-2.76 10,0l2,-2C15.14,9.14 8.87,9.14 5,13z"),
    "ic_flashlight": ("FFFFFF", "M6,2h12v2.5l-4,4V20a2,2 0 0,1 -2,2 2,2 0 0,1 -2,-2V8.5l-4,-4zM12,11a1.3,1.3 0 0,0 -1.3,1.3 1.3,1.3 0 0,0 1.3,1.3 1.3,1.3 0 0,0 1.3,-1.3A1.3,1.3 0 0,0 12,11z"),
    "ic_photo": ("FFFFFF", "M21,19V5c0,-1.1 -0.9,-2 -2,-2H5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2zM8.5,13.5l2.5,3.01L14.5,12l4.5,6H5l3.5,-4.5z"),
}


def write_icons():
    drawable = RES / "drawable"
    drawable.mkdir(parents=True, exist_ok=True)
    for name, (_, path) in ICONS.items():
        (drawable / f"{name}.xml").write_text(
            f"""<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="{path}" />
</vector>
""",
            encoding="utf-8",
        )


def write_launcher_icon():
    drawable = RES / "drawable"
    mipmap = RES / "mipmap-anydpi"
    mipmap.mkdir(parents=True, exist_ok=True)
    rows = GLYPHS["N"]
    cell, r = 8.0, 2.9
    x0, y0 = 54 - 2.5 * cell, 54 - 3.5 * cell
    paths = []
    for row, bits in enumerate(rows):
        for col, bit in enumerate(bits):
            if bit == "1":
                cx, cy = x0 + col * cell + cell / 2, y0 + row * cell + cell / 2
                paths.append(
                    f'<path android:fillColor="#FFF2F2F2" android:pathData="M{cx:.1f},{cy:.1f} '
                    f"m{-r:.1f},0 a{r:.1f},{r:.1f} 0 1,0 {2*r:.1f},0 a{r:.1f},{r:.1f} 0 1,0 {-2*r:.1f},0\" />"
                )
    (drawable / "ic_launcher_foreground.xml").write_text(
        f"""<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    {chr(10).join('    ' + p for p in paths)}
</vector>
""",
        encoding="utf-8",
    )
    (drawable / "ic_launcher_background.xml").write_text(
        """<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FF161616"
        android:pathData="M0,0h108v108h-108z" />
</vector>
""",
        encoding="utf-8",
    )
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        (mipmap / name).write_text(
            """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
""",
            encoding="utf-8",
        )


# --------------------------------------------------------------------------------------
# Launcher previews
# --------------------------------------------------------------------------------------
def write_previews():
    out = RES / "drawable-nodpi"
    out.mkdir(parents=True, exist_ok=True)
    S = 2  # supersampling factor for anti-aliasing

    def save(img, name):
        img = img.resize((img.width // S, img.height // S), Image.LANCZOS)
        img.save(out / f"preview_{name}.png", optimize=True)

    # 2x2 = 150x150 dp, 4x2 = 300x150 dp at 2 px/dp, supersampled
    sq = (300 * S, 300 * S)
    wide = (600 * S, 300 * S)
    p = 36 * S

    # Clock
    img, d = tile(*sq)
    cell = 12 * S
    dot_text_centered(d, "02", 150 * S, 52 * S, cell, LIGHT_FG)
    dot_text_centered(d, "30", 150 * S, 52 * S + 8 * cell, cell, LIGHT_FG)
    label(d, (150 * S, 250 * S), "THU 31 JAN", 15 * S, anchor="ma")
    save(img, "clock")

    # Analog clock
    img, d = tile(*sq, radius=300 * S)
    analog(d, 150 * S, 150 * S, 118 * S)
    save(img, "analog")

    # Weather
    img, d = tile(*wide)
    cell = 11 * S
    dot_text(d, "18\u00b0", p, p, cell, LIGHT_FG)
    label(d, (p, p + 8 * cell), "LONDON", 12 * S, RED)
    label(d, (p, p + 8 * cell + 18 * S), "Mainly clear", 15 * S, SECONDARY, sans(15 * S))
    x = 300 * S
    for i, (k, v) in enumerate([("FEELS LIKE", "16\u00b0"), ("HIGH / LOW", "21\u00b0 / 12\u00b0"), ("HUMIDITY", "55%"), ("WIND", "14 km/h")]):
        label(d, (x, p + i * 26 * S), k, 12 * S)
        label(d, (600 * S - p, p + i * 26 * S), v, 12 * S, LIGHT_FG, anchor="ra")
    save(img, "weather")

    # Battery
    img, d = tile(*sq)
    cell = 7 * S
    dot_text(d, "75%", p, p + 6 * S, cell, LIGHT_FG)
    battery_art(d, 300 * S - p - 50 * S, p, 96 * S)
    label(d, (150 * S, 200 * S), "STILL GOING STRONG", 11 * S, RED, anchor="ma")
    for i in range(10):
        cx, cy, r = 66 * S + i * 19 * S, 232 * S, 5 * S
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=LIGHT_FG if i < 7 else (70, 70, 70))
    save(img, "battery")

    # List
    img, d = tile(*wide)
    label(d, (p, p), "LIST", 14 * S, LIGHT_FG)
    label(d, (600 * S - p, p), "1/3", 14 * S, anchor="ra")
    for i, (text, done) in enumerate([("Wake up early", False), ("Check phone for updates", True), ("Go for a short walk", False)]):
        y = p + 40 * S + i * 44 * S
        if done:
            d.rounded_rectangle([p, y, p + 18 * S, y + 18 * S], radius=4 * S, fill=RED)
        else:
            d.rounded_rectangle([p, y, p + 18 * S, y + 18 * S], radius=4 * S, outline=LIGHT_FG, width=2 * S)
        label(d, (p + 34 * S, y + 9 * S), text, 16 * S, SECONDARY if done else LIGHT_FG, sans(16 * S), anchor="lm")
        if done:
            d.line([p + 34 * S, y + 9 * S, p + 34 * S + d.textlength(text, font=sans(16 * S)), y + 9 * S], fill=SECONDARY, width=2 * S)
    save(img, "list")

    # Quote (light tile like the reference)
    img = Image.new("RGBA", sq, (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, sq[0] - 1, sq[1] - 1], radius=44 * S, fill=(243, 241, 236))
    q = sans(19 * S)
    for i, line in enumerate(["\u201cDon't count the", "days; make the", "days count.\u201d"]):
        d.text((150 * S, 96 * S + i * 30 * S), line, font=q, fill=(27, 27, 27), anchor="ma")
    label(d, (150 * S, 236 * S), "\u2014 MUHAMMAD ALI", 11 * S, (107, 107, 107), anchor="ma")
    save(img, "quote")

    # Steps
    img, d = tile(*sq)
    cell = 13 * S
    dot_text_centered(d, "3,200", 150 * S, 96 * S, 9 * S, LIGHT_FG)
    label(d, (150 * S, 196 * S), "STEPS TODAY", 12 * S, RED, anchor="ma")
    for i in range(10):
        cx, cy, r = 66 * S + i * 19 * S, 232 * S, 5 * S
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=LIGHT_FG if i < 4 else (70, 70, 70))
    save(img, "steps")

    # Photo (simple landscape placeholder)
    mask = Image.new("L", sq, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, sq[0] - 1, sq[1] - 1], radius=44 * S, fill=255)
    img = Image.new("RGBA", sq, (0, 0, 0, 0))
    grad = Image.new("RGBA", sq)
    gd = ImageDraw.Draw(grad)
    for y in range(sq[1]):
        t = y / sq[1]
        gd.line([(0, y), (sq[0], y)], fill=(int(90 - 60 * t), int(120 - 40 * t), int(160 + 40 * t), 255))
    d = ImageDraw.Draw(grad)
    d.ellipse([190 * S, 50 * S, 250 * S, 110 * S], fill=(245, 240, 225, 255))
    d.polygon([(0, 300 * S), (120 * S, 160 * S), (220 * S, 300 * S)], fill=(52, 60, 66, 255))
    d.polygon([(130 * S, 300 * S), (250 * S, 185 * S), (300 * S, 240 * S), (300 * S, 300 * S)], fill=(78, 88, 94, 255))
    img.paste(grad, (0, 0), mask)
    save(img, "photo")

    # Toggles (4x1)
    img, d = tile(600 * S, 120 * S, radius=120 * S)
    for i, (cx, active) in enumerate([(130 * S, False), (300 * S, True), (470 * S, True)]):
        r = 40 * S
        d.ellipse([cx - r, 60 * S - r, cx + r, 60 * S + r], fill=RED if active else LIGHT_FG)
        inner = (22, 22, 22) if active else (22, 22, 22)
        # torch
        if i == 0:
            d.rectangle([cx - 8 * S, 40 * S, cx + 8 * S, 58 * S], fill=inner)
            d.rectangle([cx - 12 * S, 32 * S, cx + 12 * S, 40 * S], fill=inner)
        # bluetooth
        if i == 1:
            d.line([cx - 10 * S, 36 * S, cx + 10 * S, 84 * S], fill=inner, width=4 * S)
            d.line([cx + 10 * S, 36 * S, cx - 10 * S, 84 * S], fill=inner, width=4 * S)
            d.line([cx - 10 * S, 36 * S, cx, 48 * S], fill=inner, width=4 * S)
            d.line([cx + 10 * S, 36 * S, cx, 48 * S], fill=inner, width=4 * S)
        # wifi
        if i == 2:
            for k, rr in enumerate([28 * S, 19 * S, 10 * S]):
                d.arc([cx - rr, 60 * S - rr + 12 * S, cx + rr, 60 * S + rr + 12 * S], 225, 315, fill=inner, width=5 * S)
            d.ellipse([cx - 4 * S, 76 * S, cx + 4 * S, 84 * S], fill=inner)
    save(img, "toggles")


if __name__ == "__main__":
    write_providers()
    write_icons()
    write_launcher_icon()
    write_previews()
    print("assets written to", RES)
