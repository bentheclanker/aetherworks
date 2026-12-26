"""Creatures of the Tarnish and the Wellmaw, their drops and the well seal."""
import math
from texlib import *
from combat import faces, Skin
from entity_models import boxes

# A knuckled bone, stained green in its cracks, with a dark socket that still glows
WELLBONE = [
    '................',
    '..........000...',
    '.........04430..',
    '.........0433300',
    '........00333430',
    '.......0g3222330',
    '......04G320000.',
    '.....043g20.....',
    '....04g320......',
    '...043G20.......',
    '.0004g320.......',
    '04443G20........',
    '0332p210........',
    '.00pPp20........',
    '...0p210........',
    '....000.........']

# ---- Skins. Which box is what stands in the models themselves; here is only how each kind of surface looks ----

BARK, VEIN, BONE, BRONZE = rgb(0x642A56), rgb(0xA838E8), rgb(0xD0AEA2), rgb(0x966A32)
VOID, SWIRL, LIGHT = rgb(0x1B0630), rgb(0x9A20E0), rgb(0xFFC8FF)
SIDES = ('right', 'front', 'left', 'back')
SPIRAL = ['#######', '......#', '#####.#', '#...#.#', '#.###.#', '#.....#', '#######']

class Hide(Skin):
    """A skin that is made of patches, as if laid with small uneven tiles."""

    def patches(self, box, color, wide=(3, 6), high=(3, 4), spread=0.13, joint=0.8, shades=(1.2, 0.6, 1.0)):
        """Shades are those of the top, the bottom and the sides."""
        r = self.r
        for name, (x0, y0, w, h) in faces(box).items():
            light = shades[0] if name == 'top' else shades[1] if name == 'bottom' else shades[2]
            y = -r.randrange(high[0])
            while y < h:
                rows = r.randint(*high); x = -r.randrange(wide[0])
                while x < w:
                    cols = r.randint(*wide); f = light * (1 + r.uniform(-spread, spread))
                    for j in range(max(0, y), min(h, y + rows)):
                        for i in range(max(0, x), min(w, x + cols)):
                            g = f * (joint if i == x + cols - 1 or j == y + rows - 1 else 1) * (1 + r.uniform(-0.025, 0.025))
                            if name not in ('top', 'bottom'): g *= 1.06 - 0.16 * j / max(1, h - 1)
                            self.base.putpixel((x0 + i, y0 + j), shade(color, g) + (255,))
                    x += cols
                y += rows
            for i in range(w): self.tone(x0 + i, y0, 1.14)
            for j in range(1, h): self.tone(x0, y0 + j, 1.08); self.tone(x0 + w - 1, y0 + j, 0.86)

    def tone(self, x, y, f):
        p = self.base.getpixel((x, y))
        self.base.putpixel((x, y), shade(p[:3], f) + (p[3],))

    def dot(self, box, face, x, y, color, glow=0.0):
        x0, y0, w, h = faces(box)[face]
        if not (0 <= x < w and 0 <= y < h): return
        self.base.putpixel((x0 + x, y0 + y), color + (255,))
        if glow: self.glow.putpixel((x0 + x, y0 + y), mix((0, 0, 0), color, glow * 0.6) + (255,))

    def line(self, box, face, along, color=VEIN, share=0.75):
        """A crooked crack of light, two pixels wide, through most of a face."""
        _, _, w, h = faces(box)[face]
        long, across = (h, w) if along else (w, h)
        if across < 4: return
        at, run = across // 2 + self.r.randint(-1, 1) - 1, 0
        start = self.r.randint(0, max(0, round(long * (1 - share))))
        for i in range(start, min(long, start + max(4, round(long * share)))):
            run += 1
            turn = run > 2 and self.r.random() < 0.42
            before = at
            if turn: at, run = max(1, min(across - 3, at + self.r.choice((-1, 1)))), 0
            for k in range(min(before, at), max(before, at) + 2):
                c = mix(color, LIGHT, 0.3) if k == at and self.r.random() < 0.6 else color
                self.dot(box, face, *((k, i) if along else (i, k)), c, 0.95)
            for k in (min(before, at) - 1, max(before, at) + 2):
                x0, y0, fw, fh = faces(box)[face]
                x, y = (k, i) if along else (i, k)
                if 0 <= x < fw and 0 <= y < fh: self.tone(x0 + x, y0 + y, 0.6)

    def emblem(self, box, face, color):
        """The square spiral of the builders, as large as fits."""
        _, _, w, h = faces(box)[face]
        x, y = (w - 7) // 2, (h - 7) // 2
        dark = shade(color, 0.42)
        for j, row in enumerate(SPIRAL):
            for i, ch in enumerate(row):
                if ch == '#':
                    self.dot(box, face, x + i, y + j, shade(color, 0.42 + 0.06 * self.r.random()))
        for i in range(-1, 8):
            for px, py in ((i, -1), (i, 7), (-1, i), (7, i)): self.dot(box, face, x + px, y + py, shade(color, 1.22))

    def sheet(self, box, pixel):
        """For flat pieces: pixel(x, y) gives a colour with alpha, and how much it glows, for both sides."""
        for face in ('front', 'back'):
            x0, y0, w, h = faces(box)[face]
            for y in range(h):
                for x in range(w):
                    c, glow = pixel(x + 0.5 - w / 2, y + 0.5 - h / 2)
                    if c is None: continue
                    self.base.putpixel((x0 + x, y0 + y), c + (255,))
                    if glow > 0: self.glow.putpixel((x0 + x, y0 + y), mix((0, 0, 0), c, min(1, glow) * 0.6) + (255,))

    def gem(self, box, low, high, glow=0.9):
        """Broad facets, brighter towards the edges where two of them meet."""
        for name, (x0, y0, w, h) in faces(box).items():
            slant = self.r.choice((-1, 1)) * 0.5
            for y in range(h):
                for x in range(w):
                    split = x - w / 2 + slant * (y - h / 2)
                    t = 0.62 if split < 0 else 0.34
                    if abs(split) < 0.6: t = 1.0
                    if x in (0, w - 1) or y in (0, h - 1): t += 0.22
                    c = mix(low, high, max(0, min(1, t + self.r.uniform(-0.06, 0.06))))
                    self.base.putpixel((x0 + x, y0 + y), c + (255,))
                    if glow: self.glow.putpixel((x0 + x, y0 + y), mix((0, 0, 0), c, glow * (0.25 + 0.35 * t)) + (255,))

