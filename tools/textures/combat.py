"""Steel and voidsteel gear, the aether staff, and the skins of the mobs, the boss and the bolt."""
import random
from texlib import ramp, rgb, shade, mix, new, draw, save

BRASS, IRON, TEAL = rgb(0xC9973B), rgb(0x3E4452), rgb(0x4FE3D0)
STEEL, VOID, MURK = rgb(0x9AA6B5), rgb(0x6E4BA6), rgb(0x566B42)

# ---- Items. 0-4 metal ramp, a-c grip, g-j brass, t/T teal, o outline ----

def palette(metal):
    p = {str(i): c for i, c in enumerate(ramp(metal))}
    p.update(zip('abc', (shade(IRON, 0.5), shade(IRON, 0.9), shade(IRON, 1.3))))
    p.update(zip('ghij', (shade(BRASS, 0.45), shade(BRASS, 0.75), BRASS, shade(BRASS, 1.4))))
    p.update({'t': shade(TEAL, 0.75), 'T': TEAL, 'W': shade(TEAL, 1.6), 'o': (24, 20, 34)})
    return p

STEEL_ART = {
'sword': """
.............000
............0340
...........03430
..........03420.
.........03420..
........03420...
.......03420....
......03420.....
.gg..03420......
.ghg03420.......
..gij120........
...gijg.........
..abggig........
.abc..ghg.......
gibb...gg.......
ggg.............""",
'pickaxe': """
....0000000.....
...0344433200...
....00012gig20..
.........gibg30.
.........abcg20.
........abc.0320
.......abc...030
......abc....030
.....abc.....030
....abc......030
...abc.......00.
..abc...........
.gbc............
gih.............
.g..............
................""",
'axe': """
.......00.......
.....003430.....
....0344gij0....
...03443gigbb...
..034433ggabc...
..03433320bc....
..0333200abc....
..032200abc.....
..0200.abc......
...0..abc.......
.....abc........
....abc.........
...abc..........
.gbc............
gih.............
.g..............""",
'shovel': """
...........0000.
..........034430
.........0344320
.........0343320
.........gi3320.
.........gig20..
........abgg....
.......abc......
......abc.......
.....abc........
....abc.........
...abc..........
..abc...........
.gbc............
gih.............
.g..............""",
'hoe': """
.....000000.....
....034443gg....
....00233gig....
......000ggb....
........abc.....
.......abc......
......abc.......
.....abc........
....abc.........
...abc..........
..abc...........
.gbc............
gih.............
.g..............
................
................""",
'helmet': """
................
................
....00000000....
...0344444320...
..034433333210..
..034333333210..
..0ggggijggg10..
..03300ij00210..
..0320.gh.0210..
..0320.gh.0210..
..0220....0110..
..0210....0110..
...00......00...
................
................
................""",
'chestplate': """
................
.0000......0000.
034430....034320
0344320..0343320
0343332003333210
0233ggggggggg210
.003333ij332100.
..0334gijg3210..
..0333gijg3210..
..03333gh33210..
..0ggggggggg10..
..033333322210..
..023332222110..
...0222211110...
....00000000....
................""",
'leggings': """
................
...0000000000...
..0gggijjiggg0..
..033433333210..
..034332233210..
..034320033210..
..03320..03210..
..03320..03210..
..0ggg0..0ggg0..
..03320..03210..
..03320..03210..
..02320..02210..
..02210..02110..
...000....000...
................
................""",
'boots': """
................
................
................
................
..0000....0000..
..0340....0320..
..0340....0320..
..0gg0....0gg0..
..03320..03210..
.034320..034210.
0344320..0343210
0333320..0333210
0gggggg..gggggg0
.00000....00000.
................
................""",
}

