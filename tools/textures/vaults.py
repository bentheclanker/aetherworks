"""Giant tanks and batteries: casing, controllers, valve, terminal and cells."""
from texlib import *

PLATE, STEEL, BRASS = ramp(0xB4C3CC), ramp(0x67757F), ramp(0xD9A441)
INK = rgb(0x14171D)

# Pale duralumin plates with a thin steel seam, calm enough for walls thirty blocks wide.
CASING = [
    'c444444444444443',
    '4333333333333321',
    '43q333333333q321',
    '4333333333333321',
    '4333222222223321',
    '4332333333334321',
    '4332333333334321',
    '4332333333334321',
    '4332333333334321',
    '4332333333334321',
    '4332333333334321',
    '4333444444443321',
    '4333333333333321',
    '43q333333333q321',
    '4222222222222221',
    '311111111111111b']

# A round gauge glass, half full while it works.
TANK = [
    'dddddddddddddddc',
    'dcccccccccccccba',
    'dcb1111111111cba',
    'dc1234qqqq4321ba',
    'dc13qqkkkkpp21ba',
    'dc14qkkkkkkp21ba',
    'dc1qkkhkkkkkp1ba',
    'dc1qkhkkkkkkp1ba',
    'dc1qkwWwwWWwp1ba',
    'dc1qkwwwwwwwp1ba',
    'dc14qwwvwwwp21ba',
    'dc13qqvvvvpp21ba',
    'dc1222pppp2221ba',
    'dcc1111111111cba',
    'dbbbbbbbbbbbbbba',
    'caaaaaaaaaaaaaaa']

# A column of charge between two brass poles.
BATTERY = [
    'dddddddddddddddc',
    'dcccccccccccccba',
    'dcb1111111111cba',
    'dc1234qqqp4321ba',
    'dc13kkkkkkkk21ba',
    'dc13kggHHggk21ba',
    'dc13kkkkkkkk21ba',
    'dc1qkgHHHHgkp1ba',
    'dc1qkkkkkkkkp1ba',
    'dc1qkgHHHHgkp1ba',
    'dc13kkkkkkkk21ba',
    'dc13kggHHggk21ba',
    'dc13kkkkkkkk21ba',
    'dcc111qqqp111cba',
    'dbbbbbbbbbbbbbba',
    'caaaaaaaaaaaaaaa']

VALVE = [
    'dddddddddddddddc',
    'dcccccccccccccba',
    'dcb1111111111cba',
    'dc12dddddddd21ba',
    'dc1dcccccccca1ba',
    'dc1dckkkkkkba1ba',
    'dc1dckkwwkkba1ba',
    'dc1dckwWWwkba1ba',
    'dc1dckwWWwkba1ba',
    'dc1dckkwwkkba1ba',
    'dc1dckkkkkkba1ba',
    'dc1dcbbbbbbba1ba',
    'dc12aaaaaaaa21ba',
    'dcc1111111111cba',
    'dbbbbbbbbbbbbbba',
    'caaaaaaaaaaaaaaa']

TERMINAL = [
    'dddddddddddddddc',
    'dcccccccccccccba',
    'dcb1111111111cba',
    'dc12qqqqqqqp21ba',
    'dc1qkkkkkkkkp1ba',
    'dc1qkkkggkkkp1ba',
    'dc1qkkgHHgkkp1ba',
    'dc1qkgHHHHgkp1ba',
    'dc1qkgHHHHgkp1ba',
    'dc1qkkgHHgkkp1ba',
    'dc1qkkkggkkkp1ba',
    'dc1qkkkkkkkkp1ba',
    'dc12pppppppp21ba',
    'dcc1111111111cba',
    'dbbbbbbbbbbbbbba',
    'caaaaaaaaaaaaaaa']

