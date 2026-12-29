"""Check rendered frames of the two confinement sessions. Usage: python dev/confinement/check_pixels.py SAMPLE_DIR"""
from pathlib import Path
import sys
from PIL import Image


def violet(file):
    with Image.open(file) as frame:
        # Exclude the bar thumbnail at the left. Count pixels in the world, not the selected icon.
        rgb = frame.convert("RGB").crop((66, 0, frame.width, frame.height))
        pixels = rgb.get_flattened_data() if hasattr(rgb, "get_flattened_data") else rgb.getdata()
        return sum(b > 125 and b - r > 17 and r - g > 35 for r, g, b in pixels)


def main(folder):
    low = {"before": 0, "cancel": 0, "first": 400, "third": 800, "closing": 4500,
           "sealed": 8000, "high": 8000, "overhead": 8000, "reload": 8000, "inside": 8000, "free": 0}
    for name, minimum in low.items():
        count = violet(folder / (name + ".png"))
        print(name, count)
        if count < minimum or (minimum == 0 and count > 160):
            raise SystemExit(f"{name} has {count} violet pixels outside the HUD")
    print("PASS cancellation, formation, wall, reload and removal")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
