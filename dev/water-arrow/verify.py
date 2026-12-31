"""Compare real projectile frames at equal viewing distances (Pillow and NumPy)."""

import sys
from pathlib import Path

import numpy as np
from PIL import Image


def verify(run):
    report = (run / "result.txt").read_text(encoding="utf-8")
    if not report.startswith("PASS "):
        raise SystemExit(report)
    events = (run / "contacts.txt").read_text(encoding="utf-8")
    frames = (run / "frames.txt").read_text(encoding="utf-8").splitlines()
    for angle in ("side", "front"):
        camera = None
        for spell in ("arrow", "ball"):
            name = f"{spell}-{angle}"
            samples = [line.split() for line in frames if line.startswith(name + " ")]
            if not samples:
                raise SystemExit(f"{name}: no flight samples")
            sample = min(samples, key=lambda row: abs(float(row[4]) - 5.5))
            if abs(float(sample[4]) - 5.5) > .46 or f"{name} {sample[1]} " not in events:
                raise SystemExit(f"{name}: no matching shot at the comparison plane")
            eye = np.array(sample[5:], dtype=float)
            if camera is not None and np.linalg.norm(eye - camera) > .02:
                raise SystemExit(f"{name}: camera moved between shots")
            camera = eye
            image = np.asarray(Image.open(run / f"{name}.png").convert("RGB"), dtype=np.int16)
            r, g, b = image[160:-160, 190:-190].transpose(2, 0, 1)
            y, x = np.nonzero((g - r > 24) & (b - r > 25) & (g > 70))
            if not len(x):
                raise SystemExit(f"{name}: no visible water")
            w, h = np.ptp(x) + 1, np.ptp(y) + 1
            print(f"{name}: {w}x{h}, {len(x)} wet pixels, z={float(sample[4]):.3f}")
            if spell == "ball":
                if h < 65 or w < 65:
                    raise SystemExit(f"{name}: ball silhouette missing")
                continue
            # Both probes have the same focal length. A distant ball, a streak and a
            # ball with the right filename must all fail, even if the shot ID is valid.
            if not 14 <= h <= 55:
                raise SystemExit(f"{name}: wrong head size")
            columns = np.bincount(x - x.min(), minlength=w)
            if angle == "side":
                # Looking down -X, flight points left. Check broadhead, shaft and tail
                # separately so a long trail alone cannot satisfy the aspect ratio.
                head = columns[:w // 3]
                shaft = columns[w // 3:w // 2]
                tail = columns[w // 2:2 * w // 3]
                if (w < 2 * h or shaft.mean() < 2 or head.max() < 1.8 * shaft.mean()
                        or tail.max() < 1.25 * shaft.mean()):
                    raise SystemExit(f"{name}: missing broadhead, shaft or fins")
            elif not (.55 < w / h < 1.6 and .1 < len(x) / (w * h) < .52):
                raise SystemExit(f"{name}: expected a notched front profile")

    # Local hand, right of the reticle. Exclude the world text, HUD and sky.
    hand = np.asarray(Image.open(run / "formed.png").convert("RGB"), dtype=np.int16)
    r, g, b = hand[340:476, 760:985].transpose(2, 0, 1)
    if np.count_nonzero((g - r > 54) & (b - r > 50) & (abs(g - b) < 40)) < 400:
        raise SystemExit("Missing formed Water Arrow in the casting hand")
    print("PASS Water Arrow hand, side and front profiles, same observer and shot IDs")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