def spiral(radius, arms, twist, hollow=False):
    """Arms of light that wind outwards and fade."""
    def pixel(x, y):
        d = math.hypot(x, y)
        if d > radius: return None, 0
        t = d / radius
        # Coarse steps, as in the picture it is made from.
        wave = math.cos(arms * math.atan2(y, x) + twist * math.sqrt(t) * 6)
        fine = math.cos(2 * arms * math.atan2(y, x) + twist * math.sqrt(t) * 9 + 1)
        arm = max(0.0, 0.8 * wave + 0.25 * fine) * (1 - t) ** 0.6
        core = max(0.0, 1 - t * (3.4 if hollow else 4.5))
        v = round(min(1, arm + core) * 7) / 7
        if hollow and v < 0.4: return None, 0
        c = mix(VOID, SWIRL, min(1, v * 1.5)) if v < 0.67 else mix(SWIRL, LIGHT, (v - 0.67) * 1.6)
        return c, 0.15 + v * 0.75
    return pixel

def paint_bark(s, b): s.patches(b, BARK, spread=0.16)
def paint_vein(s, b):
    paint_bark(s, b)
    _, _, w, h, d = b
    s.line(b, 'top', d > w)
    if d > w or d > h: s.line(b, 'right', False, share=0.5); s.line(b, 'left', False, share=0.5)
    else: s.line(b, 'front', h > w, share=0.6)
def paint_void(s, b): s.patches(b, VOID, spread=0.25, joint=0.9)
def paint_whirl(s, b): s.sheet(b, spiral(b[2] / 2, 4, 1.7))
def paint_eddy(s, b): s.sheet(b, spiral(b[2] / 2, 4, 1.4, True))
def paint_heart(s, b):
    s.sheet(b, lambda x, y: (None, 0) if math.hypot(x, y) > b[2] / 2 or abs(x) + abs(y) > b[2] * 0.62 else (mix(LIGHT, SWIRL, min(1, math.hypot(x, y) / b[2] * 1.7) ** 2), 1))
