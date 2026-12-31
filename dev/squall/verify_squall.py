"""Replay Squall's integrated-server timeline and the same frame's actual rain passes, icon and HUD."""
import argparse
import re
from pathlib import Path

import numpy as np
from PIL import Image


def require(value, message):
    if not value:
        raise SystemExit("FAIL " + message)


def fields(line):
    return dict(token.split("=", 1) for token in line.split() if "=" in token)


def verify(directory):
    def load(name):
        return (directory / name).read_text(encoding="utf-8")

    # The witness stays in the open while the caster moves between the three viewpoints.
    rows = [line for line in load("server.txt").splitlines() if line.split()[0].isdigit()]
    require(rows and rows[0].startswith("0 "), "missing activation tick after payment")
    require(len(rows) == 911, "missing server ticks")
    start = int(rows[0].split()[1])
    for i, row in enumerate(rows):
        state = fields(row)
        require(row.startswith(f"{i} {start+i} "), f"gap at tick {i}")
        owner = "SQUALL" if i < 720 else "THUNDERSTORM"
        require(state["witness"] == owner and int(state["wet"]) == min(i+1, 720), f"rain owner at tick {i}")
        require(state["rainBolts"] == "0" and int(state["otherBolts"]) == int(i >= 840), f"strike at tick {i}")
        if i >= 280:
            require(int(state["other"]) == i-280, f"other cloud time at tick {i}")
        if i < 500 or i > 580:
            require(state["vanilla"] == ("true" if i > 580 else "false"), f"vanilla weather at tick {i}")
        if i in (50, 130, 205, 440, 765, 810):
            require(abs(float(state["speed"]) - (1 if i in (130, 205) else .5)) < 1e-5, f"speed at {i}")
    require(load("result.txt").startswith("PASS "), "client did not finish cleanly")
    log = load("samples.txt").splitlines()
    other = next(fields(row)["other"] for row in load("server.txt").splitlines() if row.startswith("other="))
    strikes = [line for line in log if line.startswith("StormStrikes[")]
    require(len(strikes) == 1 and f"cloud={other}, age=560," in strikes[0], "wrong strike owner or time")
    # The strike record also has an age. It is a packet, not a framebuffer capture.
    captures = [line for line in log if re.match(r"^[a-z]+ age=", line)]
    samples = {line.split()[0]: fields(line) for line in captures}
    require(len(samples) == len(captures) == len(log) - 1, "duplicate or unknown frame record")
    names = ("clear cancel gather third deck start cooldown open under roof outside drift overlap last stop fade "
             "remaining strike after").split()
    require(set(samples) == set(names), f"incomplete samples: {set(names) ^ set(samples)}")
    frames = {}
    for name in names:
        frame = Image.open(directory / (name + ".png")).convert("RGB")
        require(frame.size == (1280, 720), f"wrong resolution for {name}")
        frames[name] = np.asarray(frame, dtype=np.int16)
        data = samples[name]
        age = float(data["age"])
        wet = int(0 <= age < 720) + int(age >= 361)
        require(int(data["weatherPassPeak"]) == wet, f"{name} wrong rain count")
        if age >= 0:
            require(int(data["volumePassPeak"]) == int(age < 780) + int(age >= 280), f"{name} cloud count")
            require(data["mana"] == "75", f"{name} mana")
        if age < 840:
            require(data["boltPeak"] == data["scorchPassPeak"] == "0", f"{name} spurious bolt or scorch")
        if age < 280:
            require(data["gustPassPeak"] == "0", f"{name} gust")
    require(int(samples["strike"]["scorchPassPeak"]) == 1, "missing Cumulonimbus impact")
    require(709 <= float(samples["last"]["age"]) < 720 <= float(samples["stop"]["age"]) < 734,
            "rain boundary not captured")
    require(0 < float(samples["gather"]["chant"]) < float(samples["deck"]["chant"]) < 1,
            "missing cloud formation")
    art_path = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic"
    art = Image.open(art_path / "water_squall.png").convert("RGBA")
    icon = np.asarray(art.resize((40, 40), Image.Resampling.NEAREST), dtype=np.int16)
    covered = icon[:, :, 3] == 255
    timers = []
    for key in ("start", "cooldown", "open", "roof", "outside", "after"):
        bar = frames[key][336:384, 10:58]
        timers.append(int((np.abs(bar - [110, 232, 245]).max(2) < 5).sum()))
        require((np.abs(bar - [255, 214, 119]).max(2) < 5).sum() > 390, f"{key} selection outline")
        if key not in ("start", "cooldown"):
            delta = np.abs(bar[4:44, 4:44] - icon[:, :, :3]).max(2)
            require((delta[covered] < 5).mean() > .85, f"{key} missing Squall icon")
    require(timers[0] > timers[1] > 0 and not any(timers[2:]), f"cooldown {timers}")
    for key in ("gather", "deck"):
        band = frames[key][470:492, 480:800]
        cursor = np.flatnonzero((band > 252).all(2).sum(0) >= 17)
        require(len(cursor) == 2 and cursor[1] - cursor[0] == 1, f"{key} chant gauge")
    # At fixed camera angles the upper centre sees sky or the dry underside of the eave.
    # Look for bright narrow lines at least five pixels high, not just a darker sky.
    def streaks(key):
        y = frames[key][15:128, 300:950, 1]
        bright = y[:, 4:-4] - np.maximum(y[:, :-8], y[:, 8:]) > 12
        return int((bright[:-4] & bright[1:-3] & bright[2:-2] & bright[3:-1] & bright[4:]).sum())

    rain_pixels = {key: streaks(key) for key in ("deck", "open", "under", "roof", "outside", "drift", "last", "stop")}
    require(max(rain_pixels[k] for k in ("deck", "roof")) < 40, f"rain before release or under roof {rain_pixels}")
    require(min(rain_pixels[k] for k in ("open", "under", "last")) > 120, f"missing exposed streaks {rain_pixels}")
    require(max(rain_pixels[k] for k in ("outside", "drift")) > 30, f"lost exterior curtain {rain_pixels}")
    print("Vertical streak samples", rain_pixels)
    # A stationary exterior camera must see a moving curtain inside the radius.
    delta = np.abs(frames["outside"][90:340, 320:960] - frames["drift"][90:340, 320:960])
    require(delta.mean() > 1, "lost rain outside the footprint")
    sky = lambda key: frames[key][80:300, 300:900]
    require(sky("gather").mean() - sky("deck").mean() > 15, "missing gathering cloud")
    require(sky("roof")[:, :, 2].mean() + 16 < sky("under")[:, :, 2].mean(), "missing overhang")
    require(sky("outside")[:, :, 0].std() > 5, "no visible rain or cloud edge outside")
    print("PASS 720 wet ticks, 19 frames, independent clouds, one later strike, original weather, HUD", timers)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
