"""Verify real frames from dev/tornado/check.gradle with Pillow and NumPy."""
import sys
from pathlib import Path

import numpy as np
from PIL import Image


def require(ok, message):
    if not ok:
        raise SystemExit("FAIL " + message)


def check(directory):
    require((directory / "result.txt").read_text(encoding="utf8").startswith("PASS "), "no usable live run")
    shots = {}
    for name in "cancel third face hand drift before rise column rain spin clear thunder snow late restored observer".split():
        frame = Image.open(directory / (name + ".png")).convert("RGB")
        require(frame.size == (1280, 720), "unexpected capture size " + name)
        shots[name] = np.asarray(frame, dtype=np.int16)
    samples = {line.split()[1]: line for line in (directory / "samples.txt").read_text(encoding="utf8").splitlines()
               if not line.startswith("cast ")}
    gold = [255, 214, 119]
    art = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic"
    icon = Image.open(art / "wind_tornado.png").convert("RGBA").resize((40, 40), Image.Resampling.NEAREST)
    expected = np.asarray(icon, dtype=np.int16)
    mask = expected[:, :, 3] == 255
    timers = []
    for name in ("rise", "column", "rain", "restored"):
        bar = shots[name][336:384, 10:58]
        timers.append(int((np.abs(bar - [110, 232, 245]).max(2) < 5).sum()))
        require((np.abs(bar - gold).max(2) < 5).sum() > 390, "missing selected outline " + name)
        if name in ("rain", "restored"):
            delta = np.abs(bar[4:44, 4:44] - expected[:, :, :3]).max(2)
            require((delta[mask] < 5).mean() > .85, "wrong Tornado icon " + name)
    print("cooldown", timers)
    require(timers[0] > timers[1] > 0 and timers[2:] == [0, 0], "cooldown should shrink to zero")
    for i, name in enumerate(("rain", "clear", "thunder", "snow")):
        row = samples[name]
        require(f"mode={name.upper()} mana={150-50*i} " in row and
                "rain=" + str(i != 1).lower() + " thunder=" + str(i == 2).lower() in row, "wrong sky " + row)
        plate = shots[name][612:640, 832:936]
        counts = (np.abs(plate - gold).max(2) < 5).reshape(28, 4, 26).sum((0, 2))
        print(name, "gold frame", counts)
        require(counts.argmax() == i and counts[i] > 30, "Alt selector lost " + name)
    cursors = []
    for name in ("hand", "drift", "before"):
        gauge = shots[name][470:492, 480:800]
        mark = np.flatnonzero((gauge > 252).all(2).sum(0) >= 17)
        require(len(mark) == 2 and mark[1] == mark[0]+1, "hidden chant gauge " + name)
        cursors.append(mark[0])
    require(cursors[0] < cursors[1] < cursors[2], "chant gauge stuck")
    require("mode=DEFAULT" in samples["restored"] and "rain=false thunder=false" in samples["restored"],
            "weather failed to clear")
    for name in ("cancel", "hand", "drift", "before", "face", "restored"):
        r, g, b = shots[name].transpose(2, 0, 1)
        mist = (g > r+15) & (b > r+12) & (abs(g-b) < 10) & (r > 68) & (r < 214)
        count = mist[320:460, 488:650].sum() if name == "face" else mist[285:470, 700:920].sum()
        print(name, "palm", count)
        if name in ("cancel", "restored"):
            require(count < 150, "lingering hand effect " + name)
        else:
            require(count > (200 if name == "face" else 1000), "no palm vortex " + name)
    # The test world is a warm plain. Only a forced snow pass puts white flakes in this patch of sky.
    for name in ("rain", "clear", "thunder", "snow", "restored"):
        sky = shots[name][45:330, 20:265]
        flakes = ((sky.min(2) > 185) & (np.ptp(sky, axis=2) < 35)).sum()
        edges = np.abs(np.diff(sky, axis=1)).mean()
        print(name, "flakes / edges", flakes, edges)
        if name == "snow":
            require(flakes > 350, "warm plain did not receive visible snow")
        elif name in ("rain", "thunder"):
            require(edges > .55 and flakes < 200, "missing rain streaks " + name)
        else:
            require(edges < .5, "precipitation remained in clear weather " + name)
    centre = np.s_[185:471, 578:701, :]
    spin = np.abs(shots["rain"][centre] - shots["spin"][centre]).mean()
    clear = np.abs(shots["clear"][centre] - shots["restored"][centre]).mean()
    observer = np.abs(shots["observer"][centre] - shots["restored"][centre]).mean()
    print("funnel motion / clear / observer", spin, clear, observer)
    require(spin > 3 and min(clear, observer) > 12, "static or missing funnel")
    print("PASS", len(shots), "Tornado frames")


if __name__ == "__main__":
    check(Path(sys.argv[1]))
