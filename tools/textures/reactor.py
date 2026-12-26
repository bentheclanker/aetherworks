"""The Aether Reactor: casing, port, window, core, coils, vent and front, two items, and the small pictures of its screen."""
import math
from texlib import *
from oil import box, fill, dots, disc, outline

DAWN, DARK, COPPER, GLOW, HOT = ramp(0xC98A58), ramp(0x3A3444), ramp(0xE0A070), ramp(0x6FF0E4), ramp(0xE85A2A)
INK, WHITE = rgb(0x120F18), (255, 255, 255)

# Dark plates with a warm frame of dawnsteel, bolted at the corners. A cross of seams parts the plate in four.
CASING = [
    '4444444444444443',
    '4333333333333331',
    '43q3333333333q31',
    '433cbbbbbbbbb331',
    '433beeedbeeed331',
    '433beccdbeccd331',
    '433beccdbeccd331',
    '433bddddbdddd331',
    '433bbbbbbbbbb331',
    '433beeedbeeed331',
    '433beccdbeccd331',
    '433beccdbeccd331',
    '433bddddbdddd331',
    '43q3333333333q31',
    '4333333333333331',
    '3111111111111111']

# The three openings of every port, amber for items, blue for fluids, teal for aether, and a red lamp for redstone.
PORT = [
    '4444444444444443',
    '4333333333333331',
    '43q3333333333q31',
    '433cbbbbbbbbb331',
    '433bkkkkkkkkd331',
    '433bkyykkwwkd331',
    '433bkYykkZwkd331',
    '433bkyykkwwkd331',
    '433bkkkkkkkkd331',
    '433bkggkkrrkd331',
    '433bkHgkkRrkd331',
    '433bkggkkrrkd331',
    '433bkkkkkkkkd331',
    '43q3333333333q31',
    '4333333333333331',
    '3111111111111111']

def palette(lit=False):
    p = {str(i): c for i, c in enumerate(DAWN)}
    p.update({'b': DARK[1], 'c': DARK[3], 'd': DARK[2], 'e': DARK[4], 'q': COPPER[1], 'k': INK})
    on = {'y': 0xFF9A2E, 'Y': 0xFFE58A, 'w': 0x3F86D8, 'Z': 0xC8E6FF, 'g': 0x4FE3D0, 'H': 0xD2FFF6, 'r': 0xE0342A, 'R': 0xFFB0A0}
    off = {'y': 0x4A3426, 'Y': 0x614A34, 'w': 0x22364F, 'Z': 0x31506E, 'g': 0x2A555A, 'H': 0x47797B, 'r': 0x4C2022, 'R': 0x6A3230}
    p.update({k: rgb(c) for k, c in (on if lit else off).items()})
    return p

def grained(img, seed=811, spread=0.05):
    """A little grain, so that large walls are not flat."""
    grain = noise(0x808080, seed, spread)
    for y in range(16):
        for x in range(16):
            r, g, b, a = img.getpixel((x, y))
            d = grain.getpixel((x, y))[0] - 128
            if a: img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in (r, g, b)) + (a,))
    return img

def plated(rows, lit=False): return grained(draw(rows, palette(lit)))

def bare():
    """The casing with room in its middle."""
    return fill(plated(CASING), 3, 3, 12, 12, DARK[1])

def window():
    body = new()
    for y in range(16):
        for x in range(16): body.putpixel((x, y), (255, 170, 110, 26))
    for i in range(16):
        for (x, y, t) in ((i, 0, 4), (0, i, 4), (i, 15, 1), (15, i, 1)): body.putpixel((x, y), DAWN[t] + (240,))
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)): body.putpixel((x, y), DAWN[2] + (240,))
    for (x, y) in ((4, 3), (3, 4), (5, 3), (3, 5), (11, 10), (10, 11), (12, 10), (10, 12)): body.putpixel((x, y), (255, 240, 226, 105))
    return body

def core():
    """A caged heart of light, framed by mirrorsteel."""
    img = noise(0x2A2434, 812, 0.05)
    disc(img, 7.5, 7.5, 5.6, [rgb(0x1E7C80), rgb(0x2BA8A6), rgb(0x4FE0D4), rgb(0x8CF6EC), rgb(0xC4FFF8)])
    disc(img, 7.5, 7.5, 3.2, [rgb(0x9AF8EF), rgb(0xC4FFF8), rgb(0xE8FFFD), WHITE, WHITE])
    mirror = ramp(0xE8D2DC)
    box(img, 0, 0, 15, 1, mirror); box(img, 0, 14, 15, 15, mirror)
    for x in (0, 14): box(img, x, 0, x + 1, 15, mirror)
    # Four claws reach in from the corners.
    for i in range(2, 5):
        for (x, y, t) in ((i, i, 4), (15 - i, i, 3), (i, 15 - i, 3), (15 - i, 15 - i, 1)): img.putpixel((x, y), mirror[t] + (255,))
    return img

