"""Check the shared pressure wave in a real 960×540 SonicBoomCheck run (Pillow, NumPy)."""
import argparse
from pathlib import Path

import numpy as np
from PIL import Image


def read(path):
    with Image.open(path) as frame:
        if frame.size != (960, 540):
            raise AssertionError(f"Unexpected frame size in {path.name}")
        return np.asarray(frame.convert("RGB"), dtype=np.int16)


def air(rgb, palm=False):
    # Cool light over dark masonry. The refracted core is dimmer than the wave crest.
    r, g, b = rgb.transpose(2, 0, 1)
    if palm:
        return (r >= 100) & (g > 125) & (b > 134) & (b >= r) & (b - r <= 80)
    return (r >= 140) & (g > 161) & (b > 170) & (b - r >= -9) & (b - r <= 80)


def ring(mask):
    # Count lit sectors around the reticle, away from the hotbar, hand and spell slot.
    # A flat slash or a central hit puff can be very bright without enclosing the aim.
    y, x = np.where(mask)
    x, y = x - 480, y - 270
    distance = np.hypot(x, y)
    sector = np.floor(np.arctan2(y, x) * 16 / np.pi).astype(int) % 32
    best = (0, 0, 0)
    for radius in range(90, 181, 5):
        rim = sector[(distance > .75 * radius) & (distance <= radius)]
        if rim.size < 5000 or (distance < .45 * radius).sum() > rim.size / 3:
            continue
        coverage = int((np.bincount(rim, minlength=32) >= 14).sum())
        best = max(best, (coverage, rim.size, radius))
    return best


def flight(root):
    # Position packets can precede the visible front. Choose from the same 4–6 block
    # interval as the driver, and use the very same image to verify the cooldown.
    candidates, near = [], []
    for row in (root / "samples.txt").read_text(encoding="utf8").splitlines():
        if "distance=" not in row or "FIRST_PERSON" not in row:
            continue
        frame, tick = map(int, row.split()[:2])
        distance = float(row.split("distance=")[1].split()[0])
        if 125 < tick < 315 and distance <= 10:
            path = root / f"front-{frame}.png"
            mask = air(read(path))
            score = ring(mask)
            candidates.append((*score, path.name))
            if 4 <= distance <= 6 and row.endswith(" flight"):
                near.append((score, int(mask[50:395, 65:900].sum()), path))
    if not near:
        raise AssertionError("Missing 4–6 block first-cast flight samples")
    coverage, count, radius, label = max(candidates)
    selected = max(near)[-1]
    print(f"{label} pressure ring {coverage}/32 sectors, {count} px, radius {radius}, flight={selected.name}")
    return read(selected), coverage


def check(root):
    if not (root / "result.txt").read_text(encoding="utf8").startswith("PASS "):
        raise AssertionError("Missing successful key, damage, mana and obstruction checks")
    errors = []
    frames = {name: read(root / (name + ".png")) for name in (
        "first", "third", "third-flight", "silent", "side", "impact", "cancelled", "after", "covered")}

    frames["flight"], coverage = flight(root)

    # Sample the late charge, excluding the progress gauge and the casting text.
    for name, x, y, dx, dy, minimum in (("first", 635, 265, 80, 75, 2150), ("third", 520, 240, 45, 45, 475)):
        palm = air(frames[name], palm=True)[y-dy:y+dy, x-dx:x+dx]
        quadrants = [int(q.sum()) for row in np.split(palm, 2) for q in np.split(row, 2, axis=1)]
        print(f"{name} palm {palm.sum()} px, quadrants {quadrants}")
        if palm.sum() < minimum or min(quadrants) < 25:
            errors.append(f"{name} missing rounded pressure core at the palm")

    for name, minimum in (("flight", 450), ("third-flight", 180), ("silent", 400), ("side", 65),
                          ("impact", 70), ("cancelled", 0), ("after", 0), ("covered", 0)):
        mask = air(frames[name])
        if name in ("flight", "silent", "impact", "cancelled"):
            # First person with HUD, 960×540 at GUI scale 2. The inverted vanilla
            # crosshair can contribute up to 68 bright pixels over a villager.
            # Mask only its two strokes. The hidden-HUD controls keep every pixel.
            mask[260:278, 478:480] = False
            mask[268:270, 470:488] = False
        n = int(mask[50:395, 65:900].sum())
        print(f"{name} wind pixels {n}")
        if (minimum and n < minimum) or (not minimum and n > 40):
            errors.append(f"{name} expected {'visible air' if minimum else 'clear view'}, got {n}")

    if coverage < 26:
        errors.append("No circular pressure front around the reticle in the first cast")

    # GUI scale 2. The selected icon remains separate from Sonic Blast, even during recovery.
    art = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic"
    icon = np.asarray(Image.open(art / "wind_sonic_boom.png").convert("RGBA").resize((40, 40), Image.Resampling.NEAREST))
    opaque = icon[:, :, 3] == 255
    for name, mana in (("cancelled", 100), ("first", 100), ("flight", 85),
                       ("third", 85), ("third-flight", 70), ("silent", 55)):
        rgb = frames[name]
        slot = rgb[246:294, :64]
        selected = np.all(slot == (255, 214, 119), axis=2).sum()
        cooling = np.any(np.all(slot == (110, 232, 245), axis=2))
        gauge = np.all(rgb[340:418, 300:665] == (216, 174, 112), axis=2).sum()
        fill = (rgb[528, 706:824, 2] > 150).sum()
        print(f"{name} slot={selected} cooldown={cooling} progress={gauge} mana={fill}/118")
        if selected < 400 or cooling != (name in ("flight", "third-flight", "silent")):
            errors.append(f"{name} selection or cooldown mismatch")
        if not cooling:
            same = (np.abs(slot[4:44, 14:54] - icon[:, :, :3]) <= 3).all(axis=2)
            if opaque.sum() < 200 or (same & opaque).sum() < .82 * opaque.sum():
                errors.append(f"{name} wrong Sonic Boom icon")
        if (gauge > 500) != (name in ("first", "third")) or fill != 2 * round(59 * mana / 100):
            errors.append(f"{name} cast gauge or mana mismatch")
    if errors:
        raise AssertionError("; ".join(errors))
    print("PASS pressure core, circular front, side, impact, cancellation, cleanup, obstruction and HUD")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("run", type=Path)
    check(ap.parse_args().run)
