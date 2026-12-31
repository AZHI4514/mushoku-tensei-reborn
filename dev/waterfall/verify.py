"""Check client pixels against the actual server clocks. Requires Pillow and NumPy."""
from pathlib import Path
import re
import sys

import numpy as np
from PIL import Image


def require(ok, message):
    if not ok:
        raise ValueError(message)


def verify(root: Path):
    for report in ("result.txt", "reopened.txt"):
        require((root / report).read_text("utf-8").startswith("PASS "), f"Missing successful {report}")
    logs = "\n".join((root / name).read_text("utf-8") for name in ("server.txt", "reopen-server.txt"))
    starts = [int(x) for x in (root / "outlets.txt").read_text("utf-8").splitlines()[1:]]
    require(len(starts) == 5 and 0 < starts[4] - starts[3] < 480, "No staggered overlap")
    require("natural sources=28" in logs, "Pool not accounted for")
    for i, name in enumerate(("ledge", "stairs", "pool", "left", "pair")):
        match = re.search(rf"^{name} start=(\d+) observed=(\d+) .*mana=(\d+)$", logs, re.M)
        require(match and int(match[1]) == starts[i] and int(match[3]) == 88 - i * 12, f"Bad payment or clock {name}")
        for age, state in ((479, "true"), (480, "false")):
            row = f"{name} tick={starts[i]+age} age={age} supply={state} wet={state} tail=true"
            require(logs.splitlines().count(row) == 1, f"Missing unique shutoff sample {row}")

    def frame(name):
        with Image.open(root / (name + ".png")) as image:
            require(image.size == (1280, 720), f"Wrong frame dimensions {name}")
            rgb = np.asarray(image.convert("RGB"), dtype=np.int16)
        r, g, b = rgb.transpose(2, 0, 1)
        gold = (abs(r - 255) + abs(g - 214) + abs(b - 119) < 12)[:, :64]
        cyan = (abs(r - 110) + abs(g - 232) + abs(b - 245) < 12)[:, :64]
        require(gold.sum() > 325, "Missing selected HUD slot in " + name)
        require((cyan.sum() > 8) == (name == "cooldown"), "Incorrect HUD timer in " + name)
        water = (b > r + 64) & (g > r + 30) & (b > g + 10) & (b > 135) & (g < 200)
        foam = (r > 155) & (g > 201) & (b > 214) & (b > r + 8)
        strips = [water[238:422, x:x+100].sum() for x in (500, 590, 680)]
        print(name, "columns", *strips, "foam", foam[420:475, 575:705].sum(), "timer", cyan.sum())
        return rgb, water, foam, strips

    still = frame("cancel")[0]
    hand = frame("hand")[0]
    require(np.sum(np.abs(hand[330:610, 700:1100] - still[330:610, 700:1100]) > 45) > 1200, "No gathering hand")
    frame("cooldown")
    first, water, foam, strips = frame("ledge")
    require(strips[1] > 3200 and max(strips[0], strips[2]) < 600, "Waterfall missed fixed outlet")
    require(foam[420:475, 575:705].sum() > 400 and water[480:550, 480:800].sum() > 9000, "No impact or runoff")
    second, _, _, strips = frame("ledge2")
    require(strips[1] > 3200 and np.sum(np.abs(first[248:430, 610:670] - second[248:430, 610:670]) > 20) > 900,
            "No motion within the fixed stream")
    _, water, foam, _ = frame("stairs")
    for y in range(270, 530, 55):
        require(water[y:y+55, 565:715].sum() > 150 and foam[y:y+55, 565:715].sum() > 250,
                f"Missing stair cascade at {y}")
    _, water, foam, strips = frame("pool")
    require(strips[1] > 3200 and foam[420:490, 575:705].sum() > 400, "No waterfall above pool")
    for name in ("left", "pair", "restored", "single", "dry"):
        _, _, _, (east, center, west) = frame(name)
        require(center < 850, "Unexpected centre stream in " + name)
        require((east > 2800) == (name in ("pair", "restored", "single")), "Incorrect later stream in " + name)
        require((west > 2800) == (name in ("pair", "restored", "left")), "Incorrect earlier stream in " + name)
    print("PASS Waterfall: 5 release/retreat boundaries, 12 frames, saved overlap, original pool and HUD")


def verify_bank(root: Path):
    require((root / "result.txt").read_text("utf-8").startswith("PASS bank"), "No bank check")
    with Image.open(root / "bank.png") as image:
        require(image.size == (1280, 720), "Wrong bank dimensions")
        rgb = np.asarray(image.convert("RGB"), dtype=np.int16)
    r, g, b = rgb.transpose(2, 0, 1)
    foam = (r > 155) & (g > 201) & (b > 214) & (b > r + 8)
    blue = (b > r + 64) & (g > r + 30) & (b > g + 10) & (b > 135) & (g < 200)
    spray = int(foam[480:530, 590:690].sum())
    high = int(blue[250:410, 800:900].sum())
    print("bank foam", spray, "tall stream", high)
    require(spray > 600, "Missing final sheet at pool surface")
    require(high > 2500, "Missing tall fall from below")
    require("caster burning=false" in (root / "server.txt").read_text("utf-8"), "Missing self contact")
    print("PASS Waterfall bank, high shaft and caster contact")


if __name__ == "__main__":
    if sys.argv[1] == "--bank":
        verify_bank(Path(sys.argv[2]))
    else:
        verify(Path(sys.argv[1]))
