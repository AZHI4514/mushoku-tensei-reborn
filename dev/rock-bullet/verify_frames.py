"""Check presented frames from RockBulletCheck. Run with Python and Pillow."""
from pathlib import Path
import sys
from PIL import Image, ImageChops


def frame(folder, name):
    with Image.open(folder / (name + ".png")) as image:
        if image.size != (1280, 720):
            raise SystemExit(f"Unexpected {name} frame size {image.size}")
        return image.convert("RGB")


def changes(a, b):
    delta = ImageChops.difference(a, b)
    return sum(n for n, rgb in delta.getcolors(delta.width * delta.height) if max(rgb) > 30)


def facets(image):
    # Daytime samples from the bevel, underside and two side facets in entity/earth_rock_bullet.
    palette = [(111, 70, 41), (40, 24, 18), (214, 148, 84), (234, 180, 107), (96, 54, 37), (65, 37, 25)]
    return sum(n for n, rgb in image.getcolors(image.width * image.height)
               if any(max(abs(x - y) for x, y in zip(rgb, color)) <= 3 for color in palette))


def observer(folder):
    # Looking south, a hit one block east lies just left of the reticle on a blank blue wall.
    area = (450, 275, 625, 448)
    images = {k: frame(folder, k).crop(area) for k in ("wall", "covered", "clear", "daylight", "lost", "return", "gone")}
    counts = {k: changes(images[k], images["wall" if k in ("covered", "wall") else "clear"]) for k in images}
    print("Changed pixels", counts)
    if max(counts["covered"], counts["gone"]) > 5:
        raise SystemExit("Stone visible behind opaque cover or after expiry")
    if counts["daylight"] < 30 or counts["return"] < 5:
        raise SystemExit("Missing remote impact or same-age fragments after re-entry")
    # Only inspect pixels changed by the impact. A black silhouette passes a difference-only test.
    a, b = images["daylight"], images["clear"]
    lit = sum(1 for i in range(a.width) for j in range(a.height)
              if (rgb := a.getpixel((i, j)))[0] > 92 and rgb[0] > rgb[2] + 38
              and abs(rgb[0] - b.getpixel((i, j))[0]) > 28)
    print("Sunlit chip pixels", lit)
    if lit < 8:
        raise SystemExit("Rock chips sampled the dark interior of the sunlit target")
    print("PASS remote daylight impact, occlusion, tracking restart and expiry")


def casting(folder):
    # CAPTURES.add writes only the first frame for a label, even when later frames use a different camera.
    cameras = {}
    for line in (folder / "samples.txt").read_text(encoding="utf-8").splitlines():
        fields = line.split()
        cameras.setdefault(fields[-1], fields[3])
    for label, expected in (("third", "THIRD_PERSON_BACK"), ("shortened", "FIRST_PERSON")):
        if cameras.get(label) != expected:
            raise SystemExit(f"Wrong camera for {label}: expected {expected}, captured {cameras.get(label)}")
    lens = (110, 220, 1060, 518)
    shots = {name: facets(frame(folder, name).crop(lens)) for name in (
        "gather", "cancelled", "first", "third", "flight", "shortened", "silent", "side", "after")}
    print("Rock facet pixels", shots)
    if min(shots["first"], shots["gather"]) < 150 or max(shots["cancelled"], shots["after"]) > 5:
        raise SystemExit("Missing gathering stone or stale hand effect")
    if min(shots[k] for k in ("third", "flight", "shortened", "silent", "side")) < 8:
        raise SystemExit("Missing stone in another view or casting mode")
    area = (590, 310, 690, 410)
    for name in ("far", "impact"):
        n = changes(frame(folder, name).crop(area), frame(folder, "after").crop(area))
        print(name, n)
        if n < 6:
            raise SystemExit(f"Missing {name} at the distant wall")
    icon = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/earth_rock_bullet.png"
    art = Image.open(icon).convert("RGBA").resize((40, 40), Image.Resampling.NEAREST)
    hud = frame(folder, "first").crop((14, 340, 54, 380))
    match = sum(1 for i in range(40) for j in range(40) if (p := art.getpixel((i, j)))[3]
                and max(abs(x - y) for x, y in zip(p[:3], hud.getpixel((i, j)))) <= 4)
    if match < 600:
        raise SystemExit(f"Missing Rock Bullet HUD art ({match} matches)")
    print("PASS three casting modes, palm, cancellation, third person, side shot, range, impact and HUD", match)


if __name__ == "__main__":
    folder = Path(sys.argv[1])
    if not (folder / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("Missing successful client trace")
    (observer if (folder / "daylight.png").exists() else casting)(folder)
