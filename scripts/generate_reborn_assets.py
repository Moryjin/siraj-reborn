from __future__ import annotations

import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent

# Palette: Electric Pulse Messenger
BG_DARK = (9, 12, 22)
SURFACE_DARK = (18, 23, 40)
ELEV_DARK = (26, 34, 56)
BORDER_DARK = (44, 56, 88)
COBALT = (0, 132, 255)
COBALT_BRIGHT = (56, 166, 255)
VIOLET = (124, 58, 237)
MAGENTA = (236, 72, 153)
EMERALD = (34, 197, 94)
AMBER = (245, 158, 11)
CYAN = (34, 211, 238)
TEXT_MAIN = (248, 250, 252)
TEXT_MUTED = (168, 180, 206)
TEXT_DIM = (126, 140, 168)

LIGHT_BG = (246, 248, 252)
LIGHT_CARD = (255, 255, 255)
LIGHT_BORDER = (220, 228, 240)
LIGHT_INK = (15, 23, 42)
LIGHT_MUTED = (78, 90, 114)


def load_font(size: int, weight: str = "regular") -> ImageFont.FreeTypeFont | ImageFont.ImageFont:
    font_dir = ROOT / "core" / "ui" / "src" / "main" / "res" / "font"
    candidates = {
        "bold": [
            font_dir / "readex_pro_bold.ttf",
            font_dir / "ibm_plex_sans_arabic_bold.ttf",
            Path("C:/Windows/Fonts/segoeuib.ttf"),
        ],
        "semibold": [
            font_dir / "readex_pro_semibold.ttf",
            font_dir / "ibm_plex_sans_arabic_semibold.ttf",
            Path("C:/Windows/Fonts/seguisb.ttf"),
        ],
        "medium": [
            font_dir / "ibm_plex_sans_arabic_medium.ttf",
            Path("C:/Windows/Fonts/segoeui.ttf"),
        ],
        "regular": [
            font_dir / "ibm_plex_sans_arabic_regular.ttf",
            Path("C:/Windows/Fonts/segoeui.ttf"),
        ],
    }
    for p in candidates.get(weight, candidates["regular"]):
        if p.exists():
            return ImageFont.truetype(str(p), size=size)
    return ImageFont.load_default()


