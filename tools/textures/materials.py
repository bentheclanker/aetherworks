"""Items and blocks for every material. The list is read from the Java source, so new materials need no change here."""
import math
import random
import materials_java
from texlib import bevel, draw, mix, new, noise, paste, ramp, ramp_palette, rgb, save, shade

# '0' is the outline, '4' the highlight.
SHAPES = {
    'INGOT': [
        '................',
        '................',
        '................',
        '................',
        '....0000000000..',
        '...044444444430.',
        '..04433333333310',
        '.044333333332210',
        '0444444444432110',
        '0333333333302110',
        '0332222222210110',
        '0322222222210100',
        '032111111111000.',
        '00000000000000..',
        '................',
        '................'],
    'NUGGET': [
        '................',
        '................',
        '................',
        '................',
        '................',
        '......000.......',
        '.....04430......',
        '....0433320.....',
        '....0332210.....',
        '....03221100....',
        '.....0110430....',
        '......0003210...',
        '........02110...',
        '.........000....',
        '................',
        '................'],
    'RAW': [
        '................',
        '................',
        '.....0000.......',
        '....044330000...',
        '...04433204430..',
        '...043322043320.',
        '..0033221033210.',
        '.04302211022110.',
        '.0433201100110..',
        '.0333220443000..',
        '.03222104333220.',
        '..0211003322210.',
        '...000.0222110..',
        '........01100...',
        '.........00.....',
        '................'],
    'CRUSHED': [
        '................',
        '................',
        '.......00.......',
        '......0430......',
        '......03210.....',
        '...00..0110.....',
        '..0430..00.000..',
        '..03210...04320.',
        '...0110...03210.',
        '....00.00..000..',
        '..00..0430......',
        '.0430.032200.00.',
        '.032200211043000',
        '..02104300033210',
        '...000322102110.',
        '.....00000.000..'],
    'DUST': [
        '................',
        '................',
        '................',
        '................',
        '.........4......',
        '.......0........',
        '......0400..3...',
        '.....044330.....',
        '...0043332300...',
        '..043332332320..',
        '.04332333232210.',
        '0433233232322110',
        '0323322322121110',
        '.00221221211100.',
        '...0000000000...',
        '................'],
    'PLATE': [
        '................',
        '................',
        '.00000000000000.',
        '.04444444444430.',
        '.04333333333320.',
        '.04303333330320.',
        '.04333334433320.',
        '.04333344333320.',
        '.04333443333320.',
        '.04334433333320.',
        '.04303333330320.',
        '.04333333333320.',
        '.03222222222210.',
        '.01111111111110.',
        '.00000000000000.',
        '................'],
    'ROD': [
        '................',
        '............000.',
        '...........04430',
        '..........044320',
        '.........0443210',
        '........0443210.',
        '.......0443210..',
        '......0443210...',
        '.....0443210....',
        '....0443210.....',
        '...0443210......',
        '..0443210.......',
        '.0443210........',
        '.033210.........',
        '.02110..........',
        '..000...........'],
    'WIRE': [
        '................',
        '....00000000....',
        '..004444444300..',
        '.04433000033220.',
        '.0430......0320.',
        '.03300....00210.',
        '.04433000033220.',
        '.0430.0000.0320.',
        '.03300....00210.',
        '.04433000033220.',
        '.0430.0000.0320.',
        '.03300....00210.',
        '..033222222110..',
        '...0000000032100',
        '...........00210',
        '.............00.'],
    # Two sheets, one behind the other, with a curled corner
    'SHEET': [
        '................',
        '....00000000000.',
        '...033333333330.',
        '...032222222210.',
        '.0000000000002..',
        '.04444444444310.',
        '.04333333333210.',
        '.04333333443210.',
        '.04333334433210.',
        '.04333344333210.',
        '.04333443333210.',
        '.04333333332210.',
        '.0433333322030..',
        '.022222211030...',
        '.00000000000....',
        '................'],
    # A hank of thread, tied in the middle, with loose ends
    'FIBER': [
        '................',
        '..00......00....',
        '.0440000004400..',
        '.04334444333420.',
        '.032123332123220',
        '..0342111243210.',
        '...03432234210..',
        '....004444200...',
        '....032222210...',
        '...00433334200..',
        '..0343211234320.',
        '.03421233321243.',
        '.034234334323421',
        '..02233223322210',
        '...0011001100.30',
        '.....00..00....2'],
    # A round drop of light: the glow of an essence, held by a thin skin
    'MOTE': [
        '................',
        '.......0........',
        '......030.......',
        '......0330......',
        '.....032230.....',
        '....03222230....',
        '...0322112230...',
        '..032214412230..',
        '..032144441230..',
        '..032144441230..',
        '..032214412230..',
        '..033221122330..',
        '...0332222330...',
        '....00333300....',
        '......0000......',
        '................'],
}
# Each crystal takes one of these by position.
GEMS = [
    ['................',
     '.........000....',
     '.......004430...',
     '......04444320..',
     '.....0444433210.',
     '....04443332210.',
     '...044433322210.',
     '..0444333222110.',
     '..044333222110..',
     '..04333222110...',
     '..0333222110....',
     '..033222110.....',
     '..03222100......',
     '...02100........',
     '....00..........',
     '................'],
    ['................',
     '.......00.......',
     '......0430......',
     '.....043320.....',
     '.....0433200....',
     '..00.04332030...',
     '.04300433200430.',
     '.043304332043320',
     '.043320432043320',
     '.043320432043210',
     '..0332043204321.',
     '..0332104304210.',
     '...03210320210..',
     '...0321021010...',
     '....0000000.....',
     '................'],
    ['................',
     '................',
     '.....000000.....',
     '....04444430....',
     '...0444433320...',
     '..044000000320..',
     '.04403333320320.',
     '.04033333322020.',
     '.00333333322200.',
     '..034333322210..',
     '...0343322210...',
     '....03432210....',
     '.....034210.....',
     '......0310......',
     '.......00.......',
     '................'],
]

