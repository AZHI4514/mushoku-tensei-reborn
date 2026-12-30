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
    # Stay off the crosshair, arms, HUD and sand/sky silhouette. The roll of the
    # billows survives a five-pixel blur, fine grit does not. Count both albedos.
    pixels = np.asarray(image, dtype=np.int16)
    blur = np.asarray(image.filter(ImageFilter.GaussianBlur(5)), dtype=np.int16)
    detail = (pixels - blur)[175:405, 260:1020, 0].copy()
    detail[:, 345:415] = 0
    # Long trails make many more edge crossings in one direction. Round grains
    # give similar counts along rows and columns, even when their sizes differ.
    grains = np.abs(detail) > 23
    edges = [np.count_nonzero(np.diff(grains, axis=axis)) for axis in (0, 1)]
    print(name, "grain edge crossings", edges)
    require(max(edges) <= 2 * min(edges), f"{name}: streaks instead of grains")
    return int(np.sum(detail > 23)), int(np.sum(detail < -23))


def coverage(image):
    r, g, b = np.asarray(image, dtype=np.int16)[60:426, 120:-120].transpose(2, 0, 1)
    return np.mean((r > g + 28) & (g > b + 27))


def check(directory, wall_only):
    require((directory / "result.txt").read_text(encoding="utf-8").startswith("PASS "), "no completed client run")
    wall = frame(directory, "wall")
    require(coverage(wall) > .55, "no mature exterior sand wall")
    bright, dark = texture(wall, "wall")
    print("Exterior fleck pixels, light / dark", bright, dark)
    require(min(bright, dark) >= 35, "outer wall lost its flying sand beyond five blocks")
    if wall_only:
        print("PASS exterior")
        return
    names = "cancel hand third before rise front wall inside wind roof outside last clear observer".split()
    shots = {name: frame(directory, name) for name in names}
    sand = {k: round(float(coverage(im)), 4) for k, im in shots.items()}
    print("Sand coverage", sand)
    require(sand["cancel"] < .1 and sand["clear"] < .1, "lingering cloud after release or expiry")
    require(sand["rise"] < sand["front"] < sand["wall"], "no visible expansion")
    require(sand["observer"] > .2 and sand["outside"] > .55, "lost world or observer volume")
    require(min(sand[k] for k in ("inside", "wind", "roof")) > .72, "insufficient interior occlusion")
    for name in ("inside", "wind"):
        light, shadow = texture(shots[name], name)
        print(name, "fleck pixels", light, shadow)
        require(min(light, shadow) > 50, f"{name}: flat tint instead of moving grains")
    diff = np.abs(np.asarray(wall, dtype=np.int16) - np.asarray(shots["outside"], dtype=np.int16))
    require(diff[155:415, 255:1025].mean() > 3.0, "motionless bank at the same camera position")

    # Keep the original light-sand and cleanup checks. Thin trails alone can
    # pass the color count, but leave no solid 7 x 7 patches in the handful.
    ink, cores = [], []
    for name in ("cancel", "hand", "before", "clear"):
        sample = np.asarray(shots[name], dtype=np.int16)[360:580, 660:1030]
        ink.append(int((np.abs(sample - [255, 237, 170]).max(2) < 10).sum()))
        r, g, b = sample.transpose(2, 0, 1)
        warm = (r > 225) & (g > 135) & (g - b > 45) & (r - b > 70)
        core = Image.fromarray(warm.astype(np.uint8)).filter(ImageFilter.MinFilter(7))
        cores.append(int(np.count_nonzero(core)))
    print("Sand in hand", ink, "solid patches", cores)
    require(min(ink[1:3]) > max(ink[0], ink[3]) + 50, "palm grit missing or remained after release")
    require(min(cores[1:3]) > max(cores[0], cores[3]) + 100, "palm sand did not form a clump")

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