def paint_bone(s, b): s.patches(b, BONE, (4, 7), (3, 5), 0.07, 0.87)
def paint_tooth(s, b): s.patches(b, shade(BONE, 1.22), (4, 7), (3, 5), 0.05, 0.92)
def paint_tip(s, b): s.patches(b, shade(BONE, 1.38), (4, 7), (4, 6), 0.03, 0.96)
def paint_bronze(s, b): s.patches(b, BRONZE, (3, 6), (3, 5), 0.16, 0.76)
def paint_key(s, b):
    paint_bronze(s, b)
    s.emblem(b, 'front', BRONZE)
def paint_crystal(s, b): s.gem(b, rgb(0x7A1FC8), rgb(0xF4B4FF))

# Rustling
RUST, STEEL, GOLD = rgb(0x9A5230), rgb(0x5E5A58), rgb(0xC9A24E)
def paint_rust(s, b):
    s.patches(b, RUST, (2, 4), (2, 3), 0.2, 0.85)
    for face in ('top',):
        _, _, w, h = faces(b)[face]
        for _ in range(w * h // 9): s.dot(b, face, s.r.randrange(w), s.r.randrange(h), shade(s.r.choice((STEEL, rgb(0xC8743C))), 1.1))
def paint_iron(s, b): s.patches(b, STEEL, (2, 5), (2, 4), 0.1, 0.82)
def paint_brass(s, b): s.patches(b, GOLD, (3, 5), (3, 5), 0.08, 0.85)
def paint_face(s, b):
    paint_iron(s, b)
    for x in (0, 3):
        s.dot(b, 'front', x, 1, rgb(0xFFB03A), 1); s.dot(b, 'right' if x == 0 else 'left', 2 if x == 0 else 0, 1, rgb(0xFF7A2A), 0.9)

# Slagwalker
SLAG, EMBER, HOT = rgb(0x3C3638), rgb(0xFF7A22), rgb(0xFFDC7A)
def cracks(s, b, face, count, color=EMBER):
    _, _, w, h = faces(b)[face]
    for _ in range(count):
        x, y = s.r.randrange(w), s.r.randrange(h)
        for _ in range(s.r.randint(3, 6)):
            s.dot(b, face, x, y, mix(color, HOT, s.r.random() * 0.6), 0.9)
            if s.r.random() < 0.6: y += 1
            else: x += s.r.choice((-1, 1))
def paint_slag(s, b):
    s.patches(b, SLAG, (2, 5), (2, 4), 0.22, 0.75)
    for face in SIDES: cracks(s, b, face, 1)
def paint_molten(s, b):
    paint_slag(s, b)
    for face in SIDES: cracks(s, b, face, 3)
    _, _, w, h = faces(b)['bottom']
    for y in range(h):
        for x in range(w): s.dot(b, 'bottom', x, y, mix(EMBER, HOT, s.r.random()), 0.9)
def riveted(s, b, color):
    s.patches(b, color, (5, 9), (5, 8), 0.07, 0.75)
    for face in SIDES:
        if min(faces(b)[face][2:]) >= 4: s.rivets(b, face, shade(color, 1.1))
def paint_plate(s, b):
    riveted(s, b, rgb(0x6A625E))
    _, _, w, h = faces(b)['front']
    for x in range(3, w - 3):
        for y in (4, 5, h - 6): s.dot(b, 'front', x, y, shade(rgb(0x6A625E), 0.55 if y != 5 else 1.3))
    for y in range(8, 12):
        for x in range(5, w - 5): s.dot(b, 'front', x, y, shade(rgb(0x2A2426), 1) if y % 2 else mix(EMBER, SLAG, 0.35), 0 if y % 2 else 0.6)
def paint_plate2(s, b): riveted(s, b, rgb(0x6A625E))
def paint_furnace(s, b):
    s.patches(b, rgb(0x4A3C38), (4, 6), (3, 3), 0.12, 0.65)
    _, _, w, h = faces(b)['back']
    for y in range(3, h - 2):
        for x in range(2, w - 2):
            edge = min(x - 2, w - 3 - x, y - 3, h - 3 - y)
            if edge == 0: c, g = shade(rgb(0x6A625E), 0.9), 0
            elif x % 4 == 1: c, g = rgb(0x2A2224), 0
            else:
                heat = (y - 3) / (h - 5) + s.r.uniform(-0.2, 0.2)
                c, g = mix(rgb(0xB03010), HOT, max(0, min(1, heat))), 0.9
            s.dot(b, 'back', x, y, c, g)
def paint_visor(s, b):
    riveted(s, b, rgb(0x57504E))
    for x in range(1, 7): s.dot(b, 'front', x, 2, rgb(0x1A1416))
    for x in (1, 2, 5, 6): s.dot(b, 'front', x, 3, HOT if x in (2, 5) else EMBER, 1)
    for x in (3, 4): s.dot(b, 'front', x, 3, rgb(0x1A1416))

# Weeper
PALE, SHROUD = rgb(0xDCD2E0), rgb(0x4A3A5C)
def paint_mask(s, b):
    s.patches(b, PALE, (5, 9), (5, 8), 0.03, 0.95)
    rows = ['........', '........', '.kk..kk.', 'kkkkkkkk', 'kVk..kVk', '.V....V.', '.V....V.', '.v.kk.V.', '...kk.v.', '..kkkk..', '........']
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == 'k': s.dot(b, 'front', x, y, rgb(0x2A1C34))
            if ch in 'vV': s.dot(b, 'front', x, y, mix(VEIN, LIGHT, 0.5 if ch == 'V' else 0.1), 1)
def paint_chin(s, b): s.patches(b, shade(PALE, 0.92), (5, 9), (5, 8), 0.03, 0.95)
def paint_shroud(s, b): s.patches(b, SHROUD, (2, 4), (4, 8), 0.12, 0.85)
def paint_strand(s, b):
    for name, (x0, y0, w, h) in faces(b).items():
        for y in range(h):
            for x in range(w):
                t = y / max(1, h - 1) if name in SIDES else (0 if name == 'top' else 1)
                c = mix(SHROUD, rgb(0xB65CF0), max(0, t * 1.5 - 0.5))
                c = shade(c, 1 + s.r.uniform(-0.1, 0.1))
                # Ragged at the lower end.
                if name in SIDES and y > h - 4 and x != 1 and s.r.random() < 0.5: continue
                s.base.putpixel((x0 + x, y0 + y), c + (255,))
                if t > 0.7: s.glow.putpixel((x0 + x, y0 + y), mix((0, 0, 0), c, 0.6) + (255,))

# Hushling. The wood is that of tools/textures/tarnish.py: pale bark round a dark heart
ASH, HEART = rgb(0xB9B2AA), rgb(0x4A424C)
def wood(s, b, color):
    """Upright grain with knots."""
    for name, (x0, y0, w, h) in faces(b).items():
        if name in ('top', 'bottom'):
            for y in range(h):
                for x in range(w):
                    ring = max(abs(x + 0.5 - w / 2), abs(y + 0.5 - h / 2))
                    c = shade(color, 1.05) if ring > w / 2 - 1.2 else shade(mix(color, HEART, 0.35), 1.1 if int(ring) % 2 else 0.85)
                    s.base.putpixel((x0 + x, y0 + y), shade(c, 1 + s.r.uniform(-0.04, 0.04)) + (255,))
            continue
        tone = [s.r.uniform(0.82, 1.1) for _ in range(w)]
        for y in range(h):
            for x in range(w):
                if s.r.random() < 0.12: tone[x] = s.r.uniform(0.75, 1.12)
                s.base.putpixel((x0 + x, y0 + y), shade(color, tone[x]) + (255,))
        if w > 8:
            for _ in range(2):
                x, y = s.r.randrange(1, w - 3), s.r.randrange(1, max(2, h - 3))
                for i in range(3): s.dot(b, name, x + i, y, shade(HEART, 0.9)); s.dot(b, name, x + i, y + 1, shade(HEART, 0.6 if i == 1 else 1.1))
def paint_log(s, b): wood(s, b, ASH)
def paint_stump(s, b):
    wood(s, b, ASH)
    _, _, w, h = faces(b)['bottom']
    for y in range(h):
        for x in range(w): s.dot(b, 'bottom', x, y, shade(rgb(0x3A1836), 1 + s.r.uniform(-0.2, 0.2)))
    for x in range(1, w - 1, 2):
        for y in (0, h - 1): s.dot(b, 'bottom', x, y, shade(BONE, 1.05))
def paint_maw(s, b):
    s.patches(b, rgb(0x4A1E44), (2, 4), (2, 3), 0.2, 0.8)
    _, _, w, h = faces(b)['top']
    for y in range(h):
        for x in range(w):
            d = math.hypot(x + 0.5 - w / 2, y + 0.5 - h / 2)
            if d < 4: s.dot(b, 'top', x, y, mix(LIGHT, SWIRL, min(1, d / 3)) if d < 3 else VOID, 1 if d < 3 else 0)
    for face in SIDES:
        _, _, w, h = faces(b)[face]
        for x in range(w):
            if x % 3 != 2:
                for y in range(2 if x % 3 else 3): s.dot(b, face, x, y, shade(BONE, 1.1 - 0.12 * y))
        if face == 'front':
            for x in (2, 3, w - 4, w - 3): s.dot(b, face, x, h - 2, rgb(0xE38CFF), 1)
def paint_twig(s, b): wood(s, b, shade(HEART, 1.15))
def paint_claw(s, b): s.patches(b, shade(BONE, 1.08), (4, 7), (4, 6), 0.04, 0.95)

# Lampback
MOSS, SHELL = rgb(0x5E6E58), rgb(0x8A8070)
def paint_hide(s, b): s.patches(b, MOSS, (2, 4), (2, 3), 0.13, 0.9)
def paint_leg(s, b):
    paint_hide(s, b)
    for face in SIDES:
        _, _, w, h = faces(b)[face]
        for x in range(w): s.dot(b, face, x, h - 1, shade(SHELL, 1.15 if x % 2 else 0.8))
def paint_shell(s, b):
    s.patches(b, SHELL, (4, 6), (3, 5), 0.12, 0.72)
    for face in ('top',):
        _, _, w, h = faces(b)[face]
        for _ in range(w * h // 8): s.dot(b, face, s.r.randrange(w), s.r.randrange(h), shade(rgb(0x7C9A5A), s.r.uniform(0.8, 1.2)))
def paint_lamp(s, b): s.gem(b, rgb(0xE08A2A), rgb(0xFFF4C0))
def paint_snout(s, b):
    paint_hide(s, b)
    for face, xs in (('right', (4, 5)), ('left', (2, 3))):
        s.dot(b, face, xs[0], 1, (22, 20, 18)); s.dot(b, face, xs[1], 1, (22, 20, 18))
        s.dot(b, face, xs[0], 2, (22, 20, 18)); s.dot(b, face, xs[1], 2, (22, 20, 18))
        s.dot(b, face, xs[1] if face == 'right' else xs[0], 1, rgb(0xFFE9A0))
    for x in (1, 6): s.dot(b, 'front', x, 2, shade(MOSS, 0.4))
    for x in range(1, 7): s.dot(b, 'front', x, 5, shade(MOSS, 0.5))

# The names of files and seeds must stay; add new models at the end.
SKINS = [('wellmaw', 'WellmawModel', 101), ('wellmaw_spike', 'RootSpikeModel', 102), ('well_anchor', 'WellAnchorModel', 103), ('tarn_bolt', 'TarnBoltModel', 104),
         ('rustling', 'RustlingModel', 105), ('slagwalker', 'SlagwalkerModel', 106), ('weeper', 'WeeperModel', 107), ('hushling', 'HushlingModel', 108), ('lampback', 'LampbackModel', 109)]

def skins():
    for name, model, seed in SKINS:
        size, found = boxes(model + '.java')
        s = Hide(*size, seed)
        for style, box in found: globals()['paint_' + style](s, box)
        s.save(name)

# ---- Blocks and items ----

def tile(seed, color, *how):
    """One face of a block, made as the skins are."""
    s = Hide(32, 16, seed); s.patches((0, 0, 16, 16, 0), color, *how)
    return s.base.crop((0, 0, 16, 16))

def seal(state):
    """A lid of bone in a rim of bronze, with the well below in the middle."""
    img = tile(201, BRONZE, (3, 6), (3, 5), 0.12, 0.76)
    bone = tile(202, BONE, (4, 7), (3, 5), 0.07, 0.85)
    r = random.Random(203)
    glow = {'ready': 0.55, 'offered': 1.0, 'awake': 0.75, 'spent': 0.0}[state]
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            d = math.hypot(dx, dy)
            if d < 6.6: img.putpixel((x, y), shade(bone.getpixel((x, y))[:3], 0.62 if d > 5.8 else 1.0) + (255,))
            tooth = 2.6 + (1.5 if round(math.atan2(dy, dx) * 8 / math.tau) % 2 else 0.4)
            hole = 5.0 if state == 'awake' else tooth
            if d < hole + 0.7: img.putpixel((x, y), shade(VOID, 0.8) + (255,))
            if d < hole and glow:
                wave = 0.5 + 0.5 * math.cos(3 * math.atan2(dy, dx) + d * 1.3)
                c = mix(VOID, SWIRL, min(1, glow * (0.35 + wave)))
                if d < 1.6 * glow + 0.3: c = mix(SWIRL, LIGHT, glow)
                img.putpixel((x, y), c + (255,))
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)): img.putpixel((x, y), shade(BRONZE, 1.5) + (255,)); img.putpixel((x, y + 1 if y < 14 else 15), shade(BRONZE, 0.45) + (255,))
    save(img, 'block/well_seal_' + state)

