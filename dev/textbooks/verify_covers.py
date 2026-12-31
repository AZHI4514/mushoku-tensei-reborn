"""Compare the actual creative grid captured by TextbookCheck to the release jar (Pillow)."""

import argparse
import io
import json
import re
from pathlib import Path
from zipfile import ZipFile

from PIL import Image

MOD = "mushoku_tensei_reborn"


def check_sprite(name: str, art: Image.Image) -> None:
    # At GUI scale 2 the atlas can sample any texel of a 2x2 group. Partial alpha
    # also blends with the slot, so a source-only check can catch both before launch.
    if art.size != (64, 64) or any(v not in (0, 255) for _, v in art.getchannel("A").getcolors()):
        raise SystemExit(f"{name}: expected 64x64 with binary alpha")
    half = art.resize((32, 32), Image.Resampling.NEAREST)
    if half.resize(art.size, Image.Resampling.NEAREST).tobytes() != art.tobytes():
        raise SystemExit(f"{name}: book pixels must align to the 2x2 grid")


def compare(directory: Path, jar: Path) -> None:
    if not (directory / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("No successful client sample")
    line = (directory / "pages.txt").read_text(encoding="utf-8").splitlines()[0]
    _, left, top, labels = line.split(" ", 3)
    books = re.findall(rf"{MOD}:(spell_book_\w+)", labels)
    grid = Image.open(directory / "creative.png").convert("RGB")
    with ZipFile(jar) as archive:
        expected = {"spell_book_" + Path(n).stem for n in archive.namelist()
                    if n.startswith(f"data/{MOD}/spell/") and n.endswith(".json")}
        if len(set(books)) != len(books) or set(books) != expected or grid.size != (1140, 810):
            raise SystemExit(f"Expected {len(expected)} distinct books at the capture resolution")
        for i, book in enumerate(books):
            name = f"assets/{MOD}/models/item/{book}.json"
            layer = json.loads(archive.read(name))["textures"]["layer0"]
            namespace, path = layer.split(":")
            sprite = archive.read(f"assets/{namespace}/textures/{path}.png")
            art = Image.open(io.BytesIO(sprite)).convert("RGBA")
            check_sprite(book, art)
            art = art.resize((32, 32), Image.Resampling.NEAREST)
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
    parser.add_argument("directory", type=Path, nargs="?", help="runs/textbookCheck/<run>")
    parser.add_argument("jar", type=Path, nargs="?")
    parser.add_argument("--sources", type=Path, help="Check cover pixels below a project root without a client")
    args = parser.parse_args()
    if args.sources:
        covers = sorted((args.sources / "src/main/resources/assets" / MOD / "textures/item").glob("spell_book_*.png"))
        if not covers:
            parser.error("No spell book covers found")
        for cover in covers:
            check_sprite(cover.name, Image.open(cover).convert("RGBA"))
        print(f"PASS {len(covers)} cover sprites")
    elif args.directory and args.jar:
        compare(args.directory, args.jar)
    else:
        parser.error("Pass --sources ROOT or a client directory and a jar")
