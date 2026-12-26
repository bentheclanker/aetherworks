"""Blocks, sky and items of the Tarnish. Its rock is tarnstone() in materials.py."""
import math
from texlib import *
from materials import tarnstone

ROCK = rgb(0x4A4256)
STAIN = rgb(0x6E7F3C)
RUST = ramp(0x9A5230)
PALE = ramp(0xB9B3A8)
IRON, GOLD = ramp(0x6D6670), ramp(0xC9953B)
VEX = ramp(0xD936C8)
EMBER = ramp(0xE0672B)

def put(img, x, y, c, a=255):
    if 0 <= x < img.width and 0 <= y < img.height: img.putpixel((x, y), tuple(c[:3]) + (a,))

def tint(img, f): 
    out = img.copy()
    for y in range(img.height):
        for x in range(img.width):
            p = img.getpixel((x, y)); out.putpixel((x, y), tuple(f(p[:3])) + (p[3],))
    return out

# ---- Rock ----

def polished():
    img = noise(shade(ROCK, 1.08), 'polished tarnstone', 0.035)
    r = random.Random('polished stain')
    for _ in range(3):
        x, y = r.randrange(3, 13), r.randrange(3, 13)
        for i in range(r.randint(2, 4)): put(img, x + i, y + i // 2, mix(img.getpixel((min(15, x + i), min(15, y + i // 2)))[:3], STAIN, 0.35))
    return bevel(img, 1.18, 0.66)

def bricks():
    img = noise(shade(ROCK, 1.02), 'tarnstone bricks', 0.05)
    r = random.Random('brick shades')
    for row in range(4):
        y0, shift = row * 4, 8 * (row % 2) + 4
        for left in (shift, shift + 8):
            f = r.choice((0.88, 0.97, 1.0, 1.08))
            for y in range(4):
                for x in range(8):
                    p = ((left + x) % 16, y0 + y); c = shade(img.getpixel(p)[:3], f)
                    if y == 3 or x == 7: c = shade(ROCK, 0.42)
                    elif y == 0 or x == 0: c = shade(c, 1.15)
                    elif y == 2: c = shade(c, 0.86)
                    img.putpixel(p, tuple(c) + (255,))
    for p in ((3, 3), (4, 3), (12, 7), (11, 11), (2, 11), (7, 14)): img.putpixel(p, mix(shade(ROCK, 0.5), STAIN, 0.6) + (255,))
    return img

def deep():
    """The same scales, pressed flat, with a glimmer of embers in the seams."""
    src = tarnstone(); img = new()
    for y in range(16):
        for x in range(16):
            c = mix(src.getpixel((x, (y * 2) % 16))[:3], rgb(0x201A28), 0.62)
            if y % 2: c = shade(c, 0.86)
            img.putpixel((x, y), c + (255,))
    for p, a in (((2, 5), .5), ((3, 5), .7), ((10, 9), .6), ((11, 9), .4), ((6, 13), .5), ((13, 1), .4)): img.putpixel(p, mix(img.getpixel(p)[:3], EMBER[3], a) + (255,))
    return img

# ---- Ground ----

def rust_plate():
    img = noise(RUST[3], 'rust plate', 0.10)
    r = random.Random('rust patches')
    for cx, cy, s, c in ((4, 5, 3.6, RUST[2]), (12, 3, 2.8, rgb(0xB56A35)), (11, 12, 3.8, RUST[1]), (3, 13, 2.6, rgb(0x6B4A44))):
        for y in range(16):
            for x in range(16):
                dx, dy = (x - cx + 8) % 16 - 8, (y - cy + 8) % 16 - 8
                d = math.hypot(dx, dy) + r.uniform(-.8, .8)
                if d < s: img.putpixel((x, y), mix(img.getpixel((x, y))[:3], c, 0.7) + (255,))
    for x in range(16):
        img.putpixel((x, 15), shade(RUST[1], 0.7) + (255,)); img.putpixel((x, 0), shade(img.getpixel((x, 0))[:3], 1.18) + (255,))
    for y in range(16):
        img.putpixel((15, y), shade(RUST[1], 0.7) + (255,))
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):
        for dx, dy, c in ((0, 0, RUST[4]), (1, 0, RUST[2]), (0, 1, RUST[2]), (1, 1, RUST[0])): put(img, x + dx, y + dy, c)
    return img