VOID_ART = {
'sword': """
............0000
...........03t30
..........03tT40
.........03tT420
........03tT420.
.......03tT420..
.......03T420...
......03T4200...
.00..03T420.....
.0ii03T420......
..0iji420.......
...0iji0........
..ab0iji0.......
.abc.00i0.......
0tb....0........
0T0.............""",
'pickaxe': """
...00000000.....
..034443tT200...
.0300003ijgT20..
.00....0ibg3t20.
........abcgt320
.......abc.00320
......abc...0t20
.....abc....0320
....abc.....0320
...abc.......030
..abc........030
.0bc..........0.
0tT0............
0T0.............
.0..............
................""",
'axe': """
....0000........
...034440.......
..0344t20.00....
..034tT3g0320...
..034T33igt320..
..03t33gijgT20..
...03320gigt30..
....0000bcg320..
.......abc0320..
......abc.030...
.....abc..00....
....abc.........
...abc..........
.0bc............
0tT0............
0T0.............""",
'shovel': """
..........00000.
.........0344430
........0344T320
........034T3320
........0gT3320.
.........gi320..
........abgg0...
.......abc.0....
......abc.......
.....abc........
....abc.........
...abc..........
.0bc............
0tT0............
0T0.............
.0..............""",
'hoe': """
....0000000.....
...034443tgg....
..0342003gig....
..020...0ggb....
..00....abc.....
.......abc......
......abc.......
.....abc........
....abc.........
...abc..........
.0bc............
0tT0............
0T0.............
.0..............
................
................""",
'helmet': """
................
..0..........0..
..00.000000.00..
..030344432030..
..033444333210..
..034433333210..
..0gggijjiggg0..
..03tTTtTTTt10..
..033000000210..
..03320tt02210..
..02320tt02110..
..02210..01110..
...000....000...
................
................
................""",
'chestplate': """
.00..........00.
0330........0320
034430....034320
0344320000333210
0343333333332210
.0230gggggg0210.
..033tijjit210..
..033gtTTtg210..
..033gTWWTg210..
..033gtTTtg210..
..0233gijg2110..
..0gggggggggg0..
..033233222110..
..023t2222t110..
...0000000000...
................""",
'leggings': """
................
...0000000000...
..0gggtTTtggg0..
..034433332210..
..034332233210..
..0t4320033t10..
..0T320..03T10..
..0t320..03t10..
..03ij0..0ij10..
..033g0..0g210..
..03320..03210..
..02t20..02t10..
..02210..02110..
...000....000...
................
................""",
'boots': """
................
................
................
..00........00..
..0300....0030..
..03430..03420..
..0gig0..0gig0..
..03t20..03t10..
..03T20..03T10..
.034t20..034t10.
0344320..0343210
0333320..0333210
0ggiig0..0giigg0
.00000....00000.
................
................""",
}

# Heavier than voidsteel, with barbs and a sickly glow in the seams. The grips are bound with dusksilver.
MURK_ART = {
'sword': """
............000.
..........004430
.........0443t20
........0434T200
.......0434T20..
......0434T230..
.....0434T200...
..0.0434T230....
.0i0434T200.....
.0ii034T20......
..0gii320.......
...0hgi0........
..ab0hgi0.......
.abc.0hi0.......
0gb...00........
010.............""",
'pickaxe': """
..00000000......
.044434433000...
.03300343tgi00..
0310..00hgig3t0.
030.....abhg33t0
00.....abc.0233t
.......bc...0233
......abc....023
.....abc.....023
....abc......023
...abc......0230
..abc.......020.
.0bc.........0..
0iT0............
0h0.............
.0..............""",
'axe': """
..0.............
.030.000........
.03304430.00....
..0344t330g30...
..034tT33igi30..
.0344t33ihgT30..
0344333ahigt320.
.00033abc.03320.
...00abc..0320..
....abc..0310...
...abc...010....
..abc.....0.....
.0bc............
0iT0............
0h0.............
.0..............""",
'shovel': """
...........000..
.........004430.
.......00443t20.
.......0433T320.
........03T3320.
......0hgt3320..
.......iig220...
.......abhi0....
......abc.0.....
.....abc........
....abc.........
...abc..........
.0bc............
0iT0............
0h0.............
.0..............""",
'hoe': """
...000000.......
..04444330.gi...
.0433t3333gih0..
.033200233hg30..
.0320..00abc20..
.030...abc.00...
.00...abc.......
.....abc........
....abc.........
...abc..........
.0bc............
0iT0............
0h0.............
.0..............
................
................""",
'helmet': """
................
.0............0.
.030.000000..030
.0330344332003.0
..0334443332330.
...03444333220..
..0343i33i3210..
..03330tt02210..
..03tTT00TTt10..
..032000000210..
..033202202110..
..0232t22t2110..
...02210011110..
....000..0000...
................
................""",
'chestplate': """
0..............0
030.00....00.030
0340330..03304t0
.034433003333210
.0T4443333332T10
.0234333333221.0
..03hi3333ih210.
..034hittih3210.
..0333hTThh2210.
..0334itti32210.
..033ih33hi2210.
...0hi3322ih10..
...033t22t2210..
...0232222110...
....00000000....
................""",
'leggings': """
................
...0000000000...
..0hiihttihih0..
..034433332210..
..034t3223t210..
..03430..03210..
.044320..033210.
.03t320..033t10.
..03320..03210..
..0hi0....0ih0..
..03320..03210..
..03t20..02t10..
..02210..02110..
...000....000...
................
................""",
'boots': """
................
................
................
................
..000......000..
..04330..04320..
..03t20..03t10..
..0hi00..0hi00..
..03320..03210..
.004320..034210.
0344320..0343210
0333t20..0333t10
0222110..0222110
0000000..0000000
................
................""",
}

