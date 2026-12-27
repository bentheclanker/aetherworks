"""Machine blocks, the machine frame and general crafting items."""
from texlib import *

STEEL, BRASS, TEAL = ramp(0x59636F), ramp(0xD9A441), ramp(0x4FE3D0)
# The Essence colours, with the two palest toned down so they keep their shading
SHARDS = {'ember': 0xFF6A2B, 'tide': 0x3C8CFF, 'terra': 0x6FBF3A, 'gale': 0xE6E08A, 'lumen': 0xF2F4F8, 'umbra': 0x7A3FB5}

def palette(lit):
    p = {str(i): c for i, c in enumerate(STEEL)}
    p.update(zip('abcde', BRASS))
    p.update({'k': rgb(0x14171D), 'x': rgb(0x232A33), 'r': rgb(0x8E4B32), 'R': rgb(0xB5674A), 'u': rgb(0xC97048), 'U': rgb(0xEFA27C)})
    on = {'f': 0xD9481C, 'y': 0xFF9A2E, 'Y': 0xFFE58A, 'g': 0x1FA79B, 'G': 0x4FE3D0, 'H': 0xD2FFF6,
          'w': 0x2B6FC4, 'W': 0x6FB4F2, 'm': 0x8A6038, 'M': 0xB98A55, 'v': 0x6E3FB0, 'V': 0xB48AF0, 'n': 0x6E9A22, 'N': 0xA8D13C, 'L': 0xE4F79A}
    off = {'f': 0x2B2023, 'y': 0x3B2B29, 'Y': 0x4C3932, 'g': 0x1D3A3F, 'G': 0x2A555A, 'H': 0x47797B,
           'w': 0x22364F, 'W': 0x31506E, 'm': 0x3B3129, 'M': 0x4E4034, 'v': 0x2F2545, 'V': 0x493A66, 'n': 0x2F3A20, 'N': 0x43522B, 'L': 0x5C6B40}
    p.update({k: rgb(c) for k, c in (on if lit else off).items()})
    return p

def casing(seed, tier):
    """Dark steel plate in a brass frame. Tier 2 has a steel frame with brass corners and teal pips."""
    img = noise(0x3F4852, seed, 0.05)
    frame = BRASS if tier == 1 else STEEL
    for i in range(16):
        put(img, i, 0, frame[4 if tier == 1 else 3]); put(img, 0, i, frame[3])
        put(img, i, 15, frame[1]); put(img, 15, i, frame[1])
    for i in range(1, 15):
        put(img, i, 1, STEEL[0]); put(img, 1, i, STEEL[0])
        put(img, i, 14, STEEL[2]); put(img, 14, i, STEEL[2])
    for x, y in ((0, 0), (15, 0), (0, 15), (15, 15)):
        put(img, x, y, BRASS[1])
    if tier == 2:
        for x, y, sx, sy in ((0, 0, 1, 1), (15, 0, -1, 1), (0, 15, 1, -1), (15, 15, -1, -1)):
            for dx, dy in ((0, 0), (1, 0), (2, 0), (0, 1), (0, 2)):
                put(img, x + dx * sx, y + dy * sy, BRASS[3 if y == 0 else 2])
            put(img, x + sx, y + sy, TEAL[3])
    return img

def put(img, x, y, c): img.putpixel((x, y), tuple(c) + (255,))

def face(rows, seed, tier, lit=False):
    """A 12x12 pixel map set into a casing."""
    if len(rows) != 12 or any(len(r) != 12 for r in rows): raise ValueError('bad map %s' % [len(r) for r in rows])
    full = ['.' * 16] * 2 + ['..' + r + '..' for r in rows] + ['.' * 16] * 2
    return paste(casing(seed, tier), draw(full, palette(lit)))