def ruined():
    """The same cage, burnt out and torn open."""
    img = noise(0x241E28, 813, 0.12)
    ash = ramp(0x6A5E62)
    disc(img, 7.5, 7.5, 5.6, [rgb(0x0E0B12), rgb(0x16121A), rgb(0x1E1822), rgb(0x2A222C), rgb(0x3A3038)])
    box(img, 0, 0, 15, 1, ash); box(img, 0, 14, 15, 15, ash)
    for x in (0, 14): box(img, x, 0, x + 1, 15, ash)
    fill(img, 9, 0, 11, 1, INK); fill(img, 14, 9, 15, 11, INK); fill(img, 3, 14, 4, 15, INK)
    dots(img, [(2, 2), (3, 3), (13, 2), (2, 13), (12, 12)], ash[3])
    # Embers glow in the cracks.
    dots(img, [(7, 4), (6, 5), (6, 6), (7, 7), (8, 8), (8, 9), (7, 10), (9, 7), (10, 6), (5, 9), (4, 10)], rgb(0xC23C1C))
    dots(img, [(6, 6), (8, 8), (10, 6)], rgb(0xFFA048))
    return img

def coil():
    """Windings between two collars."""
    img = noise(0x2A2434, 814, 0.05)
    wire = ramp(0x9FC2BC)
    for row, y in enumerate(range(3, 13, 2)):
        for x in range(1, 15):
            t = 4 if 4 <= x <= 6 else 3 if x < 10 else 2 if x < 13 else 1
            img.putpixel((x, y), wire[t] + (255,)); img.putpixel((x, y + 1), wire[max(0, t - 2)] + (255,))
    box(img, 0, 0, 15, 2, DAWN); box(img, 0, 13, 15, 15, DAWN)
    for y in range(3, 13):
        img.putpixel((7, y), GLOW[2 + y % 2] + (255,)); img.putpixel((8, y), GLOW[3 + y % 2] + (255,))
    dots(img, [(2, 1), (13, 1), (2, 14), (13, 14)], COPPER[1])
    return img

def coil_end():
    img = noise(0x3A3444, 815, 0.05)
    bevel(img)
    disc(img, 7.5, 7.5, 6.3, DAWN); disc(img, 7.5, 7.5, 5, DARK)
    for i in range(48):
        a = i * math.pi / 24
        img.putpixel((round(7.5 + 3.6 * math.cos(a)), round(7.5 + 3.6 * math.sin(a))), ramp(0x9FC2BC)[3 if a > math.pi else 2] + (255,))
    disc(img, 7.5, 7.5, 2, GLOW)
    return img

def vent():
    """A grating over a dark shaft."""
    img = bare()
    fill(img, 3, 3, 12, 12, INK)
    for y in (4, 6, 8, 10):
        for x in range(3, 13):
            img.putpixel((x, y), DARK[4] + (255,)); img.putpixel((x, y + 1), DARK[2] + (255,))
    for x in (3, 12):
        for y in range(3, 13): img.putpixel((x, y), DAWN[1] + (255,))
    fill(img, 7, 3, 8, 12, DAWN[2])
    return img

LAMPS = {'off': 0x2C3038, 'on': 0x4FE3D0, 'warm': 0xFFD848, 'alarm': 0xFF8A20, 'critical': 0xFF3024}

