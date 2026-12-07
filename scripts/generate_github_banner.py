"""Generate the flagship Siraj v5.0 Multi-Module Kotlin Native GitHub Hero Banner (1600x640)."""

from __future__ import annotations

import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ICON_PATH = ROOT / "website" / "assets" / "icon.png"
FONT_BOLD = ROOT / "core" / "ui" / "src" / "main" / "res" / "font" / "readex_pro_bold.ttf"
FONT_SEMI = ROOT / "core" / "ui" / "src" / "main" / "res" / "font" / "readex_pro_semibold.ttf"
FONT_BODY = ROOT / "core" / "ui" / "src" / "main" / "res" / "font" / "ibm_plex_sans_arabic_medium.ttf"
OUT_PATH = ROOT / "docs" / "images" / "siraj-v5-hero-banner.png"

W, H = 1600, 640


def make_glow(w: int, h: int, cx: float, cy: float, r: float, color: tuple[int, int, int], alpha: int) -> Image.Image:
    sw, sh = 200, 80
    sx, sy = sw / w, sh / h
    gx, gy = cx * sx, cy * sy
    gr = max(1.0, r * sx)
    img = Image.new("RGBA", (sw, sh), (0, 0, 0, 0))
    px = img.load()
    for y in range(sh):
        for x in range(sw):
            d = math.hypot((x - gx), (y - gy)) / gr
            if d < 1.0:
                a = int(alpha * ((1.0 - d) ** 2.2))
                if a > 0:
                    px[x, y] = (color[0], color[1], color[2], a)
    return img.resize((w, h), Image.Resampling.BICUBIC)


def draw_centered_text(
    draw: ImageDraw.ImageDraw,
    box: tuple[int, int, int, int],
    text: str,
    font: ImageFont.FreeTypeFont,
    fill: tuple[int, int, int, int],
    y_offset: int = 0,
) -> None:
    x0, y0, x1, y1 = box
    tb = draw.textbbox((0, 0), text, font=font)
    tw, th = tb[2] - tb[0], tb[3] - tb[1]
    tx = x0 + (x1 - x0 - tw) // 2 - tb[0]
    ty = y0 + (y1 - y0 - th) // 2 - tb[1] + y_offset
    draw.text((tx, ty), text, font=font, fill=fill)


def draw_wifi_icon(draw: ImageDraw.ImageDraw, cx: int, cy: int, color: tuple[int, int, int, int]) -> None:
    draw.arc([cx - 10, cy - 8, cx + 10, cy + 12], 215, 325, fill=color, width=2)
    draw.arc([cx - 6, cy - 4, cx + 6, cy + 8], 215, 325, fill=color, width=2)
    draw.ellipse([cx - 2, cy + 3, cx + 2, cy + 7], fill=color)


def draw_search_icon(draw: ImageDraw.ImageDraw, cx: int, cy: int, color: tuple[int, int, int, int]) -> None:
    draw.ellipse([cx - 7, cy - 7, cx + 3, cy + 3], outline=color, width=2)
    draw.line([(cx + 2, cy + 2), (cx + 8, cy + 8)], fill=color, width=2)


def draw_lock_icon(draw: ImageDraw.ImageDraw, cx: int, cy: int, color: tuple[int, int, int, int]) -> None:
    draw.arc([cx - 5, cy - 9, cx + 5, cy + 1], 180, 360, fill=color, width=2)
    draw.rounded_rectangle([cx - 7, cy - 2, cx + 7, cy + 8], radius=3, outline=color, width=2)
    draw.ellipse([cx - 1, cy + 2, cx + 1, cy + 4], fill=color)


def draw_qr_icon(draw: ImageDraw.ImageDraw, cx: int, cy: int, color: tuple[int, int, int, int]) -> None:
    draw.rectangle([cx - 7, cy - 7, cx - 1, cy - 1], outline=color, width=2)
    draw.rectangle([cx + 1, cy - 7, cx + 7, cy - 1], outline=color, width=2)
    draw.rectangle([cx - 7, cy + 1, cx - 1, cy + 7], outline=color, width=2)
    draw.rectangle([cx + 2, cy + 2, cx + 6, cy + 6], fill=color)


def draw_cloud_icon(draw: ImageDraw.ImageDraw, cx: int, cy: int, color: tuple[int, int, int, int]) -> None:
    draw.arc([cx - 10, cy - 4, cx + 2, cy + 8], 100, 290, fill=color, width=2)
    draw.arc([cx - 5, cy - 9, cx + 7, cy + 3], 180, 360, fill=color, width=2)
    draw.arc([cx + 1, cy - 4, cx + 11, cy + 8], 260, 90, fill=color, width=2)
    draw.line([(cx - 6, cy + 8), (cx + 7, cy + 8)], fill=color, width=2)


