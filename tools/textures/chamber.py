"""The Node Engineering Chamber: casing, port, focus, window and front, and the small pictures of its screen."""
import math
from texlib import *
from oil import box, fill, dots, disc

GOLD, DARK, BRASS, GLOW = ramp(0xD9C98C), ramp(0x46523A), ramp(0xD9A441), ramp(0x6FE9DA)
INK = rgb(0x14171D)

# Pale brass around a sunken plate of dark steel, with a thin seam of light. Edges meet the next block's in one groove.
CASING = [
    '4444444444444443',
    '4333333333333331',
    '43q3333333333q31',
    '433cbbbbbbbbc331',
    '433baaaaaaaad331',
    '433babbbbbbcd331',
    '433babggggbcd331',
    '433babgccgbcd331',
    '433babgccgbcd331',
    '433babggggbcd331',
    '433babbbbbbcd331',
    '433baccccccdd331',
    '433cddddddddc331',
    '43q3333333333q31',
    '4333333333333331',
    '3111111111111111']

# The three openings of every port: amber for items, blue for fluids, teal for aether.
PORT = [
    '4444444444444443',
    '4333333333333331',
    '43q3333333333q31',
    '433cbbbbbbbbc331',
    '433bkkkkkkkkd331',
    '433bkkaykkkkd331',
    '433bkayYykkkd331',
    '433bkkyakkkkd331',
    '433bkwWkkgGkd331',
    '433bwWZwgGHgd331',
    '433bkwwkkggkd331',
    '433bkkkkkkkkd331',
    '433cddddddddc331',
    '43q3333333333q31',
    '4333333333333331',
    '3111111111111111']

WINDOW = [
    'fFFFffffffffFFFe',
    'Fe............ed',
    'F..hh..........d',
    'F.hh.......h...d',
    'f.h.......hh...d',
    'f........hh....d',
    'f.......hh.....d',
    'f..............d',
    'f..............d',
    'f.....hh.......d',
    'f....hh........d',
    'f...hh.......h.d',
    'F...h.......hh.d',
    'F..........hh..d',
    'fe............ed',
    'edddddddddddddde']

def palette(lit):
    p = {str(i): c for i, c in enumerate(GOLD)}
    p.update({'a': DARK[0], 'b': DARK[1], 'c': DARK[3], 'd': DARK[4], 'g': GLOW[2] if lit else GLOW[1], 'q': BRASS[1], 'k': INK})
    on = {'y': 0xFF9A2E, 'Y': 0xFFE58A, 'w': 0x2B6FC4, 'W': 0x6FB4F2, 'Z': 0xC8E6FF, 'G': 0x4FE3D0, 'H': 0xD2FFF6}
    off = {'y': 0x4A3426, 'Y': 0x614A34, 'w': 0x22364F, 'W': 0x31506E, 'Z': 0x46688A, 'G': 0x2A555A, 'H': 0x47797B}
    p.update({k: rgb(c) for k, c in (on if lit else off).items()})
    return p

def plated(rows, lit=False):
    """A pixel map with a little grain, so that large walls are not flat."""
    img, grain = draw(rows, palette(lit)), noise(0x808080, 211, 0.05)
    for y in range(16):
        for x in range(16):
            r, g, b, a = img.getpixel((x, y))
            d = grain.getpixel((x, y))[0] - 128
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in (r, g, b)) + (a,))
    return img

def rim():
    """The casing with its plate left bare."""
    img = plated(CASING)
    return fill(img, 3, 3, 12, 12, DARK[1])

def focus():
    """A thick lens in a ring, held by four claws."""
    img = rim()
    disc(img, 7.5, 7.5, 5.7, BRASS)
    disc(img, 7.5, 7.5, 4.9, DARK)
    disc(img, 7.5, 7.5, 4.3, [shade(c, 0.92) for c in GLOW])
    disc(img, 8.3, 8.3, 2.6, [mix(c, (255, 255, 255), 0.35) for c in GLOW])
    dots(img, [(5, 5), (6, 5), (5, 6)], (255, 255, 255))
    for x0, y0, x1, y1 in ((7, 1, 8, 3), (7, 12, 8, 14), (1, 7, 3, 8), (12, 7, 14, 8)): box(img, x0, y0, x1, y1, GOLD)
    return img

def front(lit):
    """A round window with two nodes circling each other, and a row of lamps."""
    img = plated(CASING)
    fill(img, 3, 3, 12, 12, DARK[2])
    disc(img, 7.5, 6.5, 5.2, BRASS)
    disc(img, 7.5, 6.5, 4.3, [INK] * 5)
    for (cx, cy, c) in ((6, 5, 0x8CFFF0), (9, 8, 0xFFB45A)):
        for y in range(2, 12):
            for x in range(3, 13):
                if math.hypot(x - 7.5, y - 6.5) > 4.3: continue
                d = math.hypot(x - cx, y - cy)
                if d < 2.6:
                    t = (1 - d / 2.6) * (1.0 if lit else 0.35)
                    img.putpixel((x, y), mix(img.getpixel((x, y))[:3], rgb(c), min(1, t * 1.5)) + (255,))
        if lit: dots(img, [(cx, cy)], (255, 255, 255))
    for x in (4, 7, 8, 11): dots(img, [(x, 13)], rgb(0xD2FFF6) if lit else rgb(0x24423F))
    return img

def window():
    body = new()
    for y in range(16):
        for x in range(16): body.putpixel((x, y), (150, 236, 224, 30))
    frame = {'d': GOLD[1] + (240,), 'e': GOLD[2] + (240,), 'f': GOLD[3] + (240,), 'F': GOLD[4] + (240,), 'h': (240, 255, 252, 100)}
    return paste(body, draw(WINDOW, frame))

# ---- Pictures of the screen ----