FRONTS = {
    'aether_burner': [
        '..dddddddd..',
        '.dccccccccb.',
        'dckkkkkkkkcb',
        'dckkkyfkkkcb',
        'dckfkyykfkcb',
        'dckffYyyfkcb',
        'dckfyYYyfkcb',
        'dc3f3YY3f3cb',
        'dc2y2YY2y2cb',
        'dbbbbbbbbbbb',
        '.0.0.00.0.0.',
        '.gGgGHHGgGg.'],
    'crusher': [
        '333333333333',
        '322222222221',
        '322122122121',
        'k32k32k32k3k',
        'kk3kk3kk3kkk',
        'gGGHGGHHGGGg',
        'kkkk3kk3kk3k',
        'kk3k23k23k23',
        '122322322322',
        '122222222223',
        '111111111111',
        'c.c.c..c.c.c'],
    'alloy_kiln': [
        'RrRRrRRrRRrR',
        'rRrddddddRrr',
        'RrdkkkkkkbRr',
        'rdkkkkkkkkbr',
        'RdkfyyyyfkbR',
        'rdfyYYYYyfbr',
        'RdyYYYYYYybR',
        'rdc3cccc3cbr',
        'RdkkfyyfkkbR',
        'rRbbbbbbbbrr',
        'RrRRrRRrRRrR',
        'rRrrRrrRrrRr'],
    'press': [
        '1dc1...1dc1.',
        '1dc13331dc1.',
        '1dc42221dc1.',
        '1dc42221dc1.',
        '1ddddddddb1.',
        '1cccccccca1.',
        '1dc33331dc1.',
        '1dcyYYy1dc1.',
        '1dcfyyf1dc1.',
        '44444444444.',
        '33333333333.',
        '11122222111.'],
    'battery': [
        '444444444444',
        '4kkkkkkkkkk1',
        '4kGHkGHkGHk1',
        '4kGGkGGkGGk1',
        '4kGGkGGkGGk1',
        '4kgGkgGkgGk1',
        '4kgGkgGkgGk1',
        '4kggkggkggk1',
        '4kkkkkkkkkk1',
        '411111111111',
        '...deeeed...',
        '...bGHHGb...'],
    'node_tap': [
        '....dddd....',
        '..ddc33cdd..',
        '.dc3kkkk3cb.',
        '.d3kggggk3b.',
        'dc3gGGGGg3cb',
        'd3kgGHHGgk3b',
        'd3kgGHHGgk3b',
        'dc3gGGGGg3cb',
        '.d3kggggk3b.',
        '.dc3kkkk3cb.',
        '..ccb33bbb..',
        '....bbbb....'],
    'infuser': [
        'd..........b',
        'dd.xxxxxx.bb',
        '.dxxggggxxb.',
        '.xxggGGggxx.',
        '.xggGHHGggx.',
        '.xgGHHHHGgx.',
        '.xgGHHHHGgx.',
        '.xggGHHGggx.',
        '.xxggGGggxx.',
        '.dxxggggxxb.',
        'dd3xxxxxx3bb',
        'dccccccccccb'],
    'slurry_mixer': [
        '....dccb....',
        '444422221111',
        '4kkkk23kkkk1',
        '4kkkk23kkkk1',
        '4kmmm23mmmk1',
        '4mMMm23mMMm1',
        '4mMm4323mMm1',
        '4mm44mm33mm1',
        '4m44mMMm33m1',
        '4mmmMMMMmmm1',
        '411111111111',
        '.g.G.HH.G.g.'],
    'slurry_washer': [
        '...444433...',
        '.4433kk3311.',
        '.43kkkkkk31.',
        '43kkkkkkkk31',
        '43kWWkkWWk31',
        '43WwwWWwwW31',
        '33wwHwwwww21',
        '33wwwwwHww21',
        '.33wmwwwm21.',
        '.3322mm2211.',
        '...222111...',
        '.e.d....d.e.'],
    'crystalliser': [
        '444444444444',
        '4kkkkkkkkkk1',
        '4kkkkHkkkkk1',
        '4kkkHGgkkkk1',
        '4kHkHGgkkHk1',
        '4HGgHGgkHGg1',
        '4HGgHGgkHGg1',
        '4HGgHGgHHGg1',
        '4kHGGGgGGgk1',
        '4kwgggggwwk1',
        '4wwwWWwwwww1',
        '411111111111'],
    'purifier': [
        '.4444444444.',
        '4kkkkkkkkkk1',
        '4kVkVkkVkVk1',
        '4kvkvkkvkvk1',
        '444444444441',
        '4kkgGGGGgkk1',
        '4kgGHHHHGgk1',
        '444444444441',
        '4kwWwwWwwWk1',
        '4kwwwwwwwwk1',
        '411111111111',
        '.d.d.dd.d.d.'],
    'aether_forge': [
        '444dddddd444',
        '43dccccccb31',
        '3dckkkkkkcb1',
        'dckkkvvkkkcb',
        'dckkvVVvkkcb',
        'dckvVGGVvkcb',
        'dckvGHHGvkcb',
        'dcvVGHHGVvcb',
        'dc3v3GG3v3cb',
        'dbbbbbbbbbbb',
        '32G2gGGg2G21',
        '222111111111'],
    'leaching_vat': [
        '.d........b.',
        '3dc......cb1',
        '4kkkkkkkkkk1',
        '4knkkkkNkkk1',
        '4kkkNkkkknk1',
        '4nNnnNNnnNn1',
        '4nLNnnnNLnn1',
        '4nn43n34nnn1',
        '4n4332n432n1',
        '4343223432k1',
        '411111111111',
        '.n.N.LL.N.n.'],
    'centrifuge': [
        '....4444....',
        '..44333322..',
        '.43kkkkkk31.',
        '.4kk4kkkGk1.',
        '43k433kGGk31',
        '43kk433Gkk31',
        '43kkG334kk31',
        '43kGGk334k31',
        '.4kGkkk3kk1.',
        '.43kkkkkk31.',
        '..22111111..',
        'c.g.dddd.g.c'],
    'chemical_reactor': [
        '..ddddddddb.',
        '.4433333321.',
        '43kkkk4kkk31',
        '43kkk343kk31',
        '43kNkk3kwk31',
        '43nLNk3kWw31',
        '43nnNN3WWw31',
        '43nnN434Ww31',
        '43nVNVWVww31',
        '.43vVVVVv31.',
        '..32222211..',
        '.fyf.33.fyf.'],
    'electrolyser': [
        '.ab......cd.',
        '.ab......cd.',
        '433222222331',
        '4kk3kkkk3kk1',
        '4Wk4WkkW4kW1',
        '4wW4wGGw4Ww1',
        '4ww4GHHG4ww1',
        '4wW4wGGw4ww1',
        '4ww4wwww4Ww1',
        '4wwwwWwwwww1',
        '411111111111',
        '.G.g.GG.g.G.'],
    'air_separator': [
        '444444444444',
        '400000000001',
        '422222222221',
        '400000000001',
        '422222222221',
        '411111111111',
        '.43..33..21.',
        'dkGbdkWbdkGb',
        'dGGbdWWbdGGb',
        'dGgbdWwbdGgb',
        'dggbdwwbdggb',
        '.bb..bb..bb.'],
    'fuel_engine': [
        '.33.33.33.3.',
        '432432432431',
        '432432432431',
        '411411411411',
        '444333333221',
        '4dcckkkkddb1',
        '4ckfyYyfkkb1',
        '4ckyYYYyk3b1',
        '4ckfyYyfk3b1',
        '4bbbkkkkbbb1',
        '333222222111',
        '.0.G0GG0G.0.'],
    'aether_furnace': [
        '444444444443',
        '422222222221',
        '42kkkkkkkk21',
        '42k3k33k3k21',
        '42kkkkkkkk21',
        '422222222221',
        'dcccccccccca',
        'dckkkfyfkkca',
        'dckfyyYyfkca',
        'dcfyYYYYyfca',
        'dc3GgGHGg3ca',
        'baaaaaaaaaaa']
}

