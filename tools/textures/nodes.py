"""Aether node glows, lens and jar. Renderer layers are white or pale so the game can tint them by essence."""
import math, random
from texlib import new, draw, save, rgb, shade, mix, ramp

SIZE = 32
C = (SIZE - 1) / 2.0
BAYER = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]

def stepped(value, x, y, steps=10):
    """Rounds a 0-1 brightness to a few levels with a dithered edge, so glows stay pixel art."""
    v = max(0.0, min(1.0, value)) * steps
    whole = int(v)
    return min(1.0, (whole + (1 if v - whole > (BAYER[y % 4][x % 4] + 0.5) / 16 else 0)) / float(steps))

def field(fn, size=SIZE, steps=10):
    """fn(distance 0-1, angle, x, y) gives (rgb, alpha 0-1)."""
    img = new(size, size); c = (size - 1) / 2.0
    for y in range(size):
        for x in range(size):
            dx, dy = x - c, y - c
            color, a = fn(math.hypot(dx, dy) / c, math.atan2(dy, dx), x, y)
            a = stepped(a, x, y, steps)
            if a > 0: img.putpixel((x, y), tuple(color) + (int(a * 255),))
    return img

WHITE = (255, 255, 255)

def glow(): return field(lambda d, a, x, y: (WHITE, max(0, 1 - d) ** 1.8))

def core():
    def f(d, a, x, y):
        if d < 0.3: return WHITE, 1
        if d < 0.55: return (232, 246, 250), 1
        if d < 0.75: return (186, 214, 226), 0.9
        return (150, 184, 204), max(0, (1 - d) / 0.25) * 0.7
    return field(f)

def rays():
    def f(d, a, x, y):
        long_ray = max(0, math.cos(a * 4)) ** 7
        short_ray = max(0, math.cos(a * 4 + math.pi)) ** 9 * (1 if d < 0.62 else 0)
        return WHITE, max(long_ray, short_ray * 0.8) * max(0, 1 - d) ** 0.7 + max(0, 0.35 - d)
    return field(f)

def ring():
    def f(d, a, x, y):
        # Four broken arcs make its turning visible.
        gap = 0.25 + 0.75 * (0.5 + 0.5 * math.cos(a * 4)) ** 0.6
        return WHITE, max(0, 1 - abs(d - 0.8) / 0.13) * gap
    return field(f)

def sparks():
    r = random.Random(11); img = new(SIZE, SIZE)
    for i in range(6):
        angle = i * math.pi / 3 + r.uniform(-0.25, 0.25); d = 3.0
        x, y = C + math.cos(angle) * d, C + math.sin(angle) * d
        while d < 15:
            bend = angle + r.choice((-0.9, 0.9)); run = r.randint(2, 4)
            for _ in range(run):
                x += math.cos(bend); y += math.sin(bend); d = math.hypot(x - C, y - C)
                px, py = int(round(x)), int(round(y))
                if not (1 <= px < SIZE - 1 and 1 <= py < SIZE - 1): d = 99; break
                for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if img.getpixel((px + ox, py + oy))[3] == 0: img.putpixel((px + ox, py + oy), WHITE + (55,))
                img.putpixel((px, py), WHITE + (int(255 * max(0.35, 1 - d / 22)),))
    return img

def blight():
    """Dark, curling tendrils."""
    img = new(SIZE, SIZE); dark, mid = (30, 10, 42), (78, 28, 104)
    for i in range(7):
        a = i * 2 * math.pi / 7
        for s in range(60):
            t = s / 59.0; d = 2 + t * 12.5; ang = a + t * t * 1.5 + math.sin(t * 7 + i) * 0.14
            w = 2.3 * (1 - t) + 0.45
            cx, cy = C + math.cos(ang) * d, C + math.sin(ang) * d
            for y in range(int(cy - w), int(cy + w) + 2):
                for x in range(int(cx - w), int(cx + w) + 2):
                    if 0 <= x < SIZE and 0 <= y < SIZE and math.hypot(x - cx, y - cy) <= w:
                        edge = math.hypot(x - cx, y - cy) > w * 0.6 and w > 0.8
                        old = img.getpixel((x, y))
                        if old[3] == 0 or not edge: img.putpixel((x, y), (mid if edge else dark) + (235 if t < 0.8 else 170,))
    return img

def maw():
    def f(d, a, x, y):
        swirl = math.sin(a * 3 + d * 9)
        if d < 0.55: return (6, 2, 10), 1
        if d < 0.78: return ((58, 8, 26) if swirl > 0.1 else (16, 4, 18)), 1
        if d < 0.9: return ((214, 48, 60) if swirl > 0.35 else (110, 14, 38)), 0.95
        return (90, 10, 36), max(0, (1 - d) / 0.1) * (0.8 if swirl > 0 else 0.25)
    return field(f)

def ley():
    """Tiles along its length: a bright thread with beads of aether."""
    img = new(16, 8)
    for x in range(16):
        bead = max(0, math.cos((x - 4) * math.pi / 8)) ** 3
        for y in range(8):
            d = abs(y - 3.5)
            a = (0.75 if d < 1 else 0.3 if d < 2 else 0.1 if d < 3 else 0) + bead * max(0, 1 - d / 4) * 0.7
            if a > 0: img.putpixel((x, y), WHITE + (int(min(1, a) * 255),))
    return img

