"""Desks, the Pocket Archive and their screens."""
from texlib import *
import archive

# Both desks have the casing of the archive around a wide screen, with a row of keys below it.
DESK = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd1aaaaaaaaaaaa1a',
    'd1akkkkkkkkkkd1a',
    'd1akGGkvvkGGkd1a',
    'd1akGGkvvkGGkd1a',
    'd1akkkkkkkkkkd1a',
    'd1akvvkGGkvvkd1a',
    'd1akvvkGGkvvkd1a',
    'd1akkkkkkkkkkd1a',
    'd1akHHHHHkkkkd1a',
    'd1adddddddddda1a',
    'd12222222222221a',
    'd1p4p4p4pq4q411a',
    'd11111111111111a',
    'caaaaaaaaaaaaaaa']
CRAFTING = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd1aaaaaaaaaaaa1a',
    'd1akkkkkkkkkkd1a',
    'd1akGkGkGkkkkd1a',
    'd1akkkkkkkkkkd1a',
    'd1akGkGkGkHvkd1a',
    'd1akkkkkkkHvkd1a',
    'd1akGkGkGkkkkd1a',
    'd1akkkkkkkkkkd1a',
    'd1akHHHHHkkkkd1a',
    'd1adddddddddda1a',
    'd12222222222221a',
    'd1p4p4p4pq4q411a',
    'd11111111111111a',
    'caaaaaaaaaaaaaaa']
# A worktop with nine fields, edged in brass.
TOP = [
    'dddddddddddddddc',
    'dq1222222222211a',
    'd1pppppppppppp1a',
    'd1p1111111111p1a',
    'd1p1kk1kk1kk1p1a',
    'd1p1k31k31k31p1a',
    'd1p1111111111p1a',
    'd1p1kk1kk1kk1p1a',
    'd1p1k31k31k31p1a',
    'd1p1111111111p1a',
    'd1p1kk1kk1kk1p1a',
    'd1p1k31k31k31p1a',
    'd1p1111111111p1a',
    'd1pppppppppppp1a',
    'd11111111111111a',
    'caaaaaaaaaaaaaaa']
# A small tablet, seen at an angle, with a strap ring.
POCKET = [
    '................',
    '..........pq....',
    '...dddddddppq...',
    '..d4333333322b..',
    '..d3kkkkkkkk2b..',
    '..d3kGGkvvkk2b..',
    '..d3kGGkvvkk2b..',
    '..d3kkkkkkkk2b..',
    '..d3kvvkGGkk2b..',
    '..d3kvvkGGkk2b..',
    '..d3kkkkkkkk2b..',
    '..d2222222222b..',
    '..d2q2p2p2p21b..',
    '..d1111111111b..',
    '...bbbbbbbbbb...',
    '................']
# A pearl in a silver fork, with waves around it.
UPGRADE = [
    '................',
    '...w........w...',
    '..w...w..w...w..',
    '..w..w....w..w..',
    '..w..w.eE.w..w..',
    '..w..weeEEw..w..',
    '..w...eeee...w..',
    '...w...ee...w...',
    '.......34.......',
    '.......34.......',
    '....aabbbbaa....',
    '....abqpqpba....',
    '....abbbbbba....',
    '....aabaabaa....',
    '......p..p......',
    '................']

