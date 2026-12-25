"""Conveyor belts and their devices. Belts travel towards the top of the picture."""
import math, os
from texlib import *

IRON, BRASS, DURAL, TEAL = ramp(0x8E979E), ramp(0xC9963C), ramp(0xA9B7C4), ramp(0x3FC9B8)
DARK = rgb(0x17191D)
# Belt cloth, then the ribs across it and their edge.
PLAIN = dict(rail=IRON, cloth=rgb(0x35373D), rib=rgb(0x55585F), edge=rgb(0x26282D))
FAST = dict(rail=BRASS, cloth=rgb(0x2B3440), rib=rgb(0x3FA79C), edge=rgb(0x1E2530))
PERIOD = 8

def cloth(look, phase, x, y):
    """Colour of the belt, where phase is how far along it the pixel is."""
    p = phase % PERIOD
    c = look['rib'] if p < 1.5 else look['edge'] if p < 2.5 else look['cloth']
    # A little wear, fixed to the belt so that it travels with it.
    grain = (int(p) * 7 + int(x) * 13) % 5
    return shade(c, 1.06 if grain == 0 else 0.94 if grain == 3 else 1)

def straight(look, shift):
    img = new()
    for y in range(16):
        for x in range(16):
            if x in (0, 15): c = look['rail'][3 if x == 0 else 2]
            elif x in (1, 14): c = look['rail'][0]
            else: c = cloth(look, y + shift - abs(x - 7.5) * 0.5 + 16, x, y)
            img.putpixel((x, y), c + (255,))
    # Rivets on the rails.
    for y in (3, 11):
        for x in (0, 15): img.putpixel((x, y), look['rail'][4] + (255,))
    return img

def corner(look, shift):
    """From the left edge round to the top edge."""
    img = new()
    for y in range(16):
        for x in range(16):
            r, turn = math.hypot(x + 0.5, y + 0.5), math.atan2(x + 0.5, y + 0.5) / (math.pi / 2)
            if r > 16.6: c = look['rail'][1] if (x + y) % 2 else look['rail'][2]
            elif r > 15: c = look['rail'][3]
            elif r > 14: c = look['rail'][0]
            elif r < 1.2: c = look['rail'][3]
            elif r < 2.2: c = look['rail'][0]
            else: c = cloth(look, 48 - turn * 16 + shift - abs(r - 8) * 0.4, r, 0)
            img.putpixel((x, y), c + (255,))
    return img