def blocks():
    for state in ('ready', 'offered', 'awake', 'spent'): seal(state)
    side = tile(204, BRONZE, (4, 6), (3, 5), 0.12, 0.76)
    for x in range(16):
        side.putpixel((x, 10), shade(BRONZE, 1.35) + (255,)); side.putpixel((x, 15), shade(BRONZE, 0.45) + (255,))
    save(side, 'block/well_seal_side')
    save(tile(205, BRONZE, (3, 6), (3, 5), 0.14, 0.76), 'block/wellmaw_trophy_bronze')
    save(tile(206, BONE, (3, 5), (2, 4), 0.07, 0.86), 'block/wellmaw_trophy_bone')
    save(tile(207, BARK, (2, 5), (2, 4), 0.16, 0.8), 'block/wellmaw_trophy_bark')
    whirl = new()
    pixel = spiral(11.5, 3, 1.2)
    for y in range(16):
        for x in range(16): whirl.putpixel((x, y), pixel(x - 7.5, y - 7.5)[0] + (255,))
    save(whirl, 'block/wellmaw_trophy_whirl')

def shield():
    """Bands of light that wander over the boss while it cannot be hurt."""
    img = new(64, 64); r = random.Random(208)
    for y in range(64):
        for x in range(64):
            v = max(0, math.sin((x + 5 * math.sin(y * math.tau / 32)) * math.tau / 32) * math.sin((y + 4 * math.sin(x * math.tau / 32)) * math.tau / 16))
            v = round(v * 5) / 5 * r.uniform(0.85, 1)
            c = mix((10, 2, 18), rgb(0xA040E0), v)
            img.putpixel((x, y), c + (255,))
    save(img, 'entity/wellmaw_shield')

