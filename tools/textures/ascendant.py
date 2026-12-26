"""Textures of the ascendant gear: ivory plates with gold edges over indigo cloth, and a line of light."""
from texlib import *
from combat import Skin, clear, faces, HEAD, BODY, ARM, LEG

IVORY, GOLD, INDIGO, LIGHT = rgb(0xE9DDC2), rgb(0xD9A63A), rgb(0x3A3F86), rgb(0x4FE3D0)

def palette():
    p = {str(i): c for i, c in enumerate(ramp(IVORY))}
    p['0'], p['1'] = rgb(0x3B3040), rgb(0x8C7A6E)
    p.update(zip('abc', (shade(INDIGO, 0.5), INDIGO, shade(INDIGO, 1.3))))
    p.update(zip('ghij', (shade(GOLD, 0.45), shade(GOLD, 0.75), GOLD, shade(GOLD, 1.45))))
    p.update({'t': shade(LIGHT, 0.7), 'T': LIGHT, 'W': shade(LIGHT, 1.7), 'o': (24, 20, 34), 'p': rgb(0x9A66D8), 'P': rgb(0xC9A2FF)})
    return p

ART = {
'ascendant_crown': """
.......0........
......0j0.......
..0..0jih0..0...
.0j0.0jPh0.0j0..
.0jh00iPh00ih0..
.0iih0ipg0iih0..
.0jiihijhiihg0..
.0ijiiijhiihg0..
..0ggggggggg0...
..03443333210...
..034tTWTt210...
..03200002210...
..0320aa02210...
..0210..01110...
...00....000....
................""",
'ascendant_plate': """
.00..........00.
0jj0........0jh0
0j4400....0043h0
.0344j0000j3210.
.0j344ijjih320h0
0j4334jTTi3321g0
0i3434tWWt3231g0
.0i344tWWt332g0.
..0i34jTTi32g0..
...0344ii3210...
...0ijjjjiig0...
...03433b3210...
...034cbba210...
...03cbbba210...
....0hhggg00....
................""",
'ascendant_greaves': """
................
...0000000000...
..0ijjjTtiihg0..
..034433332210..
..0344cbba3210..
..0343baab3210..
..034j0aa0i210..
..03jT0..0Tg10..
..034t0..0t210..
..0j4i0..0i2g0..
..0ijg0..0ihg0..
..03430..03210..
..034t0..0t210..
..02320..02110..
...000....000...
................""",
'ascendant_boots': """
................
................
................
..000......000..
.0jih0....0ihg0.
.03440....03210.
j034j0....0i210j
jj34t0....0t21jj
.j4340....0322j.
.jj4330..03322h.
.034330..033210.
0344320..0343210
0344j20..034i210
0iijihg..iijihg0
.00000....00000.
................""",
'ascendant_staff': """
.........0jj0...
.......0jj00ji0.
......0j0.0P.0i0
.....0j0.0PWP0h0
.....0j.0PWWWp00
.....0i0.0PWp0h0
......0i0.0p0hg0
......00iihhhg0.
.....034b0ggg0..
....0j4bg0.0....
....0iig0.......
...0bch0........
..0cba0.........
.0jig0..........
0jTg0...........
.0g0............""",
'ascendant_tool': """
....0000........
..00j4440000....
.0j44344433300..
.044300iT44tT30.
.0440..0hiT4t330
.0300...0hig0330
.0i0...0bchg0.30
..0...0cbag0..20
.....0cba0i0..20
....0cba0.0j0.0.
...0cba0...00...
..0jba0.........
.0jig0..........
0jTg0...........
0ig0............
.00.............""",
'aether_ring': """
................
......0000......
.....0tTTt0.....
....0tTWWTt0....
....0tTWWTt0....
....0itTTtg0....
...0jiittigg0...
..0jih0000hig0..
..0ji0....0hg0..
..0ji0....0hg0..
..0ji0....0hg0..
..0iih0..0hhg0..
...0iih00hhg0...
....0iihhgg0....
.....000000.....
................""",
}

