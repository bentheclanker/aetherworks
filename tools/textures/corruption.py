"""Cleansing salt and the corruption gauge."""
from texlib import draw, ramp, rgb, save, shade


def salt():
    s = ramp(0xBFD6DE)
    pal = {'k': (52, 62, 84), 'a': s[1], 'b': s[2], 'c': s[3], 'd': (238, 247, 250), 'w': (255, 255, 255),
           't': rgb(0x2A9C93), 'T': rgb(0x4FE3D0), 'L': rgb(0xC6FFF4)}
    return draw([
        '................',
        '.........T......',
        '...w............',
        '............w...',
        '......kkkk......',
        '..T..kwdcck.....',
        '....kwddkkck....',
        '...kddckLTkbk.T.',
        '...kdcdkTtkck...',
        '..kwdddckkdcbk..',
        '..kddkcdddwcbk..',
        '.kdwkLkdcddcbak.',
        '.kddkTtkddcbcak.',
        'kdcddkkcdcdcbbak',
        'kcbbccbbcbbbaaak',
        '.kkkkkkkkkkkkkk.',
    ], pal)


def gauge():
    b = ramp(0xD9A441)
    pal = {'k': shade(rgb(0x3A2A18), 0.8), '1': b[1], '2': b[2], '3': b[3], '4': b[4],
           'd': rgb(0x1B1F2B), 'e': rgb(0x2B3242), 't': rgb(0x2A9C93), 'T': rgb(0x4FE3D0),
           'p': rgb(0x7A3FA8), 'P': rgb(0xC07BEA), 'm': rgb(0x8D6BB8), 'w': (240, 250, 250)}
    return draw([
        '......kkkk......',
        '.....k4332k.....',
        '......k32k......',
        '....kkkkkkkk....',
        '...k44333322k...',
        '..k44dddddd22k..',
        '.k44dTtmmpPd21k.',
        '.k4dTeeeewePd1k.',
        '.k3dTeeeweePd1k.',
        '.k3dteewweeed1k.',
        '.k3dte43eeepd1k.',
        '.k33dee1eeed11k.',
        '..k32dddddd11k..',
        '...k22222111k...',
        '....kkkkkkkk....',
        '................',
    ], pal)


def generate():
    save(salt(), 'item/cleansing_salt')
    save(gauge(), 'item/corruption_gauge')