def animate(make, look, step, path):
    """One frame a tick, without blending, so that the surface keeps pace with what lies on it."""
    frames = [make(look, i * step) for i in range(PERIOD // step)]
    sheet = new(16, 16 * len(frames))
    for i, f in enumerate(frames): sheet.paste(f, (0, 16 * i))
    save(sheet, path)
    with open(os.path.join(ROOT, *path.split('/')) + '.png.mcmeta', 'w', newline='\n') as fh:
        fh.write('{"animation": {"frametime": 1}}\n')

def mirrored(make): return lambda look, shift: make(look, shift).transpose(0)  # left to right

# The lowest five rows are the side of a belt.
SIDE = [
    '4444444444444444',
    '3322332233223322',
    '2kk22kk22kk22kk2',
    '2kk22kk22kk22kk2',
    '1111111111111111']
END = [
    '4444444444444444',
    '3000000000000003',
    '20abbbbbbbbbba02',
    '20aaaaaaaaaaaa02',
    '1100000000000011']

def strip(rows, metal):
    p = {str(i): c for i, c in enumerate(metal)}
    p.update({'k': DARK, 'a': rgb(0x2B2D32), 'b': rgb(0x55585F)})
    body = noise(metal[2], 11, 0.05)
    lower = draw(['.' * 16] * 11 + rows, p)
    return paste(body, lower)

def panel(metal, seed):
    """Metal plate with a frame and rivets."""
    img = bevel(noise(metal[2], seed, 0.05), 1.4, 0.55)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((x, y), metal[4] + (255,)); img.putpixel((x, y + 1 if y < 8 else y - 1), metal[1] + (255,))
    return img

LOADER_TOP = [
    '................',
    '................',
    '.......yy.......',
    '......yYYy......',
    '.....yYYYYy.....',
    '....yYYYYYYy....',
    '...yYYyYYyYYy...',
    '...yYy.YY.yYy...',
    '...yy..YY..yy...',
    '.......YY.......',
    '......yYYy......',
    '......yYYy......',
    '......yyyy......',
    '................',
    '................',
    '................']
# An open mouth with a flap that pushes things out.
LOADER_FRONT = [
    '................',
    '................',
    '..4444444444444.',
    '..4kkkkkkkkkk31.',
    '..4kkkkkkkkkk31.',
    '..4kkkkkkkkkk31.',
    '..4kaaaaaaaak31.',
    '..4kabbbbbbak31.',
    '..4kabbbbbbak31.',
    '..4kaaaaaaaak31.',
    '..4kkkkkkkkkk31.',
    '..4kccccccccc31.',
    '..4kcccccccck31.',
    '..3333333333331.',
    '..1111111111111.',
    '................']
# Bars in front of the way in.
LOADER_BACK = [
    '................',
    '................',
    '..1111111111113.',
    '..1kkkkkkkkkk43.',
    '..1k3k3kk3k3k43.',
    '..1k3k3kk3k3k43.',
    '..1k3k3kk3k3k43.',
    '..1k3k3kk3k3k43.',
    '..1k3k3kk3k3k43.',
    '..1k3k3kk3k3k43.',
    '..1k3k3kk3k3k43.',
    '..1k3k3kk3k3k43.',
    '..1kkkkkkkkkk43.',
    '..1444444444443.',
    '..3333333333333.',
    '................']
LOADER_SIDE = [
    '................',
    '................',
    '................',
    '...1111111111...',
    '...1222222223...',
    '...12qqqqqq23...',
    '...12qQQQQq23...',
    '...12qQqqQq23...',
    '...12qQqqQq23...',
    '...12qQQQQq23...',
    '...12qqqqqq23...',
    '...1222222223...',
    '...1333333333...',
    '................',
    '................',
    '................']

def loader_palette():
    p = {str(i): c for i, c in enumerate(IRON)}
    p.update({'k': DARK, 'a': BRASS[1], 'b': BRASS[3], 'c': rgb(0x35373D), 'q': BRASS[2], 'Q': BRASS[3], 'y': BRASS[1], 'Y': BRASS[4]})
    return p

# In from below, out at the left, the top and the right. l, f and r are the three ways out.
WAYS = [
    '......kffk......',
    '.....kffffk.....',
    '....kffffffk....',
    '.....kkffkk.....',
    '......kffk......',
    '..kk..kffk..kk..',
    '.klk..kffk..krk.',
    'klllllkmmkrrrrrk',
    'klllllkmmkrrrrrk',
    '.klk..kiik..krk.',
    '..kk..kiik..kk..',
    '......kiik......',
    '......kiik......',
    '......kiik......',
    '......kiik......',
    '......kiik......']

def ways(metal, seed, left, front, right, middle):
    img = bevel(noise(metal[2], seed, 0.05), 1.35, 0.6)
    return paste(img, draw(WAYS, {'k': rgb(0x22262C), 'i': rgb(0x8A929A), 'l': rgb(left), 'f': rgb(front), 'r': rgb(right), 'm': rgb(middle)}))

def post(metal, lamp):
    """Sides of a post; its top is a lamp in the upper left corner of the picture."""
    img = noise(metal[2], 5, 0.05)
    for y in range(16):
        img.putpixel((0, y), metal[3] + (255,)); img.putpixel((2, y), metal[1] + (255,))
    for y in range(3):
        for x in range(3): img.putpixel((x, y), (metal[1] if (x, y) != (1, 1) else rgb(lamp)) + (255,))
    for x in range(3): img.putpixel((x, 7), rgb(lamp) + (255,))
    return img

def generate():
    for name, look, step in (('conveyor_belt', PLAIN, 1), ('fast_conveyor_belt', FAST, 2)):
        animate(straight, look, step, 'block/' + name)
        animate(corner, look, step, 'block/%s_left' % name)
        animate(mirrored(corner), look, step, 'block/%s_right' % name)
        save(strip(SIDE, look['rail']), 'block/%s_side' % name)
        save(strip(END, look['rail']), 'block/%s_end' % name)
    p = loader_palette()
    for part, rows in (('top', LOADER_TOP), ('front', LOADER_FRONT), ('back', LOADER_BACK), ('side', LOADER_SIDE)):
        save(paste(panel(IRON, 21), draw(rows, p)), 'block/belt_loader_' + part)
    save(ways(DURAL, 31, 0x3FC9B8, 0x3FC9B8, 0x3FC9B8, 0xD2FFF6), 'block/belt_splitter')
    save(ways(DURAL, 32, 0x4C8FE0, 0xF2C84B, 0xE0584C, 0xFFFFFF), 'block/belt_sorter')
    save(post(BRASS, 0x9AF5E8), 'block/belt_splitter_post')
    save(post(BRASS, 0xFFE58A), 'block/belt_sorter_post')
    save(strip(SIDE, DURAL), 'block/belt_device_side')