def armour():
    pal, sides = palette(), ('right', 'front', 'left', 'back')
    def edge(s, box, f, y, w, h=1, k=1.0): s.rect(box, f, 0, y, w, h, GOLD, k)

    s = Skin(64, 32, 61)
    # The crown leaves the face and most of the hair free: a band, points above it and guards at the cheeks.
    s.fill(HEAD, IVORY, 0.03, edge=False)
    clear(s, HEAD, 'bottom', 0, 0, 8, 8); clear(s, HEAD, 'top', 1, 1, 6, 6)
    for f in sides:
        clear(s, HEAD, f, 0, 4, 8, 4)
        s.map(HEAD, f, 0, 0, ["j  jj  j", "ji ij ih", "iiiijihh", "42333324"], pal)
        edge(s, HEAD, f, 3, 8, k=0.8)
    s.map(HEAD, 'front', 0, 0, ["j  jP  j", "ji PWpih", "iijpPhih", "ghhiihhg"], pal)
    s.map(HEAD, 'front', 0, 4, ["3t    t3", "j      h"], pal)
    for f, back in (('right', 5), ('left', 0)):
        s.rect(HEAD, f, back, 4, 3, 2, IVORY); s.rect(HEAD, f, back, 6, 2, 1, GOLD, 0.8)

    s.fill(BODY, IVORY, 0.03)
    clear(s, BODY, 'top', 2, 0, 4, 4)
    s.map(BODY, 'front', 0, 0, ["ji....ih", ".4j..i3.", "44jTTi33", ".4tWWt3.", "j.tWWt.h", "ij.TT.ih", ".ij..ih.", "4.ijih.3", "ghiijihg", "cbb34bba", "bba33bba", "bab33bab"], pal)
    # Folded wings down the back, with a line of light between them.
    s.map(BODY, 'back', 0, 0, ["j4.tt.4j", "4jiTTij4", "3.jWWj.3", "j4iTTi4j", "4jhtthj4", "3.jTTj.3", "j3itti3j", "4jhtthj4", "ghiijihg", "bb4334bb", "ab.33.ba", "ba.33.ab"], pal)
    for f in ('right', 'left'):
        edge(s, BODY, f, 0, 4); edge(s, BODY, f, 8, 4, k=0.85); s.rect(BODY, f, 0, 9, 4, 3, INDIGO)
    s.fill(ARM, IVORY, 0.03)
    for f in sides:
        s.map(ARM, f, 0, 0, ["jiih", "4433", "j43h", "ijhg"], pal); clear(s, ARM, f, 0, 4, 4, 3)
        s.map(ARM, f, 0, 7, ["ghhg", "4tT3", "43t3", "ijhg"], pal); clear(s, ARM, f, 0, 11, 4, 1)
    clear(s, ARM, 'bottom', 0, 0, 4, 4)
    s.rect(ARM, 'top', 0, 0, 4, 4, IVORY, 1.1); s.rect(ARM, 'top', 1, 1, 2, 2, GOLD)
    s.fill(LEG, IVORY, 0.03); clear(s, LEG, 'top', 0, 0, 4, 4)
    for f in sides:
        clear(s, LEG, f, 0, 0, 4, 6)
        s.map(LEG, f, 0, 6, ["jiih", "4433", "4tT3", "jijh", "4333", "ghhg"], pal)
    # A small wing on the outer side of each boot.
    s.map(LEG, 'right', 0, 6, ["jjj4", "44jj", "j444", "4jjt", "3344", "ghhg"], pal)
    save(s.base, 'models/armor/ascendant_layer_1')

    s = Skin(64, 32, 67)
    s.fill(BODY, INDIGO, 0.04); clear(s, BODY, 'top', 0, 0, 8, 4)
    for f in sides:
        clear(s, BODY, f, 0, 0, faces(BODY)[f][2], 7); edge(s, BODY, f, 7, 8); s.rect(BODY, f, 0, 8, 8, 1, GOLD, 0.6)
    s.map(BODY, 'front', 3, 7, ["TW", "tT"], pal)
    s.fill(LEG, INDIGO, 0.04); clear(s, LEG, 'bottom', 0, 0, 4, 4)
    for f in sides:
        s.map(LEG, f, 0, 0, ["bccb", "bccb", "j44h", "4tT3", "4433", "ijhg"], pal)
        s.rect(LEG, f, 0, 9, 4, 1, GOLD, 0.8); clear(s, LEG, f, 0, 10, 4, 2)
    save(s.base, 'models/armor/ascendant_layer_2')

def generate():
    for name, text in ART.items():
        rows = text.strip('\n').split('\n')
        assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, [len(r) for r in rows])
        save(draw(rows, palette()), 'item/' + name)
    armour()