# What each machine shows on its sides (left) and on top (right)
VENT = ['............', '.0000000000.', '.4444444443.', '............', '.0000000000.', '.4444444443.', '............',
        '.0000000000.', '.4444444443.', '............', '.0000000000.', '.4444444443.']
COIL = ['..11....11..', '.uUUu11uUUu.', '.ruur33ruur.', '.uUUu33uUUu.', '.ruur33ruur.', '.uUUu33uUUu.', '.ruur33ruur.',
        '.uUUu33uUUu.', '.ruur33ruur.', '.uUUu33uUUu.', '.ruur11ruur.', '..11....11..']
PIPE = ['............', '444444444443', '222222222221', '111111111110', '....dccb....', '....3221....', '....3221....',
        '....dccb....', '444444444443', '222222222221', '111111111110', '............']
GAUGE = ['............', '...dddddd...', '..dkkkkkkb..', '.dkkkGkkkkb.', '.dkkkGkkkkb.', '.dkkkGGkkkb.', '.dkkkkkGkkb.',
         '.dgkkkkkkgb.', '..dgkkkkgb..', '...bbbbbb...', '............', '..3.3..3.3..']
BRICK = ['RRRrRRRrRRRr', 'rrrrrrrrrrrr'.replace('r', 'k'), 'rRRRrRRRrRRR', 'kkkkkkkkkkkk', 'RRRrRRRrRRRr', 'kkkkkkkkkkkk',
         'rRRRrRRRrRRR', 'kkkkkkkkkkkk', 'RRRrRRRrRRRr', 'kkkkkkkkkkkk', 'rRRRrRRRrRRR', 'kkkkkkkkkkkk']
