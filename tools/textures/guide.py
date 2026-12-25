"""The guide book, and the background of the advancement screen."""
import random
from texlib import *

DARK, STEEL, BRASS, TEAL = 0x2B2F38, 0x4A5160, 0xC9973B, 0x4FE3D0


def book():
    b, t = ramp(BRASS), ramp(TEAL)
    cover = rgb(0x3A4152)
    p = {'o': (20, 18, 28), 'd': shade(cover, 0.62), 'c': cover, 'l': shade(cover, 1.28), 's': shade(cover, 0.8),
         'b': b[1], 'B': b[3], 'H': b[4], 'n': b[0],
         't': t[1], 'T': t[3], 'W': t[4], 'k': t[0],
         'p': (236, 224, 194), 'q': (196, 178, 138), 'r': (158, 138, 100)}
    return draw([
        "................",
        "..ooooooooooo...",
        ".oBHlllllllHBo..",
        ".odBllcTcllBcpo.",
        ".odlccTWTcccspo.",
        ".odlcTWWTTccsqo.",
        ".odlTTWTTTtcspo.",
        ".odlcTTTTtkcsqo.",
        ".odlccTTtkccspo.",
        ".odlcccTkcccsqo.",
        ".odBcccccccBspo.",
        ".onBBsssssBBbpo.",
        ".onddddddddddqo.",
        ".onpqpqpqpqpqro.",
        "..ooooooooooooo.",
        "................"], p)


def background():
    """Dark steel plate with brass rivets. Tiles in both directions."""
    img = noise(DARK, 41, 0.07)
    r = random.Random(7)
    for i in range(16):
        for (x, y, f) in ((i, 0, 0.55), (0, i, 0.55), (i, 1, 1.12), (1, i, 1.12)):
            img.putpixel((x, y), shade(rgb(DARK), f) + (255,))
    for x, y in ((3, 3), (13, 3), (3, 13), (13, 13)):
        img.putpixel((x, y), shade(rgb(BRASS), 0.75) + (255,))
        img.putpixel((x + 1, y + 1), shade(rgb(DARK), 0.5) + (255,))
    for _ in range(5):
        x, y = r.randrange(5, 11), r.randrange(3, 13)
        for d in range(3):
            img.putpixel((x + d, y), shade(rgb(DARK), 1.1) + (255,))
    return img


def generate():
    save(book(), 'item/aether_guide')
    save(background(), 'gui/advancements')
