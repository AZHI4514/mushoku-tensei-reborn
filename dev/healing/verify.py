"""Check light, Alt selection and rendered labels in HealingCheck 960 x 720 frames (Pillow)."""
import argparse
from pathlib import Path
from PIL import Image


def verify(directory):
    report = (directory / "result.txt").read_text(encoding="utf-8")
    if not report.startswith("PASS "):
        raise SystemExit("Incomplete client run")

    def frame(name):
        im = Image.open(directory / (name + ".png")).convert("RGB")
        if im.size != (960, 720):
            raise SystemExit("Expected 960 x 720")
        return im

    def light(name, box):
        im = frame(name).crop(box)
        return sum(n for n, (r, g, b) in im.getcolors(im.width * im.height)
                   if g > 145 and r > 120 and b < g - 24 and 4 < g - r < 55)

    def lettering(im, scale, cx, top):
        # GUI coordinates, centered on the text. Exclude the plate edges and icon row.
        crop = im.crop(((cx - 24) * scale, top * scale, (cx + 24) * scale, (top + 9) * scale))
        return {(x, y) for y in range(crop.height) for x in range(crop.width)
                if max(abs(a - b) for a, b in zip(crop.getpixel((x, y)), (255, 214, 119))) <= 6}

    palm, centre = (575, 220, 935, 575), (325, 150, 620, 505)
    layouts = [("", 610, 678, 38, 2, 376, 324), ("-compact", 563, 807, 39, 3, 286, 204)]
    references = {suffix: frame("labels" + suffix) for suffix, *_ in layouts}
    # The guide is a 1:1 crop of the three normal-size plates with 4 px gutters.
    # Compare only the label masks so a different world background is harmless.
    guide = Image.open(Path(__file__).resolve().parents[2] / "docs/player-media/guide/healing-modes.png").convert("RGB")
    for i, name in enumerate(("自己", "他人", "植物")):
        expected = lettering(references[""], 2, 32, 8 + 12 * i)
        if not expected or lettering(guide, 2, 41 + 87 * i, 22) != expected:
            raise SystemExit("Outdated Healing HUD label in the player guide: " + name)
    print("PASS three guide labels match current game font")

    ex = report.startswith("PASS Ex Healing ")
    damage = report.startswith("PASS survival leaf and creative log")
    for index, name in enumerate(("self", "other", "tree")):
        if damage and name != "tree":
            continue
        for suffix, y, x, step, scale, cx, top in layouts:
            sample = "creative" if suffix else "survival"
            row = frame(sample + "-aim" if damage else name + suffix)
            rim = [i for i in range(x - 6, x + 2 * step + 30)
                   if max(abs(a-b) for a, b in zip(row.getpixel((i, y)), (255, 214, 119))) < 4]
            start = x + step * index
            if rim != list(range(start, start + 24)):
                raise SystemExit("Gold frame on wrong mode " + name + suffix)
            expected = lettering(references[suffix], scale, 32, 8 + 12 * index)
            actual = lettering(row, scale, cx, top)
            if not expected or actual != expected:
                raise SystemExit(f"Wrong Healing Alt label {name}{suffix}: {len(expected)} reference pixels, "
                                 f"{len(actual)} visible, {len(actual ^ expected)} different")
            print(name + suffix, ("自己", "他人", "植物")[index], len(actual), "matching pixels")
            if damage:
                charge = light(sample + "-chant", palm)
                pulse = light(sample + "-flash", centre)
                after = light(sample + "-after", centre)
                print(sample, "palm", charge, "flash", pulse, "after", after)
                if charge < 500 or pulse < 5000 or after >= 150:
                    raise SystemExit("Missing Healing bloom or lingering light in " + sample)
        if damage:
            print("PASS normal and compact Tree HUD, gold selection, palm charge, bloom and fade")
            return
        area = palm if index == 0 else centre
        charge = light(name + "-palm", palm)
        pulse, sparks, after = [light(name + "-" + stage, area) for stage in ("flash", "stars", "after")]
        print(name, "palm", charge, "flash", pulse, "stars", sparks, "after", after)
        if ex and name != "tree":
            # Light around a dark silhouette can pass a broad colour count. In this fixed
            # shot the pig faces the player. Measure the face against the same area after fading.
            if name == "other":
                face = (450, 330, 510, 380)
                def greens(stage):
                    return frame("other-" + stage).crop(face).getchannel("G").tobytes()
                lit = sum(now > then + 60 for now, then in zip(greens("flash"), greens("after")))
                print("Ex Healing pig face", lit, "/ 3000 pixels")
                if lit < 1200:
                    raise SystemExit("Ex Healing contact light obscured by the target")
            # Local, steady contact light fades without the beginner's field of rising stars.
            if charge < 500 or pulse < 1200 or not pulse > sparks > 100 or after >= 150:
                raise SystemExit("Missing Ex Healing glow or failed fade at " + name)
        elif charge < 500 or pulse < 5000 or not pulse > sparks > 400 or after >= 150:
            raise SystemExit("Healing light missing or failed to fade at " + name)
    if light("third", centre) < 300 or light("cancelled", centre) >= 150:
        raise SystemExit("Third-person palm or cancellation mismatch")
    print("PASS 6 HUD choices and labels, three palm/flash/fade sequences and third-person cancellation")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