GLOW = ['.....33.....', '....3GG1....', '...3GggG1...', '..3Gg00gG1..', '.3Gg0..0gG1.', '3Gg0.dd.0gG1', '3Gg0.bb.0gG1',
        '.3Gg0..0gG1.', '..3Gg00gG1..', '...3GggG1...', '....3GG1....', '.....11.....']
FUNNEL = ['444444444443', '4kkkkkkkkkk1', '4k44444443k1', '4k4kkkkkk1k1', '4k4k3223k1k1', '4k4k2kk2k1k1', '4k4k2kk2k1k1',
          '4k4k3223k1k1', '4k4kkkkkk1k1', '4k31111111k1', '4kkkkkkkkkk1', '311111111111']
CHIMNEY = ['............', '..dddddddd..', '.dccccccccb.', '.dckkkkkkab.', '.dckffffkab.', '.dckfyyfkab.', '.dckfyyfkab.',
           '.dckffffkab.', '.dckkkkkkab.', '.dcaaaaaaab.', '..bbbbbbbb..', '............']
PORT = ['3..........1', '....dddd....', '..dd4444bb..', '..d4kkkk1b..', '.d4kxxxxk1b.', '.d4kxxxxk1b.', '.d4kxxxxk1b.',
        '.d4kxxxxk1b.', '..d4kkkk1b..', '..dd1111bb..', '....bbbb....', '3..........1']
TERMINAL = ['............', '.dd......dd.', '.db.3333.db.', '...3GGGG1...', '..3GgkkgG1..', '..3GkHHkG1..', '..3GkHHkG1..',
            '..3GgkkgG1..', '...3GGGG1...', '.dd.1111.dd.', '.db......db.', '............']
RAM = ['3..........1', '.3333333331.', '.3222222221.', '.3244444321.', '.3243333121.', '.3243cc3121.', '.3243cc3121.',
       '.3243333121.', '.3231111121.', '.3222222221.', '.1111111111.', '3..........1']
LENS = ['.....dd.....', '...ddccbb...', '..dckkkkcb..', '.dckggggkcb.', '.dkgGGGGgkb.', 'dckgGHHGgkcb', 'dckgGHHGgkcb',
        '.dkgGGGGgkb.', '.dckggggkcb.', '..dckkkkcb..', '...bbccbb...', '.....bb.....']

SPIN = ['....4444....', '..44222233..', '.42kkkkkk21.', '.2k4kkkk3k1.', '42kk4kk3kk21', '42kkkddkkk21', '42kkkbbkkk21',
        '42kk3kk2kk21', '.2k3kkkk2k1.', '.32kkkkkk21.', '..33222211..', '....1111....']
POLES = ['3..........1', '............', '.dd......44.', 'dccb....4331', 'dcab....4321', '.bb......11.', '..rR.gG.rR..',
         '..uUgGHguU..', '..rRrGgrRr..', '...rRrRrR...', '............', '3..........1']
