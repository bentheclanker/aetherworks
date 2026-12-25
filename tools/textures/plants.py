"""The ore plant: its front, the two drums with their turning shells, and the leaching rack."""
import math
from texlib import *
from structures import plated, CASING
from oil import box, fill, dots, disc

STEEL, BRASS, DARK, LEAD = ramp(0x8E9AA6), ramp(0xD9A441), ramp(0x4B545E), ramp(0x5F6484)
TUNGSTEN, STAINLESS, TEAL = ramp(0x56635C), ramp(0xA9BAC4), ramp(0x2F9BB0)
INK = rgb(0x14171D)
DRUMS = {'ore': (TUNGSTEN, BRASS), 'slurry': (STAINLESS, TEAL)}

def front(lit):
    img = plated(CASING)
    # A round window with a drum behind it, and one lamp for each lane.
    disc(img, 7.5, 6.5, 6, DARK)
    disc(img, 7.5, 6.5, 5, BRASS)
    disc(img, 7.5, 6.5, 4, [INK] * 5)
    metal = [shade(c, 1.0 if lit else 0.55) for c in TUNGSTEN]
    for y in range(3, 11):
        for x in range(4, 12):
            dx, dy = x - 7.5, y - 6.5
            d = math.hypot(dx, dy)
            if d > 3.6: continue
            spoke = (math.atan2(dy, dx) + (0.4 if lit else 0)) % (math.pi / 2) < 0.55
            img.putpixel((x, y), (metal[4] if d > 2.7 else metal[1] if d < 1 else metal[3] if spoke else metal[0]) + (255,))
    dots(img, [(5, 4), (6, 4), (5, 5)], rgb(0xCFF4F0) if lit else rgb(0x55656A))
    box(img, 2, 13, 13, 15, DARK)
    for x in (4, 7, 10): fill(img, x, 14, x + 1, 14, rgb(0x4FE3D0) if lit else rgb(0x24423F)); 
    if lit: dots(img, [(4, 14), (7, 14), (10, 14)], rgb(0xD2FFF6))
    dots(img, [(1, 6), (1, 7), (14, 6), (14, 7)], BRASS[3])
    return img

def drum_side(kind, turned=False):
    """Seen from the side: columns 2 to 13 are the drum with its hoops, the rest its bearings. Rows 13 to 15 are the stand. Turned, it is the view from above."""
    body, hoop = DRUMS[kind]
    img = noise(body[2], 131 if kind == 'ore' else 132, 0.07)
    for y in range(16):
        for x in range(16):
            tone = body[4 if y in (2, 3) else 3 if y < 7 else 2 if y < 11 else 1]
            img.putpixel((x, y), mix(img.getpixel((x, y))[:3], tone, 0.7) + (255,))
    for x in (3, 7, 8, 12):
        for y in range(16): img.putpixel((x, y), hoop[4 if y < 4 else 3 if y < 8 else 2 if y < 12 else 1] + (255,))
    for y in (4, 9):
        for x in (5, 10): img.putpixel((x, y), body[0] + (255,))
    for x in (0, 1, 14, 15):
        for y in range(16): img.putpixel((x, y), DARK[4 if x in (0, 14) else 2] + (255,))
    if turned: return img.transpose(Image.TRANSPOSE)
    fill(img, 0, 15, 15, 15, DARK[2])
    return img

def drum_end(kind):
    """The plate that a drum hangs in, with its bearing in the middle."""
    body, hoop = DRUMS[kind]
    img = bevel(noise(DARK[3], 135, 0.06))
    disc(img, 7.5, 6.5, 5.2, [shade(c, 0.9) for c in DARK])
    disc(img, 7.5, 6.5, 4.2, body)
    disc(img, 7.5, 6.5, 2.4, hoop)
    fill(img, 7, 6, 8, 7, INK)
    dots(img, [(7, 3), (8, 10), (4, 7), (11, 6)], hoop[4])
    dots(img, [(3, 13), (12, 13)], BRASS[3])
    fill(img, 0, 15, 15, 15, DARK[2])
    return img