STAFF = """
..........0000..
.........0tTt0..
....gii.0tTWTt0.
...gi..00TWWWT0.
...gi..00tTWTt0.
...gig..0gtTt0..
....gijg.0gij...
.....ggijgij....
......abgij.....
.....abc.ggg....
....abc.........
...abc..........
..ijg...........
.abc............
gij.............
.g.............."""

def art(text, pal): return draw(text.strip('\n').split('\n'), pal)

def murk_palette():
    p, silver = palette(MURK), rgb(0x8E90C8)
    p.update(zip('abc', (rgb(0x231C2E), rgb(0x40354F), rgb(0x5C4E70))))
    p.update(zip('ghi', (shade(silver, 0.45), shade(silver, 0.75), shade(silver, 1.15))))
    p.update({'t': rgb(0x93B83C), 'T': rgb(0xD8F57A)})
    return p

# ---- Skins. Each box is (u, v, width, height, depth) and must match addBox in client/model ----

def faces(box):
    u, v, w, h, d = box
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}

class Skin:
    """A texture and its glowing twin. Points are relative to one face of one box."""
    def __init__(self, w, h, seed):
        self.base, self.glow, self.r = new(w, h), new(w, h), random.Random(seed)

    def fill(self, box, color, spread=0.07, edge=True):
        light = {'top': 1.18, 'bottom': 0.55, 'right': 0.88, 'left': 0.88, 'front': 1.0, 'back': 0.82}
        for name, (x0, y0, w, h) in faces(box).items():
            for y in range(h):
                for x in range(w):
                    f = light[name] * (1.08 - 0.22 * y / max(1, h - 1)) * (1 + self.r.uniform(-spread, spread))
                    if edge and w > 3 and h > 2:
                        if y == 0 or x == 0: f *= 1.16
                        if y == h - 1 or x == w - 1: f *= 0.72
                    self.base.putpixel((x0 + x, y0 + y), shade(color, f) + (255,))

    def rect(self, box, face, x, y, w, h, color, f=1.0):
        x0, y0, fw, fh = faces(box)[face]
        for j in range(y, y + h):
            for i in range(x, x + w):
                if 0 <= i < fw and 0 <= j < fh:
                    self.base.putpixel((x0 + i, y0 + j), shade(color, f * (1 + self.r.uniform(-0.05, 0.05))) + (255,))

    def map(self, box, face, x, y, rows, pal):
        """Pixel map on a face. Teal characters also go on the glow sheet."""
        x0, y0, fw, fh = faces(box)[face]
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch == '.': continue
                assert x + i < fw and y + j < fh, (box, face, i, j)
                at = (x0 + x + i, y0 + y + j)
                if ch == ' ': self.base.putpixel(at, (0, 0, 0, 0)); continue
                self.base.putpixel(at, tuple(pal[ch]) + (255,))
                if ch in 'tTW': self.glow.putpixel(at, tuple(pal[ch]) + (255,))

    def rivets(self, box, face, color=BRASS):
        x0, y0, w, h = faces(box)[face]
        for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            self.base.putpixel((x0 + x, y0 + y), shade(color, 1.45) + (255,))
            if y + 1 < h: self.base.putpixel((x0 + x, y0 + y + 1), shade(color, 0.5) + (255,))

    def crystal(self, box):
        """Facets that brighten towards the tip."""
        for name, (x0, y0, w, h) in faces(box).items():
            for y in range(h):
                for x in range(w):
                    t = 1 - y / max(1, h - 1) if name not in ('top', 'bottom') else (1 if name == 'top' else 0)
                    c = mix(rgb(0x1F6B74), TEAL, 0.25 + 0.75 * t)
                    c = shade(c, (1.25 if x < w / 2 else 0.85) * (1 + self.r.uniform(-0.06, 0.06)))
                    self.base.putpixel((x0 + x, y0 + y), c + (255,))
                    if t > 0.45: self.glow.putpixel((x0 + x, y0 + y), shade(c, 0.45 + 0.4 * t) + (255,))

    def crack(self, box, face, points):
        x0, y0, w, h = faces(box)[face]
        for i, (x, y) in enumerate(points):
            c = TEAL if i % 3 else shade(TEAL, 1.4)
            for img in (self.base, self.glow): img.putpixel((x0 + x, y0 + y), c + (255,))

    def save(self, name):
        save(self.base, 'entity/' + name); save(self.glow, 'entity/' + name + '_glow')