def front(state):
    """A round gauge above a row of lamps. The hand and the lamps show how hot it is."""
    img = bare()
    lamp, r = rgb(LAMPS[state]), 5.0
    disc(img, 7.5, 7, 5.4, DAWN)
    disc(img, 7.5, 7, 4.5, [INK] * 5)
    # The scale, from teal on the left to red on the right.
    scale = [0x4FE3D0, 0x4FE3D0, 0x4FE3D0, 0xFFD848, 0xFF8A20, 0xFF3024]
    for i in range(25):
        a = math.pi * (1 + i / 24)
        c = rgb(scale[min(5, i * 6 // 25)])
        img.putpixel((round(7.5 + 3.7 * math.cos(a)), round(7.5 + 3.7 * math.sin(a))), (shade(c, 0.35) if state == 'off' else c) + (255,))
    turn = {'off': 0, 'on': 0.28, 'warm': 0.55, 'alarm': 0.75, 'critical': 0.95}[state]
    a = math.pi * (1 + turn)
    for i in range(12):
        d = i * 3.2 / 11
        img.putpixel((round(7.5 + d * math.cos(a)), round(8.5 + d * math.sin(a))), (WHITE if state != 'off' else rgb(0x7A7480)) + (255,))
    fill(img, 5, 9, 10, 10, shade(lamp, 0.6) if state != 'off' else lamp)
    if state != 'off': fill(img, 6, 9, 9, 9, mix(lamp, WHITE, 0.45))
    count = {'off': 0, 'on': 1, 'warm': 2, 'alarm': 3, 'critical': 4}[state]
    for i, x in enumerate((3, 6, 9, 12)): dots(img, [(x, 13)], lamp if i < count else rgb(0x2C2430))
    return img

# ---- Items ----

def quench_charge():
    """A canister of cold with a red band and a pull ring."""
    img = new()
    ice = ramp(0x9CDCF4)
    for y in range(4, 15):
        for x in range(4, 12):
            if (y in (4, 14)) and x in (4, 11): continue
            t = 4 if x == 5 else 3 if x < 8 else 2 if x < 10 else 1
            img.putpixel((x, y), ice[t] + (255,))
    for y in (6, 7, 8):
        for x in range(4, 12): img.putpixel((x, y), ramp(0xC83A2E)[4 if x == 5 else 3 if x < 8 else 2 if x < 10 else 1] + (255,))
    # A snowflake.
    dots(img, [(7, 10), (7, 11), (7, 12), (6, 11), (8, 11), (6, 10), (8, 12), (8, 10), (6, 12)], WHITE)
    img.putpixel((7, 11), ice[1] + (255,))
    for x in range(6, 10): img.putpixel((x, 3), DARK[3 if x < 8 else 1] + (255,)); img.putpixel((x, 2), DARK[4 if x < 8 else 2] + (255,))
    dots(img, [(10, 2), (11, 1), (12, 1), (13, 2), (13, 3), (12, 4), (11, 3)], COPPER[3])
    return outline(img)

def core_repair():
    """A new cage, still open, around a small spark."""
    img = new()
    box(img, 2, 2, 13, 4, DAWN); box(img, 2, 11, 13, 13, DAWN)
    box(img, 2, 2, 4, 13, DAWN); box(img, 11, 2, 13, 13, DAWN)
    fill(img, 5, 5, 10, 10, INK)
    disc(img, 7.5, 7.5, 2.6, GLOW)
    dots(img, [(7, 7)], WHITE)
    dots(img, [(3, 3), (12, 3), (3, 12), (12, 12)], COPPER[0])
    # Not yet welded.
    fill(img, 9, 2, 9, 4, (0, 0, 0)); fill(img, 6, 11, 6, 13, (0, 0, 0))
    for (x, y) in [(9, y) for y in (2, 3, 4)] + [(6, y) for y in (11, 12, 13)]: img.putpixel((x, y), (0, 0, 0, 0))
    return outline(img)

# ---- Pictures of the screen ----

LINE = (30, 34, 44)

def switch(name):
    if name == 'auto':
        # A shield with a tick.
        return draw([
            '................',
            '...kkkkkkkkkk...',
            '..kggggggggggk..',
            '..kgggggggggGk..',
            '..kggggggggwGk..',
            '..kgggggggwwGk..',
            '..kgwggggwwgGk..',
            '..kgwwggwwggGk..',
            '..kggwwwwgggGk..',
            '...kggwwgggGk...',
            '...kgggggggGk...',
            '....kgggggGk....',
            '.....kgggGk.....',
            '......kGGk......',
            '.......kk.......',
            '................'], {'k': LINE, 'g': rgb(0x3FB49C), 'G': rgb(0x2A8272), 'w': WHITE})
    if name == 'throttle':
        # A full cell with a bar across it.
        return draw([
            '................',
            '......kkkk......',
            '....kkkkkkkk....',
            '....kttttttk....',
            '....kttttttk....',
            '....kttttttk....',
            '....kttttttk....',
            '..rrrrrrrrrrrr..',
            '..rwwwwwwwwwwr..',
            '..rrrrrrrrrrrr..',
            '....kttttttk....',
            '....kttttttk....',
            '....kttttttk....',
            '....kttttttk....',
            '....kkkkkkkk....',
            '................'], {'k': LINE, 't': rgb(0x4FE3D0), 'r': rgb(0xB02A1E), 'w': WHITE})
    # Two atoms and an arrow up.
    img = new()
    for (cx, cy) in ((4.5, 5), (4.5, 11)):
        disc(img, cx, cy, 3.4, [LINE] * 5); disc(img, cx, cy, 2.4, ramp(0x6FA8F0))
    dots(img, [(4, 8), (5, 8)], LINE)
    return paste(img, draw([
        '................',
        '................',
        '...........k....',
        '..........kok...',
        '.........kooOk..',
        '........koooOOk.',
        '.......kkkooOkkk',
        '.........kooOk..',
        '.........kooOk..',
        '.........kooOk..',
        '.........kooOk..',
        '.........kooOk..',
        '.........kooOk..',
        '.........kkkkk..',
        '................',
        '................'], {'k': LINE, 'o': rgb(0xF0A038), 'O': rgb(0xB86C1C)}))

SWITCHES = ['auto', 'throttle', 'boost']

def generate():
    save(plated(CASING), 'block/reactor_casing')
    save(plated(PORT), 'block/reactor_port')
    save(plated(PORT, True), 'block/reactor_port_on')
    save(window(), 'block/reactor_window')
    save(core(), 'block/reactor_core')
    save(ruined(), 'block/ruined_core')
    save(coil(), 'block/reactor_coil')
    save(coil_end(), 'block/reactor_coil_end')
    save(vent(), 'block/reactor_vent')
    for state in LAMPS: save(front(state), 'block/aether_reactor_front' + ('' if state == 'off' else '_' + state))
    save(quench_charge(), 'item/quench_charge')
    save(core_repair(), 'item/reactor_core_repair')
    for name in SWITCHES: save(switch(name), 'gui/reactor/' + name)
