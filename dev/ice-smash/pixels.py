"""Check ice-coloured geometry in the disposable target range. Requires Pillow."""

import sys
from pathlib import Path

from PIL import Image


def count(directory, name, area):
    with Image.open(directory / (name + ".png")) as frame:
        if frame.size != (1280, 720):
            raise SystemExit(f"{name} unexpected capture size {frame.size}")
        pixels = frame.convert("RGB").crop(area)
        return sum(n for n, (r, g, b) in pixels.getcolors(pixels.width * pixels.height)
                   if b >= 170 and b - r >= 49 and g - r >= 28 and g >= 125)


def check(directory):
    if not (directory / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("No successful ice cast trace")
    if (directory / "covered.png").is_file():
        # Looking south, positive X is on the left. Both projectiles struck the same flat wall.
        views = {name: (count(directory, name, (446, 254, 638, 458)),
                        count(directory, name, (642, 254, 834, 458)))
                 for name in ("covered", "pair", "left", "rejoin", "single", "gone")}
        print("Observer cyan pixels", views)
        if max(*views["covered"], *views["gone"]) > 100:
            raise SystemExit("Ice was visible through the stone wall or after removal")
        if min(*views["pair"], *views["rejoin"]) < 500:
            raise SystemExit("A remote impact was lost or restarted from zero on re-entry")
        if any(views[k][0] > 150 or views[k][1] < 500 for k in ("left", "single")):
            raise SystemExit("Overlapping impacts did not stop independently")
        print("PASS cover, remote pair, tracking loss and return, independent removal")
        return
    centre = (490, 218, 790, 494)
    palm = (680, 246, 1190, 620)
    fields = {name: count(directory, name, centre) for name in (
        "before", "flight", "impact", "hold", "fade", "after", "shortened", "silent")}
    fields["side"] = count(directory, "side", (265, 235, 1015, 485))
    for name in ("gather", "first", "cancelled"):
        fields[name] = count(directory, name, palm)
    print("Cyan pixels", fields)
    base = max(fields["before"], fields["after"])
    if min(fields["flight"], fields["shortened"], fields["silent"], fields["side"]) <= base + 150:
        raise SystemExit("Missing airborne ice model")
    if min(fields["gather"], fields["first"]) <= fields["cancelled"] + 75:
        raise SystemExit("Missing palm water or ice after cancellation")
    if min(fields["hold"], fields["impact"]) <= base + 500:
        raise SystemExit("Missing crystal bloom at target")
    if not base + 30 < fields["fade"] < fields["hold"] * .80:
        raise SystemExit("Ice did not recede before removal")
    if fields["after"] > fields["before"] + 100:
        raise SystemExit("Ice remained after expiry")
    print("PASS palm, three releases, crossing, bloom, fade and clean target")


if __name__ == "__main__":
    check(Path(sys.argv[1]))
