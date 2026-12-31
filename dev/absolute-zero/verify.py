"""Check the same near/far flash frame, its fade, casting hand, and the victim HUD (Pillow)."""
import argparse
import re
from pathlib import Path

from PIL import Image


def check(directory: Path) -> None:
    result = (directory / 'result.txt').read_text(encoding='utf-8')
    if not result.startswith('PASS '):
        raise SystemExit('Missing successful live Absolute Zero scenario')
    # The first LevelTickEvent.Post may occur one tick after the player's casting event.
    # Require both independent origins and the last immobilized/first moving samples.
    packet = re.search(r'first=(\d+)', result)
    server = (directory / 'server.txt').read_text(encoding='utf-8')
    ticks = [int(n) for n in re.findall(r'^tick (\d+) ', server, re.M)]
    if not packet or ticks[:3] != [int(packet[1]) + offset for offset in (0, 119, 120)]:
        raise SystemExit('Expected packet and player tick to match, still pinned at +119 and moving at +120')
    names = ('cancel', 'hand', 'flash', 'still', 'free', 'frozen', 'walk')
    frames = (directory / 'frames.txt').read_text(encoding='utf-8')
    rows = re.findall(r'^(\w+) clientAge=(-?\d+) serverAge=(-?\d+) .* hp=20\.0$', frames, re.M)
    if tuple(row[0] for row in rows) != names or not 1 <= int(rows[2][1]) <= 9:
        raise SystemExit('Missing ordered frames with full health or invalid flash age')
    views = {name: Image.open(directory / (name + '.png')).convert('RGB') for name in names}
    if any(im.size != (1280, 720) for im in views.values()):
        raise SystemExit('Use the 1280x720 probe window')

    def ice(name, box):
        return sum(n for n, (r, g, b) in views[name].crop(box).getcolors(1280 * 720)
                   if b > 168 and b - r > 34 and g > 120 and b - g < 65)

    # The camera stays at yaw 0, pitch 0. Both subjects must crystallize in this single image.
    for subject, box, minimum in [('near', (387, 356, 535, 572), 900), ('far', (731, 357, 805, 423), 100)]:
        counts = [ice(name, box) for name in ('cancel', 'flash', 'still')]
        print(subject, counts)
        if counts[1] < max(counts[0], counts[2]) + minimum:
            raise SystemExit(subject + ' target missing from flash or still encased after fade')
    hand = [ice(name, (700, 370, 1210, 633)) for name in ('cancel', 'hand')]
    print('palm', hand)
    if hand[1] < hand[0] + 200:
        raise SystemExit('Missing palm frost while chanting')
    edges = [sum(ice(name, (x, y, x + 110, y + 112)) for x in (0, 1170) for y in (0, 608))
             for name in ('free', 'frozen', 'walk')]
    print('HUD corners', edges)
    if edges[1] < 500 + max(edges[0], edges[2]):
        raise SystemExit('Frost HUD absent during overlap or retained after thaw')
    print('PASS simultaneous near/far frost, fade, hand, victim overlay and release')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory', type=Path)
    check(parser.parse_args().directory)
