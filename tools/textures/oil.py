"""Oil: the Ley Sounder, tar sand, the pumpjack and the refinery with its trays."""
import math
from texlib import *
from structures import plated, CASING

STEEL, BRASS, EMBER = ramp(0x8E9AA6), ramp(0xD9A441), ramp(0xD2502A)
DARK = ramp(0x4B545E)
INK = rgb(0x14171D)

def box(img, x0, y0, x1, y1, r):
    """A filled plate with a lit upper left and a dark lower right edge. Corners are inclusive; r is a ramp."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            c = r[4] if x == x0 or y == y0 else r[1] if x == x1 or y == y1 else r[3]
            if (x, y) in ((x1, y0), (x0, y1)): c = r[3]
            img.putpixel((x, y), c + (255,))
    return img

def fill(img, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1): img.putpixel((x, y), tuple(c) + (255,))
    return img

def dots(img, points, c):
    for p in points: img.putpixel(p, tuple(c) + (255,))
    return img

def disc(img, cx, cy, radius, r):
    """A dome lit from the upper left."""
    for y in range(img.height):
        for x in range(img.width):
            dx, dy = x - cx, y - cy
            if dx * dx + dy * dy <= radius * radius:
                t = (dx + dy) / (radius * 2)
                img.putpixel((x, y), r[4 if t < -0.45 else 3 if t < 0.1 else 2 if t < 0.45 else 1] + (255,))
    return img

# ---- Tar sand ----

def tar_sand():
    img = noise(0x4A3D30, 71, 0.16)
    r = random.Random(72)
    # Grains that the tar has not covered.
    for _ in range(26): img.putpixel((r.randrange(16), r.randrange(16)), shade(rgb(0xB79A63), r.uniform(0.75, 1.1)) + (255,))
    for cx, cy, w, h in ((4, 4, 3.4, 2.2), (12, 9, 3.2, 2.6), (5, 13, 3, 1.8)):
        for y in range(16):
            for x in range(16):
                dx, dy = (x - cx + 8) % 16 - 8, (y - cy + 8) % 16 - 8
                d = (dx / w) ** 2 + (dy / h) ** 2
                if d <= 1: img.putpixel((x, y), ((0x17, 0x12, 0x14) if d < 0.65 else (0x25, 0x1D, 0x1B)) + (255,))
    # A wet gleam on each pool.
    dots(img, [(3, 3), (4, 3), (11, 8), (12, 8), (4, 12)], rgb(0x5B5570))
    dots(img, [(2, 4), (10, 9)], rgb(0x3B3547))
    return img

# ---- Items ----

def well_pipe():
    img = new()
    # Runs from the lower left to the upper right, with a wider joint at each end.
    for i in range(-1, 14):
        x, y = 1 + i, 14 - i
        for k, tone in ((-2, 4), (-1, 3), (0, 3), (1, 2), (2, 1)):
            px, py = x + (k + 2) // 2, y + (k + 3) // 2 - 1
            if 0 <= px < 16 and 0 <= py < 16: img.putpixel((px, py), STEEL[tone] + (255,))
    for a, b in ((1, 11), (10, 2)):
        for i in range(3):
            for k in range(-2, 4):
                px, py = a + i + (k + 2) // 2, b - i + (k + 3) // 2 + 0
                if 0 <= px < 16 and 0 <= py < 16: img.putpixel((px, py), BRASS[max(0, 4 - (k + 2) * 4 // 5)] + (255,))
    return outline(img)

def outline(img, c=(0x1A, 0x1C, 0x24)):
    out = img.copy()
    for y in range(img.height):
        for x in range(img.width):
            if img.getpixel((x, y))[3]: continue
            if any(0 <= x + i < img.width and 0 <= y + j < img.height and img.getpixel((x + i, y + j))[3] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.putpixel((x, y), c + (255,))
    return out

SOUNDER = [
    '......bccb......',
    '.....bdeedb.....',
    '.....c.TT.c.....',
    '.....c.TU.c.....',
    '.....bcttcb.....',
    '......abba......',
    '...bcccccccb....',
    '..bdddddddddb...',
    '..cdkkkkkkkdb...',
    '..cdkgkkGkkda...',
    '..cdkgGkGgkda...',
    '..cdGkGGkGGda...',
    '..cdkkkkkkkda...',
    '..bcccccccccb...',
    '...abbbbbbba....',
    '................']

def ley_sounder():
    p = dict(zip('abcde', BRASS))
    p.update({'k': INK, 'g': rgb(0x1FA79B), 'G': rgb(0x4FE3D0), 't': rgb(0x1D6E78), 'T': rgb(0x3FA7B8), 'U': rgb(0xA6EEF5)})
    return outline(draw(SOUNDER, p))

# ---- Controllers ----

def pumpjack_front(lit):
    img = plated(CASING)
    # A flange with bolts around a gauge.
    disc(img, 7.5, 7.5, 5.6, DARK)
    disc(img, 7.5, 7.5, 4.4, BRASS)
    fill(img, 5, 5, 10, 10, INK)
    dots(img, [(5, 5), (10, 5), (5, 10), (10, 10)], BRASS[1])
    face = 0xF2E3B8 if lit else 0x6A6558
    fill(img, 6, 5, 9, 9, rgb(face)); fill(img, 5, 6, 10, 9, rgb(face))
    dots(img, [(6, 6), (9, 6), (5, 8), (10, 8)], shade(rgb(face), 0.6))
    needle = [(8, 9), (8, 8), (9, 7), (10, 6)] if lit else [(8, 9), (7, 9), (6, 8), (5, 8)]
    dots(img, needle, rgb(0xC8321E))
    dots(img, [(7, 1), (8, 1), (7, 14), (8, 14), (1, 7), (1, 8), (14, 7), (14, 8)], BRASS[3])
    light = rgb(0xFF9A2E) if lit else rgb(0x4A3426)
    dots(img, [(12, 2), (13, 2), (12, 3), (13, 3)], light)
    if lit: dots(img, [(12, 2)], rgb(0xFFE58A))
    return img

def pumpjack_top():
    img = plated(CASING)
    disc(img, 7.5, 7.5, 5.5, DARK)
    disc(img, 7.5, 7.5, 3.6, STEEL)
    disc(img, 7.5, 7.5, 1.6, [INK] * 5)
    dots(img, [(7, 3), (8, 12), (3, 8), (12, 7), (4, 4), (11, 11), (4, 11), (11, 4)], BRASS[4])
    return img

def refinery_front(lit):
    img = plated(CASING)
    # The firebox below, a sight glass above it on the left and a dial on the right.
    box(img, 2, 8, 13, 14, DARK)
    fire = [0xFFE58A, 0xFFB23E, 0xF07A22, 0xB8411A] if lit else [0x2A2422, 0x241F20, 0x1E1A1D, 0x191619]
    for y in range(10, 14):
        for x in range(4, 12):
            up = (x * 7 + y * 3) % 5 == 0
            img.putpixel((x, y), rgb(fire[max(0, min(3, 13 - y + (1 if up else 0)))]) + (255,))
    for x in (4, 7, 11): fill(img, x, 10, x, 13, DARK[1])
    dots(img, [(3, 9), (12, 9)], BRASS[4])
    fill(img, 3, 2, 6, 6, INK); box(img, 2, 1, 7, 1, BRASS); box(img, 2, 7, 7, 7, BRASS)
    fill(img, 2, 2, 2, 6, BRASS[3]); fill(img, 7, 2, 7, 6, BRASS[1])
    for y, c in ((2, 0xD8E27A), (3, 0xE8C04A), (4, 0xC98A2C), (5, 0x6E4426), (6, 0x2A1C18)):
        fill(img, 3, y, 6, y, rgb(c) if lit else shade(rgb(c), 0.45))
    dots(img, [(3, 2), (3, 3), (3, 4)], rgb(0xF4F2D8) if lit else rgb(0x5A5A50))
    disc(img, 11, 4, 2.9, BRASS); disc(img, 11, 4, 1.8, [rgb(0xF2E3B8) if lit else rgb(0x6A6558)] * 5)
    dots(img, [(11, 4), (12, 3)] if lit else [(11, 4), (10, 5)], rgb(0xC8321E))
    return img

# ---- The tower ----

def ember_coil():
    img = noise(0x2A2326, 91, 0.12)
    for row, y in enumerate((2, 6, 10, 14)):
        for x in range(16):
            wave = round(math.sin((x + row * 4) * math.pi / 4) * 1.0)
            for k, c in ((-1, 0xFFD070), (0, 0xFF8A2E), (1, 0xC23F1A)):
                yy = y + wave + k
                if 0 <= yy < 16: img.putpixel((x, yy), rgb(c) + (255,))
    frame = ramp(0xA8472C)
    for i in range(16):
        for x, y, t in ((i, 0, 4), (0, i, 4), (i, 15, 1), (15, i, 1)): img.putpixel((x, y), frame[t] + (255,))
    for x, y in ((0, 0), (15, 0), (0, 15), (15, 15), (0, 7), (0, 8), (15, 7), (15, 8), (7, 0), (8, 0), (7, 15), (8, 15)): img.putpixel((x, y), BRASS[3] + (255,))
    return img

def tray_side():
    """Rows 7 to 11 are the rim of the tray, columns 5 to 10 the pipe through its middle."""
    img = new()
    for y in range(16):
        for x, t in zip(range(5, 11), (2, 4, 4, 3, 2, 1)): img.putpixel((x, y), STEEL[t] + (255,))
    for y, t in zip(range(7, 12), (4, 3, 2, 2, 1)):
        for x in range(16): img.putpixel((x, y), BRASS[t] + (255,))
    for x in range(1, 16, 3): img.putpixel((x, 9), BRASS[0] + (255,))
    return img

def tray_top(kind):
    img = noise(0x8E9AA6, 95, 0.05)
    for i in range(16):
        for x, y, t in ((i, 0, 4), (0, i, 4), (i, 15, 1), (15, i, 1)): img.putpixel((x, y), BRASS[t] + (255,))
    colors = {'fraction': (0xD9A441, 0x5E4416), 'washing': (0x6FC8E8, 0x1C5A78), 'cracking': (0xC67AE8, 0x4E2068)}[kind]
    light, dark = rgb(colors[0]), rgb(colors[1])
    if kind == 'fraction':
        # Bubble caps.
        for x in (2, 5, 9, 12):
            for y in (2, 5, 9, 12): fill(img, x, y, x + 1, y + 1, dark); img.putpixel((x, y), light + (255,))
    elif kind == 'washing':
        # Water lying between baffles.
        for y in range(2, 14):
            for x in range(2, 14):
                c = mix(dark, light, 0.55 + 0.25 * math.sin(x * 1.1 + y * 0.7))
                img.putpixel((x, y), tuple(c) + (255,))
        for n, x in enumerate((4, 11)): fill(img, x, 2 if n else 4, x, 11 if n else 13, STEEL[4])
    else:
        # A honeycomb of catalyst.
        for y in range(2, 14):
            for x in range(2, 14):
                cell = (x + (y // 3 % 2) * 2) % 4 == 0 or y % 3 == 1
                img.putpixel((x, y), (light if cell else dark) + (255,))
    disc(img, 7.5, 7.5, 3.1, STEEL)
    fill(img, 7, 7, 8, 8, INK)
    return img

def flare_side():
    img = new()
    box(img, 3, 13, 12, 15, DARK)
    for y in range(4, 13):
        for x, t in zip(range(5, 11), (2, 4, 3, 3, 2, 1)): img.putpixel((x, y), STEEL[t] + (255,))
    fill(img, 5, 8, 10, 8, BRASS[3]); fill(img, 5, 9, 10, 9, BRASS[1])
    box(img, 4, 0, 11, 3, DARK)
    for x in (5, 7, 9): img.putpixel((x, 1), INK + (255,)); img.putpixel((x, 2), EMBER[2] + (255,))
    return img

def flare_top():
    img = new()
    box(img, 3, 3, 12, 12, DARK)
    box(img, 4, 4, 11, 11, STEEL)
    fill(img, 6, 6, 9, 9, INK)
    dots(img, [(7, 7), (8, 8)], EMBER[3])
    return img

# ---- The moving parts ----

def beam():
    """For the renderer: the beam in 48 x 16 at the top, and below it head, dark iron, rod and counterweight in 16 x 16 each."""
    img = new(64, 64)
    paint = ramp(0xC97B2A)
    body = noise(paint[3], 97, 0.05, 48, 16)
    img.paste(body, (0, 0))
    for x in range(48):
        for y, t in ((0, 4), (3, 1), (4, 4), (15, 1)): img.putpixel((x, y), paint[t] + (255,))
        if x % 6 == 2: img.putpixel((x, 1), BRASS[4] + (255,)); img.putpixel((x, 2), paint[1] + (255,))
    img.paste(bevel(noise(paint[2], 98, 0.05)), (0, 16))
    for y in range(2, 14, 3): fill(img, 1, 16 + y, 14, 16 + y, paint[1])
    img.paste(bevel(noise(DARK[3], 99, 0.07)), (16, 16))
    rod = new()
    for y in range(16):
        for x in range(16): rod.putpixel((x, y), STEEL[(4, 3, 3, 2, 3)[(x + y // 5) % 5]] + (255,))
    img.paste(rod, (32, 16))
    weight = bevel(noise(0x5A2A22, 100, 0.08))
    for i in range(16): fill(weight, i, 7, i, 8, BRASS[3 if i % 4 < 2 else 1])
    img.paste(weight, (48, 16))
    return img

def generate():
    save(tar_sand(), 'block/tar_sand')
    save(well_pipe(), 'item/well_pipe')
    save(ley_sounder(), 'item/ley_sounder')
    for lit in (False, True):
        suffix = '_front_on' if lit else '_front'
        save(pumpjack_front(lit), 'block/pumpjack' + suffix)
        save(refinery_front(lit), 'block/refinery' + suffix)
    save(pumpjack_top(), 'block/pumpjack_top')
    save(ember_coil(), 'block/ember_coil')
    save(tray_side(), 'block/tray_side')
    for kind in ('fraction', 'washing', 'cracking'): save(tray_top(kind), 'block/' + kind + '_tray')
    save(flare_side(), 'block/flare_stack_side')
    save(flare_top(), 'block/flare_stack')
    save(beam(), 'block/pumpjack_beam')
