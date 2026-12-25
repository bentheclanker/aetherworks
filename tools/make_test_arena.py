"""Writes the empty stone-floored structures that game tests run in."""
import gzip, os, struct

def name(s): b = s.encode(); return struct.pack('>H', len(b)) + b
def tag(t, n, payload): return bytes([t]) + name(n) + payload
def ints(vals): return b'\x03' + struct.pack('>i', len(vals)) + b''.join(struct.pack('>i', v) for v in vals)

# Minecraft puts the structure one block above the test origin, so the floor is at relative y = 1 and tests build from y = 2.
def arena(w, h, d):
    blocks = [tag(9, 'pos', ints([x, 0, z])) + tag(3, 'state', struct.pack('>i', 0)) + b'\0' for x in range(w) for z in range(d)]
    body = tag(3, 'DataVersion', struct.pack('>i', 3955))
    body += tag(9, 'size', ints([w, h, d]))
    body += tag(9, 'palette', b'\x0a' + struct.pack('>i', 1) + tag(8, 'Name', name('minecraft:smooth_stone')) + b'\0')
    body += tag(9, 'blocks', b'\x0a' + struct.pack('>i', len(blocks)) + b''.join(blocks))
    body += tag(9, 'entities', b'\x0a' + struct.pack('>i', 0))
    return b'\x0a' + name('') + body + b'\0'

out = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'data', 'aetherworks', 'structure')
os.makedirs(out, exist_ok=True)
for n, size in {'arena': (9, 6, 9), 'arena_large': (17, 12, 17), 'arena_tall': (17, 20, 17)}.items():
    with open(os.path.join(out, n + '.nbt'), 'wb') as f:
        f.write(gzip.compress(arena(*size), mtime=0))