def shell(kind):
    """For the renderer, in 32 x 32: four long sides of 12 x 5 below each other, two rows for the ribs, and a round end of 12 x 12 at x = 16."""
    body, hoop = DRUMS[kind]
    img = new(32, 32)
    r = random.Random(141 if kind == 'ore' else 142)
    for side in range(4):
        for y in range(5):
            for x in range(12):
                c = shade(body[(4, 3, 3, 2, 1)[y]], 1 + r.uniform(-0.08, 0.08))
                if x in (1, 5, 6, 10): c = hoop[(4, 3, 3, 2, 1)[y]]
                elif kind == 'ore' and y in (1, 3) and x % 2 == 0: c = body[0]
                elif kind == 'slurry' and side % 2 == 0 and 1 <= y <= 3 and x in (2, 3, 4, 7, 8, 9): c = TEAL[4 if y == 1 else 3 if x % 3 else 2]
                img.putpixel((x, side * 5 + y), c + (255,))
    for x in range(12):
        img.putpixel((x, 20), hoop[4] + (255,))
        img.putpixel((x, 21), hoop[1] + (255,))
    for y in range(12):
        for x in range(12):
            dx, dy = x - 5.5, y - 5.5
            d = math.hypot(dx, dy)
            spoke = min(abs(dx), abs(dy)) < 1
            c = hoop[3] if d < 1.6 else hoop[2] if d > 5 else body[4] if spoke else body[1]
            img.putpixel((16 + x, y), c + (255,))
    return img

def rack_side():
    """Rows 5 to 7 and 11 to 13 are trays, the columns at the edges are posts."""
    img = new()
    for y in range(2, 16):
        for x, t in ((0, 4), (1, 2), (14, 3), (15, 1)): img.putpixel((x, y), STEEL[t] + (255,))
    for top in (5, 11):
        for k, t in enumerate((4, 3, 1)):
            for x in range(16): img.putpixel((x, top + k), LEAD[t] + (255,))
        for x in range(2, 14, 4): img.putpixel((x, top + 1), LEAD[1] + (255,))
        # Runs of acid over the rim.
        for x, n in ((4, 2), (10, 3)): fill(img, x, top, x, top + n - 1, rgb(0xD9D36A))
    return img

def rack_top():
    img = bevel(noise(LEAD[3], 151, 0.05))
    for y in range(2, 14):
        for x in range(2, 14):
            wave = math.sin(x * 0.9 + y * 0.5) + math.sin(y * 1.1 - x * 0.3)
            img.putpixel((x, y), mix(rgb(0x8F8A34), rgb(0xE9E48A), 0.5 + wave * 0.22) + (255,))
    for i in range(2, 14):
        img.putpixel((i, 2), LEAD[0] + (255,)); img.putpixel((2, i), LEAD[0] + (255,))
    # Lumps of ore in the acid.
    for x, y in ((5, 5), (10, 4), (8, 9), (4, 11), (11, 11)):
        dots(img, [(x, y)], TUNGSTEN[4]); dots(img, [(x + 1, y), (x, y + 1)], TUNGSTEN[2]); dots(img, [(x + 1, y + 1)], TUNGSTEN[1])
    for x, y in ((0, 0), (14, 0), (0, 14), (14, 14)): box(img, x, y, x + 1, y + 1, STEEL)
    return img

def generate():
    for lit in (False, True): save(front(lit), 'block/ore_plant_front' + ('_on' if lit else ''))
    for kind in DRUMS:
        save(drum_side(kind), f'block/{kind}_drum_side')
        save(drum_side(kind, True), f'block/{kind}_drum_top')
        save(drum_end(kind), f'block/{kind}_drum_end')
        save(shell(kind), f'block/{kind}_drum_shell')
    save(rack_side(), 'block/leaching_rack_side')
    save(rack_top(), 'block/leaching_rack')
