"""Bake Physical Shield's violet filigree and doubled-pixel art with PyMuPDF and Pillow."""
from pathlib import Path

import pymupdf
from PIL import Image, ImageDraw, ImageFilter

TEXTURES = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn/textures"


def engraving():
    # The pointed petals overlap in pairs. Leave the gaps between curls transparent.
    petal = """
    <path stroke="#ffffff" stroke-width="2.8" d="M0,-140 Q-7,-120 -23,-111 C-52,-92 -40,-58 0,-37
        C40,-58 52,-92 23,-111 Q7,-120 0,-140Z"/>
    <path stroke="#aaaaaa" stroke-width="1.3" d="M0,-128 C-18,-99 -65,-94 0,-43 C65,-94 18,-99 0,-128Z"/>
    <path fill="#ffffff" d="M0,-132 Q-6,-106 -15,-95 L-4,-100 L0,-63 L4,-100 L15,-95 Q6,-106 0,-132Z"/>
    <path stroke="#ffffff" stroke-width="2.3" d="M-1,-52 C-28,-63 -34,-91 -21,-91
        C-12,-91 -16,-78 -22,-83 M1,-52 C28,-63 34,-91 21,-91 C12,-91 16,-78 22,-83"/>
    <g transform="rotate(30)">
        <path stroke="#cccccc" stroke-width="2.4" d="M-35,-124 Q0,-88 35,-124 M-33,-114
            C-10,-64 27,-89 12,-98 C5,-102 1,-92 10,-92 M33,-114 C10,-64 -27,-89 -12,-98
            C-5,-102 -1,-92 -10,-92"/>
        <path fill="white" d="M0,-138 L7,-122 L0,-112 L-7,-122Z M0,-79 L5,-59 L0,-42 L-5,-59Z"/>
        <path stroke="white" stroke-width="1.5" d="M-12,-125 L0,-109 L12,-125 M-9,-52 L0,-36 L9,-52"/>
    </g>"""
    rings = "".join(f'<circle r="{r}" stroke="white" stroke-width="{w}"/>' for r, w in
                    ((138, 1.1), (131, 1.8), (106, 1.2), (38, 2.8), (34, 1.1)))
    petals = "".join(f'<g transform="rotate({a})">{petal}</g>' for a in range(0, 360, 60))
    svg = f"""<svg xmlns="http://www.w3.org/2000/svg" width="300" height="300">
    <rect width="300" height="300" fill="black"/><g transform="translate(150,150)" fill="none">
    {rings}{petals}
    <path stroke="white" stroke-width="3" d="M0,-27 Q9,-19 22,-19 Q23,9 0,28 Q-23,9 -22,-19 Q-9,-19 0,-27Z"/>
    <path fill="white" d="M0,-22 L4,-5 L17,-2 L4,2 L0,20 L-4,2 L-17,-2 L-4,-5Z"/>
    </g></svg>"""
    with pymupdf.open(stream=svg.encode(), filetype="svg") as doc:
        pix = doc[0].get_pixmap(matrix=pymupdf.Matrix(6, 6), colorspace=pymupdf.csGRAY)
        ink = Image.frombytes("L", (pix.width, pix.height), pix.samples).resize((512, 512), Image.Resampling.LANCZOS)
    Image.merge("RGB", (ink, ink.filter(ImageFilter.GaussianBlur(4)), ink.filter(ImageFilter.GaussianBlur(14)))).save(
        TEXTURES / "effect/physical_shield.png", optimize=True)


def icon():
    art = Image.new("RGBA", (48, 48))
    draw = ImageDraw.Draw(art)
    for inset, color in enumerate(("#271335", "#9154d4", "#ffdcff", "#4b2688", "#211239")):
        draw.ellipse((inset, inset, 47-inset, 47-inset), fill=color)
    for x, y in ((24, 3), (42, 13), (42, 34), (24, 44), (5, 34), (5, 13)):
        draw.polygon(((x-1, y), (24, 24), (x+1, y)), fill="#b367e3")
        draw.line((x-2, y, x+2, y), "#ffc670")
        draw.line((x, y-2, x, y+2), "#fff1ab")
    draw.ellipse((6, 6, 41, 41), outline="#ae71f0")
    crest = [(23, 5), (31, 10), (40, 12), (38, 24), (34, 31), (23, 42), (13, 31), (9, 24), (7, 12), (16, 10)]
    draw.polygon(crest, fill="#5721aa", outline="#ffe89a", width=2)
    draw.polygon([(23, 9), (30, 13), (36, 14), (34, 24), (30, 30), (23, 37)], fill="#a149dc")
    draw.line([(10, 14), (13, 24), (16, 30), (23, 37)], "#cc8fff", 2)
    star(draw, 23, 21, 9, 12)
    art.resize((96, 96), Image.Resampling.NEAREST).save(TEXTURES / "gui/magic/barrier_physical_shield.png")


def star(draw, x, y, w, h):
    draw.polygon([(x, y-h), (x+2, y-2), (x+w, y), (x+2, y+2),
                  (x, y+h), (x-2, y+2), (x-w, y), (x-2, y-2)], fill="#fff3bc")
    draw.line((x, y-h//2, x, y+h//2), "#ffffff")


def cover():
    # Keep the binding and bookmark of the other barrier volume.
    item = TEXTURES / "item"
    book = Image.open(item / "spell_book_barrier_confinement_barrier.png").resize((32, 32), Image.Resampling.NEAREST)
    draw = ImageDraw.Draw(book)
    draw.ellipse((10, 5, 24, 19), fill="#311344", outline="#8f40dc")
    draw.polygon([(17, 5), (20, 7), (23, 8), (22, 14), (17, 19), (12, 14), (11, 8), (14, 7)],
                 fill="#6328ba", outline="#ffdc94")
    draw.polygon([(17, 7), (21, 9), (20, 14), (17, 17)], fill="#c167ee")
    star(draw, 17, 11, 4, 5)
    book.resize((64, 64), Image.Resampling.NEAREST).save(item / "spell_book_barrier_physical_shield.png")


if __name__ == "__main__":
    engraving()
    icon()
    cover()
