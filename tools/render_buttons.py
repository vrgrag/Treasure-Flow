"""Overlay Accept/Skip/Retry on gray screens and on Crop-simulated frames."""
from __future__ import annotations

import os

from PIL import Image, ImageDraw, ImageFont

SRC = r"D:\flutter_proj\Treasure_Flow\.preview\gray_screens"
OUT = r"D:\flutter_proj\Treasure_Flow\.preview\gray_buttons"
os.makedirs(OUT, exist_ok=True)

# Fractions of SOURCE artwork height: empty gold band inside the plaque.
METRICS = {
    "Vertical_Notifications_Screen.png": (0.455, 0.585, "invite", False),
    "Horizontal_Notifications_Screen.png": (0.55, 0.705, "invite", True),
    "Vertical_Nowifi_Screen.png": (0.395, 0.505, "offline", False),
    "Horizontal_Nowifi_Screen.png": (0.52, 0.695, "offline", True),
}

# Typical device frames to verify Crop math.
FRAMES = {
    "port_tall": (1080, 2340),   # 19.5:9
    "port_16": (1080, 1920),
    "land_wide": (2340, 1080),
    "land_16": (1920, 1080),
}


def crop_into(src: Image.Image, fw: int, fh: int) -> Image.Image:
    sw, sh = src.size
    factor = max(fw / sw, fh / sh)
    nw, nh = int(sw * factor), int(sh * factor)
    scaled = src.resize((nw, nh), Image.Resampling.LANCZOS)
    left = (nw - fw) // 2
    top = (nh - fh) // 2
    return scaled.crop((left, top, left + fw, top + fh))


def gold_pill(draw: ImageDraw.ImageDraw, box, label: str, muted: bool = False) -> None:
    x0, y0, x1, y1 = box
    fill = (180, 110, 20, 235) if muted else (255, 200, 50, 245)
    outline = (120, 70, 10, 255) if muted else (255, 230, 140, 255)
    draw.rounded_rectangle(box, radius=int((y1 - y0) * 0.28), fill=fill, outline=outline, width=3)
    # label
    try:
        font = ImageFont.truetype("arialbd.ttf", max(18, int((y1 - y0) * 0.42)))
    except OSError:
        font = ImageFont.load_default()
    tw = draw.textlength(label, font=font)
    tx = (x0 + x1) / 2 - tw / 2
    ty = (y0 + y1) / 2 - (y1 - y0) * 0.28
    draw.text((tx + 1, ty + 1), label, fill=(40, 20, 0, 180), font=font)
    draw.text((tx, ty), label, fill=(255, 255, 255, 255), font=font)


def place_buttons(canvas: Image.Image, band_top: float, band_bot: float, kind: str, landscape: bool) -> Image.Image:
    w, h = canvas.size
    zone_y0 = band_top * h
    zone_y1 = band_bot * h
    zone_h = zone_y1 - zone_y0
    out = canvas.convert("RGBA")
    overlay = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)

    # visualize band
    draw.rectangle([0, zone_y0, w, zone_y1], outline=(0, 255, 80, 160), width=2)

    if kind == "invite":
        if landscape:
            bh = min(zone_h * 0.72, h * 0.12)
            bw = w * 0.26
            gap = w * 0.03
            cy = zone_y0 + (zone_h - bh) / 2
            cx = w / 2
            gold_pill(draw, (cx - gap / 2 - bw, cy, cx - gap / 2, cy + bh), "Accept")
            gold_pill(draw, (cx + gap / 2, cy, cx + gap / 2 + bw, cy + bh), "Skip", muted=True)
        else:
            ah = min(zone_h * 0.42, h * 0.055)
            sh = min(zone_h * 0.36, h * 0.048)
            gap = max(8, zone_h * 0.06)
            bw = w * 0.70
            total = ah + gap + sh
            y = zone_y0 + (zone_h - total) / 2
            x0 = (w - bw) / 2
            gold_pill(draw, (x0, y, x0 + bw, y + ah), "Accept")
            gold_pill(draw, (x0, y + ah + gap, x0 + bw, y + ah + gap + sh), "Skip", muted=True)
    else:
        bh = min(zone_h * 0.55, h * (0.10 if landscape else 0.05))
        bw = w * (0.30 if landscape else 0.55)
        y = zone_y0 + (zone_h - bh) / 2
        x0 = (w - bw) / 2
        gold_pill(draw, (x0, y, x0 + bw, y + bh), "Retry")

    return Image.alpha_composite(out, overlay).convert("RGB")


def main() -> None:
    for name, (bt, bb, kind, land) in METRICS.items():
        src = Image.open(os.path.join(SRC, name)).convert("RGB")
        # native artwork overlay
        native = place_buttons(src, bt, bb, kind, land)
        native.save(os.path.join(OUT, "native_" + name))

        # Crop onto device frames of matching orientation
        for fname, (fw, fh) in FRAMES.items():
            is_land = fw > fh
            if is_land != land:
                continue
            cropped = crop_into(src, fw, fh)
            # reproject band through Crop
            sw, sh = src.size
            factor = max(fw / sw, fh / sh)
            painted = sh * factor
            top = (fh - painted) / 2
            c_bt = (top + bt * painted) / fh
            c_bb = (top + bb * painted) / fh
            framed = place_buttons(cropped, c_bt, c_bb, kind, land)
            framed.save(os.path.join(OUT, f"{fname}_{name}"))
            print(name, fname, f"band {c_bt:.3f}..{c_bb:.3f}")
    print("wrote", OUT)


if __name__ == "__main__":
    main()