def thrall():
    s, pal = Skin(64, 32, 11), palette(BRASS)
    flesh, cloth = rgb(0x6A6478), rgb(0x37324A)
    pal.update({'k': (20, 17, 28), 'f': shade(flesh, 0.65), 'F': shade(flesh, 1.15), 'm': (44, 38, 56)})
    head, body, arm, leg, shard, plate = (0, 0, 8, 8, 8), (16, 16, 8, 12, 4), (40, 16, 3, 13, 3), (0, 16, 3, 12, 3), (32, 0, 2, 6, 2), (40, 0, 5, 3, 5)
    s.fill(head, flesh)
    s.map(head, 'front', 0, 0, ["ff.FF.ff", "f.F..F.f", "fkkffkkf", "kTWkkTTk", "fktffkkf", "f.fkk.ff", "fkmkmkmf", ".ffmkff."], pal)
    s.crack(head, 'right', [(5, 1), (5, 2), (4, 3), (4, 4), (3, 4), (2, 5)])
    s.crack(head, 'top', [(1, 6), (2, 5), (2, 4), (3, 3), (4, 3)])
    s.fill(body, cloth)
    s.map(body, 'front', 0, 0, ["fffFFfff", ".fF..Ff.", "..fkkf..", ".fktTkf.", "..kTWk..", ".fktTkf.", "..fkkf..", "........", "ghiijihg", "........", ".k....k.", "k..kk..k"], pal)
    s.map(body, 'back', 0, 8, ["ghihihhg"], pal)
    s.map(body, 'right', 0, 8, ["ghig"], pal); s.map(body, 'left', 0, 8, ["ghig"], pal)
    s.fill(arm, flesh, edge=False)
    for face in ('right', 'front', 'left', 'back'):
        s.rect(arm, face, 0, 0, 3, 5, cloth); s.rect(arm, face, 0, 10, 3, 1, BRASS, 0.8); s.rect(arm, face, 0, 11, 3, 2, flesh, 0.5)
    s.crack(arm, 'right', [(1, 5), (1, 6), (2, 7), (1, 8)])
    s.fill(leg, cloth, edge=False)
    for face in ('right', 'front', 'left', 'back'): s.rect(leg, face, 0, 8, 3, 4, IRON, 0.8); s.rect(leg, face, 0, 8, 3, 1, BRASS, 0.75)
    s.rect(leg, 'front', 0, 3, 2, 2, flesh, 0.8)
    s.crystal(shard)
    s.fill(plate, BRASS); s.rivets(plate, 'right'); s.rect(plate, 'top', 1, 1, 3, 3, BRASS, 0.75)
    s.save('aether_thrall')

def shardling():
    s = Skin(64, 32, 23); pal = palette(BRASS); pal['k'] = (16, 22, 30)
    hide = rgb(0x2E5560)
    body, head = (0, 0, 6, 3, 8), (0, 11, 4, 3, 3)
    s.fill(body, hide)
    s.crack(body, 'top', [(1, 1), (2, 2), (2, 3), (3, 4), (4, 5), (3, 6)])
    s.crack(body, 'right', [(1, 1), (2, 1), (4, 2), (5, 1)]); s.crack(body, 'left', [(1, 1), (3, 2), (4, 1), (6, 1)])
    s.fill(head, shade(hide, 1.15))
    s.map(head, 'front', 0, 0, ["....", "WkkW", "k.gk"], pal)
    for box in ((28, 0, 3, 5, 3), (40, 0, 2, 4, 2), (48, 0, 2, 3, 2)): s.crystal(box)
    s.fill((56, 0, 1, 5, 1), shade(hide, 0.7), edge=False)
    for x in range(56, 60): s.base.putpixel((x, 5), TEAL + (255,)); s.glow.putpixel((x, 5), shade(TEAL, 0.6) + (255,))
    s.save('shardling')

