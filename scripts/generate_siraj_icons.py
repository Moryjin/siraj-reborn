"""Generate flagship Lantern & Proof (Siraj) icon assets across all targets.

Renders at 2x/4x supersampling with Pillow + anti-aliased radial bloom so every
icon (iOS/store, Android adaptive foreground/background/monochrome, splash,
favicon, and website) shares pixel-aligned geometry inside the Android 66%
adaptive safe zone.
"""

from __future__ import annotations

import math
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "assets" / "images"
WEB_ASSETS = ROOT / "website" / "assets"

S = 2048  # 2x supersampled master canvas -> downsampled via LANCZOS to 1024


def lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def lerp_rgb(c1: tuple[int, int, int], c2: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        int(round(lerp(c1[0], c2[0], t))),
        int(round(lerp(c1[1], c2[1], t))),
        int(round(lerp(c1[2], c2[2], t))),
    )


def make_radial_glow(size: int, center: tuple[float, float], radius: float, color: tuple[int, int, int], max_alpha: int) -> Image.Image:
    """Create a smooth radial glow on a small grid and upscale with bicubic."""
    small = 256
    scale = small / size
    cx, cy = center[0] * scale, center[1] * scale
    r = max(1.0, radius * scale)
    img = Image.new("RGBA", (small, small), (0, 0, 0, 0))
    px = img.load()
    for y in range(small):
        dy = y - cy
        for x in range(small):
            dx = x - cx
            d = math.hypot(dx, dy) / r
            if d < 1.0:
                # Smooth cubic falloff
                falloff = (1.0 - d) ** 2.35
                a = int(round(max_alpha * falloff))
                if a > 0:
                    px[x, y] = (color[0], color[1], color[2], a)
    return img.resize((size, size), Image.Resampling.BICUBIC)


def make_background(size: int) -> Image.Image:
    """Deep obsidian midnight gradient with subtle warm amber hearth aura."""
    small = 256
    img = Image.new("RGBA", (small, small), (10, 14, 28, 255))
    px = img.load()
    cx, cy = small * 0.5, small * 0.48
    max_d = small * 0.78
    c_center = (24, 32, 62)
    c_edge = (8, 11, 22)
    for y in range(small):
        for x in range(small):
            d = math.hypot(x - cx, y - cy) / max_d
            r, g, b = lerp_rgb(c_center, c_edge, d ** 1.15)
            px[x, y] = (r, g, b, 255)
    bg = img.resize((size, size), Image.Resampling.BICUBIC)

    # Subtle ambient warm amber halo behind the lantern
    halo = make_radial_glow(size, (size * 0.5, size * 0.50), size * 0.44, (245, 158, 11), 58)
    bg = Image.alpha_composite(bg, halo)

    # Subtle cool emerald whisper near top-right proof sparkle
    mint_halo = make_radial_glow(size, (size * 0.67, size * 0.30), size * 0.24, (45, 212, 191), 36)
    bg = Image.alpha_composite(bg, mint_halo)

    # Delicate architectural compass rings (very low opacity)
    rings = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(rings)
    cx_f, cy_f = size * 0.5, size * 0.50
    for frac, alpha in [(0.34, 22), (0.43, 13)]:
        rad = size * frac
        d.ellipse(
            [cx_f - rad, cy_f - rad, cx_f + rad, cy_f + rad],
            outline=(251, 191, 36, alpha),
            width=max(2, int(size * 0.0028)),
        )
    bg = Image.alpha_composite(bg, rings)
    return bg


def flame_polygon(cx: float, cy: float, width: float, height: float, steps: int = 72) -> list[tuple[float, float]]:
    """Calligraphic teardrop flame centered around (cx, cy)."""
    pts: list[tuple[float, float]] = []
    top_y = cy - height * 0.56
    bot_y = cy + height * 0.44
    for i in range(steps):
        t = (i / steps) * 2.0 * math.pi
        # Parametric teardrop: sharp top tip, plump glowing belly
        sin_t = math.sin(t)
        cos_t = math.cos(t)
        # x widest around lower-middle
        x = cx + (width * 0.5) * sin_t * (0.58 + 0.42 * (1.0 - cos_t) * 0.5)
        # Smooth pinch at top
        if cos_t > 0:
            x = cx + (x - cx) * ((1.0 - cos_t) ** 0.42)
        y = lerp(bot_y, top_y, (cos_t + 1.0) * 0.5)
        pts.append((x, y))
    return pts


def star4_polygon(cx: float, cy: float, outer_r: float, inner_r: float) -> list[tuple[float, float]]:
    """Sharp 4-point proof sparkle."""
    pts: list[tuple[float, float]] = []
    for i in range(8):
        angle = i * math.pi / 4.0 - math.pi / 2.0
        r = outer_r if i % 2 == 0 else inner_r
        pts.append((cx + math.cos(angle) * r, cy + math.sin(angle) * r))
    return pts