FAN = ['3..........1', '...444444...', '..4kk33kk1..', '.4kk433kkk1.', '.4k3k33k4k1.', '.4333cc4431.', '.4322bb3331.',
       '.4k4k22k3k1.', '.4kkk223kk1.', '..4kk22kk1..', '...111111...', '3..........1']

BODY = {
    'aether_burner': (VENT, CHIMNEY), 'crusher': (PIPE, FUNNEL), 'alloy_kiln': (BRICK, CHIMNEY), 'press': (VENT, RAM),
    'battery': (COIL, TERMINAL), 'node_tap': (COIL, LENS), 'infuser': (GLOW, LENS), 'slurry_mixer': (PIPE, FUNNEL),
    'slurry_washer': (PIPE, PORT), 'crystalliser': (GAUGE, PORT), 'purifier': (VENT, PORT), 'aether_forge': (GLOW, CHIMNEY),
    'leaching_vat': (GAUGE, PORT), 'centrifuge': (VENT, SPIN), 'chemical_reactor': (PIPE, PORT), 'electrolyser': (COIL, POLES),
    'air_separator': (VENT, FAN), 'fuel_engine': (PIPE, CHIMNEY), 'aether_furnace': (VENT, CHIMNEY),
}
TIER_1 = ('aether_burner', 'crusher', 'alloy_kiln', 'press', 'battery', 'aether_furnace')

FRAME = [
    'dcbkkkkkkdcb', 'c43kkkkkk34b', 'b343kkkk342b', 'kk343kk342kk', 'kkk34dc42kkk', 'kkkkdccbkkkk', 'kkkkccbakkkk',
    'kkk34ba42kkk', 'kk343kk342kk', 'd343kkkk342b', 'c43kkkkkk32b', 'cbbkkkkkkbba']

# ---- Items ----

