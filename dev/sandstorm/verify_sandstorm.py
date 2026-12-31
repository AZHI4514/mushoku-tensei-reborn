"""Run after dev/sandstorm/check.gradle. Pillow and NumPy read actual framebuffer captures."""
import argparse
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter


def require(ok, message):
    if not ok:
        raise SystemExit("FAIL " + message)


def frame(directory, name):
    image = Image.open(directory / (name + ".png")).convert("RGB")
    require(image.size == (1280, 720), f"{name}: unexpected capture size")
    return image


def texture(image, name):
    # Exclude the reticle, sky, and a margin around silhouettes. Compare the
    # billows with their low-pass image to catch both bright and dark flecks.
    image = image.crop((260, 175, 1020, 405))
    r, g, b = np.asarray(image, dtype=np.int16).transpose(2, 0, 1)
    warm = (r > g + 28) & (g > b + 27)
    dust = np.array(Image.fromarray(warm.astype(np.uint8)).filter(ImageFilter.MinFilter(17)), dtype=bool)
    dust[:, 345:415] = False
    require(dust.sum() > 30000, f"{name}: no usable dust sample")
    smooth = np.asarray(image.filter(ImageFilter.GaussianBlur(5)), dtype=np.int16)[:, :, 0]
    flecks = np.count_nonzero(np.abs(r[dust] - smooth[dust]) > 23)
    spread = smooth[dust].std()
    print(name, "flecks", flecks, "of", dust.sum(), "billow contrast", round(spread, 2))
    require(flecks < .001 * dust.sum(), f"{name}: spots or streaks in the dust")
    require(spread > 1.5, f"{name}: flat tint instead of billows")


def palm_color(sample):
    r, g, b = sample.transpose(2, 0, 1)
    return (r - g > 27) & (g - b > 30) & (r > 140) & (b > 37) & (r - b > 80)


def palm(image, name):
    # Stay inside the palm area and above the chant bar. Require a continuous,
    # softly shaded patch, not a spray of disconnected flat-colored squares.
    front = name == "face"
    box = (605, 380, 642, 414) if front else (688, 302, 851, 468)
    sample = np.asarray(image.crop(box), dtype=np.int16)
    warm = palm_color(sample)
    core = np.asarray(Image.fromarray(warm.astype(np.uint8)).filter(ImageFilter.MinFilter(5 if front else 9))) > 0
    abrupt = 0
    for axis in (0, 1):
        colors = np.moveaxis(sample, axis, 0)
        rows = np.moveaxis(warm, axis, 0)
        step = np.abs(colors[1:] - colors[:-1]).max(2)
        abrupt += np.count_nonzero((step > 28) & rows[:-1] & rows[1:])
    print(name, "palm core", core.sum(), "sharp edges", abrupt, "of", warm.sum())
    if name in ("cancel", "clear"):
        require(warm.sum() < 100, f"{name}: lingering palm dust")
        return
    require(warm.any(), f"{name}: missing palm cloud")
    require(abrupt < .09 * warm.sum(), f"{name}: sharp palm flakes")
    require(core.sum() > (80 if front else 1500), f"{name}: no continuous palm cloud")
    require(sample[:, :, 0][core].std() > 2, f"{name}: flat palm patch")
    if name in ("hand", "drift"):
        # On the low earth pose a misplaced cloud can reappear below the gauge.
        lower = np.asarray(image, dtype=np.int16)[495:548, 705:790]
        require(palm_color(lower).sum() < 100,
                f"{name}: palm cloud cut in two by the chant bar")

    # The opaque two-pixel playhead must survive compositing on this same frame.
    bar = np.asarray(image, dtype=np.int16)[470:492, 480:800]
    cursor = np.flatnonzero((bar > 252).all(2).sum(0) >= 17)
    require(len(cursor) == 2 and cursor[1] == cursor[0] + 1, f"{name}: hidden chant gauge")
    return int(cursor[0])


def coverage(image):
    r, g, b = np.asarray(image, dtype=np.int16)[60:426, 120:-120].transpose(2, 0, 1)
    return np.mean((r > g + 28) & (g > b + 27))


def check(directory, wall_only):
    require((directory / "result.txt").read_text(encoding="utf-8").startswith("PASS "), "no completed client run")
    wall = frame(directory, "wall")
    require(coverage(wall) > .55, "no mature exterior sand wall")
    texture(wall, "wall")
    if wall_only:
        print("PASS exterior")
        return
    names = "cancel third face hand drift up down before rise front inside wind roof outside last clear observer".split()
    shots = {name: frame(directory, name) for name in names}
    shots["wall"] = wall
    sand = {k: round(float(coverage(im)), 4) for k, im in shots.items()}
    print("Sand coverage", sand)
    require(sand["cancel"] < .1 and sand["clear"] < .1, "lingering cloud after release or expiry")
    require(sand["rise"] < sand["front"] < sand["wall"], "no visible expansion")
    require(sand["observer"] > .2 and sand["outside"] > .55, "lost world or observer volume")
    require(min(sand[k] for k in ("inside", "wind", "roof")) > .72, "insufficient interior occlusion")
    for name in ("inside", "wind", "roof", "outside"):
        texture(shots[name], name)

    for name in ("cancel", "clear"):
        palm(shots[name], name)
    marks = [palm(shots[name], name) for name in ("face", "hand", "drift", "up", "down", "before")]
    require(all(a < b for a, b in zip(marks, marks[1:])), "chant gauge did not advance")
    print("Chant cursor", marks)

    # Compare different instants at the same viewpoint, away from the HUD.
    for first, second, box in (("wall", "outside", (255, 155, 1025, 415)),
                               ("inside", "wind", (300, 184, 600, 394)),
                               ("hand", "drift", (719, 366, 789, 434))):
        a, b = (np.asarray(shots[key].crop(box), dtype=np.int16) for key in (first, second))
        change = np.abs(a - b).mean()
        print(first, second, "motion", round(change, 2))
        require(change > (3 if first == "wall" else 1.5), f"{first}: motionless dust")

    path = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn"
    art = Image.open(path / "textures/gui/magic/earth_sandstorm.png").convert("RGBA")
    expected = np.asarray(art.resize((40, 40), Image.Resampling.NEAREST), dtype=np.int16)
    mask = expected[:, :, 3] == 255
    timers = []
    for name in ("rise", "front", "wall", "inside", "clear"):
        bar = np.asarray(shots[name], dtype=np.int16)[336:384, 10:58]
        timers.append(int((np.abs(bar - [110, 232, 245]).max(2) < 5).sum()))
        require((np.abs(bar - [255, 214, 119]).max(2) < 5).sum() > 390, "missing selected outline")
        if name not in ("rise", "front"):
            delta = np.abs(bar[4:44, 4:44] - expected[:, :, :3]).max(2)
            require((delta[mask] < 5).mean() > .85, f"{name}: actual HUD did not show Sandstorm art")
    require(timers[0] > timers[1] > 0 and timers[2:] == [0, 0, 0], "cooldown did not shrink and clear")
    print("PASS", len(shots), "frames, selected spell icon, cooldown pixels", timers)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--wall-only", action="store_true")
    args = parser.parse_args()
    check(args.directory, args.wall_only)