def orb(img, cx, cy, radius, color, line=(30, 34, 44)):
    """A ball of light with a dark edge, which shows on a grey button."""
    r = ramp(color)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d <= radius:
                t = ((x - cx) + (y - cy)) / (radius * 2)
                img.putpixel((x, y), (line if d > radius - 0.9 else r[4] if t < -0.2 else r[3] if t < 0.25 else r[2]) + (255,))
    return img

def lines(img, points, c=(30, 34, 44)): return dots(img, points, c)

TEAL, AMBER, WHITE = 0x4FE3D0, 0xFFB45A, (255, 255, 255)

def operation(name):
    img = new()
    if name == 'merge':
        orb(img, 4, 4, 3.3, TEAL); orb(img, 11, 4, 3.3, AMBER); orb(img, 7.5, 11, 4.2, 0xA8E0A0)
        lines(img, [(5, 8), (10, 8)])
    elif name == 'grow':
        orb(img, 7.5, 7.5, 3.8, TEAL)
        # An arrow out of each corner.
        for sx, sy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            f = lambda x, y: (15 - x if sx else x, 15 - y if sy else y)
            lines(img, [f(1, 1), f(2, 1), f(3, 1), f(1, 2), f(1, 3), f(2, 2), f(3, 3)])
    elif name == 'reshape':
        # Two arrows that chase each other round it.
        img = draw([
            '.....kkkkk......',
            '...kkkkkkkkk.k..',
            '..kkk.....kkkk..',
            '.kkk.......kkk..',
            '.kk......kkkkk..',
            'kk..............',
            'kk............kk',
            'kk............kk',
            'kk............kk',
            'kk............kk',
            '..............kk',
            '..kkkkk......kk.',
            '..kkk.......kkk.',
            '..kkkk.....kkk..',
            '..k.kkkkkkkkk...',
            '......kkkkk.....'], {'k': (30, 34, 44)})
        orb(img, 7.5, 7.5, 3.8, TEAL)
    elif name == 'shift':
        for i, c in enumerate((0xFF6A2B, 0x3C8CFF, 0x6FBF3A, 0xF4F1A6, 0xFFFFFF, 0x7A3FB5)):
            a = -math.pi / 2 + i * math.pi / 3
            x, y = round(7.5 + 5.6 * math.cos(a)), round(7.5 + 5.6 * math.sin(a))
            fill(img, max(0, x - 1), max(0, y - 1), min(15, x + 1), min(15, y + 1), (30, 34, 44))
            dots(img, [(x, y)], rgb(c))
        orb(img, 7.5, 7.5, 2.7, 0xFF6A2B)
    else:
        orb(img, 7.5, 7.5, 6.2, TEAL)
        # A crack, held together by two stitches.
        lines(img, [(8, 2), (7, 3), (7, 4), (8, 5), (9, 6), (8, 7), (7, 8), (6, 9), (7, 10), (8, 11), (8, 12)])
        for y in (5, 9): dots(img, [(x, y) for x in range(5, 12)], WHITE)
    return img

def node_type(name):
    img = new()
    color = {'stable': 0x55FFFF, 'bright': 0xFFF055, 'fading': 0x9AA4AC, 'volatile': 0xFFAA00, 'tainted': 0xA030B8, 'ravenous': 0xC01830}[name]
    if name == 'bright':
        lines(img, [(7, 0), (8, 0), (7, 15), (8, 15), (0, 7), (0, 8), (15, 7), (15, 8), (2, 2), (13, 2), (2, 13), (13, 13), (3, 3), (12, 3), (3, 12), (12, 12)], (150, 110, 20))
    if name == 'volatile':
        lines(img, [(1, 3), (2, 4), (1, 5), (2, 6), (14, 9), (13, 10), (14, 11), (13, 12), (10, 0), (9, 1), (10, 2), (5, 15), (6, 14), (5, 13)], (170, 60, 10))
    orb(img, 7.5, 7.5, {'fading': 3.4, 'bright': 5.2}.get(name, 4.6), color)
    if name == 'stable':
        for i in range(40):
            a = i * math.pi / 20
            if i % 10 not in (4, 5, 6): lines(img, [(round(7.5 + 6.9 * math.cos(a)), round(7.5 + 6.9 * math.sin(a)))], (20, 110, 120))
    if name == 'fading': lines(img, [(3, 2), (12, 3), (2, 11), (13, 12), (7, 1), (8, 14)], (110, 118, 126))
    if name == 'tainted':
        lines(img, [(2, 2), (3, 3), (4, 3), (13, 3), (12, 4), (12, 5), (2, 12), (3, 11), (4, 12), (13, 13), (12, 12), (11, 12), (6, 7), (7, 8), (9, 6), (10, 7), (8, 10)], (40, 10, 52))
    if name == 'ravenous':
        disc(img, 7.5, 7.5, 2.6, [(12, 6, 10)] * 5)
        dots(img, [(6, 5), (9, 5), (5, 7), (10, 8), (6, 10), (9, 10)], WHITE)
    return img

OPERATIONS = ['merge', 'grow', 'reshape', 'shift', 'mend']
TYPES = ['stable', 'bright', 'fading', 'volatile', 'tainted', 'ravenous']

def generate():
    save(plated(CASING), 'block/chamber_casing')
    save(plated(PORT), 'block/chamber_port')
    save(plated(PORT, True), 'block/chamber_port_on')
    save(focus(), 'block/chamber_focus')
    save(window(), 'block/chamber_window')
    save(front(False), 'block/node_chamber_front')
    save(front(True), 'block/node_chamber_front_on')
    for name in OPERATIONS: save(operation(name), 'gui/chamber/' + name)
    for name in TYPES: save(node_type(name), 'gui/chamber/type_' + name)
