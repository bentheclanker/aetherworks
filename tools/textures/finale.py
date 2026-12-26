"""Textures of the Crucible and the Unfinished."""
import math, random
from texlib import *
from combat import faces
from entity_models import boxes
from tarnish_mobs import Hide, SIDES

IVORY, GOLD, BRONZE = rgb(0xDCD2C0), rgb(0xCB9A40), rgb(0xAE7C3A)
DARK, DEEP, TEAL, LIGHT = rgb(0x2A221C), rgb(0x0E3D3E), rgb(0x2BC4B4), rgb(0xD8FFF6)
ROUND = ('right', 'front', 'left', 'back')

# ---- Skins. Which box is what stands in the models themselves ----

def paint_plate(s, b): s.patches(b, IVORY, (6, 10), (5, 8), 0.045, 0.94, (1.1, 0.68, 1.03))

def rim(s, b, face, inset, color=GOLD, notch=True):
    """A line of gold along the edge of a face, with a lighter upper side."""
    _, _, w, h = faces(b)[face]
    if w < 2 * inset + 3 or h < 2 * inset + 3: return
    for x in range(inset, w - inset):
        for y in (inset, h - 1 - inset): s.dot(b, face, x, y, shade(color, 1.15 if y == inset else 0.82))
    for y in range(inset, h - inset):
        for x in (inset, w - 1 - inset): s.dot(b, face, x, y, shade(color, 1.05 if x == inset else 0.88))

def paint_trim(s, b):
    paint_plate(s, b)
    for face in ('right', 'front', 'left', 'back', 'top'): rim(s, b, face, 0)
    for face in ('front', 'back'):
        _, _, w, h = faces(b)[face]
        if w > 12 and h > 8: rim(s, b, face, 2, mix(GOLD, IVORY, 0.35))

CROSS = ['..###..', '..#.#..', '###.###', '#..o..#', '###.###', '..#.#..', '..#.#..', '..###..']

def cross(s, b, face):
    _, _, w, h = faces(b)[face]
    if w < 9 or h < 9: return
    x0, y0 = (w - 7) // 2, (h - 8) // 2
    for j, row in enumerate(CROSS):
        for i, ch in enumerate(row):
            if ch != '.': s.dot(b, face, x0 + i, y0 + j, shade(GOLD, 0.95 + 0.2 * s.r.random()))

def paint_emblem(s, b):
    paint_trim(s, b)
    for face in ('front', 'back', 'bottom'): cross(s, b, face)