# Ore deposits: each metal takes one of these by position, which helps tell the pale metals apart.
DEPOSITS = [
    ['................',
     '..433.....43....',
     '.43321...4332...',
     '.3321.....321...',
     '..21............',
     '.......43.......',
     '......4332...43.',
     '.....433321.4321',
     '......3321...21.',
     '..43...21.......',
     '.4332...........',
     '..321.....433...',
     '.........43321..',
     '....43....3321..',
     '....321....21...',
     '................'],
    ['................',
     '.....4332.......',
     '....433321...43.',
     '.....2211...432.',
     '.43..........21.',
     '43321...........',
     '.3221....433....',
     '........433321..',
     '.........33211..',
     '..433.....21....',
     '.43332.......43.',
     '..3221......4321',
     '...21........21.',
     '.......433......',
     '......433321....',
     '.......2211.....'],
    ['................',
     '...43.......43..',
     '..432......432..',
     '.4321.43..4321..',
     '.321.432..321...',
     '..1.4321........',
     '....321......43.',
     '.....1......432.',
     '..43.......4321.',
     '.4321...43.321..',
     '.321...432..1...',
     '..1...4321......',
     '......321...43..',
     '...43..1...4321.',
     '..4321......21..',
     '...21...........'],
]
# Thin beds of a mineral between the layers of the rock
BEDS = [
    '................',
    '....4433........',
    '..443333321.....',
    '...22332111.....',
    '...........433..',
    '43.......433332.',
    '3321......2211..',
    '.21.............',
    '.....443333.....',
    '...4433333321...',
    '....2233221.....',
    '.............43.',
    '.433.......43332',
    '433332......2211',
    '.2211...........',
    '................']