def ash_soil():
    img = noise(0x57504F, 'ash soil', 0.12)
    r = random.Random('ash flakes')
    for _ in range(20): put(img, r.randrange(16), r.randrange(16), shade(rgb(0x8A8580), r.uniform(0.85, 1.1)))
    for _ in range(16): put(img, r.randrange(16), r.randrange(16), rgb(0x2F2A2E))
    for _ in range(3): put(img, r.randrange(16), r.randrange(16), RUST[2])
    return img

def sludge(phase):
    """Slow swirls. Partly see-through."""
    img = new()
    for y in range(16):
        for x in range(16):
            a, b, t = x / 16 * math.tau, y / 16 * math.tau, phase * math.tau
            v = math.sin(a + 1.4 * math.sin(b + t)) + 0.7 * math.sin(2 * b + 1.1 * math.cos(a - t)) + 0.4 * math.sin(3 * a - 2 * b + t)
            c = mix(rgb(0x2A2E1C), rgb(0x59632B), max(0, min(1, (v + 1.6) / 3.2)))
            if v > 1.55: c = rgb(0x8C9440)
            img.putpixel((x, y), c + (228,))
    return img

def sludge_ice():
    img = noise(0x5B6650, 'sludge ice', 0.05)
    r = random.Random('ice cracks')
    for _ in range(4):
        x, y = r.randrange(16), r.randrange(16); dx = r.choice((-1, 1))
        for i in range(r.randint(5, 9)):
            put(img, x % 16, y % 16, rgb(0xA9B59A) if i % 4 else rgb(0xC9D2BB))
            put(img, x % 16, (y + 1) % 16, rgb(0x3C4534))
            x += dx; y += r.choice((0, 1))
    return img

# ---- Hushwood ----

def bark():
    img = noise(PALE[3], 'hushwood bark', 0.05); r = random.Random('hush bark')
    for x in (1, 4, 7, 9, 12, 14):
        for y in range(16):
            if r.random() < 0.78: img.putpixel((x, y), shade(img.getpixel((x, y))[:3], 0.8) + (255,))
    for x, y in ((3, 4), (10, 10)):
        for dy, row in enumerate(('.00.', '0110', '.00.')):
            for dx, ch in enumerate(row):
                if ch != '.': put(img, x + dx, y + dy, (PALE[1], rgb(0x3A3440))[int(ch)])
    return img

def stripped():
    img = noise(0xCFC8B8, 'hushwood stripped', 0.025)
    for x in (2, 6, 11, 14):
        for y in range(16): img.putpixel((x, y), shade(img.getpixel((x, y))[:3], 0.9) + (255,))
    return img

def rings(edge):
    img = noise(0xCFC8B8, 'hushwood rings', 0.03)
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))
            if d > 7: img.putpixel((x, y), shade(edge.getpixel((x, y))[:3], 0.95) + (255,))
            elif int(d) in (5, 3, 1): img.putpixel((x, y), shade(img.getpixel((x, y))[:3], 0.86) + (255,))
    for p in ((7, 7), (8, 8)): img.putpixel(p, rgb(0x7E7768) + (255,))
    return img

def planks():
    img = noise(0xC4BCAB, 'hushwood planks', 0.03); r = random.Random('hush planks')
    for row in range(4):
        f, joint = r.choice((0.94, 1.0, 1.04)), (3, 11, 7, 14)[row]
        for x in range(16):
            for y in range(4):
                p = (x, row * 4 + y); c = shade(img.getpixel(p)[:3], f)
                if y == 3: c = shade(c, 0.62)
                elif x == joint: c = shade(c, 0.7)
                elif y == 1 and r.random() < 0.45: c = shade(c, 0.9)
                img.putpixel(p, tuple(c) + (255,))
    return img

