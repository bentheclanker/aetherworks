"""Shared crafting parts, coke and the Ward Upgrade."""
import random
from texlib import *

def colours(**given): return {k: rgb(c) if isinstance(c, int) else c for k, c in given.items()}

STEEL, BRASS, COPPER = ramp_palette(0x8C98A5), ramp(0xD9A441), ramp(0xD0703F)
GREEN, TEAL, VIOLET = ramp(0x2F7D5B), ramp(0x4FE3D0), ramp(0x7A3FB5)

PARTS = {
    'rubber_gasket': ([
        '................',
        '.....000000.....',
        '...0044444300...',
        '..044333333220..',
        '..043322222210..',
        '.04332000022210.',
        '.0432000000121b.',
        '.043200..001210.',
        '.043200..001210.',
        '.b432000000121b.',
        '.04322000022110.',
        '..032222222110..',
        '..022222211110..',
        '...0011111100...',
        '.....000000.....',
        '................'], {**ramp_palette(0x4A4340), 'b': BRASS[3]}),
    # A pale skin stretched in a steel frame, with pores
    'membrane': ([
        '................',
        '.00000000000000.',
        '.04443333333320.',
        '.04000000000010.',
        '.040wwwwWwwd010.',
        '.030wpwwwpwd010.',
        '.030wwWwwwwd010.',
        '.030WwwpwwWd010.',
        '.030wwwwwwpd010.',
        '.030wpwWwwwd010.',
        '.030wwwwpwwd010.',
        '.030dddddddd010.',
        '.03000000000010.',
        '.02111111111110.',
        '.00000000000000.',
        '................'], {**STEEL, **colours(w=0xBFE6EE, W=0xF2FDFF, d=0x86B4C8, p=0x3E7FA6)}),
    'aether_motor': ([
        '................',
        '................',
        '...0000000000...',
        '..044444444420..',
        '..0cCcCcCcCc200.',
        '.00cDcDcDcDc2330',
        '430CcCcCcCcC2B44',
        '32gDcDcDcDcD2b33',
        '21gCcCcCcCcC2b22',
        '100cDcDcDcDc2a11',
        '.00cCcCcCcCc2110',
        '..0dDdDdDdDd100.',
        '..033222222110..',
        '...01100001100..',
        '...00000000000..',
        '................'], {**STEEL, 'c': COPPER[2], 'C': COPPER[4], 'D': COPPER[3], 'd': COPPER[1], 'g': TEAL[3], 'B': BRASS[4], 'b': BRASS[3], 'a': BRASS[1]}),
    # Red-hot turns of wire between two steel ends
    'heating_coil': ([
        '................',
        '................',
        '................',
        '.000.0.0.0.000..',
        '.0430n0n0n0430..',
        '.0432YnYnYn320..',
        '00432ynynynY3200',
        '4343ynynynyn3233',
        '2132nynynyny3122',
        '0032nYnYnYny2100',
        '.0321nYnYnY210..',
        '.0320n0n0n0210..',
        '.000.0.0.0.000..',
        '................',
        '................',
        '................'], {**STEEL, **colours(n=0xB5381A, y=0xFF8A2A, Y=0xFFE08A)}),
    'circuit_board': ([
        '................',
        '................',
        '.00000000000000.',
        '.04444444444430.',
        '.04o33o33o33o20.',
        '.04333333333320.',
        '.04333333333320.',
        '.04o33333333o20.',
        '.04333333333320.',
        '.04333333333320.',
        '.04o33o33o33o20.',
        '.03222222222210.',
        '.00000000000000.',
        '................',
        '................',
        '................'], {**ramp_palette(0x2F7D5B), 'o': COPPER[3]}),
    'etched_circuit': ([
        '................',
        '................',
        '.00000000000000.',
        '.04444444444430.',
        '.04cccc33cccc20.',
        '.04c3kkkkkk3c20.',
        '.0433kxxxxk3320.',
        '.04cckxsSxkcc20.',
        '.04cckxssxkcc20.',
        '.0433kxxxxk3320.',
        '.04c3kkkkkk3c20.',
        '.03cccc22cccc10.',
        '.00000000000000.',
        '................',
        '................',
        '................'], {**ramp_palette(0x2F7D5B), 'c': COPPER[4], **colours(k=0x14171D, x=0x2E3440, s=0x4C5670, S=0x9FB0CC)}),
    'resonant_circuit': ([
        '................',
        '......l..l......',
        '.00000l00l00000.',
        '.04444l44l44430.',
        '.04lll3HH3lll20.',
        '.04l3kkGGkk3l20.',
        '.0433kGHHGk3320.',
        '.0llHGHWWHGHll0.',
        '.0llHGHWWHGHll0.',
        '.0433kGHHGk3320.',
        '.04l3kkGGkk3l20.',
        '.03lll2HH2lll10.',
        '.00000l00l00000.',
        '......l..l......',
        '................',
        '................'], {**ramp_palette(0x6B3F7E), **colours(l=0xFFE36B, k=0x14171D, G=0x3FA7B8, H=0x8CEBF2, W=0xFFE9D2)}),
    'storage_cell': ([
        '......bbbb......',
        '....00BBBB00....',
        '...0444443320...',
        '...0433332210...',
        '...00kkkkkk00...',
        '...03kGGHHk10...',
        '...03kGGGHk10...',
        '...03kgGGGk10...',
        '...03kgGGGk10...',
        '...03kggGGk10...',
        '...03kgggGk10...',
        '...00kkkkkk00...',
        '...0433332210...',
        '...0322221110...',
        '....00000000....',
        '................'], {**ramp_palette(0x4A5270), 'b': BRASS[4], 'B': BRASS[2], **colours(k=0x14171D, g=0x1FA79B, G=0x4FE3D0, H=0xD2FFF6)}),
    # Points down to the left, with hard teeth on a steel shank
    'drill_head': ([
        '................',
        '...........000..',
        '..........04420.',
        '.........0443210',
        '......00044321.0',
        '.....0tT0321100.',
        '....0tTtt0110...',
        '...0tTtw0t00....',
        '..00tTw0tTt0....',
        '..0tTw0tTtw0....',
        '.0tTw0tTtw0.....',
        '.0Tw0tTtw00.....',
        '.0w0TTtw0.......',
        '.00TTww0........',
        '.0T0000.........',
        '.00.............'], {**STEEL, **colours(t=0x5A655E, T=0xA9B8AC, w=0x313A35)}),
    # A tray of glowing grains
    'catalyst_bed': ([
        '................',
        '................',
        '..000000000000..',
        '.04444444444430.',
        '.04000000000030.',
        '.030oOyoOoyo020.',
        '.030OoooyOoO020.',
        '.030yoOoYoyo020.',
        '.030oyoOooOo020.',
        '.030OooyoOoy020.',
        '.03000000000020.',
        '.03322222222210.',
        '.02b22b22b22b10.',
        '.01111111111110.',
        '..000000000000..',
        '................'], {**STEEL, 'b': BRASS[4], **colours(o=0xC4471A, O=0x8E2F18, y=0xFF9A2E, Y=0xFFE58A)}),
    'coke': ([
        '................',
        '......0000......',
        '....0043320.....',
        '...04333322000..',
        '..0433o32204320.',
        '..033332o0433220',
        '.04o33220433o210',
        '.033322103332210',
        '.03222o103o22110',
        '..0221100322110.',
        '...000044021100.',
        '....043o320100..',
        '....03322o10....',
        '.....0221100....',
        '......0000......',
        '................'], {**ramp_palette(0x5C5F66), 'o': rgb(0x15161A)}),
    # The plate of the other upgrades, with a warding shield
    'ward_upgrade': ([
        '................',
        '..444444444443..',
        '.4333333333333..',
        '.43kkkkkkkkkk31.',
        '.43kVVvVVvVVk31.',
        '.d3kVvvHHvvvk3b.',
        '.43kVvHGGHvvk31.',
        '.d3kVvHGGHvvk3b.',
        '.43kvvvHHvvvk31.',
        '.d3kkVvvvvvkk3b.',
        '.43kkkVvvvkkk31.',
        '.d3kkkkvvkkkk3b.',
        '.43kkkkkkkkkk31.',
        '..3333333333311.',
        '..111111111111..',
        '................'], {**ramp_palette(0x59636F), 'b': BRASS[1], 'd': BRASS[3], 'v': VIOLET[3], 'V': VIOLET[4], **colours(k=0x14171D, G=0x4FE3D0, H=0xD2FFF6)}),
}

def coke_block():
    """Packed lumps with dark gaps and pores."""
    tones, r, img = ramp(0x5C5F66), random.Random('coke block'), new()
    points = [(x * 4 + r.uniform(0, 3), y * 4 + r.uniform(0, 3)) for x in range(4) for y in range(4)]
    for y in range(16):
        for x in range(16):
            near = sorted((min(abs(x - a), 16 - abs(x - a)) ** 2 + min(abs(y - b), 16 - abs(y - b)) ** 2, a, b) for a, b in points)
            (d, a, b), d2 = near[0], near[1][0]
            lit = ((a - x + 8) % 16 - 8) + ((b - y + 8) % 16 - 8)
            c = tones[0] if d2 ** 0.5 - d ** 0.5 < 0.7 else tones[4] if lit > 2 else tones[3] if lit > 0 else tones[2] if lit > -2 else tones[1]
            if r.random() < 0.06: c = tones[0]
            img.putpixel((x, y), tuple(c) + (255,))
    return img

def generate():
    for name, (rows, palette) in PARTS.items():
        assert len(rows) == 16 and all(len(row) == 16 for row in rows), name
        save(draw(rows, palette), 'item/' + name)
    save(coke_block(), 'block/coke_block')