# Six-sided crystals in the rock, for the pure crystals. Aetherium keeps its needles below.
FACETS = [
    ['................',
     '....4...........',
     '...432.......4..',
     '...432......432.',
     '..44321.....432.',
     '..44321..4.44321',
     '..44321..3244321',
     '...321..432.321.',
     '....1...432..1..',
     '........4321....',
     '...4.....21.....',
     '..432...........',
     '.44321.....4....',
     '.44321....432...',
     '..321....44321..',
     '...1......321...'],
    ['................',
     '..........4.....',
     '..4......432....',
     '.432....44321...',
     '44321...44321...',
     '44321...44321.4.',
     '.321.....321.432',
     '..1.......1.4321',
     '.....4.......21.',
     '....432.........',
     '...44321....4...',
     '...44321...432..',
     '...44321..44321.',
     '....321...44321.',
     '.....1.....321..',
     '............1...'],
]
CRYSTALS = [
     '................',
     '...4.......4....',
     '..432.....432...',
     '..4321...43321..',
     '..4321...43321..',
     '...321.4..321...',
     '....1.432..1....',
     '......4321......',
     '..4...4321...4..',
     '.432..4321..432.',
     '.4321..21...4321',
     '.4321.......4321',
     '..321..43....21.',
     '...1..4321......',
     '.......321......',
     '........1.......']


def gear(color):
    """Eight teeth around a ring with a square hub hole."""
    dark, low, mid, base, high = ramp(color)
    img = new()
    def solid(x, y):
        dx, dy = x - 7.5, y - 7.5
        d = (dx * dx + dy * dy) ** 0.5
        tooth = (min(abs(dx), abs(dy)) < 1.6 or abs(abs(dx) - abs(dy)) < 1.6) and max(abs(dx), abs(dy)) < 7.6 and d < 8.2
        return (d < 5.7 or tooth) and max(abs(dx), abs(dy)) > 1.6
    for y in range(16):
        for x in range(16):
            if not solid(x, y): continue
            edge = any(not (0 <= a < 16 and 0 <= b < 16 and solid(a, b)) for a, b in ((x-1, y), (x+1, y), (x, y-1), (x, y+1)))
            lit = (7.5 - x) + (7.5 - y)
            c = dark if edge else high if lit > 4 else base if lit > 0 else mid if lit > -4 else low
            img.putpixel((x, y), c + (255,))
    return img


def stone():
    """Rounded pebbly patches on mid grey."""
    img = noise(0x7E7E7E, 'aetherworks stone', 0.035)
    r = random.Random('aetherworks stone patches')
    for _ in range(11):
        x, y, w, f = r.randrange(16), r.randrange(16), r.randint(2, 5), r.choice((0.84, 0.9, 1.07, 1.1))
        for i in range(w):
            for j in range(r.randint(1, 2)):
                p = ((x + i) % 16, (y + j) % 16); img.putpixel(p, shade(img.getpixel(p)[:3], f) + (255,))
    return img


