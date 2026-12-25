"""Fluids, buckets, pipes, tank, pump and drain."""
import math, random
from texlib import *

BRASS, STEEL, TEAL = 0xC9974A, 0x444C5C, 0x4FE3D0
BRONZE, TIN, LEAD = 0xB5763A, 0xAFC0CA, 0x666C88

# ---- Fluids: greyscale, tinted in game. Every wave repeats across the tile and over the loop, so nothing shows a seam. ----

def waves(seed, count, top):
    r = random.Random(seed); out = []
    while len(out) < count:
        kx, ky = r.randint(-top, top), r.randint(-top, top)
        if kx or ky: out.append((kx, ky, r.choice((-1, 1)), r.uniform(0, math.tau), 1 / math.hypot(kx, ky)))
    return out

def field(ws, x, y, t, size, flow=0):
    total = sum(w[4] for w in ws)
    return sum(a * math.sin(math.tau * ((kx * x + ky * (y - flow * t * size)) / size + s * t * (0 if flow else 1)) + p)
               for kx, ky, s, p, a in ws) / total

def grey(levels, v):
    """v runs from -1 to 1. A few flat tones read better at this size than a smooth gradient."""
    g = levels[max(0, min(len(levels) - 1, int((v * 1.5 + 1) / 2 * len(levels))))]
    return (g, g, g, 255)

