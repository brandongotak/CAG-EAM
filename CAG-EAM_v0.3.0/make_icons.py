"""
Generates ic_launcher.png and ic_launcher_round.png at all Android mipmap densities.
Design: dark background, CAG-EAM branding colours from the logo SVG.
"""
from PIL import Image, ImageDraw, ImageFont
import os, math

OUT = r"l:\Apps\EmComm\CAG-EAM_v0.3.0\app\src\main\res"

SIZES = {
    "mipmap-mdpi":    48,
    "mipmap-hdpi":    72,
    "mipmap-xhdpi":   96,
    "mipmap-xxhdpi":  144,
    "mipmap-xxxhdpi": 192,
}

# Logo colours from SVG
BG      = (35,  31,  32, 255)   # #231f20
RED     = (215,  31,  40, 255)   # #d71f28
YELLOW  = (255, 200,  54, 255)   # #ffc836
GREEN   = (49,  148,  70, 255)   # #319446
BLUE    = (37,   46, 101, 255)   # #252e65
WHITE   = (255, 255, 255, 255)


def draw_helmet(draw, cx, cy, r):
    """Very simplified Spartan-helmet silhouette drawn with polygons."""
    s = r / 48          # base scale

    # Crest / plume (white)
    crest = [
        (cx,          cy - r * 0.92),
        (cx - r*0.06, cy - r * 0.72),
        (cx + r*0.06, cy - r * 0.72),
    ]
    draw.polygon(crest, fill=WHITE)

    # Helmet dome (dark blue)
    dome_box = [cx - r*0.38, cy - r*0.70, cx + r*0.38, cy - r*0.05]
    draw.ellipse(dome_box, fill=BLUE)

    # Visor slit (red)
    visor = [cx - r*0.22, cy - r*0.45, cx + r*0.22, cy - r*0.28]
    draw.rectangle(visor, fill=RED)

    # Cheek guards (dark blue)
    lg = [cx - r*0.38, cy - r*0.28, cx - r*0.18, cy + r*0.10]
    rg = [cx + r*0.18, cy - r*0.28, cx + r*0.38, cy + r*0.10]
    draw.rectangle(lg, fill=BLUE)
    draw.rectangle(rg, fill=BLUE)

    # Base plate (dark blue)
    base = [cx - r*0.42, cy + r*0.10, cx + r*0.42, cy + r*0.26]
    draw.rectangle(base, fill=BLUE)


def make_icon(size, round_bg=False):
    img   = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw  = ImageDraw.Draw(img)
    r     = size / 2
    cx    = cy = size / 2

    # Background
    if round_bg:
        draw.ellipse([0, 0, size-1, size-1], fill=BG)
    else:
        radius = int(size * 0.22)          # ~74.7/339.42 ≈ 22 %
        draw.rounded_rectangle([0, 0, size-1, size-1], radius=radius, fill=BG)

    # Status-dot row (R / Y / G) near the bottom
    dot_r = max(2, int(size * 0.055))
    dot_y = int(cy + r * 0.68)
    gap   = int(size * 0.18)
    for col, ox in zip([RED, YELLOW, GREEN], [-gap, 0, gap]):
        draw.ellipse([cx+ox-dot_r, dot_y-dot_r, cx+ox+dot_r, dot_y+dot_r], fill=col)

    # Helmet
    draw_helmet(draw, cx, cy - size*0.05, r * 0.72)

    # "CAG" text
    font_size = max(6, int(size * 0.20))
    try:
        font = ImageFont.truetype("arialbd.ttf", font_size)
    except Exception:
        try:
            font = ImageFont.truetype("Arial Bold.ttf", font_size)
        except Exception:
            font = ImageFont.load_default()

    text  = "CAG"
    bbox  = draw.textbbox((0, 0), text, font=font)
    tw    = bbox[2] - bbox[0]
    th    = bbox[3] - bbox[1]
    tx    = int(cx - tw / 2)
    ty    = int(cy + r * 0.32)
    # Shadow
    draw.text((tx+1, ty+1), text, font=font, fill=(0,0,0,180))
    draw.text((tx, ty), text, font=font, fill=WHITE)

    return img


for folder, size in SIZES.items():
    d = os.path.join(OUT, folder)
    os.makedirs(d, exist_ok=True)
    make_icon(size, False).save(os.path.join(d, "ic_launcher.png"))
    make_icon(size, True ).save(os.path.join(d, "ic_launcher_round.png"))
    print(f"  {folder} {size}x{size}")

print("Done.")