ITEMS = {
    'aether_wrench': [
        '................',
        '..........33....',
        '.........34.....',
        '........342..0..',
        '........32...40.',
        '........322.342.',
        '.......ccc2242..',
        '......dGc3222...',
        '.....dcHGc22....',
        '....ddcGcb......',
        '...ddcccb.......',
        '..ddccbb........',
        '.edccbb.........',
        '.dcGbb..........',
        '..cbb...........',
        '................'],
    'pipe_filter': [
        '................',
        '..dddddddddddd..',
        '.dcccccccccccca.',
        '.dckk3kk3kk3kca.',
        '.dckk3kk3kk3kca.',
        '.dc3333333333ca.',
        '.dckk3GG3kk3kca.',
        '.dckk3HG3kk3kca.',
        '.dc3333333333ca.',
        '.dckk3kk3GG3kca.',
        '.dckk3kk3HG3kca.',
        '.dc3333333333ca.',
        '.dckk3kk3kk3kca.',
        '.dcccccccccccca.',
        '..aaaaaaaaaaaa..',
        '................'],
    'speed_upgrade': [
        '................',
        '..444444444443..',
        '.4333333333333..',
        '.43kkkkkkkkkk31.',
        '.43kkkyYkkkkk31.',
        '.d3kkyYykkkkk3b.',
        '.43kyYykkkkkk31.',
        '.d3kYYYYYkkkk3b.',
        '.43kkkyYykkkk31.',
        '.d3kkyYykkkkk3b.',
        '.43kkYykkkkkk31.',
        '.d3kyykkkkkkk3b.',
        '.43kkkkkkkkkk31.',
        '..3333333333311.',
        '..111111111111..',
        '................'],
    'efficiency_upgrade': [
        '................',
        '..444444444443..',
        '.4333333333333..',
        '.43kkkkkkkkkk31.',
        '.43kkkkkkkGHk31.',
        '.d3kkkkkGGHGk3b.',
        '.43kkkGGHGGgk31.',
        '.d3kkGGHGGGgk3b.',
        '.43kkGHGGGgkk31.',
        '.d3kkHGGggkkk3b.',
        '.43kHkgggkkkk31.',
        '.d3kgkkkkkkkk3b.',
        '.43kkkkkkkkkk31.',
        '..3333333333311.',
        '..111111111111..',
        '................'],
    'conduit_upgrade': [
        '................',
        '..444444444443..',
        '.4333333333333..',
        '.43kkkkGGkkkk31.',
        '.43kkkkGGkkkk31.',
        '.d3kkkgHHgkkk3b.',
        '.43kkgHHHHgkk31.',
        '.d3GGHHHHHHGG3b.',
        '.43GGHHHHHHGG31.',
        '.d3kkgHHHHgkk3b.',
        '.43kkkgHHgkkk31.',
        '.d3kkkkGGkkkk3b.',
        '.43kkkkGGkkkk31.',
        '..3333333333311.',
        '..111111111111..',
        '................'],
    'preservation_upgrade': [
        '................',
        '..444444444443..',
        '.4333333333333..',
        '.43kkkkkkkkkk31.',
        '.43kGGGGGGGGk31.',
        '.d3kGHHHHHHGk3b.',
        '.43kGHgGGgHGk31.',
        '.d3kGHGHHGHGk3b.',
        '.43kGHGHHGHGk31.',
        '.d3kkGHGGHGkk3b.',
        '.43kkkGHHGkkk31.',
        '.d3kkkkGGkkkk3b.',
        '.43kkkkkkkkkk31.',
        '..3333333333311.',
        '..111111111111..',
        '................'],
    'siphon_upgrade': [
        '................',
        '..444444444443..',
        '.4333333333333..',
        '.43kkkgHHgkkk31.',
        '.43kkkHHHHkkk31.',
        '.d3kkkHHHHkkk3b.',
        '.43kkkgHHgkkk31.',
        '.d3kkkkGGkkkk3b.',
        '.43kkkkGGkkkk31.',
        '.d3kkGkGGkGkk3b.',
        '.43kkGGGGGGkk31.',
        '.d3kkkGGGGkkk3b.',
        '.43kkkkGGkkkk31.',
        '..3333333333311.',
        '..111111111111..',
        '................'],
    'aether_core': [
        '................',
        '......dddd......',
        '....ddcccccb....',
        '...dckkGGkkcb...',
        '..dckgGGGGgkcb..',
        '..dkgGGHHGGgkb..',
        '.dckGGHHHHGGkcb.',
        '.dkgGHHHHHHGgkb.',
        '.dkgGHHHHHHGgkb.',
        '.dckGGHHHHGGkcb.',
        '..dkgGGHHGGgkb..',
        '..dckgGGGGgkcb..',
        '...dckkGGkkcb...',
        '....dcccccbb....',
        '......bbbb......',
        '................'],
    'hollow_core': [
        '................',
        '......4433......',
        '...e44vvvv33e...',
        '...dvvVVVVvvb...',
        '..4vVVkkkkVVv1..',
        '..4vVkkkkkkVv1..',
        '.4vVkkkGGkkkVv1.',
        '.4vVkkGHHGkkVv1.',
        '.3vVkkGHHGkkVv1.',
        '.3vVkkkGGkkkVv1.',
        '..3vVkkkkkkVv1..',
        '..3vVVkkkkVVv1..',
        '...dvvVVVVvvb...',
        '...e31vvvv11e...',
        '......1111......',
        '................'],
}

def die(cut):
    """A brass-rimmed steel block with a dark cut in the shape of the form it presses."""
    rows = ['................', '..dddddddddddd..', '.d333333333333b.'] + ['.d3%s2b.' % ('2' * 11) for _ in range(10)] + \
           ['.d322222222221b.', '..bbbbbbbbbbbb..', '................']
    base = draw(rows, palette(False))
    top = draw(['.' * 16] * 3 + ['...' + r + '...' for r in cut] + ['.' * 16] * 3, {'k': rgb(0x14171D), 'x': rgb(0x2A313B), '4': STEEL[4]})
    return paste(base, top)