def engineer():
    s, pal = Skin(128, 128, 37), palette(BRASS)
    pal.update({'k': (14, 13, 20), 'd': shade(IRON, 0.6), 'D': shade(IRON, 1.05), 'B': shade(BRASS, 0.9)})
    head, chest, core, pipe, gear = (0, 0, 8, 9, 8), (0, 18, 18, 12, 10), (60, 18, 6, 6, 2), (100, 0, 3, 10, 3), (60, 0, 12, 12, 2)
    waist, pelvis, shoulder, upper = (0, 42, 10, 8, 6), (34, 46, 14, 4, 8), (60, 28, 8, 7, 9), (0, 58, 5, 10, 5)
    fore, hammer, cannon = (22, 60, 7, 11, 7), (52, 60, 9, 7, 12), (96, 28, 6, 5, 6)
    thigh, shin, foot = (0, 82, 6, 10, 6), (26, 82, 7, 12, 8), (58, 82, 8, 3, 11)
    sides = ('right', 'front', 'left', 'back')

    s.fill(head, BRASS)
    s.map(head, 'front', 0, 0, ["ghijjihg", "g.i..i.g", "gggggggg", "gkkkkkkg", "kTWttWTk", "gkkkkkkg", "h.gddg.h", "h.dkkd.h", "ggdkkdgg"], pal)
    for f in ('right', 'left'): s.rect(head, f, 2, 3, 4, 3, IRON, 0.7); s.rivets(head, f); s.rect(head, f, 3, 4, 2, 1, BRASS, 1.2)
    s.rect(head, 'top', 3, 0, 2, 8, IRON, 0.9); s.rect(head, 'back', 3, 0, 2, 9, IRON, 0.7)

    s.fill(chest, BRASS)
    for f in ('front', 'back'):
        s.rect(chest, f, 0, 10, 18, 2, IRON, 0.75); s.rivets((0, 18, 18, 10, 10), f)
    # The open cavity behind the core, with ribs either side
    s.map(chest, 'front', 4, 1, ["gkkkkkkkkg", "kddkkkkddk", "kkkkkkkkkk", "kddkkkkddk", "kkkkkkkkkk", "kddkkkkddk", "kkkkkkkkkk", "gkddkkddkg", ".gggggggg."], pal)
    for f in ('right', 'left'):
        s.rect(chest, f, 2, 2, 6, 6, IRON, 0.7)
        for y in (3, 5, 7): s.rect(chest, f, 3, y, 4, 1, IRON, 0.35)
        s.rect(chest, f, 0, 10, 10, 2, IRON, 0.75)
    s.rect(chest, 'top', 4, 1, 10, 8, IRON, 0.7)
    s.fill(core, IRON)
    s.map(core, 'front', 0, 0, ["gijjig", "itTTti", "jTWWTj", "iTWWTi", "itTTth", "ghiihg"], pal)

    s.fill(pipe, IRON, edge=False)
    for f in sides: s.rect(pipe, f, 0, 0, 3, 2, BRASS); s.rect(pipe, f, 0, 6, 3, 1, BRASS, 0.8)
    s.map(pipe, 'top', 0, 0, ["iii", "ikh", "hhg"], pal)

    gear_face = ["    gijh    ", " gg.gijh.gg ", " gijjiiijhg ", "..iihhhhii..", "ghihkkkkhihg", "ijihkddkhiij", "ijihkddkhiij",
                 "ghihkkkkhihg", "..iihhhhii..", " gijjiiijhg ", " gg.gijh.gg ", "    gijh    "]
    gear_face = [r.replace('.', ' ') for r in gear_face]
    s.fill(gear, shade(BRASS, 0.85), edge=False)
    for f in ('front', 'back'): s.map(gear, f, 0, 0, gear_face, pal)
    for f in ('right', 'left'): s.map(gear, f, 0, 0, ["  "] * 4 + [".."] * 4 + ["  "] * 4, pal)
    for f in ('top', 'bottom'): s.map(gear, f, 0, 0, ["    ....    "] * 2, pal)

    s.fill(waist, IRON)
    for f in sides:
        for y in (1, 3, 5): s.rect(waist, f, 0, y, 10, 1, IRON, 0.45)
    s.map(waist, 'front', 4, 0, ["gh", "ij", "gh", "ij", "gh", "ij", "gh", "ij"], pal)
    s.fill(pelvis, BRASS)
    s.map(pelvis, 'front', 5, 0, ["gddg", "dkkd", "dkkd", "gddg"], pal); s.rivets(pelvis, 'back')

    s.fill(shoulder, BRASS)
    for f in sides: s.rect(shoulder, f, 0, 5, 9, 1, IRON, 0.7)
    s.rivets(shoulder, 'right'); s.rivets(shoulder, 'front'); s.rect(shoulder, 'top', 2, 2, 4, 5, IRON, 0.9); s.rect(shoulder, 'top', 3, 3, 2, 3, BRASS, 1.2)
    s.fill(upper, IRON, edge=False)
    for f in sides: s.rect(upper, f, 2, 0, 1, 10, BRASS, 0.75); s.rect(upper, f, 0, 8, 5, 1, IRON, 0.4)
    s.fill(fore, BRASS)
    for f in sides: s.rect(fore, f, 0, 0, 7, 2, IRON, 0.8); s.rivets((22, 60, 7, 10, 7), f)
    for f in ('right', 'left'): s.map(fore, f, 2, 3, ["kkk", "tTt", "kkk", "tTt", "kkk"], pal)
    s.fill(hammer, IRON)
    for f in ('front', 'back'): s.rect(hammer, f, 1, 1, 7, 5, IRON, 1.25); s.rivets(hammer, f)
    for f in ('right', 'left'): s.rect(hammer, f, 3, 0, 2, 7, BRASS); s.rect(hammer, f, 7, 0, 2, 7, BRASS)
    s.rect(hammer, 'top', 0, 3, 9, 2, BRASS); s.rect(hammer, 'top', 0, 7, 9, 2, BRASS)
    s.fill(cannon, IRON)
    for f in sides: s.rect(cannon, f, 0, 3, 6, 1, BRASS)
    s.map(cannon, 'bottom', 0, 0, ["gijjig", "ikkkki", "jkTTkj", "jkTTkj", "ikkkki", "gijjig"], pal)

    s.fill(thigh, IRON)
    for f in sides: s.rect(thigh, f, 0, 7, 6, 1, IRON, 0.4)
    s.rect(thigh, 'front', 1, 2, 4, 4, BRASS, 0.9)
    s.fill(shin, BRASS)
    for f in sides: s.rivets(shin, f); s.rect(shin, f, 0, 10, 8, 2, IRON, 0.75)
    s.map(shin, 'front', 2, 0, [".i.", "ijh", "ijh", "ghg", ".g."], pal)
    s.fill(foot, IRON); s.rect(foot, 'front', 1, 0, 6, 2, BRASS); s.rect(foot, 'top', 1, 8, 6, 3, BRASS, 0.9)
    s.save('hollow_engineer')

    # Shield: a soft honeycomb of light that scrolls over the inflated model. Black is invisible with additive drawing.
    shield = new(128, 128)
    for y in range(128):
        for x in range(128):
            row = y // 8; cx = (x + (row % 2) * 8) % 16; edge = cx in (0, 15) or y % 8 in (0, 7)
            shield.putpixel((x, y), (shade(TEAL, 0.75) if edge else shade(TEAL, 0.32)) + (255,))
    save(shield, 'entity/hollow_engineer_shield')