def lens():
    b, t = ramp(0xD9A441), ramp(0x4FE3D0)
    pal = {'k': b[0], 'd': b[1], 'b': b[2], 'B': b[3], 'h': b[4], 's': (38, 42, 54), 'S': (84, 92, 108),
           'e': t[1], 'g': t[2], 'G': t[3], 'w': (232, 255, 250)}
    return draw([
        "......kkkkkk....",
        "....kkhhhBBbkk..",
        "...khBddddddbBk.",
        "...kBdeggggedbk.",
        "..khdewwGGGgedbk",
        "..khdgwGGGGggdbk",
        "..kBdgGGGGGggdbk",
        "..kBdgGGGGgGgdbk",
        "..kbdeggggGwedbk",
        "...kbdegggggdbk.",
        "...kbbddddddbdk.",
        "..kSkkbbbbbdkk..",
        ".kSSsk.kkkkk....",
        "kBSsk...........",
        "khBk............",
        ".kk............."], pal)

JAR = [
    "................",
    ".....kkkkkk.....",
    "....khBBBBbk....",
    "....kBTttTdk....",
    "....kkddddkk....",
    "...koo....ook...",
    "..kow......iok..",
    "..ow........io..",
    "..ow........io..",
    "..ow........io..",
    "..ow........io..",
    "..o.........io..",
    "..ko.......wok..",
    "..khoiiiiiiobk..",
    "...kBBbbbbddk...",
    "....kkkkkkkk...."]

def jar():
    b = ramp(0xD9A441)
    return draw(JAR, {'k': (34, 30, 40), 'd': b[1], 'b': b[2], 'B': b[3], 'h': b[4], 'T': rgb(0x4FE3D0), 't': rgb(0x2C9C92),
                      'o': (112, 146, 156), 'w': (236, 250, 252), 'i': (160, 196, 204, 200)})

def jar_glow():
    """Tinted by the node inside, so it only holds brightness."""
    p = {'1': (110, 110, 110, 130), '2': (170, 170, 170, 200), '3': (225, 225, 225, 255), '4': (255, 255, 255, 255)}
    return draw([
        "", "", "", "", "",
        "......1..1......",
        ".....122221.....",
        "....12233221....",
        "....23344332....",
        "...1234444321...",
        "....23344332....",
        "....12233221....",
        ".....122221.....",
        "......1..1......"], p)

def orb(inner, middle, outer, mark):
    """A small node for the creative items, with a badge to tell good from bad without relying on colour."""
    img = new()
    for y in range(16):
        for x in range(16):
            d, a = math.hypot(x - 7.5, y - 7.5), math.atan2(y - 7.5, x - 7.5)
            edge = 6.2 + 1.3 * math.cos(a * 8)
            if d < edge: img.putpixel((x, y), (WHITE if d < 1.6 else inner if d < 3 else middle if d < 4.7 else outer) + (255,))
    for x, y in ((x, y) for y in range(10, 16) for x in range(10, 16)): img.putpixel((x, y), (30, 26, 38, 255))
    for x, y in mark: img.putpixel((x, y), (255, 255, 255, 255))
    return img

PLUS = [(12, 11), (13, 11), (12, 14), (13, 14)] + [(x, y) for x in range(11, 15) for y in (12, 13)]
MINUS = [(x, y) for x in range(11, 15) for y in (12, 13)]

def catalyst():
    b, t, v = ramp(0xD9A441), ramp(0x4FE3D0), ramp(0x5B3A8C)
    return draw([
        ".......kk.......",
        "......kGGk......",
        "...kk.kwGk.kk...",
        "..kBbkkGgkkbdk..",
        "..kbvvkggkvvdk..",
        "...kvVVkkVVvk...",
        ".kkkVVwGGgVvkkk.",
        "kGGkkVGwGgVkkggk",
        "kwGgkVGGggVkgggk",
        ".kkkVVGgggVvkkk.",
        "...kvVVkkVVvk...",
        "..kBvvkGgkvvdk..",
        "..kbdkkGgkkddk..",
        "...kk.kGgk.kk...",
        "......kggk......",
        ".......kk......."], {'k': (30, 26, 38), 'B': b[3], 'b': b[2], 'd': b[1], 'g': t[2], 'G': t[3], 'w': (236, 255, 251), 'v': v[1], 'V': v[2]})

def particle():
    t = ramp(0x4FE3D0); img = new()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 7.6: img.putpixel((x, y), ((255, 255, 255) if d < 2 else t[4] if d < 3.6 else t[3] if d < 5.6 else t[2]) + (255,))
    return img

def generate():
    for name, make in {'glow': glow, 'core': core, 'rays': rays, 'ring': ring, 'sparks': sparks, 'blight': blight, 'maw': maw, 'ley': ley}.items():
        save(make(), 'node/' + name)
    save(lens(), 'item/aether_lens')
    save(catalyst(), 'item/node_catalyst')
    save(orb(rgb(0xBFFFF4), rgb(0x4FE3D0), rgb(0xF2C14E), PLUS), 'item/creative_good_node')
    save(orb(rgb(0xFF9AA8), rgb(0xB0304E), rgb(0x5A2A86), MINUS), 'item/creative_bad_node')
    save(jar(), 'item/node_jar')
    save(jar_glow(), 'item/node_jar_glow')
    save(particle(), 'block/aether_node')
