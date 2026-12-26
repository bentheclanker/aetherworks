"""Writes the structure templates of the Tarnish to data/aetherworks/structure/. Usage: python tools/structures/tarnish.py"""
import gzip, io, math, os, random, struct

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'data', 'aetherworks', 'structure')
DATA_VERSION = 3955  # 1.21.1

# ---- NBT ----

class Int(int): pass
class Double(float): pass

def tag_type(v):
    if isinstance(v, dict): return 10
    if isinstance(v, (list, tuple)): return 9
    if isinstance(v, str): return 8
    if isinstance(v, float): return 6
    return 3

def write_string(out, s):
    data = s.encode('utf-8'); out.write(struct.pack('>H', len(data)) + data)

def write_payload(out, v):
    t = tag_type(v)
    if t == 10:
        for key, value in v.items():
            out.write(bytes([tag_type(value)])); write_string(out, key); write_payload(out, value)
        out.write(b'\0')
    elif t == 9:
        out.write(bytes([tag_type(v[0]) if v else 0]) + struct.pack('>i', len(v)))
        for value in v: write_payload(out, value)
    elif t == 8: write_string(out, v)
    elif t == 6: out.write(struct.pack('>d', v))
    else: out.write(struct.pack('>i', v))

# ---- Templates ----

class Template:
    """Blocks by position. A place without a block is left as the land has it; 'air' empties it."""
    def __init__(self, x, y, z): self.size, self.blocks, self.entities = (x, y, z), {}, []

    def set(self, x, y, z, block, nbt=None):
        if all(0 <= p < s for p, s in zip((x, y, z), self.size)): self.blocks[x, y, z] = (block, nbt)

    def fill(self, x0, y0, z0, x1, y1, z1, block):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1): self.set(x, y, z, block(x, y, z) if callable(block) else block)

    def get(self, x, y, z): return self.blocks.get((x, y, z), (None, None))[0]

    def chest(self, x, y, z, facing, table):
        self.set(x, y, z, 'minecraft:chest[facing=%s]' % facing, {'id': 'minecraft:chest', 'LootTable': 'aetherworks:chests/' + table})

    def jigsaw(self, x, y, z, side, pool, final):
        self.set(x, y, z, 'minecraft:jigsaw[orientation=%s_up]' % side, {'id': 'minecraft:jigsaw', 'name': 'aetherworks:door', 'target': 'aetherworks:door', 'pool': pool,
                 'final_state': final, 'joint': 'aligned', 'placement_priority': 0, 'selection_priority': 0})

    def entity(self, x, y, z, kind):
        self.entities.append({'pos': [Double(x + .5), Double(y), Double(z + .5)], 'blockPos': [x, y, z], 'nbt': {'id': kind}})

    def save(self, name):
        palette, blocks = {}, []
        for (x, y, z), (block, nbt) in sorted(self.blocks.items(), key=lambda e: (e[0][1], e[0][2], e[0][0])):
            entry = {'pos': [x, y, z], 'state': palette.setdefault(block, len(palette))}
            if nbt: entry['nbt'] = nbt
            blocks.append(entry)
        out = io.BytesIO(); out.write(b'\x0a\0\0')
        write_payload(out, {'DataVersion': DATA_VERSION, 'size': list(self.size), 'palette': [state(p) for p in palette], 'blocks': blocks, 'entities': self.entities})
        path = os.path.join(OUT, *name.split('/')) + '.nbt'
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'wb') as raw, gzip.GzipFile(filename='', mode='wb', fileobj=raw, mtime=0) as fh: fh.write(out.getvalue())

def state(text):
    name, _, rest = text.partition('[')
    if ':' not in name: name = 'minecraft:' + name
    tag = {'Name': name}
    if rest: tag['Properties'] = dict(p.split('=') for p in rest[:-1].split(','))
    return tag