def paint_sign(s, b):
    """The large plates that fall: the cross lies on their upper and lower sides."""
    paint_trim(s, b)
    for face in ('top', 'bottom'):
        rim(s, b, face, 0); rim(s, b, face, 3, mix(GOLD, IVORY, 0.35))
        _, _, w, h = faces(b)[face]
        for i in range(-9, 10):
            for t in range(-1, 2):
                if abs(i) > 2 or abs(t) == 1:
                    s.dot(b, face, w // 2 + i, h // 2 + t * (2 if abs(i) > 6 else 1), shade(GOLD, 1.0)); s.dot(b, face, w // 2 + t * (2 if abs(i) > 6 else 1), h // 2 + i, shade(GOLD, 0.92))

def paint_mask(s, b):
    """Half a face: a brow, the hollow of an eye below it, and a cheek that catches the light."""
    paint_plate(s, b)
    _, _, w, h = faces(b)['front']
    for x in range(w):
        brow = 8 + (x > w * 0.6) + (x > w * 0.85)
        s.dot(b, 'front', x, brow - 1, shade(IVORY, 1.2)); s.dot(b, 'front', x, brow, shade(IVORY, 0.66)); s.dot(b, 'front', x, brow + 1, shade(IVORY, 0.8))
    # On the front, x runs from the outer side of the face to the open one.
    for y in range(10, 14):
        for x in range(4, 11): s.dot(b, 'front', x, y, shade(IVORY, 0.72 + 0.07 * (y - 10)))
    for y in range(14, h):
        for x in range(0, 3): s.dot(b, 'front', x, y, shade(IVORY, 0.88))
    for x in range(w): s.dot(b, 'front', x, 3, shade(GOLD, 1.0))

def paint_bronze(s, b): s.patches(b, BRONZE, (3, 6), (4, 7), 0.12, 0.78)

def paint_works(s, b):
    """What is behind the plates: posts and beams in the dark, with light between them."""
    s.patches(b, DARK, (2, 4), (2, 5), 0.25, 0.7, (0.9, 0.6, 1.0))
    for face in faces(b):
        _, _, w, h = faces(b)[face]
        for x in range(w):
            for y in range(h):
                if (x * 7 + y * 3) % 11 < 2 or s.r.random() < 0.1:
                    c = mix(DEEP, TEAL, s.r.choice((0.1, 0.25, 0.25, 0.55))); s.dot(b, face, x, y, c, 0.55)
        for x in range(1, w, 6):
            for y in range(h): s.dot(b, face, x, y, shade(BRONZE, 1.0 * s.r.uniform(0.75, 0.95))); s.dot(b, face, x + 1, y, shade(BRONZE, 0.5))
        for y in range(2, h, 8):
            for x in range(w): s.dot(b, face, x, y, shade(BRONZE, 1.05 * s.r.uniform(0.85, 1))); s.dot(b, face, x, y + 1, shade(BRONZE, 0.45))
        for x, y in ((x, y) for x in range(w) for y in range(h) if (x % 6 in (1, 2) or y % 8 in (2, 3))):
            x0, y0, _, _ = faces(b)[face]; s.glow.putpixel((x0 + x, y0 + y), (0, 0, 0, 0))

def paint_core(s, b):
    """Coarse squares of light, white in the middle."""
    for face in faces(b):
        _, _, w, h = faces(b)[face]
        r = min(w, h) / 2 if min(w, h) > 8 else 12
        for x in range(w):
            for y in range(h):
                qx, qy = x // 2 * 2 + 1 - w / 2, y // 2 * 2 + 1 - h / 2
                t = max(0, 1 - math.hypot(qx, qy) / (r * 1.25)) + 0.12 * math.sin(qx * 2.3 + qy * 4.1)
                t = max(0, min(1, t))
                c = mix(DEEP, TEAL, min(1, t * 1.9)) if t < 0.5 else mix(TEAL, LIGHT, min(1, (t - 0.5) * 2.4))
                if t < 0.04: c = mix(DARK, DEEP, 0.6)
                s.dot(b, face, x, y, c, 0.35 + 1.1 * t if t > 0.1 else 0.25)

def paint_heart(s, b):
    for face in faces(b):
        _, _, w, h = faces(b)[face]
        for x in range(w):
            for y in range(h):
                qx, qy = x // 2 * 2 + 1 - w / 2, y // 2 * 2 + 1 - h / 2
                t = max(0, min(1, 1.15 - math.hypot(qx, qy) / (max(w, h) * 0.75)))
                s.dot(b, face, x, y, mix(TEAL, LIGHT, t), 1.3)

def paint_cable(s, b):
    for face in faces(b):
        _, _, w, h = faces(b)[face]
        for y in range(h):
            for x in range(w): s.dot(b, face, x, y, mix(DARK, TEAL, 0.16 + 0.22 * (x == 0)) if y % 3 else shade(DEEP, 0.55), 0.35 if y % 3 else 0)

def paint_rod(s, b):
    for face in faces(b):
        _, _, w, h = faces(b)[face]
        for y in range(h):
            for x in range(w): s.dot(b, face, x, y, mix(TEAL, LIGHT, (0.55 if x == w // 2 else 0.1) * (y % 4 > 0)), 0.45)

def paint_joint(s, b):
    s.patches(b, DARK, (2, 3), (2, 3), 0.15, 0.8)
    for face in ROUND + ('top',):
        _, _, w, h = faces(b)[face]
        for x in range(w):
            for y in range(1, h, 2): s.dot(b, face, x, y, mix(DEEP, TEAL, 0.4 + 0.4 * s.r.random()), 0.8)

def flat(s, b, pixel):
    """Only the front and the back are drawn; pixel(x, y, w, h) gives a colour or None."""
    for face in ('front', 'back'):
        _, _, w, h = faces(b)[face]
        for x in range(w):
            for y in range(h):
                c = pixel(x, y, w, h)
                if c: s.dot(b, face, x, y, c)

def paint_cog(s, b):
    r = b[2] / 2
    def pixel(x, y, w, h):
        dx, dy = x + 0.5 - w / 2, y + 0.5 - h / 2
        d, a = math.hypot(dx, dy), math.atan2(dy, dx)
        tooth = math.cos(a * 8) > 0.05
        if d > (r if tooth else r * 0.78) or d < r * 0.4: return None
        f = 1.15 if d < r * 0.52 or dy < -r * 0.55 else 0.72 if d > r * 0.86 and dy > 0 else 0.95
        return shade(BRONZE, f * s.r.uniform(0.92, 1.08))
    flat(s, b, pixel)

def paint_railing(s, b):
    flat(s, b, lambda x, y, w, h: shade(BRONZE, 1.15 if y == 0 else 0.85) if y == 0 or x % 6 == 0 or x == w - 1 else None)

def paint_ladder(s, b):
    flat(s, b, lambda x, y, w, h: shade(BRONZE, 1.05 if x == 0 else 0.8) if x in (0, w - 1) else shade(BRONZE, 0.9) if y % 3 == 1 else None)

def paint_banner(s, b):
    """Cloth with three stripes of gold, a cross, and a torn end."""
    def pixel(x, y, w, h):
        end = h - (6 if w * 0.3 < x < w * 0.65 else 0) - (2 if x == w - 1 else 0)
        if y >= end: return None
        c = shade(IVORY, 1.02 - 0.12 * y / h) if x not in (0, w - 1) else shade(IVORY, 0.85)
        if x in (2, w - 3) and y < h * 0.5 or x == w // 2 and y < h * 0.42: c = shade(GOLD, 1)
        cx, cy = x - w // 2 + (0 if w % 2 else 0.5), y - round(h * 0.64)
        if abs(cx) <= 2.5 and abs(cy) <= 3 and (abs(cx) < 1 or abs(cy) < 1): c = shade(GOLD, 0.95)
        return tuple(shade(c, s.r.uniform(0.96, 1.03)))
    flat(s, b, pixel)

# The names of files and seeds must stay; add new models at the end.
SKINS = [('unfinished', 'UnfinishedModel', 301), ('unfinished_hand', 'UnfinishedHandModel', 302), ('falling_plate', 'FallingPlateModel', 303)]

def skins():
    for name, model, seed in SKINS:
        size, found = boxes('../../finale/' + model + '.java')
        s = Hide(*size, seed)
        for style, box in found: globals()['paint_' + style](s, box)
        s.save(name)

# ---- Blocks ----

def tile(seed, color, *how):
    """One face of a block, made as the skins are."""
    s = Hide(32, 16, seed); s.patches((0, 0, 16, 16, 0), color, *how)
    return s.base.crop((0, 0, 16, 16))

def put(img, x, y, c): img.putpixel((x, y), tuple(c) + (255,))

def cracked(img, seed):
    img = img.copy(); r = random.Random(seed)
    for start in ((0, r.randrange(4, 12)), (r.randrange(3, 13), 0), (15, r.randrange(3, 13))):
        x, y = start; tx, ty = 7 + r.randrange(3), 7 + r.randrange(3)
        while (x, y) != (tx, ty):
            put(img, x, y, DARK if r.random() < 0.55 else mix(DEEP, TEAL, 0.8))
            if r.random() < 0.5 and x != tx or y == ty: x += (tx > x) - (tx < x)
            else: y += (ty > y) - (ty < y)
            if r.random() < 0.25: put(img, max(0, x - 1), min(15, y + 1), shade(IVORY, 0.6))
    return img

def floor():
    plain = tile(311, IVORY, (5, 8), (5, 8), 0.05, 0.86)
    for i in range(16):
        put(plain, i, 15, shade(IVORY, 0.62)); put(plain, 15, i, shade(IVORY, 0.66)); put(plain, i, 0, shade(IVORY, 1.1)); put(plain, 0, i, shade(IVORY, 1.06))
    save(plain, 'block/crucible_tile'); save(cracked(plain, 312), 'block/crucible_tile_cracked')
    inlay = plain.copy()
    for i in range(16):
        for j in (3, 12):
            if 3 <= i <= 12: put(inlay, i, j, shade(GOLD, 1.12 if j == 3 else 0.8)); put(inlay, j, i, shade(GOLD, 1.05 if j == 3 else 0.85))
    for i in range(5, 11):
        for j in (7, 8): put(inlay, i, j, shade(GOLD, 1.0)); put(inlay, j, i, shade(GOLD, 0.94))
    save(inlay, 'block/crucible_inlay'); save(cracked(inlay, 313), 'block/crucible_inlay_cracked')

def frame():
    img = tile(314, BRONZE, (4, 7), (4, 7), 0.09, 0.82)
    for i in range(16):
        for a, f in ((0, 1.3), (1, 1.1), (14, 0.8), (15, 0.5)): put(img, i, a, shade(BRONZE, f)); put(img, a, i, shade(BRONZE, f))
    for i in range(2, 14):
        put(img, i, i, shade(BRONZE, 1.25)); put(img, 15 - i, i, shade(BRONZE, 0.62))
        if i < 13: put(img, i, i + 1, shade(BRONZE, 0.55))
    for x, y in ((3, 1), (12, 1), (3, 14), (12, 14)): put(img, x, y, shade(GOLD, 1.4))
    return img

def lamp():
    img = frame()
    for x in range(3, 13):
        for y in range(3, 13):
            d = max(abs(x // 2 * 2 - 7), abs(y // 2 * 2 - 7))
            put(img, x, y, mix(LIGHT, TEAL, min(1, d / 6)))
    return img

def valve(mode):
    """The front shows a wheel over a pipe; its colour says what it does."""
    side = tile(315, BRONZE, (4, 6), (4, 6), 0.1, 0.8)
    color = {'shut': shade(TEAL, 0.55), 'hot': rgb(0xFF6A22), 'open': rgb(0x9FF6FF)}[mode]
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 6.5)
            if 4.2 < d < 6: put(side, x, y, shade(GOLD, 1.3 if y < 6 else 0.8))
            elif d < 4.2 and (abs(x - 7.5) < 1 or abs(y - 6.5) < 1): put(side, x, y, shade(GOLD, 1.0))
            elif d <= 4.2: put(side, x, y, shade(DARK, 0.9))
            if d < 1.6: put(side, x, y, mix(color, LIGHT, 0.4 if mode != 'shut' else 0))
            if y > 13: put(side, x, y, shade(BRONZE, 0.6 if y == 15 else 1.2))
            if x in (1, 14) and 2 < y < 13: put(side, x, y, color if y % 3 else shade(color, 0.6))
    save(side, 'block/coolant_valve_' + mode)
    top = frame()
    for y in range(4, 12):
        for x in range(4, 12): put(top, x, y, mix(color, LIGHT if mode != 'shut' else DARK, 0.6 if 6 <= x <= 9 and 6 <= y <= 9 else 0.1))
    save(top, 'block/coolant_valve_top_' + mode)

def gate(open):
    img = frame()
    r = random.Random(316)
    for y in range(2, 14):
        for x in range(2, 14):
            d = math.hypot(x - 7.5, y - 7.5)
            wave = 0.5 + 0.5 * math.cos(3 * math.atan2(y - 7.5, x - 7.5) + d * 1.1)
            c = mix(TEAL, LIGHT, max(0, min(1, wave * 0.8 + (0.6 if d < 2.5 else 0)))) if open else mix(DARK, DEEP, 0.3 + 0.5 * wave)
            put(img, x, y, shade(c, r.uniform(0.95, 1.05)))
    save(img, 'block/crucible_gate_' + ('open' if open else 'shut'))

def chest():
    side = tile(317, IVORY, (5, 8), (4, 6), 0.05, 0.88)
    for i in range(16):
        for a, f in ((0, 1.2), (1, 0.95), (14, 0.95), (15, 0.7)): put(side, a, i, shade(GOLD, f)); put(side, i, a, shade(GOLD, f))
    save(side, 'block/spoils_chest_side')
    front = side.copy()
    for j, row in enumerate(CROSS):
        for i, ch in enumerate(row):
            if ch != '.': put(front, 4 + i, 4 + j, shade(GOLD, 0.95) if ch == '#' else TEAL)
    save(front, 'block/spoils_chest_front')
    inside = tile(318, DARK, (3, 5), (3, 5), 0.2, 0.8)
    for y in range(4, 12):
        for x in range(4, 12): put(inside, x, y, mix(DEEP, TEAL, 0.25))
    save(inside, 'block/spoils_chest_inside')

def trophy():
    save(tile(319, IVORY, (4, 6), (4, 6), 0.05, 0.9), 'block/unfinished_trophy_plate')
    save(tile(320, BRONZE, (3, 6), (3, 5), 0.12, 0.78), 'block/unfinished_trophy_bronze')
    core = new()
    for y in range(16):
        for x in range(16): put(core, x, y, mix(LIGHT, TEAL, min(1, math.hypot(x // 2 * 2 - 7, y // 2 * 2 - 7) / 9)))
    save(core, 'block/unfinished_trophy_core')

# ---- The key: a bow of ivory and gold round a spark, and a bit like a stair ----

KEY = [
    '.....000000.....',
    '....0iiGgi0.....',
    '...0iG0000ig0...',
    '...0G0tWWt0g0...',
    '...0i0WWWW0i0...',
    '...0i0WWWW0i0...',
    '...0G0tWWt0g0...',
    '...0iG0000gi0...',
    '....0iGGgi0.....',
    '.....00Gg00.....',
    '......0bg0......',
    '......0bg0000...',
    '......0bgbbg0...',
    '......0bg0000...',
    '......0bgbg0....',
    '......000000....']

def item():
    p = {'0': (38, 28, 22), 'i': shade(IVORY, 1.05), 'G': shade(GOLD, 1.2), 'g': shade(GOLD, 0.8), 'b': shade(GOLD, 1.35), 't': TEAL, 'W': LIGHT}
    save(draw(KEY, p), 'item/crucible_key')

def generate():
    skins(); floor(); save(frame(), 'block/crucible_frame'); save(lamp(), 'block/crucible_light')
    for mode in ('shut', 'hot', 'open'): valve(mode)
    gate(False); gate(True); chest(); trophy(); item()