CELL_SIDE = [
    'dddddddddddddddc',
    'dqqqqqqqqqqqqqpa',
    'dcccccccccccccba',
    'dc433221kkkkccba',
    'dc433221kgGkccba',
    'dc433221kGHkccba',
    'dc433221kGHkccba',
    'dc433221kGHkccba',
    'dc433221kGHkccba',
    'dc433221kGHkccba',
    'dc433221kGHkccba',
    'dc433221kgGkccba',
    'dc433221kkkkccba',
    'dbbbbbbbbbbbbbba',
    'dqqqqqqqqqqqqqpa',
    'caaaaaaaaaaaaaaa']

DENSE_SIDE = [
    'dddddddddddddddc',
    'dqqqqqqqqqqqqqpa',
    'dcccccccccccccba',
    'dkkkkbkkkkbkkkka',
    'dkgGkbkgGkbkgGka',
    'dkGHkbkGHkbkGHka',
    'dkGHkbkGHkbkGHka',
    'dkGHkbkGHkbkGHka',
    'dkGHkbkGHkbkGHka',
    'dkGHkbkGHkbkGHka',
    'dkGHkbkGHkbkGHka',
    'dkgGkbkgGkbkgGka',
    'dkkkkbkkkkbkkkka',
    'dbbbbbbbbbbbbbba',
    'dqqqqqqqqqqqqqpa',
    'caaaaaaaaaaaaaaa']

CELL_TOP = [
    'dddddddddddddddc',
    'dcccccccccccccba',
    'dc33333333332cba',
    'dc34444444432cba',
    'dc344qqqqpp32cba',
    'dc34qkkkkkkp2cba',
    'dc34qkkgGkkp2cba',
    'dc34qkgHHGkp2cba',
    'dc34qkGHHgkp2cba',
    'dc34qkkGgkkp2cba',
    'dc34qkkkkkkp2cba',
    'dc333pppppp32cba',
    'dc22222222222cba',
    'dcbbbbbbbbbbbbba',
    'dbbbbbbbbbbbbbba',
    'caaaaaaaaaaaaaaa']

def palette(lit, plate=PLATE, frame=STEEL):
    p = {str(i): c for i, c in enumerate(plate)}
    p.update(zip('abcd', frame[1:]))
    p.update({'q': BRASS[3], 'p': BRASS[1], 'k': INK})
    on = {'v': 0x1F55A8, 'w': 0x2B7BD6, 'W': 0x7CC4FA, 'h': 0x4A6478, 'g': 0x1FA79B, 'G': 0x4FE3D0, 'H': 0xC4FFF4}
    off = {'v': 0x14171D, 'w': 0x1D2A38, 'W': 0x263B4E, 'h': 0x4A6478, 'g': 0x1D3A3F, 'G': 0x2A555A, 'H': 0x35686B}
    p.update({k: rgb(c) for k, c in (on if lit else off).items()})
    return p

def plated(rows, lit=False, **ramps):
    """A pixel map with a little grain, so that large walls are not flat."""
    img = draw(rows, palette(lit, **ramps))
    grain = noise(0x808080, 23, 0.04)
    for y in range(16):
        for x in range(16):
            r, g, b, a = img.getpixel((x, y))
            d = grain.getpixel((x, y))[0] - 128
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in (r, g, b)) + (a,))
    return img

def generate():
    save(plated(CASING), 'block/vault_casing')
    for rows, name in ((TANK, 'tank_controller_front'), (BATTERY, 'battery_controller_front'), (VALVE, 'vault_valve'), (TERMINAL, 'battery_terminal')):
        save(plated(rows), 'block/' + name)
        save(plated(rows, True), 'block/' + name + '_on')
    save(plated(CELL_SIDE, True), 'block/charge_cell_side')
    save(plated(CELL_TOP, True), 'block/charge_cell_top')
    dark = dict(plate=ramp(0x5A5470), frame=ramp(0x4A4660))
    save(plated(DENSE_SIDE, True, **dark), 'block/dense_charge_cell_side')
    save(plated(CELL_TOP, True, **dark), 'block/dense_charge_cell_top')
