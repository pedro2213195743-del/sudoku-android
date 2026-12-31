"""Genera los iconos del lanzador (mipmap) en todas las densidades."""
import os
from PIL import Image, ImageDraw, ImageFont

BASE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "res")
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
DIGITS = {0: "5", 4: "3", 8: "9", 2: "7", 6: "1"}


def find_font():
    for p in [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
    ]:
        if os.path.exists(p):
            return p
    return None


def draw_icon(size):
    s = size * 4  # supersampling
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    m = s * 0.04
    d.rounded_rectangle([m, m, s - m, s - m], radius=s * 0.22, fill=(61, 90, 254, 255))
    g0 = s * 0.2
    g1 = s * 0.8
    cell = (g1 - g0) / 3
    d.rounded_rectangle([g0, g0, g1, g1], radius=s * 0.04, fill=(255, 255, 255, 255))
    for k in range(1, 3):
        p = g0 + k * cell
        w = max(2, int(s * 0.018))
        d.line([(g0, p), (g1, p)], fill=(61, 90, 254, 255), width=w)
        d.line([(p, g0), (p, g1)], fill=(61, 90, 254, 255), width=w)
    fp = find_font()
    font = ImageFont.truetype(fp, int(cell * 0.75)) if fp else ImageFont.load_default()
    for idx, txt in DIGITS.items():
        r, c = divmod(idx, 3)
        cx = g0 + c * cell + cell / 2
        cy = g0 + r * cell + cell / 2
        color = (26, 35, 126, 255) if idx != 4 else (61, 90, 254, 255)
        d.text((cx, cy), txt, font=font, fill=color, anchor="mm")
    return img.resize((size, size), Image.LANCZOS)


for dens, px in SIZES.items():
    out = os.path.join(BASE, f"mipmap-{dens}")
    os.makedirs(out, exist_ok=True)
    draw_icon(px).save(os.path.join(out, "ic_launcher.png"))
print("iconos generados")
