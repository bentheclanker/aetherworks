"""Writes the arena of the Crucible to data/aetherworks/structure/. Usage: python tools/structures/finale.py

The numbers of CrucibleArena.java: the valves and the gate stand at VALVES and GATE there, parts of the floor between
9.5 and 24.5 blocks from the middle can fall, and the layer with the most blocks is the floor. Only tiles and inlays fall.
Nothing may stick out below the floor where somebody could land on it: what hangs there gets narrower downwards."""
import math, random
from tarnish import Template, OUR

R, DOWN, UP = 30, 14, 14
TILE, INLAY = OUR + 'crucible_tile[cracked=false]', OUR + 'crucible_inlay[cracked=false]'
FRAME, LIGHT = OUR + 'crucible_frame', OUR + 'crucible_light'
VALVES, GATE = ((0, -27), (27, 0), (0, 27), (-27, 0)), (10, 24)
PILLARS = [(x, z) for x in (-12, 12) for z in (-12, 12)]
SEGMENTS = 12

def arena():
    r, t = random.Random(77), Template(2 * R + 1, DOWN + UP + 1, 2 * R + 1)
    def put(x, y, z, block): t.set(x + R, y + DOWN, z + R, block)

    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            far, angle = math.hypot(x, z), (math.atan2(z, x) / math.tau + 0.5) * SEGMENTS
            if far > R + 0.3: continue
            seam = abs(angle - round(angle)) * math.tau / SEGMENTS * far < 0.55
            block = TILE
            if far >= 28.6: block = FRAME
            elif 24.5 < far < 25.6 or 8.5 <= far < 9.5: block = FRAME
            elif seam and far >= 9.5: block = INLAY
            elif 16.5 <= far < 17.4 or 4.5 <= far < 5.4: block = INLAY
            elif far < 1.5: block = INLAY
            put(x, 0, z, block)
            # The middle hangs down as a solid cone, the rim as a thin keel.
            for y in range(1, 13):
                if far < 9.4 - y * 0.75: put(x, -y, z, LIGHT if far < 0.5 and y > 8 else FRAME)
            if 25.6 <= far <= 28.6: put(x, -1, z, FRAME)
            if 26.4 <= far <= 27.8: put(x, -2, z, FRAME)

    # Light in the floor, where it never falls.
    for i in range(24):
        a = math.tau * (i + 0.5) / 24
        put(round(9.05 * math.cos(a)), 0, round(9.05 * math.sin(a)), LIGHT)
        put(round(25.1 * math.cos(a)), 0, round(25.1 * math.sin(a)), LIGHT)

    for i, (px, pz) in enumerate(PILLARS):
        for x in range(px - 1, px + 2):
            for z in range(pz - 1, pz + 2):
                corner, middle = x != px and z != pz, x == px and z == pz
                height = 9 + (i * 2) % 5 - (r.randrange(3) if not middle else 0)
                for y in range(-5, height):
                    if y < 0 and not middle and (y < -2 or corner): continue
                    put(x, y, z, FRAME if corner or y <= 0 or y in (1, 6) else LIGHT if middle or y == 4 else TILE)
        put(px, 9 + (i * 2) % 5, pz, LIGHT)

    # Broken spires on the rim, between the valves. Four more posts carry lamps.
    for i in range(16):
        a = math.tau * (i + 0.5) / 16
        x, z = round(29 * math.cos(a)), round(29 * math.sin(a))
        height = r.choice((3, 4, 6, 9, 11)) if i % 2 else 2
        for y in range(1, height + 1): put(x, y, z, FRAME)
        put(x, height + 1, z, LIGHT)
    for x, z in VALVES:
        put(x, 1, z, OUR + 'coolant_valve[mode=shut]')
        for side in (-2, 2):
            sx, sz = (x + side, z) if x == 0 else (x, z + side)
            put(sx, 0, sz, LIGHT)
    gx, gz = GATE
    put(gx, 1, gz, OUR + 'crucible_gate[open=false]')
    for x, z in ((gx - 1, gz + 1), (gx + 2, gz)):
        for y in range(1, 5): put(x, y, z, FRAME if y < 4 else LIGHT)
    t.save('crucible_arena')

if __name__ == '__main__':
    arena()
