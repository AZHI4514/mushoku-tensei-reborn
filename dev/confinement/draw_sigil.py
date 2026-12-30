"""Bake the ground seal and its pixel-art thumbnail. Development only (PyMuPDF and Pillow)."""
from pathlib import Path

import pymupdf
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
TEXTURES = HERE.parents[1] / "src/main/resources/assets/mushoku_tensei_reborn/textures"


def engraving():
    with pymupdf.open(HERE / "sigil.svg") as source:
        page = source[0].get_pixmap(matrix=pymupdf.Matrix(6, 6), colorspace=pymupdf.csGRAY)
        ink = Image.frombytes("L", (page.width, page.height), page.samples)
    ink = ink.resize((512, 512), Image.Resampling.LANCZOS)
    # Precompute two scales of bloom, so the shader doesn't blur each pixel at runtime.
    path = TEXTURES / "effect/confinement.png"
    path.parent.mkdir(exist_ok=True)
    Image.merge("RGB", (ink, ink.filter(ImageFilter.GaussianBlur(4)),
                        ink.filter(ImageFilter.GaussianBlur(14)))).save(path, optimize=True)
    return ink


def thumbnail(ink):
    # The existing GUI uses doubled pixels. Simplify the engraving at 48px and accent the five tips.
    icon = Image.new("RGBA", (48, 48))
    draw = ImageDraw.Draw(icon)
    draw.ellipse((1, 3, 46, 44), fill="#23113e")
    draw.ellipse((2, 4, 45, 43), fill="#59278f", outline="#bb6dfe")
    draw.ellipse((3, 5, 44, 42), fill="#391565", outline="#f4c2ff")
    lines = ink.resize((44, 40), Image.Resampling.LANCZOS)
    colors = ["#512486", "#6630ad", "#934edc", "#bb6dfe", "#db9eff", "#f4c2ff", "#fff9ff"]
    for y in range(lines.height):
        for x in range(lines.width):
            if ((x - 21.5) / 20.5)**2 + ((y - 19.5) / 18.5)**2 < 1:
                draw.point((x + 2, y + 4), colors[min(6, lines.getpixel((x, y)) // 26)])
    star = [(13, 8), (43, 31), (4, 28), (38, 10), (22, 42)]
    draw.line(star + star[:1], fill="#f4c2ff")
    for x, y in star:
        draw.line((x - 1, y, x + 1, y), fill="#ffcb6e")
        draw.line((x, y - 2, x, y + 2), fill="#ffcb6e")
        draw.point((x, y), fill="#fff9ef")
    draw.polygon([(24, 19), (27, 24), (24, 29), (21, 24)], fill="#512486", outline="#ffcb6e")
    draw.line((24, 22, 24, 26), fill="#fff9ef")
    draw.line((23, 24, 25, 24), fill="#fff9ef")
    icon.resize((96, 96), Image.Resampling.NEAREST).save(
        TEXTURES / "gui/magic/barrier_confinement_barrier.png", optimize=True)


if __name__ == "__main__":
    thumbnail(engraving())
