"""The Everwell: a cage of ascendium and gold with axiomite set in its corners, and the star inside."""
import math
from texlib import *

PALE, GOLD, ROSE = ramp(0xF2DCA8), ramp(0xD9A800), ramp(0xFF4FA3)
# The six essences in the order of their enum, as the light runs through them.
STAR = [rgb(c) for c in (0xFF7A3C, 0x3C9CFF, 0x5CC85A, 0xBFEFFF, 0xFFE58A, 0xA06CFF)]
CORNER = ['4433',
          '4rR2',
          '3Rs1',
          '2110']

def frame():
    """Only the outer four pixels are ever seen: beams one pixel in from the edge, and a jewel in each corner."""
    img = new()
    grain = noise(0x808080, 512, 0.05)
    jewel = {'r': ROSE[4], 'R': ROSE[3], 's': ROSE[1], **{str(i): c for i, c in enumerate(PALE)}}
    for y in range(16):
        for x in range(16):
            d, along = min(x, y, 15 - x, 15 - y), x if min(y, 15 - y) < min(x, 15 - x) else y
            low = 15 - y == d or 15 - x == d
            c = PALE[4] if d == 1 and not low else PALE[2] if d == 1 else ROSE[3] if d == 2 and along in (6, 9) else GOLD[3] if d == 2 else GOLD[2] if d == 3 else GOLD[1]
            if min(x, 15 - x) < 4 and min(y, 15 - y) < 4: c = jewel[CORNER[y % 12 if y < 4 else y - 12][x if x < 4 else x - 12]]
            g = grain.getpixel((x, y))[0] / 128
            img.putpixel((x, y), shade(c, min(1.4, g)) + (255,))
    return img

def star(t):
    """A white heart whose rim runs through the colours of the essences."""
    img = new()
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            turn = (math.atan2(dy, dx) / math.tau + t) % 1 * len(STAR)
            rim = mix(STAR[int(turn)], STAR[(int(turn) + 1) % len(STAR)], turn % 1)
            img.putpixel((x, y), mix((255, 253, 246), rim, min(0.8, max(0, (math.hypot(dx, dy) - 0.9) / 3))) + (255,))
    return img

def generate():
    save(frame(), 'block/everwell_frame')
    save_animation([star(i / 12) for i in range(12)], 'block/everwell_star', 6)
