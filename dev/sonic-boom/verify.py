"""Check actual wind fragments in a completed dev/sonic-boom run. Requires Pillow and NumPy."""
from pathlib import Path
import argparse
import numpy as np
from PIL import Image


def pixels(path):
    with Image.open(path) as frame:
        rgb = np.asarray(frame.convert("RGB"), dtype=np.int16)
    h, w = rgb.shape[:2]
    # Exclude hotbar, status bars and the very edge of the image.
    r, g, b = rgb[h // 12:4 * h // 5, w // 16:-w // 16].transpose(2, 0, 1)
    bright = (g >= 232) & (b > 220) & (r > 175) & (g > r + 3) & (abs(g - b) < 27)
    mint = (g > 212) & (b > 206) & (r + 12 < g) & (abs(g - b) < 39)
    return bright, bright | mint


def check(root):
    for name, minimum in (("first", 350), ("third", 70), ("flight", 450),
                          ("third-flight", 180), ("silent", 400), ("side", 65), ("impact", 70),
                          ("cancelled", 0), ("after", 0), ("covered", 0)):
        _, visible = pixels(root / (name + ".png"))
        n = int(visible.sum())
        print(f"{name} wind pixels {n}")
        if (minimum and n < minimum) or (not minimum and n > 40):
            raise AssertionError(f"{name} expected {'visible blade' if minimum else 'clear view'}, got {n}")

    # Use the widest bright front during the first real cast, not an assumed network delay.
    stream = (root / "samples.txt").read_text(encoding="utf8").splitlines()
    # Tie frames to the first cast and camera. Never substitute the later silent or side views.
    paths = set()
    for row in stream:
        if "distance=" not in row or "FIRST_PERSON" not in row:
            continue
        frame, tick = map(int, row.split()[:2])
        if 125 < tick < 315:
            paths.add(root / f"tick-{tick}.png")
            extra = root / f"front-{frame}.png"
            if extra.is_file():
                paths.add(extra)
    if not paths:
        raise AssertionError("No flight sample")
    candidates = []
    for path in sorted(paths):
        bright, _ = pixels(path)
        y, x = np.where(bright)
        if x.size < 600:
            continue
        left, right = np.percentile(x, [.5, 99.5])
        width = right - left
        if width < .53 * bright.shape[1]:
            continue
        bands = [y[(x > left + z * width) & (x < left + (z + .10) * width)] for z in (.08, .45, .82)]
        if min(map(len, bands)) < 12:
            continue
        a, mid, b = (np.percentile(s, 4) for s in bands)
        candidates.append((width, ((a + b) * .5 - mid) / width, path.name))
    if not candidates:
        raise AssertionError("No unobstructed front to measure")
    span, rise, label = max(candidates)
    print(f"{label} luminous blade spans {span:.0f} px, arc rise {rise:.3f}")
    if rise < .015:
        raise AssertionError("Wind crest is flat when viewed along the cast")
    print("PASS wind blade, curved crest, impact, cancellation, cleanup and wall occlusion")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("run", type=Path)
    check(ap.parse_args().run)
