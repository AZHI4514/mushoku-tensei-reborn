"""Check the actual tooltip pixels from -Ptooltips (Pillow), including wrapped English titles."""

import argparse
from pathlib import Path

from PIL import Image


def ink(image, rgb):
    target = bytes.fromhex(rgb)
    return sum(n for n, color in image.getcolors(image.width * image.height)
               if all(abs(v - t) <= 4 for v, t in zip(color, target)))


def verify(directory: Path) -> None:
    if not (directory / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("No successful tooltip probe")
    spells = Path(__file__).resolve().parents[2] / "src/main/resources/data/mushoku_tensei_reborn/spell"
    count = len(list(spells.glob("*.json")))
    expected = {f"{lang}-{i}" for i in range(count) for lang in ("zh_cn", "en_us")} | {"survival"}
    missing = expected.copy()
    rows = []
    for line in (directory / "hover.txt").read_text(encoding="utf-8").splitlines():
        if "\t" in line:
            rows.append(line.split("\t", 1)[1])
        elif not line.startswith("draw "):
            sample, spell, gui_width = line.split()
            rows = []
        else:
            if sample not in missing:
                raise SystemExit(f"Unexpected capture {sample}")
            missing.remove(sample)
            x, y, w, h = map(int, line.split()[1:])
            frame = Image.open(directory / f"{sample}.png").convert("RGB")
            scale = frame.width // int(gui_width)
            tip = frame.crop((x * scale, y * scale, (x + w) * scale, (y + h) * scale))
            tip = tip.resize((w, h), Image.Resampling.NEAREST)
            # Title may occupy two lines. The cost is the first blue row, followed by effect rows.
            # Allow the small RGB shift introduced by the default client renderer.
            def band(i):
                return tip.crop((0, 10*i + 2, w, 10*i + 10))

            cost = next((i for i in (2, 3) if ink(band(i), "70beff") > 12), None)
            if cost is None or ink(band(cost), "b6b6c6") < 12:
                raise SystemExit(f"{sample} missing mana or label pixels")
            separator = cost + rows.index("") - 2
            effects = tip.crop((0, (cost + 1) * 10 + 2, w, separator * 10 + 2))
            if ink(effects, "88e5a2") < 8:
                raise SystemExit(f"{sample} missing green distances")
            damaging = not spell.endswith((
                "_heat_hand", "_healing", "_flood_flush", "_deep_mist", "_fortress", ":earth_lance",
                "_confinement_barrier", "_physical_shield", "_absolute_zero", "_ice_pillar", "_squall",
                "_tornado", "_water_shield", "_splash", "_waterfall", "_wind_blast"))
            if (ink(effects, "ff817b") >= 8) != damaging:
                raise SystemExit(f"{sample} incorrect damage color")
            if ink(band(separator + 1), "b6b6c6") < 30:
                raise SystemExit(f"{sample} time table displaced")
            for i in range(separator + 2, separator + 5):
                if ink(band(i), "ffd06b") < 20:
                    raise SystemExit(f"{sample} missing gold cast or cooldown in row {i}")
            print(f"{sample} {spell} {w}x{h} ok")
    if missing:
        raise SystemExit(f"Missing samples {sorted(missing)}")
    print(f"PASS {len(expected)} rendered tooltips")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