AIR = 'air'
OUR = 'aetherworks:'
BRICKS, POLISHED, ROCK, RUST, ASH = OUR + 'tarnstone_bricks', OUR + 'polished_tarnstone', OUR + 'tarnstone', OUR + 'rust_plate', OUR + 'ash_soil'
WALL, SLAB, PLANKS, SLUDGE = OUR + 'tarnstone_brick_wall', OUR + 'tarnstone_brick_slab', OUR + 'hushwood_planks', OUR + 'tarn_sludge'
LOG, EYE, CHAIN = OUR + 'hushwood_log', 'crying_obsidian', 'chain[axis=y]'
LAMP, HANGING = 'soul_lantern[hanging=false]', 'soul_lantern[hanging=true]'

def stairs(facing, half='bottom'): return OUR + 'tarnstone_brick_stairs[facing=%s,half=%s,shape=straight]' % (facing, half)
def conduit(axis): return OUR + 'dead_conduit[axis=%s]' % axis
def mixed(r, *choices):
    """A material that is a random pick for each block. Name a block twice to make it likelier."""
    return lambda *p: r.choice(choices)

# ---- The Last Well ----

# The way round the pillar of the stair, seen from its middle, with the direction in which each step rises.
STEPS = [(1, 0, 'south'), (1, 1, 'south'), (0, 1, 'west'), (-1, 1, 'west'), (-1, 0, 'north'), (-1, -1, 'north'), (0, -1, 'east'), (1, -1, 'east')]

def flight(t, cx, y0, cz, r, walls=True):
    """One turn of the stair: eight steps, eight blocks high."""
    for y in range(y0, y0 + 8):
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                edge = max(abs(dx), abs(dz)) == 2
                if edge and walls: t.set(cx + dx, y, cz + dz, r.choice((BRICKS, BRICKS, BRICKS, POLISHED)))
                elif not edge: t.set(cx + dx, y, cz + dz, POLISHED if dx == dz == 0 else AIR)
    for i, (dx, dz, facing) in enumerate(STEPS): t.set(cx + dx, y0 + i, cz + dz, stairs(facing))
    # Something to see by.
    t.set(cx, y0 + 3, cz, EYE); t.set(cx, y0 + 7, cz, EYE)

def shaft():
    t = Template(5, 8, 5); flight(t, 2, 0, 2, random.Random('well shaft')); return t

ARENA, ROUND = 41, 17.5

def arena():
    """A round hall under a dome. The stair comes down in one corner; a passage leads from there into the hall."""
    r, t, c = random.Random('well arena'), Template(ARENA, 24, ARENA), 20
    inside = set()
    for x in range(ARENA):
        for z in range(ARENA):
            d = math.hypot(x - c, z - c)
            if d > ROUND: continue
            top = 9 + 13 * math.sqrt(1 - (d / 17.6) ** 2)
            inside.update((x, y, z) for y in range(1, 23) if y < top)
    # A hollow in the wall on each of the four sides.
    for a in range(-1, 2):
        for b in range(1, 5):
            for s in (-18, 18): inside.add((c + a, b, c + s)); inside.add((c + s, b, c + a))
    passage = {(x, y, z) for x in range(7, 16) for y in range(1, 4) for z in range(3, 6)}
    inside |= passage
    for x, y, z in inside:
        for dx in range(-1, 2):
            for dy in range(-1, 2):
                for dz in range(-1, 2):
                    p = (x + dx, y + dy, z + dz)
                    if p not in inside: t.set(*p, r.choice((BRICKS, BRICKS, BRICKS, POLISHED, ROCK)))
    for p in inside: t.set(*p, AIR)
    # Floor: rings and a cross, with the seal in the middle.
    for x in range(ARENA):
        for z in range(ARENA):
            d = math.hypot(x - c, z - c)
            if d > ROUND: continue
            ring = min(abs(d - 5), abs(d - 10), abs(d - 15)) < 0.5
            t.set(x, 0, z, POLISHED if ring or d < 2.3 else RUST if (x == c or z == c) else r.choice((BRICKS, BRICKS, ROCK)))
    for dx, dz in ((-3, -3), (3, -3), (-3, 3), (3, 3)): t.set(c + dx, 0, c + dz, EYE)
    # Pillars to hide behind. Every second one is broken.
    for i in range(8):
        a = math.tau * (i + .5) / 8; px, pz = round(c + 11.5 * math.cos(a)), round(c + 11.5 * math.sin(a))
        for dx in (0, 1):
            for dz in (0, 1):
                height = 23 if i % 2 == 0 else 4 + r.randint(0, 2)
                for y in range(1, height):
                    if t.get(px + dx, y, pz + dz) == AIR: t.set(px + dx, y, pz + dz, EYE if y == 3 and dx == dz else BRICKS)
        if i % 2: t.set(px, 7, pz, LAMP); t.set(px, 6, pz, BRICKS)
    # Lamps on chains.
    for dx, dz in ((-6, 0), (6, 0), (0, -6), (0, 6)):
        y = max(y for y in range(1, 23) if t.get(c + dx, y, c + dz) == AIR)
        for i in range(y, 9, -1): t.set(c + dx, i, c + dz, CHAIN)
        t.set(c + dx, 9, c + dz, HANGING)
    # What the boss sleeps under. The block belongs to another feature and is air while that is missing.
    t.set(c, 1, c, OUR + 'well_seal')
    for y in (0, 8, 16): flight(t, 4, y, 4, r)
    for x in range(2, 7):
        for z in range(2, 7):
            if max(abs(x - 4), abs(z - 4)) < 2 and t.get(x, 0, z) == AIR: t.set(x, 0, z, BRICKS)
    t.fill(6, 1, 4, 6, 3, 4, AIR)
    t.chest(9, 1, 3, 'south', 'last_well'); t.chest(12, 1, 5, 'north', 'last_well')
    t.set(8, 1, 5, LAMP)
    return t

