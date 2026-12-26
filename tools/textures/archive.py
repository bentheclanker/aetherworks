"""Blocks and memory crystals of the archive."""
from texlib import *

STEEL, FRAME, BRASS = ramp(0x8E98A8), ramp(0x4C5468), ramp(0xD9A441)
INK = rgb(0x12141E)

# Slate plates with a brass corner on each side, so that a wall of devices reads as one cabinet.
CASING = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd13333333333321a',
    'd23333333333321a',
    'd23322222222331a',
    'd23321111112341a',
    'd23321222212341a',
    'd23321222212341a',
    'd23321222212341a',
    'd23321222212341a',
    'd23321111112341a',
    'd23334444444341a',
    'd23333333333331a',
    'd12222222222211a',
    'd111111111111p1a',
    'caaaaaaaaaaaaaaa']

# An octagonal glass with a facetted crystal in it.
HEART = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd12222pppp22221a',
    'd122ppkkkkpp221a',
    'd12pkkkGHkkkp21a',
    'd12pkkGHHGkkp21a',
    'd1pkkgGHHGgkkp1a',
    'd1pkgvGHHGvgkp1a',
    'd1pkgvGHGGvgkp1a',
    'd1pkkgGHGGgkkp1a',
    'd12pkkgGGgkkp21a',
    'd12pkkkgvkkkp21a',
    'd122ppkkkkpp221a',
    'd12222pppp22221a',
    'd111111111111p1a',
    'caaaaaaaaaaaaaaa']

# A drawer front with eight sockets. The sockets are filled below.
SHELF = [
    'dddddddddddddddc',
    'dqqqqqqqqqqqqqpa',
    'd11111111111111a',
    'd1kk1kk11kk1kk1a',
    'd1kk1kk11kk1kk1a',
    'd1kk1kk11kk1kk1a',
    'd1kk1kk11kk1kk1a',
    'd14414411441441a',
    'dqqqqqqqqqqqqqpa',
    'd1kk1kk11kk1kk1a',
    'd1kk1kk11kk1kk1a',
    'd1kk1kk11kk1kk1a',
    'd1kk1kk11kk1kk1a',
    'd14414411441441a',
    'd11111111111111a',
    'caaaaaaaaaaaaaaa']
SOCKETS = [(x, y) for y in (3, 9) for x in (2, 5, 9, 12)]

# The side that touches the other block.
PORT = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd12222222222221a',
    'd122aaaaaaaa221a',
    'd12akkkkkkkkd21a',
    'd12akppppppkd21a',
    'd12akpkkkkqkd21a',
    'd12akpkggkqkd21a',
    'd12akpkggkqkd21a',
    'd12akpkkkkqkd21a',
    'd12akqqqqqqkd21a',
    'd12akkkkkkkkd21a',
    'd122dddddddd221a',
    'd12222222222221a',
    'd111111111111p1a',
    'caaaaaaaaaaaaaaa']

# The signs on the other side: into the archive, out of it, and both ways.
INTAKE = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd12kkkkkkkkkk21a',
    'd1kkkkkkkkkkkk1a',
    'd1kGkkkkkkkkGk1a',
    'd1kGGkkkkkkGGk1a',
    'd1kkGGkkkkGGkk1a',
    'd1kkkGGkkGGkkk1a',
    'd1kkkkGGGGkkkk1a',
    'd1kkkkkGGkkkkk1a',
    'd1kkkkkkkkkkkk1a',
    'd1kkHHHHHHHHkk1a',
    'd1kkkkkkkkkkkk1a',
    'd12kkkkkkkkkk21a',
    'd111111111111p1a',
    'caaaaaaaaaaaaaaa']
DISPATCHER = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd12kkkkkkkkkk21a',
    'd1kkkkkkkkkkkk1a',
    'd1kkkkkOOkkkkk1a',
    'd1kkkkOOOOkkkk1a',
    'd1kkkOOkkOOkkk1a',
    'd1kkOOkkkkOOkk1a',
    'd1kOOkkkkkkOOk1a',
    'd1kOkkkkkkkkOk1a',
    'd1kkkkkkkkkkkk1a',
    'd1kkPPPPPPPPkk1a',
    'd1kkkkkkkkkkkk1a',
    'd12kkkkkkkkkk21a',
    'd111111111111p1a',
    'caaaaaaaaaaaaaaa']