def door():
    wood = planks(); dark = shade(rgb(0xC4BCAB), 0.55)
    parts = []
    for top in (True, False):
        img = tint(wood.rotate(90), lambda c: shade(c, 0.97))
        for i in range(16):
            for p in ((0, i), (15, i)): img.putpixel(p, dark + (255,))
            img.putpixel((i, 0 if top else 15), dark + (255,))
        if top:
            for x0 in (3, 9):
                for y in range(3, 9):
                    for x in range(x0, x0 + 4): img.putpixel((x, y), (0, 0, 0, 0))
                for i in range(-1, 5): put(img, x0 + i, 2, dark); put(img, x0 + i, 9, shade(dark, 1.2))
                for y in range(2, 10): put(img, x0 - 1, y, dark); put(img, x0 + 4, y, dark)
        else:
            for i in range(2, 14): put(img, i, 4, IRON[2]); put(img, i, 5, IRON[1])
            for p, c in (((12, 1), GOLD[4]), ((13, 1), GOLD[3]), ((12, 2), GOLD[2]), ((13, 2), GOLD[1])): put(img, *p, c)
        parts.append(img)
    return parts

def trapdoor():
    img = planks(); dark = shade(rgb(0xC4BCAB), 0.5)
    for i in range(16):
        for p in ((i, 0), (i, 15), (0, i), (15, i)): img.putpixel(p, dark + (255,))
    for x0 in (3, 9):
        for y0 in (3, 9):
            for y in range(4):
                for x in range(4): img.putpixel((x0 + x, y0 + y), (0, 0, 0, 0))
    return img

def leaves():
    r, img = random.Random('hushwood leaves'), new()
    for y in range(16):
        for x in range(16):
            v = r.random()
            if v < 0.2: continue
            img.putpixel((x, y), shade(rgb(0xD5D2CF), 0.62 + v * 0.5) + (255,))
    for _ in range(7): put(img, r.randrange(16), r.randrange(16), rgb(0x9A8FB0))
    return img

def sapling():
    return draw(['................', '......22........', '.....2332..2....', '....233432.32...', '...2343333332...', '....23332.343...', '..2..2321.232...', '.232..11...1....',
                 '.2432.1.1.1.....', '..231.1..1......', '....1111........', '......11........', '......11........', '......1.........', '......11........', '.....111........'],
                {'1': PALE[1], '2': PALE[2], '3': rgb(0xD5D2CF), '4': rgb(0xF1EFEC)})

# ---- Finds ----

def cluster():
    return draw(['................', '........4.......', '.......432......', '.......432...4..', '..4....4321.43..', '..43...4321.432.', '..432..4321.432.', '..432.44321.421.',
                 '...432143214321.', '.4.432143214321.', '.43.43214321321.', '.432.4321321321.', '..432432132132..', '..432332132121..', '...33222122111..', '....2221111.....'],
                {'1': VEX[1], '2': VEX[2], '3': VEX[3], '4': VEX[4]})

def conduit():
    """Unwraps to the eight-pixel faces of the pipe: the middle rows are the pipe itself."""
    img = noise(0x6A5A55, 'dead conduit', 0.08); r = random.Random('conduit rust')
    for x in range(16):
        for y in range(16):
            band = y % 8
            c = img.getpixel((x, y))[:3]
            c = shade(c, 1.25 if band == 0 else 0.6 if band == 7 else 1.0)
            if r.random() < 0.28: c = mix(c, RUST[3], 0.7)
            if x in (1, 2, 13, 14): c = shade(IRON[3], 1.2 if band == 0 else 0.7 if band == 7 else 0.95)
            img.putpixel((x, y), tuple(c) + (255,))
    for x, y in ((6, 6), (7, 6), (7, 7), (9, 10), (10, 10)): img.putpixel((x, y), rgb(0x1B1518) + (255,))
    return img

