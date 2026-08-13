#!/usr/bin/env python3
"""Copy gray-flow artwork and rebuild the adaptive launcher from Icon.png."""
from __future__ import annotations

import shutil
from pathlib import Path

from PIL import Image

ROOT = Path(r"D:\flutter_proj\Treasure_Flow")
ASSETS = ROOT / "assets"
DRAW = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
MIPMAP = ROOT / "app" / "src" / "main" / "res" / "mipmap-xxxhdpi"

SCREENS = {
    "Vertical_Loading_Screen.webp": "drift_warm_v.webp",
    "Horizontal_Loading_Screen.webp": "drift_warm_h.webp",
    "Vertical_Notifications_Screen.webp": "drift_ping_v.webp",
    "Horizontal_Notifications_Screen.webp": "drift_ping_h.webp",
    "Vertical_Nowifi_Screen.webp": "drift_hush_v.webp",
    "Horizontal_Nowifi_Screen.webp": "drift_hush_h.webp",
}


def copy_screens() -> None:
    DRAW.mkdir(parents=True, exist_ok=True)
    for src_name, dst_name in SCREENS.items():
        src = ASSETS / src_name
        dst = DRAW / dst_name
        shutil.copy2(src, dst)
        print("copied", dst_name, dst.stat().st_size)


def build_icons() -> None:
    src_path = ASSETS / "icon2.jpg"
    if not src_path.exists():
        src_path = ASSETS / "Icon.png"
    src = Image.open(src_path).convert("RGBA")
    canvas = 432  # 108dp * 4 (xxxhdpi)
    bg_color = (12, 28, 18, 255)
    background = Image.new("RGBA", (canvas, canvas), bg_color)

    # Adaptive safe zone is the inner 66%. Scale the mark to ~72% so the
    # fruit splash reaches the mask edge while the R stays inside 66%.
    mark = int(canvas * 0.72)
    icon = src.resize((mark, mark), Image.Resampling.LANCZOS)
    fg = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    off = (canvas - mark) // 2
    fg.paste(icon, (off, off), icon)

    MIPMAP.mkdir(parents=True, exist_ok=True)
    fg.save(MIPMAP / "ic_launcher_foreground.webp", "WEBP", quality=92)
    background.convert("RGB").save(MIPMAP / "ic_launcher_background.webp", "WEBP", quality=92)

    legacy = Image.new("RGBA", (canvas, canvas), bg_color)
    legacy.paste(icon, (off, off), icon)
    legacy.convert("RGB").save(MIPMAP / "ic_launcher.webp", "WEBP", quality=92)
    # round uses the same full-bleed art; the OS applies the circle mask
    legacy.convert("RGB").save(MIPMAP / "ic_launcher_round.webp", "WEBP", quality=92)
    print("icons written to", MIPMAP)


if __name__ == "__main__":
    copy_screens()
    build_icons()