def vertical_gradient_fill(size: int, mask: Image.Image, y_top: float, y_bot: float, c_top: tuple[int, int, int], c_mid: tuple[int, int, int], c_bot: tuple[int, int, int]) -> Image.Image:
    """Fill a grayscale mask with a 3-stop vertical gold gradient."""
    grad = Image.new("RGBA", (1, size))
    gpx = grad.load()
    span = max(1.0, y_bot - y_top)
    for y in range(size):
        t = max(0.0, min(1.0, (y - y_top) / span))
        if t < 0.45:
            rgb = lerp_rgb(c_top, c_mid, t / 0.45)
        else:
            rgb = lerp_rgb(c_mid, c_bot, (t - 0.45) / 0.55)
        gpx[0, y] = (*rgb, 255)
    grad_full = grad.resize((size, size), Image.Resampling.BILINEAR)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(grad_full, (0, 0), mask)
    return out


def build_lantern_masks(size: int, scale: float = 1.0) -> dict[str, Image.Image]:
    """Return crisp anti-aliased masks for every architectural part of the lantern.

    All coordinates sit comfortably inside the Android adaptive 66% safe circle
    when scale = 1.0 (spanning ~0.23..0.77 of canvas).
    """
    cx = size * 0.5
    cy = size * 0.515
    u = size * 0.001 * scale  # 1u = 0.1% of canvas

    def blank() -> tuple[Image.Image, ImageDraw.ImageDraw]:
        m = Image.new("L", (size, size), 0)
        return m, ImageDraw.Draw(m)

    # 1. Outer lantern golden frame (ring + dome + collar + tapered octagonal cage + pedestal)
    frame_m, fd = blank()

    # Top suspension ring (bold enough for crisp 24dp notifications)
    ring_cy = cy - 275 * u
    ring_r = 36 * u
    ring_w = int(round(20 * u))
    fd.ellipse(
        [cx - ring_r, ring_cy - ring_r, cx + ring_r, ring_cy + ring_r],
        outline=255,
        width=ring_w,
    )

    # Pointed Islamic arch dome cap
    dome_pts: list[tuple[float, float]] = []
    dome_top = cy - 248 * u
    dome_bot = cy - 148 * u
    dome_half_w = 128 * u
    steps = 36
    # Right curve from top to bottom-right
    for i in range(steps + 1):
        t = i / steps
        x = cx + dome_half_w * math.sin(t * math.pi * 0.5) ** 0.85
        y = lerp(dome_top, dome_bot, t ** 1.35)
        dome_pts.append((x, y))
    # Left curve from bottom-left back to top
    for i in range(steps, -1, -1):
        t = i / steps
        x = cx - dome_half_w * math.sin(t * math.pi * 0.5) ** 0.85
        y = lerp(dome_top, dome_bot, t ** 1.35)
        dome_pts.append((x, y))
    fd.polygon(dome_pts, fill=255)

    # Upper collar rim (beveled eaves)
    fd.rounded_rectangle(
        [cx - 168 * u, cy - 156 * u, cx + 168 * u, cy - 122 * u],
        radius=17 * u,
        fill=255,
    )

    # Main lantern body outer silhouette (slightly tapered architectural chamber)
    body_outer = [
        (cx - 150 * u, cy - 124 * u),
        (cx + 150 * u, cy - 124 * u),
        (cx + 132 * u, cy + 168 * u),
        (cx - 132 * u, cy + 168 * u),
    ]
    fd.polygon(body_outer, fill=255)

    # Lower collar rim
    fd.rounded_rectangle(
        [cx - 156 * u, cy + 154 * u, cx + 156 * u, cy + 188 * u],
        radius=17 * u,
        fill=255,
    )

    # Chamfered pedestal foot (echoing a shield / stable lantern base)
    pedestal = [
        (cx - 118 * u, cy + 186 * u),
        (cx + 118 * u, cy + 186 * u),
        (cx + 88 * u, cy + 236 * u),
        (cx, cy + 252 * u),
        (cx - 88 * u, cy + 236 * u),
    ]
    fd.polygon(pedestal, fill=255)

    # 2. Glass chamber cutout (arch-topped window inside the body)
    glass_m, gd = blank()
    win_top = cy - 92 * u
    win_arch_base = cy - 42 * u
    win_bot = cy + 132 * u
    win_w_top = 104 * u
    win_w_bot = 92 * u
    glass_pts: list[tuple[float, float]] = []
    # Arch top from left to right
    for i in range(steps + 1):
        t = i / steps
        ang = math.pi - t * math.pi
        x = cx + win_w_top * math.cos(ang)
        # Subtle ogee point
        arch_lift = math.sin(t * math.pi) ** 0.78
        y = win_arch_base - (win_arch_base - win_top) * arch_lift
        glass_pts.append((x, y))
    glass_pts.append((cx + win_w_bot, win_bot))
    glass_pts.append((cx - win_w_bot, win_bot))
    gd.polygon(glass_pts, fill=255)

    # Subtract glass from frame so frame is a crisp hollow lantern cage
    frame_hollow = ImageChops.subtract(frame_m, glass_m)

    # Add subtle architectural side mullions inside the glass edges (framing the flame)
    mullion_m, md = blank()
    mw = int(round(12 * u))
    md.line([(cx - 56 * u, cy - 78 * u), (cx - 48 * u, cy + 138 * u)], fill=255, width=mw)
    md.line([(cx + 56 * u, cy - 78 * u), (cx + 48 * u, cy + 138 * u)], fill=255, width=mw)
    # Clip mullions to glass window
    mullion_m = ImageChops.multiply(mullion_m, glass_m)

    # 3. Outer Flame mask (floating inside glass chamber)
    flame_outer_m, fod = blank()
    fod.polygon(flame_polygon(cx, cy + 22 * u, 114 * u, 168 * u), fill=255)

    # 4. Inner Flame core mask
    flame_inner_m, fid = blank()
    fid.polygon(flame_polygon(cx, cy + 40 * u, 60 * u, 96 * u), fill=255)

    # 5. Emerald proof 4-point sparkles with crisp 48dp breathing room
    star_m, sd = blank()
    star_cx, star_cy = cx + 198 * u, cy - 190 * u
    sd.polygon(star4_polygon(star_cx, star_cy, 52 * u, 14 * u), fill=255)
    # Secondary accent star nudged clear of upper-left rim
    sd.polygon(star4_polygon(cx - 212 * u, cy - 134 * u, 24 * u, 7 * u), fill=255)

    return {
        "frame": frame_hollow,
        "glass": glass_m,
        "mullions": mullion_m,
        "flame_outer": flame_outer_m,
        "flame_inner": flame_inner_m,
        "star": star_m,
    }


