"""Inspect the spectator frames. Use only with the SplashObserver camera and 1280x720 viewport."""
from pathlib import Path
import sys

import numpy as np
from PIL import Image


def verify(run):
    if not (run / "result.txt").read_text("utf-8").startswith("PASS "):
        raise SystemExit("Incomplete spectator capture")
    counts = {}
    for name in ("before", "wave", "coated", "moved", "back", "pinned", "released", "dense"):
        with Image.open(run / f"{name}.png") as frame:
            if frame.size != (1280, 720):
                raise SystemExit(f"Unexpected viewport in {name}")
            r, g, b = np.asarray(frame.convert("RGB"), dtype=np.int16).transpose(2, 0, 1)
        mask = (g - r > 52) & (b - r > 65) & (g > 103) & (b > 125) & (b - g < 52)
        band = mask[165:525]
        counts[name] = (int(band[:, :620].sum()), int(band[:, 685:905].sum()),
                        int(band[:, 925:1160].sum()), int(mask.sum()))
        print(name, "covered / original / moved / total", *counts[name])

    # Looking south, the stone wall and sheltered villager are on the left.
    for name in ("coated", "moved", "back", "released"):
        sheltered, original, moved, total = counts[name]
        expected, empty = (original, moved) if name == "coated" else (moved, original)
        if sheltered > 32 or expected < 75 or empty > 60 or total >= 3000:
            raise SystemExit(f"{name} water film missing, on wrong side, left behind or replayed")
    if counts["before"][3] > 32 or counts["wave"][3] < 4500:
        raise SystemExit("Expected a single splash after the dry baseline")
    if counts["pinned"][2] < counts["released"][2] + 1000 or counts["dense"][3] < 1200:
        raise SystemExit("Missing ice strike or dense field")
    print("PASS spectator film, movement, retracking, impact, recovery and dense field")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