def main() -> None:
    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    canvas = Image.new("RGBA", (W, H), (8, 12, 24, 255))

    # Rich ambient architectural glows
    canvas = Image.alpha_composite(canvas, make_glow(W, H, 250, 200, 500, (245, 158, 11), 66))
    canvas = Image.alpha_composite(canvas, make_glow(W, H, 1290, 320, 480, (45, 212, 191), 54))
    canvas = Image.alpha_composite(canvas, make_glow(W, H, 820, 570, 400, (59, 130, 246), 30))

    # Architectural grid + subtle gold frame
    grid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grid)
    for x in range(40, W, 64):
        gd.line([(x, 0), (x, H)], fill=(255, 255, 255, 9), width=1)
    for y in range(40, H, 64):
        gd.line([(0, y), (W, y)], fill=(255, 255, 255, 9), width=1)
    gd.rounded_rectangle([18, 18, W - 19, H - 19], radius=34, outline=(251, 191, 36, 62), width=2)
    canvas = Image.alpha_composite(canvas, grid)

    d = ImageDraw.Draw(canvas, "RGBA")

    # Glowing Lantern icon with bezel
    icon = Image.open(ICON_PATH).convert("RGBA").resize((124, 124), Image.Resampling.LANCZOS)
    d.rounded_rectangle([84, 82, 224, 222], radius=34, fill=(19, 25, 46, 245), outline=(245, 158, 11, 165), width=2)
    canvas.alpha_composite(icon, (92, 90))
    d = ImageDraw.Draw(canvas, "RGBA")

    f_title = ImageFont.truetype(str(FONT_BOLD), 64)
    f_sub = ImageFont.truetype(str(FONT_SEMI), 24)
    f_pill = ImageFont.truetype(str(FONT_SEMI), 17)
    f_metric_num = ImageFont.truetype(str(FONT_BOLD), 36)
    f_metric_lbl = ImageFont.truetype(str(FONT_BODY), 16)
    f_small = ImageFont.truetype(str(FONT_SEMI), 14)
    f_badge = ImageFont.truetype(str(FONT_BOLD), 13)

    # Top release pill
    d.rounded_rectangle([248, 92, 650, 130], radius=19, fill=(13, 62, 64, 235), outline=(45, 212, 191, 195), width=1)
    d.ellipse([264, 106, 274, 116], fill=(45, 212, 191, 255))
    d.text((284, 98), "v5.0.0  ·  6-MODULE KOTLIN NATIVE", font=f_pill, fill=(153, 246, 228, 255))

    # Main brand title & subtitle
    d.text((248, 142), "SIRAJ MESSENGER", font=f_title, fill=(248, 245, 238, 255))
    d.text((88, 252), "Arabic-First RTL · Room SQLite · Keystore AES-256-GCM · Cloud & LAN", font=f_sub, fill=(184, 196, 224, 255))

    # 3 high-contrast architectural stat cards
    metrics = [
        ("2.64 MB", "6-Module R8 Release APK", (245, 158, 11)),
        ("AES-256", "Keystore + PBKDF2 120k", (45, 212, 191)),
        ("Room DB", "Outbox + Swipe-Reply UI", (96, 165, 250)),
    ]
    mx = 88
    for num, lbl, accent in metrics:
        d.rounded_rectangle([mx, 324, mx + 268, 438], radius=22, fill=(18, 24, 46, 248), outline=(52, 66, 108, 235), width=1)
        d.rounded_rectangle([mx + 18, 344, mx + 24, 418], radius=3, fill=(*accent, 255))
        d.text((mx + 38, 340), num, font=f_metric_num, fill=(255, 251, 240, 255))
        d.text((mx + 38, 392), lbl, font=f_metric_lbl, fill=(166, 178, 208, 255))
        mx += 288

    # High-contrast dark slate tech pills
    pills = ["Kotlin 2.1", "Compose M3", "Room SQLite", "DataStore", "WorkManager", "Supabase RLS", "LAN NSD", "MIT"]
    px_x = 88
    for text in pills:
        bbox = d.textbbox((0, 0), text, font=f_small)
        tw = bbox[2] - bbox[0]
        pw = tw + 24
        d.rounded_rectangle([px_x, 484, px_x + pw, 520], radius=18, fill=(23, 32, 58, 248), outline=(74, 92, 140, 215), width=1)
        draw_centered_text(d, (px_x, 484, px_x + pw, 520), text, f_small, (232, 238, 248, 255))
        px_x += pw + 8

    # Right-side stylized Android phone UI showcase card
    px0, py0, px1, py1 = 1040, 56, 1518, 584
    d.rounded_rectangle([px0, py0, px1, py1], radius=38, fill=(13, 18, 35, 252), outline=(245, 158, 11, 140), width=2)
    d.rounded_rectangle([px0 + 188, py0 + 16, px1 - 188, py0 + 23], radius=4, fill=(56, 68, 104, 210))

    # Phone header bar + centered v5.0 LIVE badge
    d.text((px0 + 28, py0 + 44), "SIRAJ v5.0 · LIVE", font=f_small, fill=(251, 191, 36, 255))
    ob0, ob1 = px1 - 126, px1 - 26
    d.rounded_rectangle([ob0, py0 + 38, ob1, py0 + 66], radius=14, fill=(13, 62, 64, 245), outline=(45, 212, 191, 195), width=1)
    d.ellipse([ob0 + 12, py0 + 48, ob0 + 20, py0 + 56], fill=(45, 212, 191, 255))
    draw_centered_text(d, (ob0 + 18, py0 + 38, ob1 - 4, py0 + 66), "SYNCED", f_badge, (153, 246, 228, 255))

    # Quick dock 4 tiles inside phone
    dock_items = [
        ("LAN NSD", (45, 212, 191), (15, 58, 66), draw_wifi_icon),
        ("SEARCH", (96, 165, 250), (22, 44, 82), draw_search_icon),
        ("VAULT", (251, 191, 36), (62, 46, 20), draw_lock_icon),
        ("QR ID", (245, 158, 11), (62, 42, 18), draw_qr_icon),
    ]
    dx = px0 + 28
    for dl, fg_col, bg_col, icon_fn in dock_items:
        d.rounded_rectangle([dx, py0 + 84, dx + 98, py0 + 150], radius=16, fill=(22, 30, 56, 250), outline=(52, 66, 108, 220), width=1)
        d.ellipse([dx + 33, py0 + 93, dx + 65, py0 + 125], fill=(*bg_col, 255), outline=(*fg_col, 220), width=2)
        icon_fn(d, dx + 49, py0 + 109, (*fg_col, 255))
        draw_centered_text(d, (dx, py0 + 127, dx + 98, py0 + 148), dl, f_badge, (226, 232, 244, 255))
        dx += 108

    # Stylized v5.0 chat/feature stream cards inside phone
    rows = [
        ("Cloud + Auto-Reconnect", "Supabase RLS + WorkManager", (45, 212, 191), (14, 58, 64), "LIVE", draw_cloud_icon),
        ("Swipe-Reply & Drafts", "Edit, Delete, Forward & Pin", (96, 165, 250), (22, 44, 82), "v5.0", draw_search_icon),
        ("Keystore & AES-256", "PBKDF2 120k + FLAG_SECURE", (251, 191, 36), (58, 44, 20), "SAFE", draw_lock_icon),
    ]
    ry = py0 + 170
    for rtitle, rsub, rcol, rbg, rbadge, icon_fn in rows:
        d.rounded_rectangle([px0 + 28, ry, px1 - 28, ry + 76], radius=18, fill=(21, 28, 52, 250), outline=(48, 62, 102, 215), width=1)
        d.rounded_rectangle([px0 + 42, ry + 15, px0 + 88, ry + 61], radius=14, fill=(*rbg, 255), outline=(*rcol, 220), width=2)
        icon_fn(d, px0 + 65, ry + 38, (*rcol, 255))
        d.text((px0 + 102, ry + 14), rtitle, font=f_pill, fill=(248, 245, 238, 255))
        d.text((px0 + 102, ry + 43), rsub, font=f_small, fill=(160, 174, 206, 255))
        d.rounded_rectangle([px1 - 98, ry + 24, px1 - 40, ry + 52], radius=14, fill=(*rbg, 255), outline=(*rcol, 195), width=1)
        draw_centered_text(d, (px1 - 98, ry + 24, px1 - 40, ry + 52), rbadge, f_badge, (*rcol, 255))
        ry += 88

    # Floating bottom navigation pill inside phone
    d.rounded_rectangle([px0 + 26, py1 - 68, px1 - 26, py1 - 18], radius=22, fill=(20, 27, 50, 252), outline=(64, 80, 124, 225), width=1)
    d.rounded_rectangle([px0 + 34, py1 - 61, px0 + 136, py1 - 25], radius=16, fill=(245, 158, 11, 255))
    tabs = ["CHATS", "LAN", "FEED", "PREFS"]
    tx = px0 + 34
    for idx, tlbl in enumerate(tabs):
        color = (11, 16, 33, 255) if idx == 0 else (170, 184, 214, 255)
        draw_centered_text(d, (tx, py1 - 61, tx + 102, py1 - 25), tlbl, f_badge, color)
        tx += 105

    canvas.convert("RGB").save(OUT_PATH, "PNG", optimize=True)
    print(f"Generated {OUT_PATH} ({OUT_PATH.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