def head():
    """The small house over the stair. Its lowest layer replaces the ground."""
    r, t, c = random.Random('well head'), Template(11, 9, 11), 5
    t.fill(0, 1, 0, 10, 8, 10, AIR)
    t.fill(0, 0, 0, 10, 0, 10, mixed(r, BRICKS, BRICKS, BRICKS, POLISHED, ROCK))
    dx, dz, facing = STEPS[0]; t.set(c + dx, 0, c + dz, stairs(facing))
    for dx, dz, _ in STEPS[5:]: t.set(c + dx, 0, c + dz, AIR)
    for p in [(x, -2) for x in range(-2, 3)] + [(-2, -1), (2, -1), (2, 0), (-1, 0), (0, 0)]: t.set(c + p[0], 1, c + p[1], WALL)
    for x in (1, 9):
        for z in (1, 9):
            for y in range(1, 5): t.set(x, y, z, POLISHED if y == 1 else BRICKS)
    for i in range(11):
        for x, z in ((i, 0), (i, 10), (0, i), (10, i)): t.set(x, 5, z, SLAB + '[type=bottom]')
    t.fill(1, 5, 1, 9, 5, 9, lambda x, y, z: BRICKS if x in (1, 9) or z in (1, 9) else AIR)
    t.fill(2, 6, 2, 8, 6, 8, lambda x, y, z: BRICKS if (x in (2, 8) or z in (2, 8)) and r.random() < .85 else AIR)
    t.fill(3, 7, 3, 7, 7, 7, lambda x, y, z: POLISHED if x in (3, 7) or z in (3, 7) else BRICKS)
    t.set(c, 8, c, LAMP)
    for y in (6, 5): t.set(c, y, c, CHAIN)
    t.set(c, 4, c, HANGING)
    for x, z in ((1, 5), (5, 9)): t.set(x, 1, z, ROCK)
    return t

# ---- The Drowned Foundry ----