def make_foreground(size: int, scale: float = 1.0) -> Image.Image:
    """Render full-color Lantern & Proof foreground on transparent canvas."""
    cx = size * 0.5
    cy = size * 0.515
    u = size * 0.001 * scale
    masks = build_lantern_masks(size, scale=scale)

    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))

    # Soft warm bloom radiating from inside the lantern chamber
    chamber_glow = make_radial_glow(size, (cx, cy + 24 * u), 235 * u, (245, 158, 11), 115)
    canvas = Image.alpha_composite(canvas, chamber_glow)

    # Translucent dark amber-tinted glass interior
    glass_layer = vertical_gradient_fill(
        size,
        masks["glass"],
        cy - 92 * u,
        cy + 132 * u,
        (42, 31, 22),
        (26, 22, 34),
        (16, 20, 38),
    )
    canvas = Image.alpha_composite(canvas, glass_layer)

    # Warm inner glow clipped strictly inside glass
    inner_bloom = make_radial_glow(size, (cx, cy + 28 * u), 130 * u, (251, 191, 36), 195)
    inner_bloom_clipped = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    inner_bloom_clipped.paste(inner_bloom, (0, 0), masks["glass"])
    canvas = Image.alpha_composite(canvas, inner_bloom_clipped)

    # Keep dark glass arch completely unobstructed around the flame for maximum small-size legibility

    # Sculpted golden lantern frame with rich amber-to-gold metallic gradient
    frame_layer = vertical_gradient_fill(
        size,
        masks["frame"],
        cy - 300 * u,
        cy + 255 * u,
        (253, 230, 138),  # champagne gold highlight
        (245, 158, 11),   # vibrant lantern amber
        (194, 96, 8),     # deep burnished copper-amber
    )
    canvas = Image.alpha_composite(canvas, frame_layer)

    # Subtle drop glow behind outer flame
    flame_glow = make_radial_glow(size, (cx, cy + 26 * u), 95 * u, (253, 224, 71), 165)
    canvas = Image.alpha_composite(canvas, flame_glow)

    # Outer golden flame
    flame_outer = vertical_gradient_fill(
        size,
        masks["flame_outer"],
        cy - 65 * u,
        cy + 105 * u,
        (255, 251, 235),
        (251, 191, 36),
        (234, 88, 12),
    )
    canvas = Image.alpha_composite(canvas, flame_outer)

    # Incandescent white-gold core flame
    flame_inner = vertical_gradient_fill(
        size,
        masks["flame_inner"],
        cy - 10 * u,
        cy + 90 * u,
        (255, 255, 255),
        (254, 243, 199),
        (253, 224, 71),
    )
    canvas = Image.alpha_composite(canvas, flame_inner)

    # Emerald proof sparkle glow + sharp star
    star_glow = make_radial_glow(size, (cx + 196 * u, cy - 186 * u), 82 * u, (45, 212, 191), 150)
    canvas = Image.alpha_composite(canvas, star_glow)
    star_layer = vertical_gradient_fill(
        size,
        masks["star"],
        cy - 240 * u,
        cy - 90 * u,
        (204, 251, 241),
        (45, 212, 191),
        (15, 118, 110),
    )
    canvas = Image.alpha_composite(canvas, star_layer)

    return canvas


