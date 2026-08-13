"""Measure gold plaque bounds on gray-flow artwork."""
from __future__ import annotations

import os

import numpy as np
from PIL import Image

BASE = r"D:\flutter_proj\Treasure_Flow\.preview\gray_screens"


def gold_mask(arr: np.ndarray) -> np.ndarray:
    r = arr[:, :, 0].astype(np.int16)
    g = arr[:, :, 1].astype(np.int16)
    b = arr[:, :, 2].astype(np.int16)
    return (r > 140) & (g > 90) & (b < 160) & (r > b + 30)


def main() -> None:
    names = [
        "Vertical_Notifications_Screen.png",
        "Horizontal_Notifications_Screen.png",
        "Vertical_Nowifi_Screen.png",
        "Horizontal_Nowifi_Screen.png",
    ]
    for name in names:
        path = os.path.join(BASE, name)
        im = Image.open(path)
        arr = np.asarray(im)
        h, w = arr.shape[:2]
        mask = gold_mask(arr)
        row_frac = mask.mean(axis=1)
        col_frac = mask.mean(axis=0)

        def longest_run(vec: np.ndarray, thresh: float) -> tuple[int, int]:
            good = vec > thresh
            best = (0, 0)
            start = None
            for i, v in enumerate(good):
                if v and start is None:
                    start = i
                if (not v) and start is not None:
                    if i - 1 - start > best[1] - best[0]:
                        best = (start, i - 1)
                    start = None
            if start is not None and h - 1 - start > best[1] - best[0]:
                best = (start, len(vec) - 1)
            return best

        ry = longest_run(row_frac, 0.18)
        rx = longest_run(col_frac, 0.08)
        # tighten: rows with gold in the horizontal plaque band
        inner_rows = row_frac.copy()
        if rx[1] > rx[0]:
            band = mask[:, rx[0] : rx[1] + 1]
            inner_rows = band.mean(axis=1)
        ry2 = longest_run(inner_rows, 0.35)

        print(f"\n{name}  {w}x{h}  gold={mask.mean():.3f}")
        print(f"  row run 0.18: {ry}  frac {ry[0]/h:.4f}..{ry[1]/h:.4f}")
        print(f"  col run 0.08: {rx}  frac {rx[0]/w:.4f}..{rx[1]/w:.4f}")
        print(f"  inner row 0.35: {ry2} frac {ry2[0]/h:.4f}..{ry2[1]/h:.4f}  bottom={ry2[1]/h:.4f}")

        # sample a few rows near the lower plaque to see leftover empty gold
        if ry2[1] > ry2[0]:
            plaque_h = ry2[1] - ry2[0]
            for t in (0.55, 0.65, 0.75, 0.85, 0.92):
                y = ry2[0] + int(plaque_h * t)
                print(f"    y={y} ({y/h:.3f}) gold_in_plaque_x={inner_rows[y]:.3f}")


if __name__ == "__main__":
    main()