def foundry():
    r, t = random.Random('drowned foundry'), Template(25, 14, 25)
    t.fill(0, 0, 0, 24, 0, 24, mixed(r, BRICKS, BRICKS, POLISHED, ROCK))
    t.fill(1, 1, 1, 23, 13, 23, AIR)
    for i in range(25):
        for x, z in ((i, 0), (i, 24), (0, i), (24, i)):
            pier = i % 6 == 0
            top = 11 if pier else 7 + int(2.2 * math.sin(i * .7 + x * .3) + r.random() * 1.5)
            for y in range(1, 14): t.set(x, y, z, (POLISHED if pier else r.choice((BRICKS, BRICKS, BRICKS, ROCK, RUST))) if y <= top else AIR)
    # Tall windows above the sludge outside, and two gates that it presses against.
    for i in range(3, 24, 6):
        for x, z in ((i, 0), (i, 24), (0, i), (24, i)): t.fill(x, 5, z, x, 7, z, AIR)
    for z in (0, 24): t.fill(11, 1, z, 13, 4, z, AIR)
    # Beams, some of them broken.
    for x in (6, 12, 18):
        for z in range(1, 24):
            if r.random() < .72: t.set(x, 11, z, LOG + '[axis=z]')
    for x in (6, 18):
        for z in (6, 18): t.fill(x, 1, z, x, 10, z, POLISHED)
    # Two channels full of sludge.
    for x0 in (3, 19):
        t.fill(x0 - 1, 1, 7, x0 + 3, 1, 17, lambda x, y, z: BRICKS if x in (x0 - 1, x0 + 3) or z in (7, 17) else SLUDGE)
    # A forge that has burst: a few casings are left.
    t.fill(10, 1, 10, 14, 1, 14, RUST)
    for p in ((10, 2, 10), (14, 2, 10), (14, 2, 14), (10, 3, 10)): t.set(*p, OUR + 'forge_casing')
    for p in ((10, 2, 14), (11, 2, 10), (12, 2, 14), (14, 3, 10), (10, 2, 12)): t.set(*p, RUST)
    for p in ((12, 1, 12), (11, 1, 12), (12, 1, 11), (13, 1, 12), (12, 1, 13)): t.set(*p, 'magma_block')
    # Rubble that serves as a stair up to the windows.
    for i in range(5):
        for w in range(2): t.fill(1 + i, 1, 21 + w, 1 + i, 5 - i, 21 + w, ROCK if (i + w) % 3 else BRICKS)
    for z in (4, 20):
        for x in range(8, 17):
            if r.random() < .8: t.set(x, 1, z, conduit('x'))
    for x, z in ((8, 8), (16, 16)): t.set(x, 1, z, LAMP)
    for x, z in ((12, 6), (12, 18)):
        if t.get(x, 11, z) != LOG + '[axis=z]': t.set(x, 11, z, LOG + '[axis=z]')
        t.set(x, 10, z, CHAIN); t.set(x, 9, z, HANGING)
    t.chest(22, 1, 2, 'west', 'drowned_foundry'); t.chest(2, 1, 2, 'east', 'drowned_foundry')
    t.entity(9, 1, 16, OUR + 'slagwalker'); t.entity(16, 1, 8, OUR + 'slagwalker')
    return t

# ---- The Rusted Outpost ----

HOUSES = 'aetherworks:rusted_outpost/houses'

def yard():
    """The middle: paved ground and a watchtower. A house can join on each side."""
    r, t = random.Random('outpost yard'), Template(13, 12, 13)
    t.fill(0, 1, 0, 12, 11, 12, AIR)
    t.fill(0, 0, 0, 12, 0, 12, mixed(r, BRICKS, RUST, ASH, ROCK))
    for x in (4, 8):
        for z in (4, 8): t.fill(x, 1, z, x, 9, z, LOG + '[axis=y]')
    t.fill(4, 7, 4, 8, 7, 8, lambda x, y, z: AIR if (x, z) == (5, 5) else PLANKS)
    for i in range(4, 9):
        for x, z in ((i, 4), (i, 8), (4, i), (8, i)):
            if t.get(x, 8, z) == AIR and r.random() < .85: t.set(x, 8, z, OUR + 'tarnstone_wall')
    for i in range(3, 10):
        for j in range(3, 10):
            if r.random() < .8: t.set(i, 10, j, OUR + 'hushwood_slab[type=bottom]')
    for y in range(1, 8): t.set(5, y, 5, 'ladder[facing=south]'); t.set(5, y, 4, PLANKS)
    t.set(6, 9, 6, HANGING)
    t.chest(7, 8, 7, 'north', 'rusted_outpost')
    for x, z in ((1, 1), (11, 1), (1, 11), (11, 11)): t.set(x, 1, z, WALL); t.set(x, 2, z, LAMP)
    for x, z, side in ((6, 0, 'north'), (12, 6, 'east'), (6, 12, 'south'), (0, 6, 'west')): t.jigsaw(x, 0, z, side, HOUSES, BRICKS)
    return t

