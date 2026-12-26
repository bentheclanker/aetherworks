"""Reads what exists (items, entities, dimensions, advancements) and how it is made, from the mod's present resources."""
import glob
import json
import os
import re
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
MOD = os.path.dirname(HERE)
FARWRITTEN = os.environ.get('FARWRITTEN', os.path.join(os.path.dirname(MOD), 'Farwritten'))
KNOWN = os.path.join(HERE, 'known')
KINDS = ('item', 'entity', 'dimension', 'advancement')


class Folders:
    """Several resource folders read as one."""
    def __init__(self, *roots):
        self.roots = [r for r in roots if os.path.isdir(r)]

    def names(self):
        for root in self.roots:
            for path, _, files in os.walk(root):
                for f in files:
                    yield os.path.relpath(os.path.join(path, f), root).replace('\\', '/')

    def json(self, name):
        for root in self.roots:
            p = os.path.join(root, name)
            if os.path.isfile(p):
                with open(p, encoding='utf-8-sig') as f:
                    return json.load(f)


class Jar:
    def __init__(self, path):
        self.zip = zipfile.ZipFile(path)

    def names(self):
        return self.zip.namelist()

    def json(self, name):
        return json.loads(self.zip.read(name).decode('utf-8-sig'))


def scan(source):
    """An item exists if it has both an item model and a name. That leaves out blocks without an item and helper models."""
    out = {k: set() for k in KINDS}
    models, named, langs = set(), set(), []
    for n in source.names():
        m = re.fullmatch(r'assets/([^/]+)/models/item/([^/]+)\.json', n)
        if m:
            models.add(m[1] + ':' + m[2])
        if re.fullmatch(r'assets/[^/]+/lang/en_us\.json', n):
            langs.append(n)
        m = re.fullmatch(r'data/([^/]+)/(advancement|dimension)/(.+)\.json', n)
        if m and '/recipes/' not in '/' + m[3] and not m[3].startswith('recipes/'):
            out[m[2]].add(m[1] + ':' + m[3])
    for lang in langs:
        for k in source.json(lang):
            m = re.fullmatch(r'(item|block|entity)\.([^.]+)\.([^.]+)', k)
            if m:
                (out['entity'] if m[1] == 'entity' else named).add(m[2] + ':' + m[3])
    out['item'] = models & named
    return out


def _sources():
    def first(*patterns):
        for p in patterns:
            found = sorted(glob.glob(p))
            if found:
                return found
        return []
    res = lambda base: Folders(os.path.join(base, 'src/generated/resources'), os.path.join(base, 'src/main/resources'))
    return {
        'minecraft': [Jar(p) for p in first(os.path.join(glob.escape(MOD), 'build/moddev/artifacts/*minecraft-resources.jar'))[:1]],
        'farwritten': [res(FARWRITTEN)] if os.path.isdir(os.path.join(FARWRITTEN, 'src')) else [],
        'modulararms': [Jar(p) for p in first(os.path.join(glob.escape(MOD), 'libs/modulararms*.jar'))],
        'aetherworks': [res(MOD)],
    }


def ids():
    """Known ids of each kind. Mods that are not here now are taken from known/, which is brought up to date when they are."""
    all_ids = {k: set() for k in KINDS}
    os.makedirs(KNOWN, exist_ok=True)
    for name, sources in _sources().items():
        got = {k: set() for k in KINDS}
        for s in sources:
            for k, v in scan(s).items():
                got[k] |= v
        if name == 'minecraft':
            got['dimension'] |= {'minecraft:overworld', 'minecraft:the_nether', 'minecraft:the_end'}
        cache = os.path.join(KNOWN, name + '.txt')
        if got['item'] and name != 'aetherworks':
            text = ''.join('%s %s\n' % (k, i) for k in KINDS for i in sorted(got[k]))
            old = open(cache, encoding='utf-8').read() if os.path.isfile(cache) else None
            if text != old:
                with open(cache, 'w', encoding='utf-8', newline='\n') as f:
                    f.write(text)
        elif name != 'aetherworks' and os.path.isfile(cache):
            for line in open(cache, encoding='utf-8'):
                k, i = line.split()
                got[k].add(i)
        for k in KINDS:
            all_ids[k] |= got[k]
    return all_ids


