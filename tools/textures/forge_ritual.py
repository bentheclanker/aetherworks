"""Aether Forge plating, port and vent, plus the ritual altar and pedestal."""
import math, random
from texlib import new, noise, shade, rgb, mix, ramp, save, save_animation

STEEL, BRASS, TEAL, STONE = rgb(0x3E434E), rgb(0xC9973F), rgb(0x4FE3D0), rgb(0x3A3B46)

def put(img, x, y, c): img.putpixel((x, y), tuple(c) + (255,))
def rect(img, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1): put(img, x, y, c)
def frame(img, x0, y0, x1, y1, light, dark):
    """One-pixel outline lit from the top left."""
    for x in range(x0, x1 + 1): put(img, x, y0, light); put(img, x, y1, dark)
    for y in range(y0 + 1, y1): put(img, x0, y, light); put(img, x1, y, dark)
def rivet(img, x, y):
    b = ramp(BRASS); put(img, x, y, b[4]); put(img, x + 1, y, b[3]); put(img, x, y + 1, b[3]); put(img, x + 1, y + 1, b[1])

def plate(seed):
    """Riveted steel panel with a seam running off every edge, so walls of it tile."""
    s = ramp(STEEL); img = noise(STEEL, seed, 0.07)
    frame(img, 0, 0, 15, 15, s[2], s[0])
    frame(img, 1, 1, 14, 14, s[4], s[1])
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)): rivet(img, x, y)
    return img

def casing():
    b, s = ramp(BRASS), ramp(STEEL); img = plate(1)
    # Recessed centre panel.
    frame(img, 4, 4, 11, 11, s[0], s[4]); rect(img, 5, 5, 10, 10, s[1])
    r = random.Random(4)
    for y in range(5, 11):
        for x in range(5, 11): put(img, x, y, shade(s[1], 1 + r.uniform(-.12, .12)))
    # Diamond boss, lit from the top left.
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) + abs(y - 7.5)
            if d > 3: continue
            up = (x - 7.5) + (y - 7.5)
            put(img, x, y, (b[4] if up < 0 else b[1]) if d == 3 else b[3] if up < 1 else b[2])
    return img

def port(lit):
    b, s, t = ramp(BRASS), ramp(STEEL), ramp(TEAL); img = plate(2)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 6.2:
                lightness = (x + y) / 30
                if d > 4.9: c = b[4] if lightness < .36 else b[3] if lightness < .62 else b[2]
                elif d > 3.9: c = b[1] if lightness < .55 else b[2]
                elif d > 2.6: c = t[3] if lit else s[1]
                elif d > 1.6: c = t[4] if lit else s[0]
                else: c = shade(TEAL, 1.8) if lit else shade(STEEL, .22)
                put(img, x, y, c)
    # Four locking lugs around the collar.
    for (x, y) in ((7, 1), (7, 13), (1, 7), (13, 7)): rect(img, x, y, x + 1, y + 1, b[2]); put(img, x, y, b[4]); put(img, x + 1, y + 1, b[1])
    return img

def grate(lit, phase=0):
    """See-through bars. The gaps are transparent, so the fire in the core shows."""
    b, s, t = ramp(BRASS), ramp(STEEL), ramp(TEAL); img = new()
    frame(img, 0, 0, 15, 15, s[2], s[0]); frame(img, 1, 1, 14, 14, s[4], s[1]); frame(img, 2, 2, 13, 13, b[4], b[1])
    glow = .5 + .5 * math.sin(phase * math.pi * 2 / 4)
    for i in (5, 10):
        for j in range(3, 13):
            hot = max(0, 1 - abs(j - 7.5) / 5) if lit else 0
            put(img, j, i, mix(s[3], shade(TEAL, 1.2 + .3 * glow), hot * .9)); put(img, i, j, mix(s[4], shade(TEAL, 1.4 + .3 * glow), hot * .9))
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)): rivet(img, x, y)
    for (x, y) in ((5, 5), (10, 5), (5, 10), (10, 10)): put(img, x, y, t[4] if lit else b[3])
    return img

def vent_side(lit, phase=0):
    b, s, t = ramp(BRASS), ramp(STEEL), ramp(TEAL); img = plate(3)
    glow = .5 + .5 * math.sin(phase * math.pi * 2 / 4)
    for y in (4, 7, 10):
        rect(img, 3, y, 12, y, s[4]); rect(img, 3, y + 1, 12, y + 1, shade(STEEL, .22))
        if lit:
            for x in range(3, 13): put(img, x, y + 1, mix(t[2], shade(TEAL, 1.5), (1 - abs(x - 7.5) / 5) * (.5 + .5 * glow)))
    rect(img, 1, 1, 14, 1, b[3]); rect(img, 1, 14, 14, 14, b[1])
    return img