def draw_radial_glow(canvas: Image.Image, center: tuple[int, int], radius: int, color: tuple[int, int, int], max_alpha: int) -> None:
    overlay = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay)
    cx, cy = center
    steps = 26
    for i in range(steps, 0, -1):
        frac = i / steps
        r = int(radius * frac)
        alpha = int(max_alpha * ((1.0 - frac) ** 2.1))
        if alpha <= 0:
            continue
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(*color, alpha))
    overlay = overlay.filter(ImageFilter.GaussianBlur(radius=max(2, radius // 18)))
    canvas.alpha_composite(overlay)


def draw_text_centered_xy(
    draw: ImageDraw.ImageDraw,
    cx: float,
    cy: float,
    text: str,
    font: ImageFont.ImageFont,
    fill: tuple[int, int, int, int] | tuple[int, int, int],
) -> tuple[int, int]:
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    th = bbox[3] - bbox[1]
    tx = cx - (bbox[0] + bbox[2]) / 2.0
    ty = cy - (bbox[1] + bbox[3]) / 2.0
    draw.text((tx, ty), text, font=font, fill=fill)
    return tw, th


def draw_pill(
    draw: ImageDraw.ImageDraw,
    x: int,
    y: int,
    text: str,
    font: ImageFont.ImageFont,
    fill: tuple[int, int, int, int],
    border: tuple[int, int, int, int],
    text_color: tuple[int, int, int, int],
    pad_x: int = 24,
    pad_y: int = 12,
    border_w: int = 2,
    center_x: int | None = None,
) -> tuple[int, int, int, int]:
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    th = bbox[3] - bbox[1]
    w = tw + pad_x * 2
    h = th + pad_y * 2
    if center_x is not None:
        x = int(center_x - w / 2)
    r = h // 2
    draw.rounded_rectangle((x, y, x + w, y + h), radius=r, fill=fill, outline=border, width=border_w)
    tx = x + w / 2.0 - (bbox[0] + bbox[2]) / 2.0
    ty = y + h / 2.0 - (bbox[1] + bbox[3]) / 2.0
    draw.text((tx, ty), text, font=font, fill=text_color)
    return (x, y, x + w, y + h)


def make_gradient_rect(w: int, h: int, c1: tuple[int, int, int], c2: tuple[int, int, int], c3: tuple[int, int, int] | None = None) -> Image.Image:
    grad = Image.new("RGBA", (w, h), (0, 0, 0, 255))
    px = grad.load()
    denom = max(1, (w - 1) + (h - 1))
    for y in range(h):
        for x in range(w):
            t = (x + y) / denom
            if c3 is None:
                r = int(c1[0] * (1 - t) + c2[0] * t)
                g = int(c1[1] * (1 - t) + c2[1] * t)
                b = int(c1[2] * (1 - t) + c2[2] * t)
            else:
                if t < 0.55:
                    lt = t / 0.55
                    r = int(c1[0] * (1 - lt) + c2[0] * lt)
                    g = int(c1[1] * (1 - lt) + c2[1] * lt)
                    b = int(c1[2] * (1 - lt) + c2[2] * lt)
                else:
                    lt = (t - 0.55) / 0.45
                    r = int(c2[0] * (1 - lt) + c3[0] * lt)
                    g = int(c2[1] * (1 - lt) + c3[1] * lt)
                    b = int(c2[2] * (1 - lt) + c3[2] * lt)
            px[x, y] = (r, g, b, 255)
    return grad


def create_pulse_bubble_emblem(size: int, monochrome: bool = False) -> Image.Image:
    """Messenger speech bubble in Electric Cobalt -> Violet -> Magenta with smooth curved tail, symmetrical bolt, and true alpha-carved active emerald dot."""
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    cx, cy = size * 0.5, size * 0.48
    s = size / 2048.0

    # 1. Speech bubble mask with smooth quadratic Bezier tangent tail
    bubble_mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(bubble_mask)
    rx, ry = 545 * s, 495 * s
    md.ellipse((cx - rx, cy - ry, cx + rx, cy + ry), fill=255)

    # Smooth curved tail (Bezier sample polygon smoothly bridging oval to rounded tip)
    def quad_bez(p0, p1, p2, steps=20):
        pts = []
        for i in range(steps + 1):
            t = i / steps
            u = 1.0 - t
            x = u * u * p0[0] + 2 * u * t * p1[0] + t * t * p2[0]
            y = u * u * p0[1] + 2 * u * t * p1[1] + t * t * p2[1]
            pts.append((x, y))
        return pts

    p_left_join = (cx - 388 * s, cy + 312 * s)
    p_tip_l = (cx - 436 * s, cy + 516 * s)
    p_tip_ctrl = (cx - 446 * s, cy + 548 * s)
    p_tip_r = (cx - 404 * s, cy + 536 * s)
    p_right_join = (cx - 140 * s, cy + 455 * s)
    tail_poly = (
        quad_bez(p_left_join, (cx - 420 * s, cy + 420 * s), p_tip_l, 16)
        + quad_bez(p_tip_l, p_tip_ctrl, p_tip_r, 12)
        + quad_bez(p_tip_r, (cx - 280 * s, cy + 506 * s), p_right_join, 16)
        + [(cx - 220 * s, cy + 340 * s)]
    )
    md.polygon(tail_poly, fill=255)

    # Active emerald dot position — carve true transparent cutout out of bubble alpha mask (zero muddy dark halo!)
    dot_cx, dot_cy = cx + 412 * s, cy - 332 * s
    dot_r = 100 * s
    cutout_r = dot_r + 34 * s
    if not monochrome:
        md.ellipse((dot_cx - cutout_r, dot_cy - cutout_r, dot_cx + cutout_r, dot_cy + cutout_r), fill=0)

    # 100% point-symmetrical Electric Pulse Bolt centered at (cx, cy)
    bolt = [
        (cx - 315 * s, cy + 132 * s),
        (cx - 58 * s, cy - 155 * s),
        (cx + 76 * s, cy - 18 * s),
        (cx + 315 * s, cy - 132 * s),
        (cx + 58 * s, cy + 155 * s),
        (cx - 76 * s, cy + 18 * s),
    ]

    if monochrome:
        md.polygon(bolt, fill=0)
        fill_img = Image.new("RGBA", (size, size), (255, 255, 255, 255))
        fill_img.putalpha(bubble_mask)
        layer.alpha_composite(fill_img)
    else:
        grad = make_gradient_rect(256, 256, COBALT, VIOLET, MAGENTA).resize((size, size), Image.Resampling.BILINEAR)
        grad.putalpha(bubble_mask)
        layer.alpha_composite(grad)

        bd = ImageDraw.Draw(layer)
        bd.polygon(bolt, fill=(255, 255, 255, 255))

        # Smooth emerald gradient active dot (no crude hard highlight circle!)
        dot_size = int(dot_r * 2) + 4
        dot_grad = make_gradient_rect(64, 64, (74, 222, 128), (22, 163, 74)).resize((dot_size, dot_size), Image.Resampling.BILINEAR)
        dot_mask = Image.new("L", (dot_size, dot_size), 0)
        ImageDraw.Draw(dot_mask).ellipse((2, 2, dot_size - 2, dot_size - 2), fill=255)
        dot_grad.putalpha(dot_mask)
        layer.alpha_composite(dot_grad, (int(dot_cx - dot_size / 2), int(dot_cy - dot_size / 2)))

    return layer


def generate_icons() -> None:
    hi = 2048
    bg = Image.new("RGBA", (hi, hi), (*BG_DARK, 255))
    draw_radial_glow(bg, (int(hi * 0.28), int(hi * 0.26)), int(hi * 0.62), COBALT, 110)
    draw_radial_glow(bg, (int(hi * 0.74), int(hi * 0.76)), int(hi * 0.60), MAGENTA, 95)
    draw_radial_glow(bg, (int(hi * 0.50), int(hi * 0.50)), int(hi * 0.46), VIOLET, 80)

    launcher_dir = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
    launcher_dir.mkdir(parents=True, exist_ok=True)
    bg.resize((432, 432), Image.Resampling.LANCZOS).convert("RGB").save(launcher_dir / "ic_launcher_background.png", optimize=True)

    emblem = create_pulse_bubble_emblem(hi, monochrome=False)
    fg_canvas = Image.new("RGBA", (hi, hi), (0, 0, 0, 0))
    scaled_w = int(hi * 0.76)
    off = (hi - scaled_w) // 2
    fg_canvas.alpha_composite(emblem.resize((scaled_w, scaled_w), Image.Resampling.LANCZOS), (off, off))
    fg_canvas.resize((432, 432), Image.Resampling.LANCZOS).save(launcher_dir / "ic_launcher_foreground.png", optimize=True)

    mono_emblem = create_pulse_bubble_emblem(hi, monochrome=True)
    mono_canvas = Image.new("RGBA", (hi, hi), (0, 0, 0, 0))
    mono_canvas.alpha_composite(mono_emblem.resize((scaled_w, scaled_w), Image.Resampling.LANCZOS), (off, off))
    mono_canvas.resize((432, 432), Image.Resampling.LANCZOS).save(launcher_dir / "ic_launcher_monochrome.png", optimize=True)

    # Brand Icon (512x512 rounded squircle) + Circle round icon for mipmap densities
    brand_full = bg.copy()
    be = emblem.resize((int(hi * 0.86), int(hi * 0.86)), Image.Resampling.LANCZOS)
    boff = (hi - be.width) // 2
    brand_full.alpha_composite(be, (boff, boff))

    brand = brand_full.copy()
    mask = Image.new("L", (hi, hi), 0)
    md = ImageDraw.Draw(mask)
    md.rounded_rectangle((36, 36, hi - 36, hi - 36), radius=420, fill=255)
    brand.putalpha(mask)

    rim = Image.new("RGBA", (hi, hi), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rim)
    rd.rounded_rectangle((44, 44, hi - 44, hi - 44), radius=412, outline=(*COBALT_BRIGHT, 145), width=14)
    brand.alpha_composite(rim)

    brand_round = brand_full.copy()
    cmask = Image.new("L", (hi, hi), 0)
    ImageDraw.Draw(cmask).ellipse((36, 36, hi - 36, hi - 36), fill=255)
    brand_round.putalpha(cmask)

    brand_512 = brand.resize((512, 512), Image.Resampling.LANCZOS)
    ui_dir = ROOT / "core" / "ui" / "src" / "main" / "res" / "drawable-nodpi"
    ui_dir.mkdir(parents=True, exist_ok=True)
    brand_512.save(ui_dir / "siraj_brand_icon.png", optimize=True)
    brand_512.save(launcher_dir / "siraj_brand_icon.png", optimize=True)
    brand_512.save(launcher_dir / "splash_icon.png", optimize=True)

    # Update all legacy mipmap densities cleanly
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for dname, px_size in densities.items():
        mdir = ROOT / "app" / "src" / "main" / "res" / f"mipmap-{dname}"
        mdir.mkdir(parents=True, exist_ok=True)
        brand.resize((px_size, px_size), Image.Resampling.LANCZOS).save(mdir / "ic_launcher.png", optimize=True)
        brand_round.resize((px_size, px_size), Image.Resampling.LANCZOS).save(mdir / "ic_launcher_round.png", optimize=True)

    web_assets = ROOT / "website" / "assets"
    web_assets.mkdir(parents=True, exist_ok=True)
    brand_512.save(web_assets / "icon.png", optimize=True)


def draw_phone_shell(
    canvas: Image.Image,
    x: int,
    y: int,
    w: int,
    h: int,
    screen_bg: tuple[int, int, int],
    border_col: tuple[int, int, int] = (54, 66, 98),
    is_light: bool = False,
) -> tuple[int, int, int, int]:
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.rounded_rectangle((x + 10, y + 18, x + w + 10, y + h + 22), radius=54, fill=(0, 0, 0, 145))
    shadow = shadow.filter(ImageFilter.GaussianBlur(radius=22))
    canvas.alpha_composite(shadow)

    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle((x, y, x + w, y + h), radius=52, fill=(14, 18, 30, 255), outline=(*border_col, 255), width=4)
    pad = 14
    sx, sy, sw, sh = x + pad, y + pad, w - pad * 2, h - pad * 2
    d.rounded_rectangle((sx, sy, sx + sw, sy + sh), radius=40, fill=(*screen_bg, 255))

    cam_r = 8
    d.ellipse((sx + sw // 2 - cam_r, sy + 16, sx + sw // 2 + cam_r, sy + 16 + cam_r * 2), fill=(26, 30, 44, 255))
    f_stat = load_font(18, "semibold")
    stat_col = LIGHT_INK if is_light else TEXT_MUTED
    d.text((sx + 26, sy + 14), "09:41", font=f_stat, fill=(*stat_col, 255))
    d.rounded_rectangle((sx + sw - 54, sy + 18, sx + sw - 24, sy + 32), radius=4, outline=(*stat_col, 220), width=2)
    d.rounded_rectangle((sx + sw - 50, sy + 21, sx + sw - 30, sy + 29), radius=2, fill=(*EMERALD, 255))
    return (sx, sy, sw, sh)


def paste_gradient_rounded(
    canvas: Image.Image,
    box: tuple[int, int, int, int],
    radius: int,
    c1: tuple[int, int, int],
    c2: tuple[int, int, int],
    c3: tuple[int, int, int] | None = None,
) -> None:
    x1, y1, x2, y2 = box
    w, h = max(1, x2 - x1), max(1, y2 - y1)
    grad = make_gradient_rect(max(16, w // 4), max(16, h // 4), c1, c2, c3).resize((w, h), Image.Resampling.BILINEAR)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w, h), radius=radius, fill=255)
    grad.putalpha(mask)
    canvas.alpha_composite(grad, (x1, y1))


def generate_hero_banner() -> None:
    W, H = 3200, 1280
    img = Image.new("RGBA", (W, H), (*BG_DARK, 255))
    draw_radial_glow(img, (640, 290), 940, COBALT, 95)
    draw_radial_glow(img, (2450, 700), 980, VIOLET, 115)
    draw_radial_glow(img, (2800, 240), 620, MAGENTA, 75)

    d = ImageDraw.Draw(img)
    for gx in range(160, W, 160):
        d.line([(gx, 0), (gx, H)], fill=(255, 255, 255, 8), width=2)
    for gy in range(160, H, 160):
        d.line([(0, gy), (W, gy)], fill=(255, 255, 255, 8), width=2)
    d.rounded_rectangle((28, 28, W - 28, H - 28), radius=44, outline=(*BORDER_DARK, 190), width=4)

    lx = 148
    f_badge = load_font(27, "bold")
    f_title = load_font(144, "bold")
    f_sub = load_font(52, "semibold")
    f_desc = load_font(37, "regular")
    f_pill = load_font(27, "semibold")

    icon_sm = Image.open(ROOT / "core" / "ui" / "src" / "main" / "res" / "drawable-nodpi" / "siraj_brand_icon.png").convert("RGBA").resize((124, 124), Image.Resampling.LANCZOS)
    img.alpha_composite(icon_sm, (lx, 128))

    draw_pill(
        d,
        lx + 154,
        158,
        "v1.0.0  •  ELECTRIC PULSE MESSENGER EDITION",
        f_badge,
        fill=(18, 34, 62, 255),
        border=(*COBALT_BRIGHT, 220),
        text_color=(186, 224, 255, 255),
        pad_x=32,
        pad_y=16,
        border_w=3,
    )

    d.text((lx, 288), "Siraj Reborn", font=f_title, fill=(*TEXT_MAIN, 255))
    d.text((lx + 6, 472), "Messenger Experience • Connected 100% to Siraj", font=f_sub, fill=(*COBALT_BRIGHT, 255))
    d.text((lx + 6, 574), "Active Now & 24h Bubble Notes, 8 Per-Chat Gradient Themes,", font=f_desc, fill=(204, 214, 234, 255))
    d.text((lx + 6, 632), "Vanish Mode + 100 Screenshot Roasts, Polls, Gift Wrap & Bubbles.", font=f_desc, fill=(204, 214, 234, 255))

    py1 = 758
    p1 = draw_pill(d, lx, py1, "Live Siraj Sync + Tink E2EE", f_pill, (*ELEV_DARK, 255), (*COBALT, 200), (*TEXT_MAIN, 255), 30, 17, 3)
    p2 = draw_pill(d, p1[2] + 22, py1, "8 Chat Themes", f_pill, (36, 22, 62, 255), (*MAGENTA, 195), (251, 207, 232, 255), 30, 17, 3)
    draw_pill(d, p2[2] + 22, py1, "Vanish + 100 Roasts", f_pill, (*ELEV_DARK, 255), (*VIOLET, 200), (*TEXT_MAIN, 255), 30, 17, 3)

    py2 = 858
    p4 = draw_pill(d, lx, py2, "Gift Wrap • Spoiler • Live Polls", f_pill, (16, 44, 34, 255), (*EMERALD, 195), (167, 243, 208, 255), 30, 17, 3)
    draw_pill(d, p4[2] + 22, py2, "Chat Bubbles + WebRTC + LAN", f_pill, (16, 36, 56, 255), (*CYAN, 205), (186, 238, 252, 255), 30, 17, 3)

    d.line([(lx, 1018), (1500, 1018)], fill=(*BORDER_DARK, 210), width=3)
    d.text((lx, 1056), "6 Native Kotlin Modules  •  Android Bubbles API  •  1x/1.5x/2x Voice  •  Zero Ads", font=load_font(27, "medium"), fill=(176, 188, 212, 255))

    # RIGHT FLAGSHIP PHONE (strictly non-overlapping floating cards!)
    px, py, pw, ph = 2035, 118, 595, 1044
    sx, sy, sw, sh = draw_phone_shell(img, px, py, pw, ph, BG_DARK, border_col=(68, 86, 132))
    d = ImageDraw.Draw(img)

    # Phone Header
    d.text((sx + 32, sy + 68), "Chats", font=load_font(42, "bold"), fill=(*TEXT_MAIN, 255))
    draw_pill(d, sx + sw - 196, sy + 72, "Siraj Sync", load_font(20, "bold"), (16, 44, 34, 255), (*EMERALD, 210), (*EMERALD, 255), 18, 9, 2)

    # Active Now & Floating Thought Bubbles Rail (generous horizontal padding!)
    peers = [("You", "Coding", COBALT), ("Amina", "Coffee", VIOLET), ("Omar", "Online", MAGENTA), ("Lina", "Music", EMERALD)]
    for idx, (pname, note, col) in enumerate(peers):
        acx = sx + 82 + idx * 134
        acy = sy + 218
        draw_pill(d, 0, sy + 144, note, load_font(15, "semibold"), (*ELEV_DARK, 255), (*col, 205), (*TEXT_MAIN, 255), 18, 7, 2, center_x=acx)
        # Ring + Avatar
        d.ellipse((acx - 40, acy - 40, acx + 40, acy + 40), outline=(*col, 240), width=4)
        d.ellipse((acx - 32, acy - 32, acx + 32, acy + 32), fill=(*col, 255))
        draw_text_centered_xy(d, acx, acy, pname[0], load_font(28, "bold"), (255, 255, 255, 255))
        # Green Active Dot
        d.ellipse((acx + 18, acy + 18, acx + 38, acy + 38), fill=(*EMERALD, 255), outline=(*BG_DARK, 255), width=3)
        draw_text_centered_xy(d, acx, acy + 56, pname, load_font(18, "medium"), (*TEXT_MUTED, 255))

    # Chat Stream preview inside Hero Phone
    # Incoming bubble
    d.rounded_rectangle((sx + 28, sy + 328, sx + 430, sy + 422), radius=28, fill=(*ELEV_DARK, 255))
    d.text((sx + 52, sy + 350), "Just joined from Siraj v6!", font=load_font(24, "semibold"), fill=(*TEXT_MAIN, 255))
    d.text((sx + 52, sy + 384), "Does Reborn sync live?", font=load_font(21, "regular"), fill=(*TEXT_MUTED, 255))

    # Outgoing Gradient Bubble (Cobalt -> Violet)
    paste_gradient_rounded(img, (sx + 115, sy + 448, sx + sw - 28, sy + 560), 28, COBALT, VIOLET)
    d = ImageDraw.Draw(img)
    d.text((sx + 142, sy + 470), "100% live + Tink E2EE!", font=load_font(24, "bold"), fill=(255, 255, 255, 255))
    d.text((sx + 142, sy + 506), "Try tapping this Gift Wrap:", font=load_font(21, "regular"), fill=(230, 238, 255, 255))

    # Gift Wrap Interactive Card
    paste_gradient_rounded(img, (sx + 145, sy + 584, sx + sw - 28, sy + 696), 28, VIOLET, MAGENTA, AMBER)
    d = ImageDraw.Draw(img)
    d.text((sx + 174, sy + 608), "GIFT WRAP MESSAGE", font=load_font(22, "bold"), fill=(255, 255, 255, 255))
    d.text((sx + 174, sy + 644), "Tap to unwrap surprise!", font=load_font(21, "regular"), fill=(255, 244, 230, 255))

    # Poll Preview Mini Card
    d.rounded_rectangle((sx + 28, sy + 724, sx + sw - 28, sy + 884), radius=26, fill=(*SURFACE_DARK, 255), outline=(*COBALT_BRIGHT, 165), width=2)
    d.text((sx + 52, sy + 744), "LIVE POLL • Best Chat Theme?", font=load_font(20, "bold"), fill=(*COBALT_BRIGHT, 255))
    d.rounded_rectangle((sx + 52, sy + 784, sx + sw - 52, sy + 824), radius=14, fill=(*ELEV_DARK, 255))
    d.rounded_rectangle((sx + 52, sy + 784, sx + 52 + int((sw - 104) * 0.72), sy + 824), radius=14, fill=(*COBALT, 120))
    d.text((sx + 68, sy + 792), "Electric Cobalt", font=load_font(19, "semibold"), fill=(*TEXT_MAIN, 255))
    d.text((sx + sw - 122, sy + 792), "72%", font=load_font(19, "bold"), fill=(*COBALT_BRIGHT, 255))
    d.text((sx + 52, sy + 838), "Aurora Violet (28%) • 12 votes", font=load_font(18, "medium"), fill=(208, 218, 238, 255))

    # Bottom Composer Pill inside Phone
    ny = sy + sh - 92
    d.rounded_rectangle((sx + 24, ny, sx + sw - 96, sy + sh - 24), radius=34, fill=(*ELEV_DARK, 255), outline=(*BORDER_DARK, 255), width=2)
    d.text((sx + 54, ny + 20), "Message...", font=load_font(23, "regular"), fill=(192, 204, 226, 255))
    paste_gradient_rounded(img, (sx + sw - 82, ny + 4, sx + sw - 22, ny + 64), 30, COBALT, VIOLET)
    d = ImageDraw.Draw(img)
    draw_text_centered_xy(d, sx + sw - 52, ny + 34, "+", load_font(34, "bold"), (255, 255, 255, 255))

    # Floating Card Top-Right (trimmed height + high-contrast body!)
    fc1_x, fc1_y, fc1_w, fc1_h = 2666, 232, 476, 196
    d.rounded_rectangle((fc1_x, fc1_y, fc1_x + fc1_w, fc1_y + fc1_h), radius=28, fill=(22, 26, 46, 252), outline=(*MAGENTA, 220), width=3)
    d.text((fc1_x + 30, fc1_y + 24), "8 PER-CHAT THEMES", font=load_font(22, "bold"), fill=(249, 134, 192, 255))
    d.text((fc1_x + 30, fc1_y + 62), "Nicknames + Quick Burst", font=load_font(25, "bold"), fill=(*TEXT_MAIN, 255))
    d.text((fc1_x + 30, fc1_y + 108), "Live gradient bubbles, seen", font=load_font(22, "regular"), fill=(226, 234, 248, 255))
    d.text((fc1_x + 30, fc1_y + 142), "peer avatars & Chat Bubbles.", font=load_font(22, "regular"), fill=(226, 234, 248, 255))

    # Floating Card Left of Phone (trimmed height + high-contrast body!)
    fc2_x, fc2_y, fc2_w, fc2_h = 1545, 756, 456, 196
    d.rounded_rectangle((fc2_x, fc2_y, fc2_x + fc2_w, fc2_y + fc2_h), radius=28, fill=(24, 18, 44, 252), outline=(*VIOLET, 225), width=3)
    d.text((fc2_x + 30, fc2_y + 24), "VANISH + 100 ROASTS", font=load_font(22, "bold"), fill=(208, 158, 255, 255))
    d.text((fc2_x + 30, fc2_y + 62), "Auto-Purge + Shield", font=load_font(25, "bold"), fill=(*TEXT_MAIN, 255))
    d.text((fc2_x + 30, fc2_y + 108), "Messages vanish on exit &", font=load_font(22, "regular"), fill=(228, 232, 248, 255))
    d.text((fc2_x + 30, fc2_y + 142), "screenshots trigger roasts!", font=load_font(22, "regular"), fill=(228, 232, 248, 255))

    out = img.resize((1600, 640), Image.Resampling.LANCZOS).convert("RGB")
    docs_img = ROOT / "docs" / "images"
    docs_img.mkdir(parents=True, exist_ok=True)
    out.save(docs_img / "siraj-reborn-hero-banner.png", optimize=True)
    out.save(ROOT / "website" / "assets" / "siraj-reborn-hero-banner.png", optimize=True)


def generate_screens_showcase() -> None:
    W, H = 3200, 1520
    img = Image.new("RGBA", (W, H), (*BG_DARK, 255))
    draw_radial_glow(img, (780, 460), 920, COBALT, 68)
    draw_radial_glow(img, (2420, 960), 920, MAGENTA, 60)

    d = ImageDraw.Draw(img)
    d.rounded_rectangle((28, 28, W - 28, H - 28), radius=42, outline=(*BORDER_DARK, 190), width=4)

    draw_text_centered_xy(d, W / 2, 92, "SIRAJ REBORN v1.0.0 — ELECTRIC PULSE MESSENGER SHOWCASE", load_font(44, "bold"), (*TEXT_MAIN, 255))
    draw_text_centered_xy(d, W / 2, 156, "Active Now & Bubble Notes • Per-Chat Gradients, Polls & Gift Wrap • Vanish + 100 Roasts • 8 Themes & Chat Bubbles", load_font(27, "medium"), (*COBALT_BRIGHT, 255))

    pw, ph = 640, 1100
    gap = 110
    start_x = (W - (pw * 4 + gap * 3)) // 2
    py = 224

    captions = [
        ("01 • CHATS & ACTIVE NOTES", "24h Bubble Notes • Presence Dots • Siraj Sync", COBALT_BRIGHT),
        ("02 • GRADIENT CHAT & POLLS", "Gift Wrap • Live Polls • 1.5x Voice • Seen Dot", MAGENTA),
        ("03 • VANISH MODE & ROASTS", "Pitch-Black Auto-Purge • 100 Screenshot Roasts", (192, 132, 252)),
        ("04 • MESSENGER LIGHT & THEMES", "8 Live Themes • Nicknames • Android Bubbles", EMERALD),
    ]

    f_cap_t = load_font(27, "bold")
    f_cap_s = load_font(22, "regular")
    f_h = load_font(34, "bold")
    f_card_t = load_font(23, "bold")
    f_card_b = load_font(19, "regular")
    f_chip = load_font(18, "semibold")

    for i in range(4):
        px = start_x + i * (pw + gap)
        is_light = (i == 3)
        screen_col = LIGHT_BG if is_light else ((6, 4, 13) if i == 2 else BG_DARK)
        sx, sy, sw, sh = draw_phone_shell(
            img, px, py, pw, ph, screen_col,
            border_col=(140, 152, 178) if is_light else ((124, 58, 237) if i == 2 else (58, 72, 108)),
            is_light=is_light,
        )
        d = ImageDraw.Draw(img)

        if i == 0:
            # Screen 1: Chats + Active Now & Bubble Notes
            d.text((sx + 30, sy + 64), "Chats", font=f_h, fill=(*TEXT_MAIN, 255))
            draw_pill(d, sx + sw - 186, sy + 68, "Siraj Live", f_chip, (16, 44, 34, 255), (*EMERALD, 210), (*EMERALD, 255), 18, 8, 2)

            d.rounded_rectangle((sx + 28, sy + 132, sx + sw - 28, sy + 188), radius=24, fill=(*SURFACE_DARK, 255), outline=(*BORDER_DARK, 255), width=2)
            d.text((sx + 52, sy + 148), "Search chats, people, notes...", font=f_card_b, fill=(154, 168, 196, 255))

            # Active Now & Bubble Notes row (generous horizontal pill padding)
            rail = [("You", "Idea?", COBALT), ("Amina", "Coffee", VIOLET), ("Omar", "Code", MAGENTA), ("Tariq", "Live", EMERALD)]
            for ri, (rn, note, col) in enumerate(rail):
                rcx = sx + 82 + ri * 146
                rcy = sy + 288
                draw_pill(d, 0, sy + 212, note, load_font(15, "semibold"), (*ELEV_DARK, 255), (*col, 205), (*TEXT_MAIN, 255), 18, 7, 2, center_x=rcx)
                d.ellipse((rcx - 38, rcy - 38, rcx + 38, rcy + 38), outline=(*col, 240), width=4)
                d.ellipse((rcx - 30, rcy - 30, rcx + 30, rcy + 30), fill=(*col, 255))
                draw_text_centered_xy(d, rcx, rcy, rn[0], load_font(26, "bold"), (255, 255, 255, 255))
                d.ellipse((rcx + 17, rcy + 17, rcx + 35, rcy + 35), fill=(*EMERALD, 255), outline=(*BG_DARK, 255), width=3)
                draw_text_centered_xy(d, rcx, rcy + 54, rn, load_font(17, "medium"), (*TEXT_MUTED, 255))

            # Chat Rows
            rows = [
                ("Amina (Nickname)", "Sent a Gift Wrap message!", "Now", 3, VIOLET),
                ("Design Squad", "Poll: Electric Cobalt 72%", "4m", 1, COBALT),
                ("Omar • Siraj v6", "Voice memo 0:18 • E2EE", "12m", 0, EMERALD),
                ("Secret Vault Chat", "Vanish Mode active", "1h", 0, MAGENTA),
            ]
            for ri, (cname, sub, tm, unread, col) in enumerate(rows):
                ry = sy + 382 + ri * 136
                d.rounded_rectangle((sx + 28, ry, sx + sw - 28, ry + 118), radius=24, fill=(*SURFACE_DARK, 255), outline=(*BORDER_DARK, 255), width=2)
                d.ellipse((sx + 48, ry + 27, sx + 112, ry + 91), fill=(*col, 255))
                draw_text_centered_xy(d, sx + 80, ry + 59, cname[0], load_font(26, "bold"), (255, 255, 255, 255))
                d.text((sx + 130, ry + 26), cname, font=f_card_t, fill=(*TEXT_MAIN, 255))
                d.text((sx + 130, ry + 64), sub, font=f_card_b, fill=(*TEXT_MUTED, 255))
                d.text((sx + sw - 92, ry + 28), tm, font=load_font(17, "semibold"), fill=(*(COBALT_BRIGHT if unread else TEXT_DIM), 255))
                if unread > 0:
                    d.ellipse((sx + sw - 74, ry + 62, sx + sw - 42, ry + 94), fill=(*COBALT, 255))
                    draw_text_centered_xy(d, sx + sw - 58, ry + 78, str(unread), load_font(17, "bold"), (255, 255, 255, 255))

            # Bottom 4-Tab Bar
            ny = sy + sh - 86
            d.rounded_rectangle((sx + 24, ny, sx + sw - 24, sy + sh - 18), radius=28, fill=(*ELEV_DARK, 255), outline=(*BORDER_DARK, 255), width=2)
            tabs = ["Chats", "Nearby", "Stories", "Menu"]
            step = (sw - 48) / 4.0
            for ti, tl in enumerate(tabs):
                draw_text_centered_xy(d, sx + 24 + step * (ti + 0.5), (ny + sy + sh - 18) / 2.0, tl, f_chip, (*(COBALT_BRIGHT if ti == 0 else (188, 198, 218)), 255))

        elif i == 1:
            # Screen 2: Gradient Chat + Gift Wrap + Poll + Voice 1.5x + Seen Peer Avatar
            d.text((sx + 30, sy + 64), "Amina", font=f_h, fill=(*TEXT_MAIN, 255))
            draw_pill(d, sx + sw - 208, sy + 68, "Aurora Theme", f_chip, (44, 22, 68, 255), (*MAGENTA, 210), (251, 207, 232, 255), 16, 8, 2)

            # Outgoing Aurora Gradient Bubble
            paste_gradient_rounded(img, (sx + 126, sy + 144, sx + sw - 28, sy + 248), 26, VIOLET, MAGENTA)
            d = ImageDraw.Draw(img)
            d.text((sx + 150, sy + 166), "Check out the new Aurora", font=f_card_t, fill=(255, 255, 255, 255))
            d.text((sx + 150, sy + 200), "per-chat gradient theme!", font=f_card_b, fill=(252, 231, 243, 255))

            # Gift Wrap Card
            paste_gradient_rounded(img, (sx + 126, sy + 270, sx + sw - 28, sy + 378), 26, VIOLET, MAGENTA, AMBER)
            d = ImageDraw.Draw(img)
            d.text((sx + 152, sy + 292), "GIFT WRAP SURPRISE", font=load_font(22, "bold"), fill=(255, 255, 255, 255))
            d.text((sx + 152, sy + 328), "Tap bubble to unwrap!", font=f_card_b, fill=(255, 246, 232, 255))

            # Voice Memo with Play Triangle, Duration & 1.5x Speed Pill
            d.rounded_rectangle((sx + 28, sy + 404, sx + sw - 28, sy + 506), radius=24, fill=(*SURFACE_DARK, 255), outline=(*BORDER_DARK, 255), width=2)
            pcx, pcy = sx + 68, sy + 455
            d.ellipse((pcx - 24, pcy - 24, pcx + 24, pcy + 24), fill=(*COBALT, 255))
            d.polygon([(pcx - 6, pcy - 10), (pcx - 6, pcy + 10), (pcx + 11, pcy)], fill=(255, 255, 255, 255))
            for bi in range(12):
                bh = 12 + int(22 * abs(math.sin(bi * 0.8 + 0.4)))
                bx = sx + 110 + bi * 21
                d.rounded_rectangle((bx, pcy - bh // 2, bx + 10, pcy + bh // 2), radius=4, fill=(*(EMERALD if bi < 6 else COBALT_BRIGHT), 235))
            d.text((sx + 372, sy + 442), "0:18", font=load_font(19, "semibold"), fill=(*TEXT_MUTED, 255))
            draw_pill(d, sx + sw - 134, sy + 435, "1.5x", load_font(17, "bold"), (20, 44, 78, 255), (*COBALT_BRIGHT, 210), (*COBALT_BRIGHT, 255), 16, 7, 2)

            # Interactive Poll Card (clean slim progress bar BELOW each option text — ZERO text clash!)
            d.rounded_rectangle((sx + 28, sy + 530, sx + sw - 28, sy + 834), radius=26, fill=(*SURFACE_DARK, 255), outline=(*MAGENTA, 185), width=2)
            d.text((sx + 52, sy + 552), "INTERACTIVE POLL", font=load_font(19, "bold"), fill=(*MAGENTA, 255))
            d.text((sx + 52, sy + 584), "Where should we meet tonight?", font=f_card_t, fill=(*TEXT_MAIN, 255))
            poll_opts = [("Downtown Coffee", 0.68, True), ("Study Lounge", 0.22, False), ("Voice Call", 0.10, False)]
            for pi, (olbl, frac, mine) in enumerate(poll_opts):
                oy = sy + 632 + pi * 62
                d.rounded_rectangle((sx + 52, oy, sx + sw - 52, oy + 52), radius=14, fill=(*ELEV_DARK, 255), outline=(*(MAGENTA if mine else BORDER_DARK), 200), width=2)
                d.text((sx + 68, oy + 8), olbl, font=load_font(18, "semibold"), fill=(*TEXT_MAIN, 255))
                d.text((sx + sw - 114, oy + 8), f"{int(frac * 100)}%", font=load_font(18, "bold"), fill=(*(MAGENTA if mine else TEXT_MUTED), 255))
                # Clean slim progress bar underneath option label
                bar_x1, bar_x2, bar_y = sx + 68, sx + sw - 68, oy + 38
                d.rounded_rectangle((bar_x1, bar_y, bar_x2, bar_y + 7), radius=4, fill=(38, 48, 76, 255))
                d.rounded_rectangle((bar_x1, bar_y, bar_x1 + max(16, int((bar_x2 - bar_x1) * frac)), bar_y + 7), radius=4, fill=(*(MAGENTA if mine else COBALT_BRIGHT), 255))

            # Seen Peer Avatar Dot cleanly spaced 14px left of avatar (zero overlap!)
            seen_font = load_font(17, "medium")
            seen_txt = "Seen by Amina"
            sb = d.textbbox((0, 0), seen_txt, font=seen_font)
            sw_txt = sb[2] - sb[0]
            av_x1 = sx + sw - 56
            d.text((av_x1 - 14 - sw_txt, sy + 855), seen_txt, font=seen_font, fill=(*TEXT_MUTED, 255))
            d.ellipse((av_x1, sy + 850, av_x1 + 28, sy + 878), fill=(*VIOLET, 255))
            draw_text_centered_xy(d, av_x1 + 14, sy + 864, "A", load_font(14, "bold"), (255, 255, 255, 255))

            # Bottom Composer with clean crisp Paper-Plane/Arrow Send glyph
            ny = sy + sh - 92
            d.rounded_rectangle((sx + 28, ny, sx + sw - 102, sy + sh - 22), radius=34, fill=(*ELEV_DARK, 255), outline=(*BORDER_DARK, 255), width=2)
            d.text((sx + 54, ny + 22), "Message...", font=f_card_b, fill=(192, 204, 226, 255))
            paste_gradient_rounded(img, (sx + sw - 88, ny + 4, sx + sw - 24, ny + 68), 32, VIOLET, MAGENTA)
            d = ImageDraw.Draw(img)
            scx, scy = sx + sw - 56, ny + 36
            d.polygon([(scx - 10, scy - 12), (scx + 14, scy), (scx - 10, scy + 12), (scx - 5, scy)], fill=(255, 255, 255, 255))

        elif i == 2:
            # Screen 3: Pitch-Black Vanish Mode + 100 Screenshot Roasts
            d.text((sx + 30, sy + 64), "Vanish Mode", font=f_h, fill=(233, 213, 255, 255))
            draw_pill(d, sx + sw - 178, sy + 68, "AUTO-PURGE", f_chip, (44, 18, 76, 255), (192, 132, 252, 230), (233, 213, 255, 255), 16, 8, 2)

            # Active Vanish Banner
            d.rounded_rectangle((sx + 28, sy + 136, sx + sw - 28, sy + 228), radius=22, fill=(32, 16, 58, 255), outline=(147, 51, 234, 210), width=2)
            d.text((sx + 52, sy + 154), "VANISH MODE ACTIVE", font=load_font(20, "bold"), fill=(216, 180, 254, 255))
            d.text((sx + 52, sy + 186), "Messages vanish on exit • Shield armed", font=f_card_b, fill=(*TEXT_MUTED, 255))

            # Ghost Bubbles
            d.rounded_rectangle((sx + 108, sy + 260, sx + sw - 28, sy + 366), radius=26, fill=(76, 29, 149, 255), outline=(168, 85, 247, 210), width=2)
            d.text((sx + 134, sy + 280), "VANISH MESSAGE", font=load_font(16, "bold"), fill=(233, 213, 255, 255))
            d.text((sx + 134, sy + 312), "This note disappears on close!", font=f_card_t, fill=(255, 255, 255, 255))

            d.rounded_rectangle((sx + 28, sy + 394, sx + sw - 96, sy + 496), radius=26, fill=(26, 18, 44, 255), outline=(124, 58, 237, 175), width=2)
            d.text((sx + 52, sy + 414), "SPOILER BLUR", font=load_font(16, "bold"), fill=(192, 132, 252, 255))
            d.text((sx + 52, sy + 446), "Hidden message — tap to reveal", font=f_card_b, fill=(226, 232, 240, 255))

            # 100 Screenshot Roasts Alert Card (full-width 3-line body + generous pill clearance!)
            d.rounded_rectangle((sx + 28, sy + 536, sx + sw - 28, sy + 868), radius=28, fill=(44, 16, 36, 255), outline=(*MAGENTA, 225), width=3)
            draw_pill(d, sx + 52, sy + 562, "SCREENSHOT #4 CAUGHT!", load_font(18, "bold"), (88, 22, 54, 255), (*MAGENTA, 225), (253, 164, 175, 255), 16, 7, 2)
            d.text((sx + 52, sy + 622), "100 Sarcastic Roast Shield", font=load_font(26, "bold"), fill=(255, 255, 255, 255))
            d.text((sx + 52, sy + 670), "Attempts 1-3 warn silently. On attempt 4+,", font=f_card_b, fill=(246, 220, 234, 255))
            d.text((sx + 52, sy + 706), "Siraj Reborn fires a unique random roast", font=f_card_b, fill=(246, 220, 234, 255))
            d.text((sx + 52, sy + 742), "from 100 curated witty Arabic messages!", font=f_card_b, fill=(246, 220, 234, 255))
            d.rounded_rectangle((sx + 52, sy + 798, sx + sw - 52, sy + 846), radius=16, fill=(*MAGENTA, 255))
            draw_text_centered_xy(d, sx + sw / 2.0, sy + 822, "FLAG_SECURE + Roast Engine Active", load_font(18, "bold"), (255, 255, 255, 255))

            # Bottom Vanish Input
            ny = sy + sh - 92
            d.rounded_rectangle((sx + 28, ny, sx + sw - 28, sy + sh - 22), radius=34, fill=(24, 16, 42, 255), outline=(147, 51, 234, 195), width=2)
            d.text((sx + 56, ny + 22), "Vanish message...", font=f_card_b, fill=(216, 180, 254, 255))

        else:
            # Screen 4: Crisp Messenger Light — 8 Themes, Nicknames & Floating Bubbles
            d.text((sx + 30, sy + 64), "Customize", font=f_h, fill=(*LIGHT_INK, 255))
            draw_pill(d, sx + sw - 196, sy + 68, "CRISP LIGHT", f_chip, (226, 240, 255, 255), (*COBALT, 210), (*COBALT, 255), 16, 8, 2)

            # 8 Theme Swatches Card
            d.rounded_rectangle((sx + 28, sy + 136, sx + sw - 28, sy + 412), radius=26, fill=(*LIGHT_CARD, 255), outline=(*LIGHT_BORDER, 255), width=2)
            d.text((sx + 52, sy + 158), "8 Per-Chat Gradient Themes", font=load_font(24, "bold"), fill=(*LIGHT_INK, 255))
            d.text((sx + 52, sy + 194), "Instant live tinting per conversation", font=f_card_b, fill=(*LIGHT_MUTED, 255))

            swatches = [
                (COBALT, VIOLET), (VIOLET, MAGENTA), ((244, 63, 94), (251, 146, 60)), ((5, 150, 105), CYAN),
                ((217, 119, 6), AMBER), ((2, 132, 199), CYAN), ((190, 18, 60), VIOLET), ((51, 65, 85), (30, 41, 59)),
            ]
            for si, (sc1, sc2) in enumerate(swatches):
                scx = sx + 96 + (si % 4) * 130
                scy = sy + 266 + (si // 4) * 92
                paste_gradient_rounded(img, (scx - 34, scy - 34, scx + 34, scy + 34), 34, sc1, sc2)
                d = ImageDraw.Draw(img)
                if si == 0:
                    d.ellipse((scx - 38, scy - 38, scx + 38, scy + 38), outline=(*LIGHT_INK, 255), width=4)

            # Customization Rows
            crows = [
                ("Peer Nickname", "Custom display name per chat"),
                ("Quick Reaction Burst", "Tap or long-press for giant emoji"),
                ("Tink E2EE & WebRTC", "100% synced with Siraj v6.1.0"),
                ("Wi-Fi LAN & Bluetooth", "Encrypted offline mesh rooms"),
            ]
            for ci, (ct, cs) in enumerate(crows):
                cy_r = sy + 436 + ci * 120
                d.rounded_rectangle((sx + 28, cy_r, sx + sw - 28, cy_r + 104), radius=22, fill=(*LIGHT_CARD, 255), outline=(*LIGHT_BORDER, 255), width=2)
                d.text((sx + 52, cy_r + 22), ct, font=f_card_t, fill=(*LIGHT_INK, 255))
                d.text((sx + 52, cy_r + 56), cs, font=f_card_b, fill=(*LIGHT_MUTED, 255))

            # Bottom Floating Bubble CTA (exact XY centered!)
            paste_gradient_rounded(img, (sx + 28, sy + 936, sx + sw - 28, sy + 1018), 24, COBALT, VIOLET)
            d = ImageDraw.Draw(img)
            draw_text_centered_xy(d, sx + sw / 2.0, sy + 977, "Launch Floating Chat Bubble", load_font(22, "bold"), (255, 255, 255, 255))

        cap_t, cap_s, cap_col = captions[i]
        draw_text_centered_xy(d, px + pw / 2.0, py + ph + 48, cap_t, f_cap_t, (*cap_col, 255))
        draw_text_centered_xy(d, px + pw / 2.0, py + ph + 92, cap_s, f_cap_s, (*TEXT_MUTED, 255))

    out = img.resize((1600, 760), Image.Resampling.LANCZOS).convert("RGB")
    docs_img = ROOT / "docs" / "images"
    docs_img.mkdir(parents=True, exist_ok=True)
    out.save(docs_img / "siraj-reborn-screens-showcase.png", optimize=True)
    out.save(ROOT / "website" / "assets" / "siraj-reborn-screens-showcase.png", optimize=True)


def generate_svg_divider() -> None:
    svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 32" width="1200" height="32" role="img" aria-label="Electric Pulse divider">
  <defs>
    <linearGradient id="pulseL" x1="0%" y1="0%" x2="100%" y2="0%">
      <stop offset="0%" stop-color="#0084FF" stop-opacity="0"/>
      <stop offset="100%" stop-color="#0084FF" stop-opacity="0.85"/>
    </linearGradient>
    <linearGradient id="pulseR" x1="0%" y1="0%" x2="100%" y2="0%">
      <stop offset="0%" stop-color="#EC4899" stop-opacity="0.85"/>
      <stop offset="100%" stop-color="#EC4899" stop-opacity="0"/>
    </linearGradient>
  </defs>
  <rect x="40" y="15.25" width="505" height="1.5" fill="url(#pulseL)"/>
  <rect x="655" y="15.25" width="505" height="1.5" fill="url(#pulseR)"/>
  <polygon points="600,3 614,16 600,29 586,16" fill="none" stroke="#7C3AED" stroke-width="2"/>
  <polygon points="600,9 607,16 600,23 593,16" fill="#0084FF"/>
  <circle cx="566" cy="16" r="2.5" fill="#22C55E"/>
  <circle cx="634" cy="16" r="2.5" fill="#EC4899"/>
</svg>
"""
    out = ROOT / "docs" / "images" / "divider-pulse.svg"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(svg, encoding="utf-8")


if __name__ == "__main__":
    generate_icons()
    generate_hero_banner()
    generate_screens_showcase()
    generate_svg_divider()
    print("Generated all Siraj Reborn v1.0.0 Electric Pulse assets successfully.")