# ---------------------------------------------------------------------------------------------------------------------
# How things are made: for every item and fluid the list of ways, each a list of ingredients, each a list of alternatives.
# '~name' is a fluid, '@name' a place or a state.

A = 'aetherworks:'
REACTOR = ['aether_reactor', 'reactor_casing', 'reactor_core', 'reactor_coil', 'reactor_vent', 'fuel_cell']
CHAMBER = ['node_chamber', 'chamber_casing', 'chamber_window', 'chamber_focus']
FORGE = ['aether_forge', 'forge_casing', 'forge_vent']
ALTAR = ['ritual_altar', 'ritual_pedestal']
PUMPJACK = ['pumpjack', 'plant_casing', 'plant_port', 'well_pipe']
REFINERY = ['refinery', 'ember_coil', 'fraction_tray', 'plant_casing', 'plant_port']
# What is found, dropped or pumped and so has no recipe file.
WORLD = {
    **{x: [] for x in 'raw_tin raw_lead raw_zinc raw_silver raw_nickel raw_aetherium raw_aluminum raw_titanium raw_tungsten sulfur_dust salt_dust '
                      'fluorite_crystal monazite_dust pyrelith_crystal tideglass_crystal zephyrite_crystal tar_sand raw_iridium raw_empyrium nullite_crystal'.split()},
    **{x: ['@tarnish'] for x in 'raw_murkite raw_dusksilver vexalite_crystal hollowite_crystal tarnstone hushwood_log'.split()},
    **{x + '_shard': ['node_tap'] for x in 'ember tide terra gale lumen umbra'.split()},
    '~liquid_aether': ['node_tap'], '~crude_oil': PUMPJACK, '~brine': PUMPJACK, '~petroleum_gas': PUMPJACK, '~blight_oil': PUMPJACK,
    '~ichor': ['@tarnish'], '~aether_plasma': REACTOR, 'spent_aetherium_ingot': REACTOR,
    'wellbone': ['@tarnish', 'well_offering'], 'wellmaw_trophy': ['@tarnish', 'well_offering'],
    'godspark': ['@crucible'], 'unfinished_plate': ['@crucible'], 'unfinished_trophy': ['@crucible'],
}
# Advancements that are not about having an item.
DONE_WITH = {
    'hollow_engineer': ['hollow_core'], 'other_side': ['@tarnish'], 'wellmaw': ['wellbone'], 'unfinished': ['godspark'], 'controlled_burn': REACTOR,
    'delegation': ['archive_heart', 'archive_shelf', 'archive_desk', 'blueprint', 'crafting_archive_desk'], 'mutant': [], 'close_call': REACTOR, 'load_bearing': REACTOR,
    'safe_hands': CHAMBER + ['node_jar', '~stillwater'], 'off_the_ground': ['ascendant_crown', 'ascendant_plate', 'ascendant_greaves', 'ascendant_boots'],
}


def _name(id):
    return id if id[0] in '~@' or ':' in id else A + id