def house(seed, w, h, d):
    """A floor, four worn walls and a way in at the north side, where the yard lies."""
    r, t, door = random.Random(seed), Template(w, h, d), w // 2
    t.fill(0, 1, 0, w - 1, h - 1, d - 1, AIR)
    t.fill(0, 0, 0, w - 1, 0, d - 1, mixed(r, BRICKS, BRICKS, RUST, ROCK))
    for x in range(w):
        for z in range(d):
            if x not in (0, w - 1) and z not in (0, d - 1): continue
            corner = x in (0, w - 1) and z in (0, d - 1)
            top = h - 2 if corner else h - 2 - r.choice((0, 0, 0, 1, 2))
            t.fill(x, 1, z, x, top, z, POLISHED if corner else mixed(r, BRICKS, BRICKS, RUST, ROCK))
    t.fill(door, 1, 0, door, 3, 0, AIR)
    t.jigsaw(door, 0, 0, 'north', 'minecraft:empty', BRICKS)
    return r, t

def workshop():
    r, t = house('outpost workshop', 9, 7, 9)
    for x in range(9):
        for z in range(9):
            if r.random() < .7: t.set(x, 6, z, SLAB + '[type=bottom]')
    t.set(2, 1, 6, 'smithing_table'); t.set(3, 1, 7, 'anvil[facing=east]'); t.set(6, 1, 6, 'blast_furnace[facing=north,lit=false]')
    t.fill(1, 1, 3, 1, 1, 5, conduit('z')); t.set(4, 1, 7, LAMP)
    t.chest(7, 1, 7, 'west', 'rusted_outpost')
    return t

def store():
    r, t = house('outpost store', 7, 6, 9)
    for x in range(7):
        for z in range(9):
            if r.random() < .8: t.set(x, 5, z, OUR + 'hushwood_slab[type=bottom]')
    for z in (3, 5, 7):
        for x in (1, 5):
            if r.random() < .8: t.set(x, 1, z, 'barrel[facing=up,open=false]')
            if r.random() < .4: t.set(x, 2, z, PLANKS)
    t.set(3, 4, 4, HANGING); t.set(3, 5, 4, PLANKS)
    t.chest(3, 1, 7, 'north', 'rusted_outpost')
    return t

def chimney():
    r, t = house('outpost chimney', 7, 12, 7)
    for y in range(6, 11):
        for x in range(7):
            for z in range(7): t.set(x, y, z, AIR)
    t.fill(1, 1, 1, 5, 4, 5, AIR)
    for y in range(1, 12):
        for x in range(2, 5):
            for z in range(3, 6):
                if (x, z) != (3, 4) and not (y > 9 and r.random() < .4): t.set(x, y, z, r.choice((BRICKS, BRICKS, RUST)))
    t.set(3, 1, 3, 'iron_bars[east=true,west=true]'); t.set(3, 1, 4, 'magma_block')
    return t

def wall():
    r, t = random.Random('outpost wall'), Template(11, 6, 5)
    t.fill(0, 1, 0, 10, 5, 4, AIR)
    t.fill(0, 0, 0, 10, 0, 4, mixed(r, BRICKS, RUST, ASH))
    for x in range(11):
        top = 5 if x in (0, 10) else 1 + int(1.7 + 1.7 * math.cos(x * .9))
        t.fill(x, 1, 3, x, top, 3, mixed(r, BRICKS, BRICKS, ROCK))
    t.fill(2, 1, 1, 7, 1, 1, conduit('x')); t.set(9, 1, 1, LAMP)
    t.jigsaw(5, 0, 0, 'north', 'minecraft:empty', BRICKS)
    return t

ALL = {'last_well/shaft': shaft, 'last_well/arena': arena, 'last_well/head': head, 'drowned_foundry': foundry, 'rusted_outpost/yard': yard, 'rusted_outpost/workshop': workshop,
       'rusted_outpost/store': store, 'rusted_outpost/chimney': chimney, 'rusted_outpost/wall': wall}

def generate():
    for name, build in ALL.items(): build().save(name)

if __name__ == '__main__':
    generate()