def stone(seed, spread=.09):
    img = noise(STONE, seed, spread); s = ramp(STONE); r = random.Random(seed)
    for _ in range(3):
        x, y = r.randrange(1, 13), r.randrange(1, 15)
        put(img, x, y, s[1]); put(img, x + 1, y, s[1]); put(img, x + 2, min(15, y + 1), s[2])
    return img

def altar_top():
    b, t, s = ramp(BRASS), ramp(TEAL), ramp(STONE); img = stone(11)
    frame(img, 0, 0, 15, 15, b[4], b[1]); frame(img, 1, 1, 14, 14, b[2], b[3])
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if 4.4 < d < 5.5: put(img, x, y, t[3] if (x + y) % 3 else t[4])
            elif 5.5 <= d < 6.3 and 1 < x < 14 and 1 < y < 14: put(img, x, y, s[1])
    # Six marks, one per essence, around the bright centre.
    for (x, y) in ((7, 4), (8, 4), (7, 11), (8, 11), (4, 6), (5, 6), (10, 6), (11, 6), (4, 9), (5, 9), (10, 9), (11, 9)): put(img, x, y, t[4])
    frame(img, 6, 6, 9, 9, t[2], t[2])
    rect(img, 7, 7, 8, 8, shade(TEAL, 1.8))
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)): rivet(img, x, y)
    return img

def altar_side():
    """Used for the whole height of the altar: slab at the top, column in the middle, foot at the bottom."""
    b, t, s = ramp(BRASS), ramp(TEAL), ramp(STONE); img = stone(12)
    rect(img, 0, 1, 15, 1, b[4]); rect(img, 0, 4, 15, 4, b[1])
    for x in range(1, 16, 4): rect(img, x, 2, x + 1, 3, b[2]); put(img, x, 2, b[3])
    rect(img, 0, 5, 15, 5, s[0])
    for (x, y) in ((7, 6), (8, 6), (6, 7), (9, 7), (7, 8), (8, 8), (7, 10), (8, 10), (7, 11), (8, 11), (6, 9), (9, 9)): put(img, x, y, t[3])
    put(img, 7, 7, t[4]); put(img, 8, 7, t[4])
    for y in range(6, 13): put(img, 4, y, s[4]); put(img, 11, y, s[1])
    rect(img, 0, 13, 15, 13, s[4]); rect(img, 0, 15, 15, 15, s[0])
    return img

def pedestal_top():
    b, t, s = ramp(BRASS), ramp(TEAL), ramp(STONE); img = stone(13)
    frame(img, 3, 3, 12, 12, b[4], b[1]); frame(img, 4, 4, 11, 11, s[1], s[4])
    for (x, y) in ((7, 5), (8, 5), (5, 7), (5, 8), (10, 7), (10, 8), (7, 10), (8, 10)): put(img, x, y, t[3])
    rect(img, 7, 7, 8, 8, t[4])
    return img

def pedestal_side():
    b, t, s = ramp(BRASS), ramp(TEAL), ramp(STONE); img = stone(14)
    rect(img, 0, 2, 15, 2, b[4]); rect(img, 0, 3, 15, 3, b[2]); rect(img, 0, 4, 15, 4, s[1]); rect(img, 0, 5, 15, 5, s[0])
    for y in range(6, 13): put(img, 5, y, s[4]); put(img, 10, y, s[1])
    for y in range(7, 12): put(img, 7, y, t[3] if y % 2 else t[4]); put(img, 8, y, t[2])
    rect(img, 0, 13, 15, 13, s[4]); rect(img, 0, 15, 15, 15, s[0])
    return img

def generate():
    save(casing(), 'block/forge_casing')
    save(port(False), 'block/forge_port'); save(port(True), 'block/forge_port_on')
    save(grate(False), 'block/forge_vent_top'); save(vent_side(False), 'block/forge_vent_side')
    save_animation([grate(True, i) for i in range(4)], 'block/forge_vent_top_on', 5)
    save_animation([vent_side(True, i) for i in range(4)], 'block/forge_vent_side_on', 5)
    save(altar_top(), 'block/ritual_altar_top'); save(altar_side(), 'block/ritual_altar_side'); save(stone(15), 'block/ritual_stone')
    save(pedestal_top(), 'block/ritual_pedestal_top'); save(pedestal_side(), 'block/ritual_pedestal_side')