def bolt():
    s = Skin(32, 32, 5)
    for box, c in (((0, 0, 3, 3, 8), TEAL), ((0, 11, 1, 1, 14), shade(TEAL, 1.7))): s.fill(box, c, edge=False)
    for f in ('top', 'bottom', 'left', 'right'):
        x, y, w, h = faces((0, 0, 3, 3, 8))[f]
        for j in range(h):
            for i in range(w):
                if (i if w == 3 else j) == 1: s.base.putpixel((x + i, y + j), shade(TEAL, 1.65) + (255,))
    save(s.base, 'entity/aether_bolt')

# ---- Armour as worn. Vanilla layout: helmet, chest and boots on layer 1, leggings on layer 2 ----

HEAD, BODY, ARM, LEG = (0, 0, 8, 8, 8), (16, 16, 8, 12, 4), (40, 16, 4, 12, 4), (0, 16, 4, 12, 4)

def clear(s, box, face, x, y, w, h):
    x0, y0, _, _ = faces(box)[face]
    for j in range(h):
        for i in range(w): s.base.putpixel((x0 + x + i, y0 + y + j), (0, 0, 0, 0))

def armour(name, metal, void):
    pal = palette(metal); sides = ('right', 'front', 'left', 'back')
    s = Skin(64, 32, 41)
    s.fill(HEAD, metal, 0.04); s.rect(HEAD, 'top', 3, 0, 2, 8, BRASS); clear(s, HEAD, 'bottom', 0, 0, 8, 8)
    for f in sides: s.rect(HEAD, f, 0, 3, 8, 1, BRASS, 0.9)
    if void:
        clear(s, HEAD, 'front', 1, 5, 6, 3)
        s.map(HEAD, 'front', 0, 3, ["gijTTjig", "0tT..Tt0"], pal); s.map(HEAD, 'front', 1, 4, ["tT  Tt"], pal)
        for f in ('right', 'left'): s.map(HEAD, f, 2, 5, ["0t0", "0T0", "0t0"], pal)
    else:
        clear(s, HEAD, 'front', 1, 4, 6, 4); s.map(HEAD, 'front', 3, 3, ["ij", "ij", "gh"], pal)
        clear(s, HEAD, 'back', 0, 7, 8, 1)
    s.fill(BODY, metal, 0.04)
    clear(s, BODY, 'top', 2, 0, 4, 4)
    if void: s.map(BODY, 'front', 1, 1, ["0giig0", "gitTig", "itWWti", "itWWti", "gitTig", "0ghhg0"], pal)
    else: s.map(BODY, 'front', 1, 2, ["gg..gg", "0gijg0", "..ij..", "..ij..", "0gijg0"], pal)
    for f in sides: s.rect(BODY, f, 0, 9, 8, 1, BRASS, 0.85); s.rect(BODY, f, 0, 10, 8, 2, metal, 0.6)
    s.map(BODY, 'back', 3, 1, ["tT" if void else "gh"] * 7, pal)
    s.fill(ARM, metal, 0.04)
    for f in sides:
        s.rect(ARM, f, 0, 4, 4, 1, BRASS, 0.85); clear(s, ARM, f, 0, 5, 4, 7)
        if void: s.map(ARM, f, 1, 2, ["tT"], pal)
    clear(s, ARM, 'bottom', 0, 0, 4, 4)
    s.fill(LEG, metal, 0.04); clear(s, LEG, 'top', 0, 0, 4, 4)
    for f in sides:
        clear(s, LEG, f, 0, 0, 4, 6); s.rect(LEG, f, 0, 7, 4, 1, BRASS, 0.85); s.rect(LEG, f, 0, 11, 4, 1, metal, 0.5)
        if void: s.map(LEG, f, 1, 9, ["tT"], pal)
    save(s.base, 'models/armor/%s_layer_1' % name)

    s = Skin(64, 32, 43)
    s.fill(BODY, metal, 0.04); clear(s, BODY, 'top', 0, 0, 8, 4)
    for f in sides: clear(s, BODY, f, 0, 0, faces(BODY)[f][2], 7); s.rect(BODY, f, 0, 7, 8, 2, BRASS, 0.9)
    s.map(BODY, 'front', 3, 7, ["TW" if void else "jj", "tT" if void else "hh"], pal)
    s.fill(LEG, metal, 0.04); clear(s, LEG, 'bottom', 0, 0, 4, 4)
    for f in sides:
        s.rect(LEG, f, 0, 5, 4, 1, BRASS, 0.8); s.rect(LEG, f, 0, 9, 4, 1, metal, 0.5); clear(s, LEG, f, 0, 10, 4, 2)
        if void: s.map(LEG, f, 1, 2, ["tT", "Tt"], pal)
    save(s.base, 'models/armor/%s_layer_2' % name)