# Pictures on the buttons, 12 by 12.
ICONS = {
    'sort_name': ['............', '..ww.....w..', '.w..w....w..', '.w..w....w..', '.wwww....w..', '.w..w....w..', '.w..w....w..', '.......w.w.w', '.www....www.', '...w.....w..', '..w.........', '.www........'],
    'sort_amount': ['............', '.........w..', '.w.......w..', '.w.......w..', '.www.....w..', '.www.....w..', '.wwwww...w..', '.wwwww.w.w.w', '.wwwwwww.ww.', '.wwwwwww.w..', '............', '............'],
    'sort_mod': ['............', '..ggg....w..', '.ggggg...w..', '.ggggg...w..', '..ggg....w..', '.........w..', '.vvvvv...w..', '.vvvvv.w.w.w', '.vvvvv..www.', '.vvvvv...w..', '............', '............'],
    'ascending': ['............', '.....ww.....', '....wwww....', '...wwwwww...', '..wwwwwwww..', '.....ww.....', '.....ww.....', '.....ww.....', '.....ww.....', '.....ww.....', '............', '............'],
    'descending': ['............', '............', '.....ww.....', '.....ww.....', '.....ww.....', '.....ww.....', '.....ww.....', '..wwwwwwww..', '...wwwwww...', '....wwww....', '.....ww.....', '............'],
    'show_all': ['............', '.oooo...b...', '.oooo..bbb..', '.oooo..bbb..', '.oooo.bbbbb.', '......bbbbb.', '.......bbb..', '............', '.wwwwwwwwww.', '............', '.wwwwwwwwww.', '............'],
    'show_items': ['............', '..oooooooo..', '.oOOOOOOOOo.', '.oOOOOOOOOo.', '.oooossoooo.', '.oooossoooo.', '.oOOOssOOOo.', '.oOOOOOOOOo.', '.oOOOOOOOOo.', '.oOOOOOOOOo.', '.oooooooooo.', '............'],
    'show_fluids': ['............', '.....bb.....', '.....bb.....', '....bbbb....', '...bbBbbb...', '...bBbbbb...', '..bBBbbbbb..', '..bBbbbbbb..', '..bbbbbbbb..', '...bbbbbb...', '....bbbb....', '............'],
    'show_craftable': ['............', '.ww.ww.ww...', '.ww.ww.ww...', '............', '.ww.ww.ww...', '.ww.ww.ww.g.', '..........gg', '.ww.ww.wwggg', '.ww.ww.ww.gg', '..........g.', '............', '............'],
    'jobs': ['............', '.....ww.....', '.w..wwww..w.', '..wwwwwwww..', '..www..www..', '.www....www.', '.www....www.', '..www..www..', '..wwwwwwww..', '.w..wwww..w.', '.....ww.....', '............'],
    'sheet': ['............', '..BBBBBBB...', '..BbbbbbBB..', '..BbwwwbBBB.', '..BbwbwbbbB.', '..BbwwwbbbB.', '..BbbbbbbbB.', '..BbwwwwwbB.', '..BbbbbbbbB.', '..BbwwwwbbB.', '..BBBBBBBBB.', '............'],
    'grid': ['............', '.www.www.www', '.w.w.w.w.w.w', '.www.www.www', '............', '.www.www.www', '.w.w.w.w.w.w', '.www.www.www', '............', '.www.www.www', '.w.w.w.w.w.w', '.www.www.www'],
    'clear': ['............', '.w........w.', '.ww......ww.', '..ww....ww..', '...ww..ww...', '....wwww....', '....wwww....', '...ww..ww...', '..ww....ww..', '.ww......ww.', '.w........w.', '............'],
    'exact': ['............', '............', '.wwwwwwwwww.', '.wwwwwwwwww.', '............', '............', '............', '.wwwwwwwwww.', '.wwwwwwwwww.', '............', '............', '............'],
    'substitutes': ['............', '............', '..ww.....w..', '.wwwww..ww..', '.w..wwwwww..', '.w....www...', '............', '..ww.....w..', '.wwwww..ww..', '.w..wwwwww..', '.w....www...', '............'],
    'crafting': ['............', '.oooooooooo.', '.oOOOOOOOOo.', '.oOoOoOoOOo.', '.oOOOOOOOOo.', '.oooooooooo.', '.oo......oo.', '.oo......oo.', '.oo......oo.', '.oo......oo.', '............', '............'],
    'processing': ['............', '.ssssssssss.', '.swwwwwwwws.', '.sskkkkkkss.', '.sskOOOOkss.', '.sskOwwOkss.', '.sskOOOOkss.', '.sskkkkkkss.', '.ssssssssss.', '.sgsgssssws.', '.ssssssssss.', '............'],
    'write': ['............', '.........ww.', '........wwww', '.......owww.', '......ooow..', '.....ooo....', '....ooo.....', '...ooo......', '..kko.......', '..kk........', '.wwwwwwww...', '............'],
}

def icon(rows):
    return draw(rows, {'w': rgb(0xF2F4F8), 'g': rgb(0x4FE3D0), 'v': rgb(0xA88CF0), 'o': rgb(0xB07A3C), 'O': rgb(0xE8B060), 's': rgb(0xAEB6C4), 'b': rgb(0x3F86DC), 'B': rgb(0x9CC8FF), 'k': rgb(0x2A3040)}, 12)

def item(rows):
    p = archive.palette()
    p.update({'b': archive.FRAME[1], 'w': rgb(0x9AB4D8), 'e': rgb(0x1F7A6C), 'E': rgb(0x8FF0D8)})
    return draw(rows, p)

def generate():
    for rows, name in ((DESK, 'archive_desk'), (CRAFTING, 'crafting_archive_desk')):
        save(archive.block(rows, False), 'block/' + name)
        save(archive.block(rows), 'block/%s_on' % name)
    save(archive.block(TOP), 'block/crafting_archive_desk_top')
    save(item(POCKET), 'item/pocket_archive')
    save(item(UPGRADE), 'item/broadcast_upgrade')
    for name, rows in ICONS.items(): save(icon(rows), 'gui/sprites/desk/' + name)