def conduit_end():
    img = noise(0x6A5A55, 'dead conduit end', 0.08)
    for y in range(4, 12):
        for x in range(4, 12):
            d = max(abs(x - 7.5), abs(y - 7.5))
            put(img, x, y, IRON[3] if d > 3 else RUST[2] if d > 2 else rgb(0x120E12))
    return img

def lantern(phase):
    """Laid out like vanilla's lantern: body at the top left, lid and floor below, chain on the right."""
    img = new(); glow = 0.5 + 0.5 * math.sin(phase * math.tau)
    core = mix(rgb(0xBFE9DF), rgb(0xF4FFFB), glow)
    for y in range(2, 9):
        for x in range(6):
            frame = x in (0, 5) or y in (2, 8)
            d = math.hypot(x - 2.5, y - 5.5)
            c = IRON[3 if y == 2 or x == 0 else 1] if frame else core if d < 1.6 else mix(rgb(0x6FB5AE), core, 0.3)
            put(img, x, y, c)
    for y in range(9, 15):
        for x in range(6): put(img, x, y, IRON[3] if x in (0, 5) or y in (9, 14) else IRON[2])
    for y in range(0, 2):
        for x in range(1, 5): put(img, x, y, GOLD[3 if y == 0 else 2])
    for x, y in ((11, 1), (12, 1), (13, 1), (11, 2), (13, 2), (11, 3), (12, 3), (13, 3), (12, 4), (12, 5), (11, 6), (12, 6), (13, 6), (11, 7), (13, 7), (11, 8), (12, 8), (13, 8), (11, 10), (12, 10), (13, 10), (11, 11), (13, 11), (11, 12), (12, 12), (13, 12)):
        put(img, x, y, IRON[3 if x < 13 else 1])
    return img

def rift(phase):
    """Torn light round a dark middle."""
    img = new(); t = phase * math.tau
    for y in range(16):
        for x in range(16):
            a, b = x / 16 * math.tau, y / 16 * math.tau
            v = math.sin(b * 2 + t + 1.5 * math.sin(a)) + math.sin(a * 2 - t + 1.2 * math.cos(b)) + 0.6 * math.sin(3 * a + 2 * b + 2 * t)
            c = mix(rgb(0x1A0E16), rgb(0x8E3A22), max(0, min(1, (v + 1.5) / 3)))
            if v > 1.35: c = mix(EMBER[3], rgb(0xFFD9A0), min(1, (v - 1.35) / 1.1))
            img.putpixel((x, y), c + (235,))
    return img

# ---- Items ----

def door_item():
    img = new(); wood = planks()
    for y in range(1, 15):
        for x in range(4, 12):
            c = wood.getpixel((y % 16, x))[:3]
            edge = x in (4, 11) or y in (1, 14)
            put(img, x, y, shade(c, 0.6) if edge else c)
    for x0 in (6, 9):
        for y in range(3, 6): put(img, x0, y, rgb(0x3A3440)); 
    put(img, 10, 8, GOLD[3])
    return img

def anchor():
    """A black star of steel with an eye that looks out of it."""
    return draw(['.......44.......', '.......32.......', '...4..4321..4...', '...32.4321.32...', '....32.21.321...', '.....3233231....', '..44332aa321122.', '4333322bcb222111',
                 '3222212bcb211110', '..11122aa221100.', '.....1211210....', '....21.21.100...', '...21.3211.10...', '...1..3210..0...', '.......21.......', '.......10.......'],
                {'0': rgb(0x120E1A), '1': rgb(0x2A2338), '2': rgb(0x443A58), '3': rgb(0x6A5D84), '4': rgb(0xA79AC4), 'a': EMBER[2], 'b': EMBER[4], 'c': rgb(0x1A0A08)})