def deepslate():
    """Dark rock with broken horizontal layers."""
    img = noise(0x505057, 'aetherworks deepslate', 0.05)
    r = random.Random('aetherworks deepslate layers')
    for y in range(0, 16, 2):
        x = r.randrange(16)
        for _ in range(3):
            length, f = r.randint(3, 5), r.choice((0.66, 0.74, 1.1, 1.15))
            for i in range(length):
                p = ((x + i) % 16, (y + (i > length // 2)) % 16); img.putpixel(p, shade(img.getpixel(p)[:3], f) + (255,))
            x += length + 1
    return img


def netherrack():
    """Soft red rock with crumbling, uneven pits."""
    img = noise(0x6E3331, 'aetherworks netherrack', 0.07)
    r = random.Random('aetherworks netherrack pits')
    for _ in range(18):
        x, y, f = r.randrange(16), r.randrange(16), r.choice((0.62, 0.72, 0.8, 1.12, 1.18))
        for dx, dy in ((0, 0), (1, 0), (2, 0), (r.choice((0, 1)), 1))[:r.randint(2, 4)]:
            p = ((x + dx) % 16, (y + dy) % 16); img.putpixel(p, shade(img.getpixel(p)[:3], f) + (255,))
    return img


def tarnstone():
    """Rock of the Tarnish: dark violet scales, each lit along its upper edge, with a sick green stain in the seams."""
    r, img = random.Random('aetherworks tarnstone'), noise(0x4A4256, 'aetherworks tarnstone', 0.05)
    for row in range(4):
        shift = 4 * (row % 2) + r.randint(0, 1)
        for n in range(2):
            left, f = shift + n * 8, r.choice((0.9, 1.0, 1.08))
            for y in range(4):
                inset = (0, 0, 1, 2)[y]
                for x in range(8):
                    p = ((left + x) % 16, row * 4 + y); c = shade(img.getpixel(p)[:3], f)
                    if x < inset or x >= 8 - inset: c = shade(c, 0.62)
                    elif y == 0: c = shade(c, 1.16)
                    elif y == 3: c = shade(c, 0.72)
                    if x == 0 and r.random() < 0.45: c = mix(c, rgb(0x6E7F3C), 0.5)
                    img.putpixel(p, tuple(c) + (255,))
    return img


def end_stone():
    """Pale lumps that lie close together, with sandy hollows between them."""
    r, img = random.Random('aetherworks end stone'), noise(0xD9DBA0, 'aetherworks end stone', 0.035)
    for _ in range(9):
        x, y, w, h = r.randrange(16), r.randrange(16), r.randint(3, 5), r.randint(2, 3)
        for j in range(h + 1):
            for i in range(w + 1):
                if (i in (0, w)) and (j in (0, h)): continue
                f = 1.12 if j == 0 or i == 0 else 0.78 if j == h or i == w else 1.03
                p = ((x + i) % 16, (y + j) % 16); img.putpixel(p, shade(img.getpixel(p)[:3], f) + (255,))
    return img


# Quintessence is all six essences at once, one in each sixth of the drop.
ESSENCES = (0xFF6A2B, 0xF4F1A6, 0x6FBF3A, 0x3C8CFF, 0x7A3FB5, 0xFFFFFF)


def quintessence():
    img = new()
    for y, row in enumerate(SHAPES['MOTE']):
        for x, ch in enumerate(row):
            if ch == '.': continue
            turn = (math.atan2(y - 8.5, x - 6.5) / math.tau + 0.25) % 1
            c = ramp(ESSENCES[int(turn * 6)])
            # Light at the heart, clear colours around it
            img.putpixel((x, y), tuple(mix(c[3], (255, 255, 255), 0.75) if ch == '4' else mix(c[3], (255, 255, 255), 0.35) if ch == '1' else c[0] if ch == '0' else c[4] if ch == '3' else c[3]) + (255,))
    return img


def ore(background, rows, color):
    palette = {str(i): c for i, c in enumerate(ramp(color))}
    # Deposits sit in the rock: a dark rim below and to the right, taken from the rock itself.
    out = background.copy()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == '.': continue
            for a, b in ((x + 1, y), (x, y + 1), (x - 1, y), (x, y - 1)):
                if 0 <= a < 16 and 0 <= b < 16 and rows[b][a] == '.':
                    f = 0.55 if a > x or b > y else 0.8
                    out.putpixel((a, b), shade(background.getpixel((a, b))[:3], f) + (255,))
    return paste(out, draw(rows, palette))


def block(color, alloy, seed):
    """Pure metals are cast slabs; alloys are riveted, cross-braced panels."""
    dark, low, mid, base, high = ramp(color)
    img = bevel(noise(base, seed, 0.03), 1.35, 0.6)
    put = lambda x, y, c: img.putpixel((x, y), tuple(c) + (255,))
    for i in range(2, 14):
        put(i, 2, low); put(2, i, low); put(i, 13, high); put(13, i, high)
    if alloy:
        for y in range(3, 13):
            for x in range(3, 13):
                if x == y or x + y == 15: put(x, y, low)
                elif x == y + 1 or x + y == 14: put(x, y, mix(base, high, 0.6))
        for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)): put(x, y, dark)
        for x in range(6, 10):
            for y in range(6, 10): put(x, y, high if x == 6 or y == 6 else low if x == 9 or y == 9 else base)
    else:
        for y, start, end in ((5, 4, 11), (8, 5, 12), (11, 4, 10)):
            for x in range(start, end): put(x, y, mid); put(x, y - 1, mix(base, high, 0.45))
    return img


def crystal_block(color, seed):
    """Square-cut facets, four to a block, each a low pyramid lit from the top left and streaked in its own way."""
    dark, low, mid, base, high = ramp(color)
    r, img = random.Random(seed), noise(base, seed, 0.02)
    for left in (0, 8):
        for top in (0, 8):
            slant = r.randint(-1, 1)
            for y in range(8):
                for x in range(8):
                    a, b = x + y, x - y
                    c = high if b >= 0 and a < 7 else base if b < 0 and a < 7 else mid if b > 0 else low
                    if a == 7: c = mix(c, high, 0.35)
                    if x == 7 or y == 7: c = shade(low, 0.75)
                    elif 2 <= x <= 5 and 2 <= y <= 5: c = mix(base, high, 0.75) if a + slant in (6, 7) else base
                    img.putpixel((left + x, top + y), tuple(c) + (255,))
    return img


def mineral_block(color, seed):
    """Pressed grains in uneven beds."""
    dark, low, mid, base, high = ramp(color)
    img, r = noise(base, seed, 0.04), random.Random(seed)
    for y in (3, 8, 13):
        for x in range(16):
            if r.random() < 0.75: img.putpixel((x, (y + (r.random() < 0.3)) % 16), mid + (255,))
    for _ in range(26):
        p = (r.randrange(16), r.randrange(16)); img.putpixel(p, r.choice((mid, high, high, mix(mid, low, 0.5))) + (255,))
    return img


def generate():
    patterns, index = {form: v['pattern'] for form, v in materials_java.forms().items()}, {}
    rocks = {'ORE': stone(), 'DEEPSLATE_ORE': deepslate(), 'NETHER_ORE': netherrack(), 'TARN_ORE': tarnstone(), 'END_ORE': end_stone()}
    for m in materials_java.materials():
        name, color, kind, forms = m['id'], m['color'], m['kind'], m['forms']
        # A look is chosen by position among those of the same group. A new row at the end therefore changes no older one.
        group = m['factory'] if m['factory'] in ('ore', 'farOre') else kind
        n = index[group] = index.get(group, -1) + 1
        rows = CRYSTALS if name == 'aetherium' else FACETS[n % 2] if kind == 'CRYSTAL' else BEDS if kind == 'MINERAL' else DEPOSITS[n % len(DEPOSITS)]
        for form in forms:
            file = patterns[form] % name
            if form in rocks: save(ore(rocks[form], rows, color), 'block/' + file)
            elif form == 'BLOCK' and kind == 'CRYSTAL': save(crystal_block(color, file), 'block/' + file)
            elif form == 'BLOCK' and kind == 'MINERAL': save(mineral_block(color, file), 'block/' + file)
            elif form == 'BLOCK': save(block(color, kind == 'ALLOY', file), 'block/' + file)
            elif name == 'quintessence': save(quintessence(), 'item/' + file)
            elif form == 'GEAR': save(gear(color), 'item/' + file)
            elif form == 'CRYSTAL': save(draw(GEMS[n % len(GEMS)], ramp_palette(color)), 'item/' + file)
            else: save(draw(SHAPES[form], ramp_palette(color)), 'item/' + file)