# A bowl of murkite with two dark red crystals, and shards of umbra round them
OFFERING = [
    '................',
    '......0.........',
    '.....0h0..0.....',
    '.....0H0.0h0....',
    '..0..0Hh00H0.0..',
    '.0u0.0hH0HH00u0.',
    '.0U0.0hhHhh0uU0.',
    '.0uU00hhHhh0Uu0.',
    '..0uU0ghHhg0U0..',
    '0000000000000000',
    '0MmmMMmmmmMmmgg0',
    '.0mmgGGgggmmgg0.',
    '.0mgG.uU.gmggg0.'.replace('.uU.', 'uUUu'),
    '..0mmgGGggmgg0..',
    '...0gggggggg0...',
    '....00000000....']

def generate():
    palette = ramp_palette(0xC9C2A4)
    palette['0'] = rgb(0x26221C)
    save(draw(WELLBONE, {**palette, **{k: rgb(v) for k, v in dict(g=0x6E8A4A, G=0x93B45C, p=0x4B2A66, P=0xD08CFF).items()}}), 'item/wellbone')
    skins()
    blocks()
    shield()
    pal = {'0': rgb(0x18141C), 'h': rgb(0x8E1F3C), 'H': rgb(0xF0688A), 'u': rgb(0x5A2A8C), 'U': rgb(0xC080FF), 'm': rgb(0x5A6B4A), 'M': rgb(0x93A878), 'g': rgb(0x3A4632), 'G': rgb(0x7C9060)}
    save(draw(OFFERING, pal), 'item/well_offering')