def slurry(size, frames, flow):
    ws, r = waves(11, 5, 2), random.Random(5)
    grit = [(r.randrange(size), r.randrange(size), r.choice((-34, -24, 20))) for _ in range(size * size // 14)]
    out = []
    for f in range(frames):
        img, t = new(size, size), f / frames
        for y in range(size):
            for x in range(size): img.putpixel((x, y), grey((150, 166, 182, 198, 214), field(ws, x, y, t, size, flow)))
        for x, y, d in grit:
            y = (y + int(flow * t * size)) % size
            g = max(0, min(255, img.getpixel((x, y))[0] + d)); img.putpixel((x, y), (g, g, g, 255))
        out.append(img)
    return out

def molten(size, frames, flow):
    """Bright cracks between cooler plates."""
    ws, out = waves(23, 6, 2), []
    for f in range(frames):
        img, t = new(size, size), f / frames
        for y in range(size):
            for x in range(size):
                img.putpixel((x, y), grey((172, 188, 206, 230, 255), 0.75 - 2.6 * abs(field(ws, x, y, t, size, flow))))
        out.append(img)
    return out

def aether(size, frames, flow):
    """Soft drifting wisps with twinkling motes."""
    ws, r = waves(37, 5, 2), random.Random(8)
    motes = [(r.randrange(size), r.randrange(size), r.random()) for _ in range(size * size // 40)]
    out = []
    for f in range(frames):
        img, t = new(size, size), f / frames
        for y in range(size):
            for x in range(size):
                v = field(ws, x, y, t, size, flow)
                img.putpixel((x, y), grey((142, 162, 184, 206, 232), v + 0.35 * math.sin(6 * v)))
        for x, y, p in motes:
            y = (y + int(flow * t * size)) % size
            if math.sin(math.tau * (t + p)) > 0.35: img.putpixel((x, y), (255, 255, 255, 255))
        out.append(img)
    return out

def liquid(size, frames, flow):
    """Clear and smooth, with thin bright lines where the light gathers."""
    ws, out = waves(41, 5, 2), []
    for f in range(frames):
        img, t = new(size, size), f / frames
        for y in range(size):
            for x in range(size):
                v = field(ws, x, y, t, size, flow)
                img.putpixel((x, y), (250, 250, 250, 255) if abs(v - 0.12) < 0.035 else grey((168, 184, 200, 214), v))
        out.append(img)
    return out

def gas(size, frames, flow):
    """Pale billows that fade into one another."""
    ws, out = waves(53, 4, 1), []
    for f in range(frames):
        img, t = new(size, size), f / frames
        for y in range(size):
            for x in range(size):
                img.putpixel((x, y), grey((186, 196, 206, 216, 226, 236, 246), field(ws, x, y, t, size, flow)))
        out.append(img)
    return out

def oil(size, frames, flow):
    """Thick and dark, with a broad sheen."""
    ws, out = waves(67, 5, 2), []
    for f in range(frames):
        img, t = new(size, size), f / frames
        for y in range(size):
            for x in range(size):
                v = field(ws, x, y, t, size, flow)
                img.putpixel((x, y), (244, 244, 244, 255) if 0.24 < v < 0.3 else grey((150, 160, 172, 190, 218), v))
        out.append(img)
    return out

# ---- Bucket ----

BUCKET = [
    "................",
    "....33444433....",
    "..344ffffff443..",
    ".34ffffffffff32.",
    ".334ffffffff322.",
    ".2.3444433222.2.",
    ".2.3443111122.2.",
    "..2344b1ff1b22..",
    "...344b1ff1b2...",
    "...344b1ff1b2...",
    "...344b1ff1b2...",
    "....34b1ff1b....",
    "....34bbbbb2....",
    "....23332221....",
    ".....222111.....",
    "................"]

def bucket():
    pal = ramp_palette(0xA9B0BC)
    pal['b'] = ramp(BRASS)[3]
    save(draw([row.replace('f', '.') for row in BUCKET], pal), 'item/fluid_bucket')
    # Only the shape of this one matters: the model fills it with the fluid's own texture.
    save(draw([''.join('f' if c == 'f' else '.' for c in row) for row in BUCKET], {'f': (255, 255, 255)}), 'item/fluid_bucket_fluid')

# ---- Pipes. Core face at (0,0) 6x6, arm at (6,0) 4x5 with its outer end on top, the same arm sideways at (0,6), end cap at (10,0) 4x4. ----

def pipe(name, core, arm, cap, palette, base):
    img = noise(base, name, 0.06)
    def put(px, py, ch):
        c = (0, 0, 0, 0) if ch == ' ' else tuple(palette[ch])
        img.putpixel((px, py), c if len(c) == 4 else c + (255,))
    for y, row in enumerate(core):
        for x, ch in enumerate(row): put(x, y, ch)
    for y, row in enumerate(arm):
        for x, ch in enumerate(row): put(6 + x, y, ch); put(4 - y, 6 + x, ch)
    for y, row in enumerate(cap):
        for x, ch in enumerate(row): put(10 + x, y, ch)
    save(img, 'block/' + name)

# The tiers have the same shape. Their metal takes on the colour of what they are made of.
TIERS = (('', None), ('improved_', 0x4FE3D0), ('advanced_', 0x6B45A8))

def tiered(name, core, arm, cap, palette, base):
    """palette(metal) gives the colours for a metal."""
    for prefix, tint in TIERS:
        metal = rgb(base) if tint is None else mix(rgb(base), rgb(tint), 0.7)
        pipe(prefix + name, core, arm, cap, palette(metal), metal)

def pipes():
    b, s, t = ramp(BRASS), ramp(STEEL), ramp(TEAL)
    # Cage around a glowing core
    tiered('aether_conduit', ["432332", "3    1", "2 11 1", "2 11 1", "3    1", "211110"],
         ["4332", "3  1", "3  1", "3  1", "2  1"], ["4332", "3gg1", "3gg1", "2110"],
         lambda m: {**ramp_palette(m), 'g': t[3]}, BRASS)
    glow = []
    for f in range(8):
        img = new()
        for y in range(16):
            for x in range(16):
                v = 0.5 + 0.5 * math.sin(math.tau * ((x + y) / 16 - f / 8))
                img.putpixel((x, y), mix(t[2], t[4], round(v * 3) / 3) + (255,))
        glow.append(img)
    save_animation(glow, 'block/aether_conduit_glow', 3)
    # Pale metal with dark slots
    tiered('item_pipe', ["443332", "4dddd2", "3dbbd2", "3dbbd1", "3dddd1", "221110"],
         ["bBBn", "4dd2", "3332", "4dd2", "3332"], ["4332", "3dd1", "3dd1", "2110"],
         lambda m: {**ramp_palette(m), 'd': shade(rgb(STEEL), 0.45), 'b': b[3], 'B': b[4], 'n': b[1]}, TIN)
    # A riveted flange and a blue sight glass
    glass, shine = (62, 120, 168), (158, 214, 236)
    tiered('fluid_pipe', ["4r33r2", "rwwww1", "3wgGw1", "3wggw1", "rwwwwr", "2r11r0"],
         ["r44r", "2110", "4332", "4Gg2", "4gg2"], ["4332", "3ww1", "3ww1", "2110"],
         lambda m: {**ramp_palette(m), 'r': s[2], 'w': ramp(m)[0], 'g': glass, 'G': shine}, BRONZE)
    # A glass tube full of teal light, held by thin rings
    tiered('liquid_aether_conduit', ["433332", "3gGGg1", "3GWGg1", "3GGgg1", "3ggdd1", "221110"],
         ["4332", "GWgd", "GWgd", "3221", "GWgd"], ["4332", "3gg1", "3gg1", "2110"],
         lambda m: {**ramp_palette(m), 'd': t[1], 'g': t[2], 'G': t[3], 'W': t[4]}, LEAD)
    r = ramp(0xD8281E)
    pipe('redstone_conduit', ["433332", "3dddd1", "3drRd1", "3drrd1", "3dddd1", "221110"],
         ["4332", "drrd", "dRrd", "drrd", "dRrd"], ["4332", "3rr1", "3rr1", "2110"],
         {**ramp_palette(0x5A5560), 'd': (38, 30, 36), 'r': r[2], 'R': r[4]}, 0x5A5560)
    # Greyscale: the game tints it with the colour of the side's mode.
    save(bevel(noise(0xD0D0D0, 41, 0.04, 5, 5)).crop((0, 0, 16, 16)), 'block/conduit_connector')

def facade():
    """A sheet folded like a cover, with a corner peeled back to show a conduit."""
    save(draw([
        "................",
        ".44444444444443.",
        ".43333333333332.",
        ".43222222222332.",
        ".43233333332332.",
        ".43233333332332.",
        ".43233333332332.",
        ".43233333332332.",
        ".43233333332332.",
        ".43233333332221.",
        ".43222222221bBb.",
        ".4333333331bBTB.",
        ".433333331bBTtb.",
        ".32222221BTtTB..",
        ".........bBbb...",
        "................"], {**ramp_palette(0xB9AE98), 'b': ramp(BRASS)[1], 'B': ramp(BRASS)[3], 't': ramp(TEAL)[3], 'T': ramp(TEAL)[4]}), 'item/conduit_facade')

# ---- Blocks ----

def rect(img, x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1): img.putpixel((x, y), tuple(c) + (255,))

def panel(img, x0, y0, x1, y1, color, seed):
    """A bevelled plate set into the block."""
    img.paste(bevel(noise(color, seed, 0.05, x1 - x0, y1 - y0)), (x0, y0))

def rivets(img, points, color=BRASS):
    r = ramp(color)
    for x, y in points: img.putpixel((x, y), r[4] + (255,)); img.putpixel((x + 1, y), r[2] + (255,)); img.putpixel((x, y + 1), r[2] + (255,)); img.putpixel((x + 1, y + 1), r[0] + (255,))

CORNERS = ((1, 1), (13, 1), (1, 13), (13, 13))

def tank():
    img = new()
    panel(img, 0, 0, 16, 2, STEEL, 1); panel(img, 0, 14, 16, 16, STEEL, 2)
    panel(img, 0, 2, 2, 14, BRASS, 3); panel(img, 14, 2, 16, 14, BRASS, 4)
    b, glass = ramp(BRASS), (196, 236, 240, 255)
    for x in (0, 1, 14, 15):
        for y in (0, 1, 14, 15): img.putpixel((x, y), b[4 if (x + y) % 2 == 0 and y < 8 else 2] + (255,))
    # Highlights only, so the contents stay visible through the glass
    for x, y in ((4, 4), (3, 5), (5, 3), (6, 3), (3, 6), (12, 11), (11, 12), (12, 10)): img.putpixel((x, y), glass)
    for y in (5, 8, 11): img.putpixel((13, y), b[2] + (255,)); img.putpixel((12, y), b[2] + (255,)) if y == 8 else None
    save(img, 'block/portable_tank_side')
    top = bevel(noise(STEEL, 6, 0.05)); panel(top, 4, 4, 12, 12, BRASS, 7)
    rect(top, 6, 6, 10, 10, ramp(STEEL)[0]); rect(top, 7, 7, 9, 9, ramp(STEEL)[1]); rivets(top, CORNERS)
    save(top, 'block/portable_tank_top')

def pump():
    s, b, t = ramp(STEEL), ramp(BRASS), ramp(TEAL)
    img = bevel(noise(STEEL, 21, 0.05))
    panel(img, 1, 11, 15, 15, BRONZE, 22)
    rect(img, 4, 2, 12, 11, s[0])                     # cylinder recess
    panel(img, 5, 5, 11, 9, BRASS, 23)                # piston head
    rect(img, 7, 2, 9, 5, s[4]); rect(img, 8, 2, 9, 5, s[2])
    rect(img, 5, 9, 11, 11, t[2]); rect(img, 5, 9, 11, 10, t[4])
    for x in (3, 6, 9, 12): img.putpixel((x, 13), b[4] + (255,)); img.putpixel((x, 12), ramp(BRONZE)[1] + (255,))
    rivets(img, ((1, 2), (13, 2), (1, 8), (13, 8)))
    save(img, 'block/pump_side')
    top = bevel(noise(STEEL, 24, 0.05)); panel(top, 3, 3, 13, 13, BRASS, 25)
    rect(top, 5, 5, 11, 11, s[0]); rect(top, 6, 6, 10, 10, t[1]); rect(top, 6, 6, 9, 7, t[3]); rect(top, 6, 6, 7, 9, t[3])
    rivets(top, CORNERS); save(top, 'block/pump_top')
    bottom = bevel(noise(BRONZE, 26, 0.05)); rect(bottom, 3, 3, 13, 13, s[0])
    for i in range(4, 13, 3): rect(bottom, i, 3, i + 1, 13, s[3]); rect(bottom, 3, i, 13, i + 1, s[2])
    rivets(bottom, CORNERS); save(bottom, 'block/pump_bottom')

def drain():
    l, s, t = ramp(LEAD), ramp(STEEL), ramp(TEAL)
    side = bevel(noise(LEAD, 31, 0.05))
    panel(side, 1, 1, 15, 4, BRASS, 32)
    for x in (3, 7, 11): rect(side, x, 6, x + 2, 13, l[0]); rect(side, x, 6, x + 1, 13, l[1]); rect(side, x, 12, x + 2, 13, l[4])
    save(side, 'block/fluid_drain_side')
    top = bevel(noise(LEAD, 33, 0.05)); panel(top, 2, 2, 14, 14, BRASS, 34); rect(top, 3, 3, 13, 13, (14, 16, 24))
    rect(top, 6, 6, 10, 10, t[0])
    for y in (4, 7, 10): rect(top, 3, y, 13, y + 1, s[4]); rect(top, 3, y + 1, 13, y + 2, s[2])
    rivets(top, ((0, 0), (14, 0), (0, 14), (14, 14))); save(top, 'block/fluid_drain_top')
    bottom = bevel(noise(LEAD, 35, 0.05)); panel(bottom, 4, 4, 12, 12, STEEL, 36); rivets(bottom, CORNERS)
    save(bottom, 'block/fluid_drain_bottom')

def generate():
    for name, make in (('slurry', slurry), ('molten', molten), ('aether', aether), ('liquid', liquid), ('gas', gas), ('oil', oil)):
        save_animation(make(16, 16, 0), 'block/fluid/' + name, 4)
        save_animation(make(32, 16, 1), 'block/fluid/' + name + '_flow', 3)
    bucket(); pipes(); facade(); tank(); pump(); drain()
