"""Reads the material list from the Java source, so the other scripts never need a list of their own."""
import os, re

JAVA = os.path.join(os.path.dirname(os.path.abspath(__file__)), *'../src/main/java/com/aetherworks/material'.split('/'))
ENTRY = re.compile(r'^    ([A-Z_]+)\("([^"]+)", 0x([0-9A-F]{6}), (\d), ([\w.]+), (-?\d+), '
                   r'(\w+)\((?:\w+\(\))?\)((?:, [A-Z_]+)*)\)[,;]', re.M)
FORM = re.compile(r'^    ([A-Z_]+)\("([^"]+)", "(\w+)", "[^"]+", (true|false)\)', re.M)
BASE = re.compile(r'private static Base (\w+)\([^)]*\) \{\s*return new Base\(MaterialKind\.(\w+), (?:EnumSet\.of\(([^)]*)\))?')
# The last metal of 0.1. All metals up to here smelt in a furnace and have a molten fluid.
LAST_OLD = 'voidsteel'


def _source(name):
    with open(os.path.join(JAVA, name + '.java'), encoding='utf-8') as f: return f.read()


def _names(text): return re.findall(r'[A-Z_]+', text or '')


def forms():
    """Each form with its id pattern, tag folder and whether it is a block, in order."""
    return {name: dict(pattern=pattern, folder=folder, block=block == 'true') for name, pattern, folder, block in FORM.findall(_source('Form'))}


def materials():
    """One dict for each row, in order.

    id, name, color (number), tier, melting (Celsius), factory ('ore', 'blend'...), kind ('METAL'...),
    forms (those this mod registers, in enum order), vanilla (the game has the main forms),
    furnace_smelts and molten (as the Java methods furnaceSmelts and hasOwnMoltenFluid),
    exact (recipes must use our own item and not the tag).
    """
    text = _source('AetherMaterial')
    order = list(forms())
    bases = {name: (kind, _names(given)) for name, kind, given in BASE.findall(text)}
    cast = {n.lower() for n in _names(re.search(r'CAST = EnumSet\.of\(([^)]*)\)', text).group(1))}
    exact = {n.lower() for n in _names(re.search(r'EXACT = EnumSet\.of\(([^)]*)\)', text).group(1))}
    ranges = re.findall(r'EXACT\.addAll\(EnumSet\.range\((\w+), (\w+)\)\)', text)
    starts, ends = {a.lower() for a, _ in ranges}, {b.lower() for _, b in ranges}
    assert starts
    found, old, magical = [], True, False
    for name, shown, color, tier, _, melting, factory, extra in ENTRY.findall(text):
        kind, base = bases[factory]
        given = set(base + _names(extra))
        assert given <= set(order), (name, given)
        id, melting, vanilla = name.lower(), int(melting), factory == 'vanilla'
        metal = kind in ('METAL', 'ALLOY')
        magical = magical or id in starts
        found.append(dict(id=id, name=shown, color=int(color, 16), tier=int(tier), melting=melting, factory=factory, kind=kind,
                          forms=[f for f in order if f in given], vanilla=vanilla,
                          furnace_smelts=metal and (old or melting <= 1300), molten=metal and not vanilla and (old or id in cast),
                          exact=magical or id in exact))
        if id == LAST_OLD: old = False
        if id in ends: magical = False
    expected = len(re.findall(r'^    [A-Z_]+\("', text, re.M))
    assert found and len(found) == expected, 'read %d of %d materials' % (len(found), expected)
    return found
