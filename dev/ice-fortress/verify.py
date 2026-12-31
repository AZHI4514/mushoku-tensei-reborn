"""Validate the live client's shots, cast clocks and rendered evidence. Requires Pillow."""
from pathlib import Path
import re
import sys
from PIL import Image, ImageChops


def count(im, box, test):
    area = im.crop(box)
    return sum(n for n, rgb in area.getcolors(area.width * area.height) if test(*rgb))


def delta(a, b, box):
    return count(ImageChops.difference(a, b), box, lambda r, g, b: max(r, g, b) > 30)


def verify(run):
    result = (run / "result.txt").read_text(encoding="utf-8")
    assert result.startswith("PASS "), result
    rows = (run / "frames.txt").read_text(encoding="utf-8").splitlines()
    clocks = {}
    for name in ("first", "second"):
        start, = [int(r.split()[1]) for r in rows if re.match(name + r" \d+ BlockPos", r)]
        end, = [int(r.split()[2]) for r in rows if r.startswith(name + " gone ")]
        assert end - start == 480, (name, start, end)
        clocks[name] = start
    assert 0 < clocks["second"] - clocks["first"] < 480
    lanes = ("center", "edge", "gap")
    for kind in ("water", "arrow"):
        hits = [r for r in rows if r.startswith(kind + " ")]
        assert [r.split()[1] for r in hits] == list(lanes), hits
        xyz = [tuple(map(int, re.findall(r"[xyz]=(-?\d+)", r)[:3])) for r in hits]
        x, y, z = xyz[0]
        assert xyz[1:] == [(x - 3, y, z), (x + 2, y, z + 4)], xyz
    names = ["cancel", "hand", "rise", "crest", "gap", "both", "later", "expired"]
    names.extend(kind + "-" + lane for kind in ("arrow", "water", "hit") for lane in lanes)
    frames = {}
    for name in names:
        row, = [r for r in rows if r.startswith("capture " + name + " ")]
        with Image.open(run / (name + ".png")) as im:
            assert im.size == (1280, 720), (name, im.size)
            frames[name] = im.convert("RGB")
    # A block packet precedes the mesh. Check the actual rendered walls independently.
    both, later, expired = (frames[key] for key in ("both", "later", "expired"))
    left, right = (310, 235, 590, 450), (690, 235, 980, 450)
    first = delta(both, later, right)
    second = delta(later, expired, left)
    assert first > 18000 and delta(both, later, left) < 500, ("first expiry", first)
    assert second > 18000 and delta(later, expired, right) < 500, ("second expiry", second)
    print("Removed wall pixels", first, second)
    # At z = 10 a block spans 54 pixels. Confirm the top, outer columns, sky beyond
    # both ends, clear grass through the two-cell opening, and ice above that opening.
    gap = frames["gap"]
    def ice(r, g, b):
        return 102 <= r <= 149 and 127 <= g <= 178 and 186 <= b <= 223
    for x in (478, 532, 586, 640, 694, 748, 802):
        assert count(gap, (x-12, 244, x+12, 278), ice) > 650, ("missing column", x)
    for box in [(404, 240, 440, 310), (844, 240, 880, 310), (490, 184, 780, 214)]:
        assert count(gap, box, ice) < 40, ("outside hitbox", box)
    assert count(gap, (526, 390, 554, 425), lambda r, g, b: g > r and r > b) > 720, "closed gap"
    def crystal(r, g, b):
        return g > 202 and b > 222 and g-r > 20 and b-g < 43
    palm = (710, 350, 1160, 640)
    top = (430, 55, 850, 136)
    assert count(frames["hand"], palm, crystal) > count(frames["cancel"], palm, crystal) + 150, "hand"
    assert count(frames["crest"], top, crystal) > count(frames["rise"], top, crystal) + 45, "no crystal growth"
    for name, im in frames.items():
        assert count(im, (0, 0, 45, 640), crystal) >= 25, ("missing spell HUD", name)
    # Water is sampled in flight. The arrows remain embedded in different target faces.
    for lane, x, interval in zip(lanes, (640, 805, 560), ((595, 690), (785, 1020), (355, 536))):
        arrow = delta(frames["arrow-" + lane], gap, (x-18, 340, x+18, 390))
        water = delta(frames["water-" + lane], gap, (interval[0], 320, interval[1], 415))
        assert arrow >= 10 and water >= 85, ("missing projectile", lane, arrow, water)
        print(lane, "changed pixels", arrow, water)
    print("PASS", len(frames), "frames, six real impacts and two 480-tick walls")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
