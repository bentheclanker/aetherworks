"""Blocks that all large structures share: casing, port and aetherglass."""
from texlib import *

PLATE, BRASS = ramp(0x93A1AC), ramp(0xD9A441)

# Four riveted panels around a pressed cross, so that walls of any size read as one surface.
CASING = [
    '4444444444444443',
    '4333333223333331',
    '43q33332233333q1',
    '4333333223333331',
    '4333221111223331',
    '4332044444402331',
    '4332433333312331',
    '4221433333311221',
    '4221433333311221',
    '4332433333312331',
    '4332011111102331',
    '4333221111223331',
    '4333333223333331',
    '43q33332233333q1',
    '4333333223333331',
    '3111111111111111']

# One opening for each of the three things that pass: amber for items, blue for fluids, teal for aether.
PORT = [
    '4444444444444443',
    '4333333333333331',
    '43q3dddddddd33q1',
    '433dcccccccca331',
    '43dckkkkkkkkba31',
    '43dckkaykkkkba31',
    '43dckayYykkkba31',
    '43dckkyakkkkba31',
    '43dckwWkkgGkba31',
    '43dcwWZwgGHgba31',
    '43dckwwkkggkba31',
    '43dckkkkkkkkba31',
    '433cbbbbbbbba331',
    '43q3aaaaaaaa33q1',
    '4333333333333331',
    '3111111111111111']

GLASS = [
    'fFFFfeeeeeefFFFe',
    'Ff............ed',
    'F..hh..........d',
    'F.hh........h..d',
    'fhh........hh..d',
    'e.........hh...d',
    'e........hh....d',
    'e..............d',
    'e..............d',
    'e....hh........d',
    'e...hh.........d',
    'f..hh........h.d',
    'F.hh........hh.d',
    'F..........hh..d',
    'fe............dd',
    'edddddddddddddde']

def palette(lit):
    p = {str(i): c for i, c in enumerate(PLATE)}
    p.update(zip('abcd', BRASS[1:]))
    p.update({'q': BRASS[2], 'k': rgb(0x14171D)})
    on = {'y': 0xFF9A2E, 'Y': 0xFFE58A, 'w': 0x2B6FC4, 'W': 0x6FB4F2, 'Z': 0xC8E6FF, 'g': 0x1FA79B, 'G': 0x4FE3D0, 'H': 0xD2FFF6}
    off = {'y': 0x4A3426, 'Y': 0x614A34, 'w': 0x22364F, 'W': 0x31506E, 'Z': 0x46688A, 'g': 0x1D3A3F, 'G': 0x2A555A, 'H': 0x47797B}
    p.update({k: rgb(c) for k, c in (on if lit else off).items()})
    return p

def plated(rows, lit=False):
    """A pixel map over plate with a little grain, so that large walls are not flat."""
    img = draw(rows, palette(lit))
    grain = noise(0x808080, 5, 0.05)
    for y in range(16):
        for x in range(16):
            r, g, b, a = img.getpixel((x, y))
            d = grain.getpixel((x, y))[0] - 128
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in (r, g, b)) + (a,))
    return img

def glass():
    body = new()
    for y in range(16):
        for x in range(16): body.putpixel((x, y), (120, 214, 214, 38))
    frame = {'d': (52, 116, 122, 235), 'e': (86, 160, 164, 235), 'f': (128, 206, 206, 235), 'F': (190, 246, 240, 240), 'h': (226, 255, 252, 110)}
    return paste(body, draw(GLASS, frame))

def generate():
    save(plated(CASING), 'block/plant_casing')
    save(plated(PORT), 'block/plant_port')
    save(plated(PORT, True), 'block/plant_port_on')
    save(glass(), 'block/aetherglass')