def murk_armour():
    """Scaled plates with a glow in the gaps between them, horned shoulders and bands of dusksilver."""
    metal, pal, sides = MURK, murk_palette(), ('right', 'front', 'left', 'back')
    silver, glow = rgb(0x8E90C8), rgb(0x93B83C)
    def scales(s, box, f, y0, y1):
        w = faces(box)[f][2]
        for y in range(y0, y1):
            for x in range(w):
                step = (x + 2 * ((y // 3) % 2)) % 4
                if y % 3 == 2: s.rect(box, f, x, y, 1, 1, glow if step == 0 and y % 2 == 0 else metal, 0.8 if step == 0 and y % 2 == 0 else 0.55)
                elif y % 3 == 0 and step in (1, 2): s.rect(box, f, x, y, 1, 1, metal, 1.25)
    s = Skin(64, 32, 47)
    s.fill(HEAD, metal, 0.04); clear(s, HEAD, 'bottom', 0, 0, 8, 8)
    for x in (1, 6): s.rect(HEAD, 'top', x, 0, 1, 8, silver, 0.9)
    for f in sides: scales(s, HEAD, f, 0, 7); s.rect(HEAD, f, 0, 7, 8, 1, silver, 0.7)
    clear(s, HEAD, 'front', 2, 5, 4, 3)
    s.map(HEAD, 'front', 0, 3, ["0ihggih0", "0TT00TT0"], pal); s.map(HEAD, 'front', 1, 5, ["0"], pal); s.map(HEAD, 'front', 6, 5, ["0"], pal)
    s.fill(BODY, metal, 0.04); clear(s, BODY, 'top', 2, 0, 4, 4)
    for f in sides: scales(s, BODY, f, 0, 9); s.rect(BODY, f, 0, 9, 8, 1, silver, 0.85); s.rect(BODY, f, 0, 10, 8, 2, metal, 0.6)
    s.map(BODY, 'front', 1, 1, ["i0000i", "hi00ih", "0hTTh0", "00TT00", "0ihhi0", "i0000i"], pal)
    s.map(BODY, 'back', 3, 0, ["it", "tT", "ht", "tT", "ht", "tT", "ht", "tT", "ih"], pal)
    s.fill(ARM, metal, 0.04)
    for f in sides:
        scales(s, ARM, f, 0, 4); s.rect(ARM, f, 0, 4, 4, 1, silver, 0.85); clear(s, ARM, f, 0, 5, 4, 4)
        s.rect(ARM, f, 0, 9, 4, 1, silver, 0.7); s.rect(ARM, f, 0, 10, 4, 2, metal, 0.85)
    s.fill(LEG, metal, 0.04); clear(s, LEG, 'top', 0, 0, 4, 4)
    for f in sides:
        clear(s, LEG, f, 0, 0, 4, 7); scales(s, LEG, f, 7, 11); s.rect(LEG, f, 0, 7, 4, 1, silver, 0.85); s.rect(LEG, f, 0, 11, 4, 1, metal, 0.5)
    save(s.base, 'models/armor/murksteel_layer_1')
    s = Skin(64, 32, 53)
    s.fill(BODY, metal, 0.04); clear(s, BODY, 'top', 0, 0, 8, 4)
    for f in sides: clear(s, BODY, f, 0, 0, faces(BODY)[f][2], 7); s.rect(BODY, f, 0, 7, 8, 1, silver, 0.9); s.rect(BODY, f, 0, 8, 8, 1, metal, 0.7)
    s.map(BODY, 'front', 3, 7, ["TT", "tt"], pal)
    s.fill(LEG, metal, 0.04); clear(s, LEG, 'bottom', 0, 0, 4, 4)
    for f in sides: scales(s, LEG, f, 0, 9); s.rect(LEG, f, 0, 9, 4, 1, silver, 0.7); clear(s, LEG, f, 0, 10, 4, 2)
    save(s.base, 'models/armor/murksteel_layer_2')

def generate():
    for name, metal, maps in (('steel', STEEL, STEEL_ART), ('voidsteel', VOID, VOID_ART)):
        for item, text in maps.items(): save(art(text, palette(metal)), 'item/%s_%s' % (name, item))
        armour(name, metal, name == 'voidsteel')
    for item, text in MURK_ART.items(): save(art(text, murk_palette()), 'item/murksteel_' + item)
    murk_armour()
    save(art(STAFF, palette(STEEL)), 'item/aether_staff')
    thrall(); shardling(); engineer(); bolt()