ANNEX = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd12kkkkkkkkkk21a',
    'd1kkkkkkkkkkkk1a',
    'd1kVVVVVVVVVVk1a',
    'd1kVkkkkkkkkVk1a',
    'd1kVkkkkkkkkVk1a',
    'd1kVVVVWWVVVVk1a',
    'd1kVkkkWWkkkVk1a',
    'd1kVkkkkkkkkVk1a',
    'd1kVkkkkkkkkVk1a',
    'd1kVVVVVVVVVVk1a',
    'd1kkkkkkkkkkkk1a',
    'd12kkkkkkkkkk21a',
    'd111111111111p1a',
    'caaaaaaaaaaaaaaa']

# A crystal in a metal clasp. Lines of light in it hold the memory.
CRYSTAL = [
    '................',
    '.......44.......',
    '......4334......',
    '.....433324.....',
    '....43h3l234....',
    '....33h3l223....',
    '....33hll223....',
    '....33h3l222....',
    '....33hll221....',
    '....23h3l221....',
    '....23322221....',
    '...abbbbbbbba...',
    '...bdqcqcqcqb...',
    '...bccccccccb...',
    '...abaabaabaa...',
    '................']
# The same with a sealed drop inside.
DROP = [
    '................',
    '.......44.......',
    '......4334......',
    '.....433324.....',
    '....43372234....',
    '....33776223....',
    '....33776223....',
    '....37877623....',
    '....37877623....',
    '....33776221....',
    '....23322221....',
    '...abbbbbbbba...',
    '...bdqcqcqcqb...',
    '...bccccccccb...',
    '...abaabaabaa...',
    '................']
# Glass of each size, smallest first, then its clasp.
SIZES = [(0x9FC4CF, 0x7C8894), (0x8C6FE0, 0x5E7FB8), (0x3FBFA8, 0x4A4660), (0xE07A5A, 0x3A3448)]

def palette(lit=True):
    p = {str(i): c for i, c in enumerate(STEEL)}
    p.update(zip('abcd', FRAME[1:]))
    p.update({'q': BRASS[3], 'p': BRASS[1], 'k': INK, 'O': rgb(0xF0A848), 'P': rgb(0xFFD890), 'V': rgb(0x8C6FE0), 'W': rgb(0xE0D4FF)})
    on = {'v': 0x5B45B8, 'g': 0x1FA79B, 'G': 0x4FE3D0, 'H': 0xC4FFF4}
    off = {'v': 0x26263C, 'g': 0x1D3A3F, 'G': 0x2A555A, 'H': 0x35686B}
    p.update({k: rgb(c) for k, c in (on if lit else off).items()})
    return p

def block(rows, lit=True):
    """A pixel map with a little grain, so that large walls are not flat."""
    img = draw(rows, palette(lit))
    grain = noise(0x808080, 31, 0.04)
    for y in range(16):
        for x in range(16):
            r, g, b, a = img.getpixel((x, y))
            d = grain.getpixel((x, y))[0] - 128
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in (r, g, b)) + (a,))
    return img

def shelf(count):
    img = block(SHELF)
    glass = ramp(0x4FE3D0)
    for x, y in SOCKETS[:count]:
        for dy, (left, right) in enumerate(((4, 3), (3, 2), (3, 2), (2, 1))):
            img.putpixel((x, y + dy), glass[left] + (255,))
            img.putpixel((x + 1, y + dy), glass[right] + (255,))
    return img

def crystal(rows, size, glass, clasp, drop):
    p = {str(i): c for i, c in enumerate(ramp(glass))}
    p.update(zip('abcd', ramp(clasp)[0:]))
    p.update({'l': shade(rgb(glass), 1.7), 'h': shade(rgb(glass), 1.25), '6': ramp(drop)[1], '7': rgb(drop), '8': ramp(drop)[4]})
    # One brass stud for each size.
    img = draw([row.replace('q', 'c') for row in rows], p)
    for i in range(size + 1): img.putpixel((5 + 2 * i, 12), BRASS[4] + (255,))
    return img

def generate():
    save(block(CASING), 'block/archive_casing')
    save(block(HEART, False), 'block/archive_heart')
    save(block(HEART), 'block/archive_heart_on')
    for count in range(9): save(shelf(count), 'block/archive_shelf_%d' % count)
    save(block(PORT), 'block/archive_port')
    save(block(INTAKE), 'block/archive_intake')
    save(block(DISPATCHER), 'block/archive_dispatcher')
    save(block(ANNEX), 'block/archive_annex')
    for size, ((glass, clasp), items, fluids) in enumerate(zip(SIZES, ('4k', '32k', '262k', '2m'), ('64', '512', '4k', '32k'))):
        save(crystal(CRYSTAL, size, glass, clasp, 0), 'item/memory_crystal_' + items)
        save(crystal(DROP, size, glass, clasp, 0x2B7BD6), 'item/fluid_crystal_' + fluids)