def make_monochrome(size: int, scale: float = 0.96) -> Image.Image:
    """Pure crisp white monochrome silhouette for Android 13+ Material You & notifications."""
    masks = build_lantern_masks(size, scale=scale)
    combined = ImageChops.lighter(masks["frame"], masks["flame_outer"])
    combined = ImageChops.lighter(combined, masks["star"])
    out = Image.new("RGBA", (size, size), (255, 255, 255, 0))
    out.putalpha(combined)
    return out


def make_rounded_mask(size: int, radius: int) -> Image.Image:
    m = Image.new("L", (size, size), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=255)
    return m


def main() -> None:
    ASSETS.mkdir(parents=True, exist_ok=True)
    WEB_ASSETS.mkdir(parents=True, exist_ok=True)

    bg_hi = make_background(S)
    # Adaptive foreground uses 0.94 scale so everything sits strictly inside 66% safe zone
    fg_adaptive_hi = make_foreground(S, scale=0.94)
    # Full square store/web icon uses slightly bolder 1.12 scale for instant impact
    fg_full_hi = make_foreground(S, scale=1.12)
    icon_full_hi = Image.alpha_composite(bg_hi, fg_full_hi)
    mono_hi = make_monochrome(S, scale=0.94)

    # 1. Main app icon (1024x1024 RGB/RGBA full-bleed)
    icon_1024 = icon_full_hi.resize((1024, 1024), Image.Resampling.LANCZOS).convert("RGB")
    icon_1024.save(ASSETS / "icon.png", "PNG", optimize=True)

    # 2. Android adaptive foreground (1024x1024 RGBA transparent)
    fg_1024 = fg_adaptive_hi.resize((1024, 1024), Image.Resampling.LANCZOS)
    fg_1024.save(ASSETS / "android-icon-foreground.png", "PNG", optimize=True)

    # 3. Android adaptive background (1024x1024 RGB)
    bg_1024 = bg_hi.resize((1024, 1024), Image.Resampling.LANCZOS).convert("RGB")
    bg_1024.save(ASSETS / "android-icon-background.png", "PNG", optimize=True)

    # 4. Android monochrome & notification icon (1024x1024 RGBA white silhouette)
    mono_1024 = mono_hi.resize((1024, 1024), Image.Resampling.LANCZOS)
    mono_1024.save(ASSETS / "android-icon-monochrome.png", "PNG", optimize=True)

    # 5. Splash screen icon (1024x1024 RGBA crisp lantern mark with subtle drop shadow)
    splash_shadow = fg_full_hi.getchannel("A").filter(ImageFilter.GaussianBlur(24))
    splash_hi = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    shadow_img = Image.new("RGBA", (S, S), (10, 14, 28, 0))
    shadow_img.putalpha(splash_shadow.point(lambda a: int(a * 0.25)))
    splash_hi = Image.alpha_composite(splash_hi, shadow_img)
    splash_hi = Image.alpha_composite(splash_hi, fg_full_hi)
    splash_1024 = splash_hi.resize((1024, 1024), Image.Resampling.LANCZOS)
    splash_1024.save(ASSETS / "splash-icon.png", "PNG", optimize=True)

    # 6. Favicon (192x192 rounded square RGBA)
    fav_raw = icon_full_hi.resize((192, 192), Image.Resampling.LANCZOS)
    fav_out = Image.new("RGBA", (192, 192), (0, 0, 0, 0))
    fav_out.paste(fav_raw, (0, 0), make_rounded_mask(192, 44))
    fav_out.save(ASSETS / "favicon.png", "PNG", optimize=True)

    # 7. Website brand icon (512x512 rounded square RGBA)
    web_raw = icon_full_hi.resize((512, 512), Image.Resampling.LANCZOS)
    web_out = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    web_out.paste(web_raw, (0, 0), make_rounded_mask(512, 116))
    web_out.save(WEB_ASSETS / "icon.png", "PNG", optimize=True)

    print("Generated all 7 Lantern & Proof icon assets successfully!")


if __name__ == "__main__":
    main()