DIES = {
    'plate_die': ['..........', '.kkkkkkkk.', '.kxxxxxx4.', '.kxxxxxx4.', '.kxxxxxx4.', '.kxxxxxx4.', '.kxxxxxx4.', '.kxxxxxx4.', '.44444444.', '..........'],
    'gear_die': ['....kk....', '.kk.kk.kk.', '.kkkkkkkk.', '..kk44kk..', 'kkk4..kkkk', 'kkk4..kkkk', '..kkkkkk..', '.kkkkkkkk.', '.kk.kk.kk.', '....kk....'],
    'rod_die': ['.......kk.', '......kkk4', '.....kkk4.', '....kkk4..', '...kkk4...', '..kkk4....', '.kkk4.....', 'kkk4......', 'kk4.......', '.4........'],
    'wire_die': ['..........', '.kkkkkkk..', '.4444444k.', '........k.', '.kkkkkkk4.', 'k4444444..', 'k.........', '.kkkkkkkk.', '.44444444.', '..........'],
}

SHARD = [
    '................',
    '.........34.....',
    '........344.....',
    '........3442....',
    '.......23442....',
    '...3...23432....',
    '..342..23432....',
    '..3421.234321...',
    '..23421234321...',
    '...2342234321...',
    '...12342343210..',
    '....1234343210..',
    '....0123432100..',
    '.....01232100...',
    '......011000....',
    '................']

# ---- Machine levels ----

# The metal of each kit, of the corners it puts on a machine and of the upgrades that need it
LEVELS = {1: 0xD08A3C, 2: 0x35A89D, 3: 0x7D4FC0}

KIT = [
    '................',
    '.....333333.....',
    '....32....21....',
    '....3......1....',
    '.44444444444443.',
    '.43333333333331.',
    '.43322222222331.',
    '.432kkkkkkkk231.',
    '.d30kkGHHGkk03b.',
    '.d30kkHHHHkk03b.',
    '.432kkGHHGkk231.',
    '.432kkkkkkkk231.',
    '.43322222222331.',
    '.31111111111110.',
    '................',
    '................']

def metal(level): return {**palette(True), **ramp_palette(LEVELS[level])}

def trim(level):
    """Brackets on the corners of a block face. Each level adds something to them."""
    img, tones = new(), ramp(LEVELS[level])
    for right in (0, 1):
        for low in (0, 1):
            def dot(a, b, c): put(img, 15 - a if right else a, 15 - b if low else b, c)
            for i in range(5):
                dot(i, 0, tones[2 if low else 4]); dot(0, i, tones[2 if right else 4])
                if i: dot(i, 1, tones[1 if low else 3]); dot(1, i, tones[1 if right else 3])
            dot(0, 0, tones[1])
            if level > 1:
                for i in (2, 3): dot(i, 2, tones[0]); dot(2, i, tones[0])
            if level > 2:
                for a, b in ((5, 0), (6, 0), (0, 5), (0, 6)): dot(a, b, tones[3])
    return img

def better(rows, base, step):
    """An upgrade on the metal of the kit it needs, with a light for each step."""
    img = draw(rows, {**base, **ramp_palette(LEVELS[step])})
    for i in range(step + 1): put(img, 8 - step + i * 2, 13, rgb(0xFFF2B0))
    return img

def generate():
    for level, kit in ((1, 'reinforced'), (2, 'aetheric'), (3, 'umbral')):
        save(draw(KIT, metal(level)), 'item/%s_machine_kit' % kit)
        save(trim(level), 'block/machine_trim_%d' % level)
    for name in ('speed_upgrade', 'efficiency_upgrade', 'siphon_upgrade'):
        for step in (1, 2): save(better(ITEMS[name], palette(True), step), 'item/%s_%d' % (name, step + 1))
    for n, (name, rows) in enumerate(FRONTS.items()):
        tier = 1 if name in TIER_1 else 2
        side, top = BODY[name]
        save(face(rows, n, tier), 'block/%s_front' % name)
        save(face(rows, n, tier, True), 'block/%s_front_on' % name)
        save(face(side, 40 + n, tier, True), 'block/%s_side' % name)
        save(face(top, 80 + n, tier), 'block/%s_top' % name)
    save(face(FRAME, 7, 1), 'block/machine_frame')
    for name, rows in ITEMS.items(): save(draw(rows, palette(True)), 'item/%s' % name)
    for name, cut in DIES.items(): save(die(cut), 'item/%s' % name)
    for name, color in SHARDS.items(): save(draw(SHARD, ramp_palette(color)), 'item/%s_shard' % name)
