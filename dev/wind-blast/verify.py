"""Check actual world frames and their own HUD. Requires Pillow and NumPy."""
from pathlib import Path
import argparse

import numpy as np
from PIL import Image

ART = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic"


def frame(path):
    with Image.open(path) as image:
        if image.size != (960, 540):
            raise AssertionError(f"Unexpected size for {path.name}")
        return np.array(image.convert("RGB"), dtype=np.int16)


def wind(rgb):
    r, g, b = rgb.transpose(2, 0, 1)
    return (r > 95) & (g > 123) & (b > 130) & (b >= r) & (b - r < 96)


def hud(rgb, label, mana, casting=False, cooling=False):
    slot = rgb[246:294, :64]
    selected = np.all(slot == (255, 214, 119), axis=2).sum()
    cooldown = np.all(slot == (110, 232, 245), axis=2).sum()
    gauge = np.all(rgb[340:418, 300:665] == (216, 174, 112), axis=2).sum()
    fill = (rgb[528, 706:824, 2] > 150).sum()
    print(label, "slot", selected, "cooldown", cooldown, "chant", gauge, "mana", fill)
    if selected < 400 or (cooldown > 0) != cooling or (gauge > 500) != casting:
        raise AssertionError(f"{label} selection, recovery or chant bar mismatch")
    if fill != 2 * round(59 * mana / 100):
        raise AssertionError(f"{label} wrong mana fill")
    if not cooling:
        icon = np.array(Image.open(ART / "wind_wind_blast.png").convert("RGBA").resize((40, 40), 0))
        opaque = icon[:, :, 3] == 255
        same = (np.abs(slot[4:44, 14:54] - icon[:, :, :3]) <= 3).all(axis=2)
        if opaque.sum() < 200 or (same & opaque).sum() < .82 * opaque.sum():
            raise AssertionError(f"{label} wrong spell icon")


def initial(root):
    for label, mana in (("first", 100), ("third", 100), ("cancelled", 100), ("after", 88)):
        rgb = frame(root / (label + ".png"))
        casting = label in ("first", "third")
        hud(rgb, label, mana, casting)
        palm = wind(rgb)[207:340, 572:737] if label == "first" else wind(rgb)[205:332, 485:580]
        if casting and palm.sum() < (250 if label == "first" else 65):
            raise AssertionError(f"{label} missing palm curl")
        if not casting and wind(rgb)[30:330, 72:895].sum() > 150:
            raise AssertionError(f"{label} lingering wind")
    for cast, mana in ((1, 88), (2, 76), (3, 64)):
        frames = [path for n in range(1, 7) if (path := root / f"cast{cast}-{n}.png").exists()]
        if not frames:
            raise AssertionError(f"Missing burst {cast}")
        def count(path):
            return int(wind(frame(path))[20:336, 80:895].sum())
        best = max(frames, key=count)
        print("air", best.name, count(best))
        if count(best) < 650:
            raise AssertionError(f"Missing wind at launch {cast}")
        hud(frame(best), best.name, mana, cooling=True)


def rescue(root, follow_up):
    samples = np.loadtxt(root / "samples.txt")
    # The last two impulses must have two separate peaks with a real descent
    # between them, even if the second packet was received a tick before takeoff.
    high = samples[(samples[:, 0] >= 580) & (samples[:, 0] < 610), 2]
    falling = samples[(samples[:, 0] >= 612) & (samples[:, 0] < 628), 2]
    rise = samples[(samples[:, 0] >= 630) & (samples[:, 0] < 651), 2]
    if min(map(len, (high, falling, rise))) < 10:
        raise AssertionError("Incomplete airborne trajectory")
    latest = falling.min()
    print("peaks", high.max(), rise.max(), "last takeoff", latest)
    if not (abs(high.max() - 24) < .15 and 4 < latest < 15 and abs(rise.max() - latest - 8) < .25
            and high.max() > falling[0] > latest < falling[-1]):
        raise AssertionError("Expected upward recovery while descending, from the second takeoff")
    ground = samples[(samples[:, 0] >= 670) & (samples[:, 0] < 680)]
    if not len(ground) or np.any(ground[:, 2] != 0) or np.any(ground[:, 3] != 20 - np.ceil(latest - 3)):
        raise AssertionError("Actual landing did not charge only the final drop")
    # Check both shoulders and the unobstructed centre on the same frame as mana and cooldown.
    best = (0, None)
    for step in range(1, 8):
        path = root / f"cast6-{step}.png"
        if not path.is_file():
            continue
        mask = wind(frame(path))[20:330]
        sides = min(mask[:, 65:285].sum(), mask[:, 675:945].sum())
        if mask[:, 365:595].sum() < 60 and sides > best[0]:
            best = (sides, path)
    if best[0] < 15:
        raise AssertionError("No clear-centred first-person slipstream")
    shot = best[1]
    hud(frame(shot), shot.name, 76 if follow_up else 28, cooling=True)


def check(root):
    result = (root / "result.txt").read_text(encoding="utf8")
    if not result.startswith("PASS survival "):
        raise AssertionError(result)
    follow_up = "follow-up" in result
    if not follow_up:
        initial(root)
    rescue(root, follow_up)
    hud(frame(root / "rescued.png"), "rescued", 76 if follow_up else 28)
    before = wind(frame(root / "observer-before.png"))
    after = wind(frame(root / "observer-after.png"))
    scores = [(int((wind(frame(path)) & ~before)[80:390, 100:860].sum()), path.name)
              for path in root.glob("side-*.png")]
    scores.sort(reverse=True)
    print("observer", scores[:4], "after", after.sum())
    if len(scores) < 3 or scores[1][0] < 200 or after.sum() > before.sum() + 100:
        raise AssertionError("Missing tracked wake or failed cleanup")
    print("PASS Wind Blast motion and HUD")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("run", type=Path)
    check(ap.parse_args().run)