def bell():
    return draw(['......4433......', '.....4....3.....', '.....4....2.....', '......3332......', '......1111......', '.....443321.....', '....44333221....', '....43333221....',
                 '....43aa3221....', '....4a33a221....', '....43aa3221....', '...4433332221...', '...4333332211...', '..444333332221..', '..111111111111..', '......3221......'],
                {'1': GOLD[1], '2': GOLD[2], '3': GOLD[3], '4': GOLD[4], 'a': rgb(0x5E7F6B)})

def compass(frame):
    img = draw(['................', '.....333333.....', '...3344444433...', '..344000000331..', '..340000000032..', '.34000000000031.', '.34000000000021.', '.34000000000021.',
                '.34000000000021.', '.33000000000021.', '.33000000000021.', '..320000000021..', '..332000000211..', '...1122222211...', '.....111111.....', '................'],
               {'0': rgb(0x1C1522), '1': RUST[1], '2': RUST[2], '3': RUST[3], '4': RUST[4]})
    a = frame / 16 * math.tau
    # The needle points up when the target lies ahead. Its tail is dull.
    for i in range(-3, 5):
        x, y = round(7.5 + math.sin(a) * i), round(7.5 - math.cos(a) * i)
        put(img, x, y, VEX[4] if i > 2 else VEX[3] if i > 0 else rgb(0xEDE6F2) if i == 0 else IRON[3])
    return img

def lantern_item():
    return draw(['................', '......3221......', '.....2....1.....', '......2..1......', '......3221......', '.....433221.....', '....44333221....', '....3aaaaa21....',
                 '....3abbba21....', '....3abcba21....', '....3abcba21....', '....3abbba21....', '....3aaaaa21....', '....33222111....', '.....322111.....', '................'],
                {'1': IRON[1], '2': IRON[2], '3': IRON[3], '4': IRON[4], 'a': rgb(0x6FB5AE), 'b': rgb(0xBFE9DF), 'c': rgb(0xF4FFFB)})

def generate():
    save(tarnstone(), 'block/tarnstone'); save(polished(), 'block/polished_tarnstone'); save(bricks(), 'block/tarnstone_bricks'); save(deep(), 'block/deep_tarnstone')
    save(rust_plate(), 'block/rust_plate'); save(ash_soil(), 'block/ash_soil'); save(sludge_ice(), 'block/sludge_ice')
    save_animation([sludge(i / 8) for i in range(8)], 'block/tarn_sludge', 12)
    log = bark(); bare = stripped()
    save(log, 'block/hushwood_log'); save(rings(log), 'block/hushwood_log_top'); save(bare, 'block/stripped_hushwood_log'); save(rings(bare), 'block/stripped_hushwood_log_top')
    save(planks(), 'block/hushwood_planks'); top, bottom = door(); save(top, 'block/hushwood_door_top'); save(bottom, 'block/hushwood_door_bottom')
    save(trapdoor(), 'block/hushwood_trapdoor'); save(leaves(), 'block/hushwood_leaves'); save(sapling(), 'block/hushwood_sapling')
    save(cluster(), 'block/vexalite_cluster'); save(conduit(), 'block/dead_conduit'); save(conduit_end(), 'block/dead_conduit_end')
    save_animation([lantern(i / 4) for i in range(4)], 'block/quiet_lantern', 16)
    save_animation([rift(i / 8) for i in range(8)], 'block/tarnish_rift', 3)
    # Without its node the tear is only a scar.
    save(tint(rift(0), lambda c: mix((sum(c) // 3,) * 3, rgb(0x3A3038), 0.55)), 'block/tarnish_rift_dormant')
    save(door_item(), 'item/hushwood_door'); save(anchor(), 'item/rift_anchor'); save(bell(), 'item/homeward_bell'); save(lantern_item(), 'item/quiet_lantern')
    for i in range(16): save(compass(i), 'item/rift_compass_%02d' % i)
