"""Compare the actual creative grid captured by TextbookCheck to the release jar (Pillow)."""

import argparse
import io
import json
import re
from pathlib import Path
from zipfile import ZipFile

from PIL import Image

MOD = "mushoku_tensei_reborn"


def compare(directory: Path, jar: Path) -> None:
    if not (directory / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("No successful client sample")
    line = (directory / "pages.txt").read_text(encoding="utf-8").splitlines()[0]
    _, left, top, labels = line.split(" ", 3)
    books = re.findall(rf"{MOD}:(spell_book_\w+)", labels)
    grid = Image.open(directory / "creative.png").convert("RGB")
    with ZipFile(jar) as archive:
        expected = {Path(name).stem for name in archive.namelist()
                    if name.startswith(f"assets/{MOD}/models/item/spell_book_") and name.endswith(".json")}
        if len(set(books)) != len(books) or not expected or set(books) != expected or grid.size != (1140, 810):
            raise SystemExit("Expected one cover per packaged textbook at the capture resolution")
        for i, book in enumerate(books):
            name = f"assets/{MOD}/models/item/{book}.json"
            layer = json.loads(archive.read(name))["textures"]["layer0"]
            namespace, path = layer.split(":")
            sprite = archive.read(f"assets/{namespace}/textures/{path}.png")
            art = Image.open(io.BytesIO(sprite)).convert("RGBA").resize((32, 32), Image.Resampling.NEAREST)
            # Vanilla creative slots, GUI scale 2. The original bindings use 2x2 pixel blocks.
            x = 2 * (int(left) + 9 + 18 * (i % 9))
            y = 2 * (int(top) + 18 + 18 * (i // 9))
            visible = 0
            for u in range(32):
                for v in range(32):
                    pixel = art.getpixel((u, v))
                    if pixel[3] == 0:
                        continue
                    actual = grid.getpixel((x + u, y + v))
                    # The GUI lighting in 1.21.1 shifts solid sprite channels by up to three.
                    if max(abs(a - b) for a, b in zip(actual, pixel[:3])) > 4:
                        raise SystemExit(f"Slot {i + 1} differs from {book} at {u},{v}")
                    visible += 1
            if not visible:
                raise SystemExit(f"Blank cover for {book}")
            print(f"{i + 1} {book} {visible} opaque pixels")
    print("PASS all displayed covers match the packaged models")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, help="runs/textbookCheck/<run>")
    parser.add_argument("jar", type=Path)
    args = parser.parse_args()
    compare(args.directory, args.jar)
