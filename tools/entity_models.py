"""Finds the boxes of entity models that say how they are to be painted, and gives each a place on the texture.

A box looks like this in the model: .texOffs(0, 0).addBox(x, y, z, width, height, depth) // style
Usage: python tools/entity_models.py <model.java> [...]    writes new places for all boxes into the files
"""
import os, re, sys

MODELS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'java', 'com', 'aetherworks', 'client', 'tarnish', 'entity')
BOX = re.compile(r'texOffs\((\d+), (\d+)\)\.addBox\(([^()]*)\)(\s*(?://|/\*) )(\w+)')

def _size(args):
    w, h, d = (int(a) for a in args.split(',')[3:6])
    return w, h, d

def boxes(path):
    """Size of the texture and a list of (style, (u, v, width, height, depth)) in the order of the file."""
    text = open(os.path.join(MODELS, path), encoding='utf-8').read()
    size = tuple(int(n) for n in re.search(r'LayerDefinition\.create\(mesh, (\d+), (\d+)\)', text).groups())
    assert text.count('.addBox(') == len(BOX.findall(text)), path + ': a box without a style'
    return size, [(m[5], (int(m[1]), int(m[2])) + _size(m[3])) for m in BOX.finditer(text)]

def pack(path):
    full = os.path.join(MODELS, path)
    text = open(full, encoding='utf-8').read()
    (width, height), found = boxes(path)
    order = sorted(range(len(found)), key=lambda i: (-(found[i][1][3] + found[i][1][4]), -(found[i][1][2] + found[i][1][4]), i))
    # Always as far up, then as far left, as there is room.
    used = [[False] * width for _ in range(height)]
    places = {}
    for i in order:
        _, _, w, h, d = found[i][1]
        need_w, need_h = 2 * (w + d), h + d
        spot = next(((u, v) for v in range(height - need_h + 1) for u in range(width - need_w + 1)
                     if not (used[v][u] or used[v + need_h - 1][u + need_w - 1] or used[v][u + need_w - 1] or used[v + need_h - 1][u])
                     and not any(any(used[y][u:u + need_w]) for y in range(v, v + need_h))), None)
        if spot is None: raise SystemExit('%s: no room for box %d %s' % (path, i, found[i]))
        places[i] = spot
        for y in range(spot[1], spot[1] + need_h): used[y][spot[0]:spot[0] + need_w] = [True] * need_w
    count = iter(range(len(found)))
    text = BOX.sub(lambda m: 'texOffs(%d, %d).addBox(%s)%s%s' % (*places[next(count)], m[3], m[4], m[5]), text)
    open(full, 'w', encoding='utf-8', newline='\n').write(text)
    print(path, len(found), 'boxes, filled', max(y for y in range(height) if any(used[y])) + 1, 'of', height, 'rows')

if __name__ == '__main__':
    for name in sys.argv[1:]: pack(name)