class Making:
    def __init__(self):
        data = os.path.join(MOD, 'src/generated/resources/data')
        self.tags, self.ways, self.advancements = {}, {}, {}
        for f in glob.glob(os.path.join(glob.escape(data), '*/tags/item/**/*.json'), recursive=True):
            space, _, rest = os.path.relpath(f, data).replace('\\', '/').partition('/tags/item/')
            self.tags[space + ':' + rest[:-5]] = [v if isinstance(v, str) else v['id'] for v in json.load(open(f, encoding='utf-8'))['values']]
        for f in glob.glob(os.path.join(glob.escape(data), 'aetherworks/recipe/**/*.json'), recursive=True):
            self.recipe(json.load(open(f, encoding='utf-8')))
        for f in glob.glob(os.path.join(glob.escape(data), 'aetherworks/advancement/progress/*.json')):
            a = json.load(open(f, encoding='utf-8'))
            sets = [[c['conditions']['items'][0]['items']] for c in a['criteria'].values() if c['trigger'] == 'minecraft:inventory_changed']
            one = len(a.get('requirements', [])) == 1
            self.advancements[os.path.basename(f)[:-5]] = [[i for s in sets for i in s]] if one and sets else sets
        for k, v in WORLD.items():
            self.way(k, [[_name(i)] for i in v])
        self.solve()

    def way(self, out, needs):
        self.ways.setdefault(_name(out), []).append(needs)

    def options(self, x):
        """The alternatives of one ingredient."""
        if isinstance(x, list):
            return [i for y in x for i in self.options(y)]
        if 'children' in x:
            return [i for y in x['children'] for i in self.options(y)]
        if x.get('type') == 'aetherworks:everwell_node':
            return ['@great_node']
        if 'ingredient' in x:
            return self.options(x['ingredient'])
        if 'tag' in x:
            return self.tagged(x['tag'])
        if x.get('type') == 'neoforge:components':
            return x['items'] if isinstance(x['items'], list) else [x['items']]
        if 'item' not in x and 'id' not in x:
            raise ValueError('unknown kind of ingredient: %s' % x)
        return [x.get('item') or x['id']]

    def tagged(self, tag):
        found = []
        for v in self.tags.get(tag, []):
            found += self.tagged(v[1:]) if v.startswith('#') else [v]
        # A tag that we do not fill at all is a vanilla one.
        return found or ['minecraft:' + tag]

    def recipe(self, r):
        kind = r['type']
        fluid = lambda x: ['~' + (x.get('fluid') or x.get('id')).split(':')[1]] if 'tag' not in x else ['minecraft:fluid']
        if kind == 'aetherworks:machine':
            machine = r['machine']
            needs = [[_name(i)] for i in (FORGE if machine == 'aether_forge' else [machine])]
            needs += [self.options(i) for i in r.get('inputs', [])] + [fluid(f) for f in r.get('fluid_inputs', [])]
            if 'catalyst' in r:
                needs.append(self.options(r['catalyst']))
            for o in r.get('outputs', []):
                self.way(o['id'], needs)
            for o in r.get('fluid_outputs', []):
                self.way('~' + o['id'].split(':')[1], needs)
        elif kind == 'aetherworks:ritual':
            needs = [[_name(i)] for i in ALTAR + ['node_tap']] + [self.options(r['center'])] + [self.options(p) for p in r['pedestals']]
            effect = r['effect']
            if effect in ('ascend', 'everwell'):
                needs += [[_name(i)] for i in REACTOR]
            out = {'summon': 'hollow_core', 'open_rift': '@tarnish', 'ascend': '@crucible'}.get(effect) or r.get('result', {}).get('id')
            if out:
                self.way(out, needs)
        elif kind == 'aetherworks:refining':
            for o in r['outputs']:
                self.way('~' + o['id'].split(':')[1], [[_name(i)] for i in REFINERY] + [['~crude_oil']])
        elif 'result' in r:
            grid = [self.options(v) for v in r['key'].values()] if 'key' in r else [self.options(i) for i in r.get('ingredients', [])]
            if 'ingredient' in r:
                grid = [self.options(r['ingredient'])]
            self.way(r['result']['id'] if isinstance(r['result'], dict) else r['result'], grid)

    def solve(self):
        """needed[x]: everything that every way of getting x goes through."""
        self.way('@great_node', [[_name(i)] for i in CHAMBER])
        for f in [k for k in self.ways if k[0] == '~']:
            self.ways.setdefault(A + f[1:] + '_bucket', []).append([[f]])
        self.ways['~water'] = [[]]
        self.needed = known = {}
        changed = True
        while changed:
            changed = False
            for out, ways in self.ways.items():
                best = None
                for way in ways:
                    got = {out} if out != '~water' else set()
                    for options in way:
                        sets = [frozenset() if o.startswith('minecraft:') and o not in self.ways else known.get(o) for o in options]
                        if any(o.startswith('minecraft:') for o in options):
                            sets.append(frozenset())
                        sets = [s for s in sets if s is not None]
                        if not sets:
                            break
                        got |= frozenset.intersection(*sets)
                    else:
                        best = got if best is None else best & got
                if best is not None and known.get(out) != frozenset(best):
                    known[out] = frozenset(best)
                    changed = True

    def wants(self, task):
        """The things a task is about, as groups of alternatives. None if it is not about Aetherworks things."""
        if task['type'] == 'item':
            return [[task['item']]]
        if task['type'] == 'dimension' and task['dimension'].startswith(A):
            return [['@' + task['dimension'][len(A):]]]
        if task['type'] == 'advancement' and task['advancement'].startswith(A + 'progress/'):
            key = task['advancement'].split('/')[1]
            return [[_name(i)] for i in DONE_WITH[key]] if key in DONE_WITH else self.advancements.get(key, [])
        return []
