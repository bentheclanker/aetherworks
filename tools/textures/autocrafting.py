"""Blueprints and the blocks of autocrafting."""
from texlib import *
from archive import block

# A rolled sheet, blue with a pale plan of a gear, curled at the top and the foot
BLUEPRINT = [
    '................',
    '..0000000000....',
    '.0ddeeeeeeed0...',
    '.0d0eeeeeeeed0..',
    '..00bbbbbbbbb0..',
    '...0bbwbwbwbb0..',
    '...0bwbwwwbwb0..',
    '...0bbwwbwwbb0..',
    '...0bwwbbbwwb0..',
    '...0bbwwbwwbb0..',
    '...0bwbwwwbwb0..',
    '...0bbwbwbwbb0..',
    '...0aaaaaaaaa00.',
    '...0deeeeeeed0d0',
    '....0deeeeeeedd0',
    '.....0000000000.']

# The same sheet before anything is drawn on it.
BLANK = [row if n < 4 or n > 11 else '...0' + 'b' * 9 + '0' + row[14:] for n, row in enumerate(BLUEPRINT)]

# A desk of orders: a plan on a board, with a lamp that says that work is going on.
FOREMAN = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd1aaaaaaaaaaaa1a',
    'd1akkkkkkkkkkd1a',
    'd1akGkkkkOOkkd1a',
    'd1akGGGGkOOkkd1a',
    'd1akGkkGkkkkkd1a',
    'd1akGkkGGGGkkd1a',
    'd1akGkkkkkGkkd1a',
    'd1akHHkkkHHkkd1a',
    'd1akHHkkkHHkkd1a',
    'd1akkkkkkkkkkd1a',
    'd1addddddddddd1a',
    'd12vgvgkkgvgv21a',
    'd111111111111p1a',
    'caaaaaaaaaaaaaaa']
# A crafting grid between two arms.
ASSEMBLER = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd1aaaaaaaaaaaa1a',
    'd1akkkkkkkkkkd1a',
    'd1akpqkkkkqpkd1a',
    'd1akkpqkkqpkkd1a',
    'd1akkkpGGpkkkd1a',
    'd1akkkGHHGkkkd1a',
    'd1akkkGHHGkkkd1a',
    'd1akkkkGGkkkkd1a',
    'd1akvkvkkvkvkd1a',
    'd1akg44444434d1a',
    'd1addddddddddd1a',
    'd12vgvgkkgvgv21a',
    'd111111111111p1a',
    'caaaaaaaaaaaaaaa']
# A brain of light: rings around a bright point, always on.
PLANNING = [
    'dddddddddddddddc',
    'dqp1222222221pqa',
    'dp1aaaaaaaaaa1pa',
    'd1akkkkVVkkkkd1a',
    'd2akkVVkkVVkkd1a',
    'd2akVkkkkkkVkd1a',
    'd2akVkkGGkkVkd1a',
    'd2aVkkGHHGkkVd1a',
    'd2aVkkGHHGkkVd1a',
    'd2akVkkGGkkVkd1a',
    'd2akVkkkkkkVkd1a',
    'd2akkVVkkVVkkd1a',
    'd1akkkkWWkkkkd1a',
    'dp1dddddddddd1pa',
    'dqp1111111111pqa',
    'caaaaaaaaaaaaaaa']

def generate():
    colours = {**{str(i): c for i, c in enumerate([rgb(0x121A33)])}, **{k: rgb(v) for k, v in
               dict(a=0x24407F, b=0x2F56A8, d=0x4C78CC, e=0x7DA6EA, w=0xDCEBFF).items()}}
    save(draw(BLUEPRINT, colours), 'item/blueprint')
    save(draw(BLANK, colours), 'item/blueprint_blank')
    for name, rows in (('foreman', FOREMAN), ('assembler', ASSEMBLER)):
        save(block(rows, False), 'block/archive_' + name)
        save(block(rows), 'block/archive_%s_on' % name)
    save(block(PLANNING), 'block/planning_core')
