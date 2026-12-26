"""Builds the optional FTB Quests book for Aetherworks. Standard library only.

  python build.py                  check everything, then write out/config/ftbquests/quests and the three zips
  python build.py --check          only check (writes nothing here)
  python build.py --check nodes oil     the same, but show only what concerns these chapters. For writers.
  python build.py --skeleton nodes      print a chapter file with everything from the plan and empty texts
  python build.py --plan           write PLAN.md from plan.py, and check the plan itself
"""
import collections
import hashlib
import itertools
import math
import os
import re
import runpy
import shutil
import subprocess
import sys
import tempfile
import zipfile

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import plan as plan_file  # noqa: E402
import truth  # noqa: E402
from frame import full  # noqa: E402

BOOK = 'config/ftbquests/quests'
VERSION = '1.0'
STEP, ROW = 2.5, 1.5  # distance of two main quests, and of a side quest from its line

# ---- Rewards ----
MAX_XP, MAX_COUNT, MAX_GIFTS = 100, 16, 2
# Never given, whatever the quest. Regular expressions for whole ids; those without a namespace belong to Aetherworks.
FORBIDDEN = r'''
minecraft:(diamond|emerald|netherite|ancient_debris|gold_block|iron_block|enchanted|golden_apple|golden_carrot|totem|elytra|beacon|nether_star|dragon|echo_shard|shulker|end_crystal|trident|mace|heavy_core).*
minecraft:(ender_pearl|ender_eye|blaze_rod|blaze_powder|ghast_tear|wither_skeleton_skull|conduit|heart_of_the_sea|nautilus_shell|experience_bottle|spawner|written_book|writable_book|obsidian|crying_obsidian)
.*spawn_egg creative_.* minecraft:.*(_smithing_template|_music_disc|music_disc_.*|command_block|_ore)
hollow_core godspark unfinished_.* wellbone .*_trophy well_offering crucible_key rift_anchor everwell axiomite_crystal quintessence_mote .*_mote node_catalyst node_jar
aether_core ascendant_.* ascendium_.* .*_upgrade .*_core .*_controller .*_block .*_ore archive_.* .*memory_crystal.* fluid_crystal_.* pocket_archive blueprint data_matrix
(voidsteel|murksteel|dawnsteel|hushsteel|stillgold|empyrium|iridium|osmium|platinum|heavy_aetherium|superalloy|mirrorsteel|chimesilver|hallowbrass)_.* fuel_cell spent_aetherium_ingot
(nullite|hollowite|vexalite|eclipsite|horalite|soarstone|mnemosite|nodeglass)_crystal .*_shard homeward_bell rift_compass quench_charge superconducting_coil flight_core aether_ring
machine_frame press crusher alloy_kiln infuser centrifuge electrolyser purifier battery pump pumpjack refinery everwell aether_(burner|furnace|forge|reactor|lens|motor|staff) .*_(tap|vat|reactor|engine|separator|mixer|washer|chamber|plant|drum|rack|coil|vent|casing|altar|pedestal)
farwritten:.* modulararms.*:.*
'''.split()
# Things of the mod that may be given before a quest has asked for them: raw ore that lies around anyway.
BASICS = {'aetherworks:' + x for x in ('raw_tin', 'raw_lead', 'raw_zinc', 'cleansing_salt', 'aether_conduit')}

# ---- Tasks that a setting can make impossible. Such a quest must be optional and nothing may wait for it. ----
SWITCHED = {'aetherworks:progress/mutant', 'aetherworks:progress/close_call', 'aetherworks:progress/load_bearing', 'aetherworks:aether_thrall', 'aetherworks:shardling',
            'farwritten:progress/dangerous', 'farwritten:progress/portable'}
# Real items that no recipe or loot file shows: made by using something, or found.
MADE_OTHERWISE = {'farwritten:waybook', 'farwritten:worldbook', 'farwritten:page', 'minecraft:raw_copper', 'minecraft:raw_iron'}

GOLD = '&6'
AMERICAN = re.compile(r"\b(colors?|colou?red? gray|gray|armor|aluminum|sulfur\w*|center|centers|centered|favorite|neighbor\w*|meters?|liters?|fiber|catalog|mold|plow|\w+(?:iz)(?:e|es|ed|ing|er|ation))\b", re.I)
FINE = {'size', 'sizes', 'sized', 'prize', 'seize'}


class Problems:
    def __init__(self):
        self.bad, self.notes = [], []

    def add(self, chapter, text):
        self.bad.append((chapter, text))

    def note(self, chapter, text):
        self.notes.append((chapter, text))


def book_id(kind, key):
    """Always the same for the same key. 4A in front keeps it positive and out of the way of ids that FTB makes up."""
    return '4A' + hashlib.sha256(('aetherworks/%s/%s' % (kind, key)).encode()).hexdigest()[:14].upper()


# ---- Reading ----

def load(p, draft=False):
    """Chapters with the quests of their files. With draft, or without a file, the chapter has the quests of the plan, or none."""
    chapters = []
    planned = {c.key for c in plan_file.CHAPTERS}
    folder = os.path.join(HERE, 'chapters')
    for f in sorted(os.listdir(folder)):
        if f.endswith('.py') and f[:-3] not in planned:
            p.add(f[:-3], 'chapters/%s is not in plan.py' % f)
    for c in plan_file.CHAPTERS:
        c.planned = c.quests
        path = os.path.join(folder, c.key + '.py')
        c.written = os.path.isfile(path)
        if not draft:
            c.quests = []
            if c.written:
                try:
                    c.quests = list(runpy.run_path(path)['QUESTS'])
                except Exception as e:
                    p.add(c.key, 'chapters/%s.py cannot be read: %s: %s' % (c.key, type(e).__name__, e))
        for q in c.quests:
            q.chapter = c
        chapters.append(c)
    return chapters


# ---- Layout ----

def gap(a, b, size_a, size_b):
    return max(abs(a[0] - b[0]), abs(a[1] - b[1])) - (size_a + size_b) / 2


def off_line(p, a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    length = dx * dx + dy * dy
    t = 0 if not length else max(0, min(1, ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / length))
    return math.hypot(p[0] - a[0] - t * dx, p[1] - a[1] - t * dy)


def crossing(a, b, c, d):
    if a in (c, d) or b in (c, d):
        return False
    side = lambda p, q, r: (q[0] - p[0]) * (r[1] - p[1]) - (q[1] - p[1]) * (r[0] - p[0])
    return side(a, b, c) * side(a, b, d) < 0 and side(c, d, a) * side(c, d, b) < 0


def settle(columns, parents):
    """Moves the quests of a column up or down until no line runs through a quest and few lines cross."""
    main = [q for quests in columns.values() for q in quests]
    links = [(q, d) for q in main for d in parents(q) if d in main]

    def cost():
        lines = [((a.x, a.y), (b.x, b.y)) for a, b in links]
        out = sum(abs(q.y) for q in main) * 0.1 + sum(abs(a[1] - b[1]) for a, b in lines) * 0.2
        out += sum(100 for (a, b), line in zip(links, lines) for q in main if q is not a and q is not b and off_line((q.x, q.y), *line) < q.size / 2 + 0.2)
        return out + sum(10 for i, a in enumerate(lines) for b in lines[i + 1:] if crossing(*a, *b))
    best = cost()
    for _ in range(4):
        before = best
        for n in sorted(columns):
            quests = [q for q in columns[n] if not q.at]
            if not 0 < len(quests) < 5:
                continue
            keep = [q.y for q in quests]
            for ys in itertools.permutations([i * ROW for i in range(-3, 4)], len(quests)):
                if any(abs(a - b) < 2 * ROW for a, b in itertools.combinations(ys, 2)):
                    continue
                for q, y in zip(quests, ys):
                    q.y = y
                new = cost()
                if new < best - 1e-9:
                    best, keep = new, ys
            for q, y in zip(quests, keep):
                q.y = y
        if best == before:
            break


def layout(chapter):
    """Main quests run from left to right, one column for each step. Side quests take the nearest free place above or below."""
    here = {q.key: q for q in chapter.quests}
    parents = lambda q: [here[k] for k in q.after if k in here]
    main = [q for q in chapter.quests if not q.side]
    column = {}

    def depth(q, seen=()):
        if q.key in seen:
            return 0
        if q.key not in column:
            column[q.key] = max([depth(d, seen + (q.key,)) + 1 for d in parents(q) if not d.side] or [0])
        return column[q.key]
    columns = collections.defaultdict(list)
    for q in main:
        columns[depth(q)].append(q)
    for n, quests in columns.items():
        for i, q in enumerate(quests):
            q.x, q.y = q.at or (n * STEP, (i - (len(quests) - 1) / 2) * 2 * ROW)
    settle(columns, parents)
    placed = list(main)

    def fits(q, spot, strict):
        lines = [(spot, (d.x, d.y)) for d in parents(q) if d in placed]
        old = [((o.x, o.y), (d.x, d.y)) for o in placed for d in parents(o) if d in placed]
        for o in placed:
            if gap(spot, (o.x, o.y), q.size, o.size) < 0.2:
                return False
            if o not in parents(q) and any(off_line((o.x, o.y), *line) < o.size / 2 + 0.1 for line in lines):
                return False
        if any(off_line(spot, *line) < q.size / 2 + 0.1 for line in old):
            return False
        return not strict or not any(crossing(*a, *b) for a in lines for b in old)
    rest = [q for q in chapter.quests if q.side]
    while rest:
        q = next((r for r in rest if all(d in placed for d in parents(r))), rest[0])
        rest.remove(q)
        near = parents(q)[0] if parents(q) and parents(q)[0] in placed else None
        px, py = (near.x, near.y) if near else (0, 0)
        out = 1 if near and near.side and py > 0 else -1
        spots = [(dx, out * s * n * ROW) for n in (1, 2, 3, 4) for dx in (0, STEP / 2, -STEP / 2, STEP, -STEP) for s in (1, -1)]
        if near and near.side:
            spots = [(STEP / 2, 0), (STEP, 0)] + spots
        q.x, q.y = q.at or next(((px + dx, py + dy) for strict in (True, False) for dx, dy in spots if fits(q, (px + dx, py + dy), strict)), (px, py))
        placed.append(q)


# ---- Checks ----

def ancestors(quests):
    """All quests that come before each one. Loops are left out here and reported by check()."""
    before = {}

    def walk(k, path):
        if k in before or k not in quests:
            return before.get(k, set())
        if k in path:
            return set()
        out = set()
        for d in quests[k].after:
            out |= {d} | walk(d, path + (k,))
        before[k] = out
        return out
    for k in quests:
        walk(k, ())
    return before


def words(text):
    return len(re.findall(r'[.!?](?=\s|$|\*)', text))


def check(chapters, p, making, known, draft=False):
    quests = {}
    planned = {q.key: q for c in chapters for q in c.planned}
    for c in chapters:
        if c.icon not in known['item']:
            p.add(c.key, 'unknown icon ' + c.icon)
        for q in c.quests:
            if not re.fullmatch('[a-z][a-z0-9_]*', q.key):
                p.add(c.key, 'bad key %r' % q.key)
            if q.key in quests:
                p.add(c.key, 'key %s is used twice' % q.key)
            quests[q.key] = q
    before = ancestors(quests)
    title_of = collections.Counter((q.chapter.key, q.title) for q in quests.values())
    teachers = collections.defaultdict(list)
    missing, untaught = {}, []
    taught = {}
    for q in quests.values():
        for t in q.tasks:
            for group in making.wants(t):
                for i in group if len(group) == 1 else []:
                    teachers[i].append(q.key)
        got = {i for t in q.tasks for group in making.wants(t) for i in group}
        taught[q.key] = got | {'~' + i.split(':')[1][:-7] for i in got if i.endswith('_bucket')}

    for c in chapters:
        bad = lambda q, text: p.add(c.key, '%s: %s' % (q.key, text))
        note = lambda q, text: p.note(c.key, '%s: %s' % (q.key, text))
        if c.quests and not draft:
            for k in [q.key for q in c.planned if q.key not in quests]:
                p.add(c.key, 'the planned quest %s is missing' % k)
        for q in c.quests:
            old = planned.get(q.key)
            if not old:
                bad(q, 'is not in plan.py. Add it there or use the planned key')
            elif not draft:
                # Compared as sets, so the order does not matter.
                sig = lambda x: sorted((t['type'], t['name'], t.get('count', 1), t['either']) for t in x.tasks)
                if sig(old) != sig(q):
                    note(q, 'its tasks differ from the plan')
                if sorted(old.after) != sorted(q.after):
                    note(q, 'comes after %s, in the plan after %s' % (q.after, old.after))
            # What it depends on
            for k in q.after:
                if k not in quests:
                    (note if k in planned else bad)(q, 'comes after %s, which is not written yet' % k if k in planned else 'comes after the unknown quest ' + k)
                    continue
                d = quests[k]
                if d.optional and not q.optional:
                    bad(q, 'is a main quest but waits for the optional quest ' + k)
                if d.chapter.addon and d.chapter.addon != c.addon:
                    bad(q, 'waits for %s of the add-on %s' % (k, d.chapter.addon))
                if any(k in before.get(o, ()) for o in q.after if o != k):
                    bad(q, 'does not need to name %s, which comes before another of its quests anyway' % k)
                if any(t['name'] in SWITCHED for t in d.tasks) and not any(t['either'] and t['name'] not in SWITCHED for t in d.tasks):
                    bad(q, 'waits for %s, which a setting can make impossible' % k)
            if q.key in before[q.key]:
                bad(q, 'waits for itself (loop)')
            if not q.after and q is not chapters[0].quests[0]:
                bad(q, 'comes after nothing')
            # Tasks
            if not q.tasks:
                bad(q, 'has no task')
            if len({t['either'] for t in q.tasks}) > 1:
                bad(q, 'mixes either(...) with other tasks')
            for t, n in collections.Counter((t['type'], t['name']) for t in q.tasks).items():
                if n > 1:
                    bad(q, 'has the task %s twice' % (t,))
            for t in q.tasks:
                kind = t['type']
                if kind == 'checkmark':
                    if not t['title']:
                        bad(q, 'has a checkmark without a title')
                elif t['name'] not in known[{'kill': 'entity'}.get(kind, kind)]:
                    bad(q, 'unknown %s %s' % (kind, t['name']))
                if t['name'] in SWITCHED and not q.optional and not t['either']:
                    bad(q, '%s depends on a setting, so the quest must be optional' % t['name'])
                if kind == 'kill' and not q.optional:
                    bad(q, 'kills count only for the one who strikes last. Use adv(...)')
                if kind == 'item' and t['name'].startswith('aetherworks:') and t['name'] not in making.needed:
                    bad(q, 'nothing gives ' + t['name'])
            # Its things must not need what is taught only later
            needs = set()
            for t in q.tasks:
                for group in making.wants(t):
                    sets = [making.needed[i] for i in group if i in making.needed]
                    if sets:
                        needs |= frozenset.intersection(*sets)
            own = taught[q.key]
            missing[q.key] = needs - own
            for i in sorted(needs - own):
                who = teachers.get(i, [])
                metal = re.sub('_(plate|wire|rod|gear|nugget)$', '_ingot', i)
                if any(k in before[q.key] for k in teachers.get(metal, [])):
                    continue
                if not who or any(k in before[q.key] or k == q.key for k in who):
                    continue
                if all(q.key in before.get(k, ()) for k in who):
                    bad(q, 'needs %s, which is only the task of the later quest %s' % (i, who[0]))
                elif not any(quests[k].optional for k in who):
                    untaught.append((q, i, who[0]))
            # Namespaces and icon
            used = [t['name'] for t in q.tasks if t['type'] not in ('checkmark',)] + [r['item'] for r in q.rewards if r['type'] == 'item'] + ([full(q.icon)] if q.icon else [])
            for i in used:
                space = i.split(':')[0]
                owner = 'modular_arms' if space.startswith('modulararms') else 'farwritten' if space == 'farwritten' else None
                if owner and owner != c.addon:
                    bad(q, 'uses %s, which only exists with the add-on mod' % i)
            if q.icon and full(q.icon) not in known['item']:
                bad(q, 'unknown icon ' + q.icon)
            # Rewards
            if not q.rewards:
                bad(q, 'has no reward')
            gifts = [r for r in q.rewards if r['type'] == 'item']
            if len(gifts) > MAX_GIFTS or len(q.rewards) != len({r['name'] for r in q.rewards}):
                bad(q, 'has too many rewards, or one twice')
            for r in q.rewards:
                if r['type'] == 'xp':
                    if not 0 < r['xp'] <= MAX_XP:
                        bad(q, 'gives %d experience, more than %d' % (r['xp'], MAX_XP))
                    continue
                i = r['item']
                if i not in known['item']:
                    bad(q, 'unknown reward ' + i)
                if not 0 < r['count'] <= MAX_COUNT:
                    bad(q, 'gives %d of %s, more than %d' % (r['count'], i, MAX_COUNT))
                if any(re.fullmatch(f if ':' in f or f.startswith('.*spawn') else 'aetherworks:' + f, i) for f in FORBIDDEN):
                    bad(q, 'must not give ' + i)
                asked = {t['name'] for k in before[q.key] | {q.key} if k in quests for t in quests[k].tasks}
                if not i.startswith('minecraft:') and i not in BASICS | asked:
                    bad(q, 'gives %s before any quest has asked for it' % i)
            for t in q.tasks:
                if t['type'] == 'item':
                    given = sum(r.get('count', 0) for k in before[q.key] if k in quests for r in quests[k].rewards if r['name'] == t['name'])
                    if given >= t['count']:
                        bad(q, 'asks for %d %s, but the quests before it give %d' % (t['count'], t['name'], given))
            # Texts
            if title_of[c.key, q.title] > 1 or not q.title:
                bad(q, 'has no title, or one that another quest of the chapter has')
            if draft:
                continue
            text = ' '.join(q.text)
            if not 2 <= words(text) <= 5 or not q.text or not all(s.strip() for s in q.text):
                bad(q, 'has %d sentences. 2 to 5 are wanted, and no empty paragraph' % words(text))
            if len(text) > 650:
                bad(q, 'its text has %d letters. Keep it below 650' % len(text))
            for s in q.text + [q.title, q.subtitle] + [t['title'] for t in q.tasks]:
                if re.search('[\u2013\u2014]|TODO|&#|\u00a7|\n|\\\\', s):
                    bad(q, 'has a long dash, TODO, a colour code, a backslash or a line break in %r' % s[:50])
                if s.count('**') % 2:
                    bad(q, 'has a single ** in %r' % s[:50])
                if any(ord(ch) > 0x24F for ch in s):
                    bad(q, 'has an unusual letter in %r' % s[:50])
                for m in AMERICAN.finditer(s):
                    if m[0].lower() not in FINE:
                        bad(q, 'British spelling: ' + m[0])
        # Places
        for i, a in enumerate(c.quests):
            for b in c.quests[i + 1:]:
                if gap((a.x, a.y), (b.x, b.y), a.size, b.size) < 0:
                    bad(a, 'lies on top of ' + b.key)
            for d in (quests[k] for k in a.after if k in quests and quests[k].chapter is c):
                for o in c.quests:
                    if o not in (a, d) and off_line((o.x, o.y), (a.x, a.y), (d.x, d.y)) < o.size / 2:
                        bad(a, 'its line to %s runs through %s. Use at=(x, y) for one of them' % (d.key, o.key))
    for q, i, k in untaught:
        # Only where it comes up first, not again in every quest after that.
        if not any(i in missing.get(o, ()) or i in taught.get(o, ()) for o in before[q.key]):
            p.note(q.chapter.key, '%s: needs %s, the task of %s, which does not have to come before it. Say where it comes from' % (q.key, i, k))
    return quests


# ---- Writing ----

class Raw(str):
    """A number that is written as it stands."""


def snbt(value, indent=0):
    tab = '\t' * indent
    if isinstance(value, Raw):
        return str(value)
    if isinstance(value, bool):
        return 'true' if value else 'false'
    if isinstance(value, float):
        return '%sd' % (0.0 if value == 0 else round(value, 3))
    if isinstance(value, int):
        return str(value)
    if isinstance(value, str):
        return '"%s"' % value.replace('\\', '\\\\').replace('"', '\\"')
    if isinstance(value, list):
        if not value:
            return '[ ]'
        return '[\n' + ''.join('%s\t%s\n' % (tab, snbt(v, indent + 1)) for v in value) + tab + ']'
    return '{\n' + ''.join('%s\t%s: %s\n' % (tab, k, snbt(v, indent + 1)) for k, v in value.items()) + tab + '}'


def styled(text):
    """Plain text as FTB wants it. & and { start codes there, so they are escaped; **x** becomes gold."""
    text = text.replace('&', '\\&').replace('{', '\\{')
    text = re.sub(r'\*\*(.+?)\*\*', GOLD + r'\1&r', text)
    # A whole line in brackets would be taken for JSON.
    return '&r' + text if text[:1] in '[{' else text


def write(path, value):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write(snbt(value) + '\n')


def write_book(root, chapters):
    """The whole book. Text and group headings of add-ons are always there and do no harm while their chapters are missing."""
    lang = {'file.0000000000000001.title': 'Aetherworks'}
    write(os.path.join(root, 'data.snbt'), {
        'version': 13, 'default_autoclaim_rewards': 'disabled', 'default_consume_items': False, 'default_quest_disable_jei': False, 'default_quest_shape': 'circle',
        'default_reward_team': False, 'detection_delay': 20, 'disable_gui': False, 'drop_book_on_death': False, 'drop_loot_crates': False, 'emergency_items_cooldown': 300,
        'fallback_locale': 'en_us', 'grid_scale': 0.5, 'hide_excluded_quests': False, 'icon': {'id': 'aetherworks:aether_guide'}, 'lock_message': '',
        'loot_crate_no_drop': {'boss': 0, 'monster': 600, 'passive': 4000}, 'pause_game': False, 'progression_mode': 'flexible', 'show_lock_icons': True, 'verify_on_load': True})
    groups = {k: book_id('group', k) for k, _ in plan_file.GROUPS}
    write(os.path.join(root, 'chapter_groups.snbt'), {'chapter_groups': [{'id': groups[k]} for k, _ in plan_file.GROUPS]})
    for k, title in plan_file.GROUPS:
        lang['chapter_group.%s.title' % groups[k]] = styled(title)
    for n, c in enumerate(chapters):
        if not c.quests:
            continue
        cid = book_id('chapter', c.key)
        lang['chapter.%s.title' % cid] = styled(c.title)
        lang['chapter.%s.chapter_subtitle' % cid] = [styled(c.subtitle)]
        quests = []
        for q in c.quests:
            qid = book_id('quest', q.key)
            lang['quest.%s.title' % qid] = styled(q.title)
            if q.subtitle:
                lang['quest.%s.quest_subtitle' % qid] = styled(q.subtitle)
            lines = []
            for s in q.text:
                lines += ([''] if lines else []) + [styled(s)]
            if lines:
                lang['quest.%s.quest_desc' % qid] = lines
            out = {'id': qid, 'x': float(q.x), 'y': float(q.y)}
            if q.big:
                out.update(shape='hexagon', size=q.size)
            elif q.optional:
                out['shape'] = 'diamond'
            icon = q.icon and full(q.icon) or next((t['item'] for t in q.tasks if t['type'] == 'item'), None)
            if icon:
                out['icon'] = {'id': icon}
            if q.optional:
                out['optional'] = True
            if q.after:
                out['dependencies'] = [book_id('quest', k) for k in q.after]
            out['tasks'], out['rewards'] = [], []
            for t in q.tasks:
                tid = book_id('task', '%s/%s/%s' % (q.key, t['type'], t['name']))
                task = {'id': tid, 'type': t['type']}
                if t['type'] == 'item':
                    task.update(item={'id': t['item']}, count=Raw('%dL' % t['count']))
                elif t['type'] == 'kill':
                    task.update(entity=t['entity'], value=Raw('%dL' % t['count']))
                elif t['type'] == 'dimension':
                    task['dimension'] = t['dimension']
                elif t['type'] == 'advancement':
                    task.update(advancement=t['advancement'], criterion='')
                if t['either']:
                    task['optional_task'] = True
                if t['title']:
                    lang['task.%s.title' % tid] = styled(t['title'])
                out['tasks'].append(task)
            for r in q.rewards:
                reward = {'id': book_id('reward', '%s/%s' % (q.key, r['name'])), 'type': r['type']}
                reward.update({'item': {'id': r['item']}, 'count': r['count']} if r['type'] == 'item' else {'xp': r['xp']})
                out['rewards'].append(reward)
            quests.append(out)
        write(os.path.join(root, 'chapters', c.key + '.snbt'), {
            'id': cid, 'filename': c.key, 'group': groups[c.group], 'order_index': n, 'icon': {'id': c.icon}, 'default_quest_shape': '',
            'default_hide_dependency_lines': False, 'autofocus_id': book_id('quest', c.quests[0].key), 'quests': quests, 'quest_links': []})
    write(os.path.join(root, 'lang/en_us.snbt'), lang)
    return lang


def run_checker(root, known, p, what):
    """The separate checker reads the finished files again, as FTB would."""
    listing = os.path.join(root, '..', 'item_ids.txt')
    with open(listing, 'w') as f:
        f.write('\n'.join(sorted(known['item'])))
    r = subprocess.run([sys.executable, '-I', os.path.join(HERE, 'check_quests.py'), root, listing], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, universal_newlines=True)
    os.remove(listing)
    if r.returncode:
        for line in r.stdout.strip().splitlines():
            p.add('', 'check_quests.py, %s: %s' % (what, line))
    return r.stdout.strip().splitlines()[-1] if r.stdout.strip() else 'check_quests.py said nothing'


def verify(chapters, known, p):
    """Writes the book to a folder that is thrown away: once whole, once without the add-ons and their text."""
    with tempfile.TemporaryDirectory() as tmp:
        whole = os.path.join(tmp, 'whole', 'quests')
        write_book(whole, chapters)
        result = run_checker(whole, known, p, 'whole book')
        ids = [i for f in walk_files(whole) if f.startswith('chapters/') for i in re.findall(r'\bid: "([0-9A-F]{16})"', open(os.path.join(whole, f), encoding='utf-8').read())]
        for i, n in collections.Counter(ids).items():
            if n > 1:
                p.add('', 'id %s is used %d times' % (i, n))
        run_checker(write_core(os.path.join(tmp, 'core', 'quests'), chapters), known, p, 'core without add-ons')
    return result


def write_core(root, chapters):
    write_book(root, [c for c in chapters if not c.addon])
    return root


def walk_files(root):
    return sorted(os.path.relpath(os.path.join(d, f), root).replace('\\', '/') for d, _, files in os.walk(root) for f in files)


# ---- Zips ----

README = {
    'core': '''Aetherworks quest book {version}: the core
==========================================

A guide through Aetherworks in {quests} quests. It is optional: the mod works without it.

You need
  Minecraft 1.21.1 with NeoForge, and Aetherworks
  FTB Quests, FTB Library, FTB Teams and Architectury API (for NeoForge 1.21.1)

Install
  1. Close the game, or stop the server.
  2. BACK UP YOUR OWN QUESTS FIRST: if the folder config/ftbquests/quests exists, copy it to a safe place and then
     delete it. This book replaces it. It cannot be mixed with another quest book by copying.
  3. Copy the folder "config" from this zip into the game folder, the one that holds "mods".
     On a server, only the server needs these files.
  4. Do you play with Modular Arms or Farwritten? Copy the "config" folder of their zips in as well.
  5. Start the game. The book opens from the button in the inventory.

Update
  Do the same again. Your progress is stored in the world and stays.

Remove
  Delete config/ftbquests/quests, and put your own quests back.
''',
    'modular_arms': '''Aetherworks quest book {version}: add-on for Modular Arms
=====================================================

Adds {quests} quests to the core book.

You need
  The core quest book, installed first, with everything that it needs
  Modular Arms

Install
  1. Close the game, or stop the server. Back up config/ftbquests/quests if you have changed it.
  2. Copy the folder "config" from this zip into the game folder, the one that holds "mods".

Two chapters
  modular_arms.snbt            needs only Modular Arms itself
  modular_arms_modules.snbt    needs the modules Smeltery, Power, Armour and Vault as well. If you do not have all of
                               them, delete this file from config/ftbquests/quests/chapters.
  Without these mods, leave the files out: their quests could never be finished. The core book does not need them.
''',
    'farwritten': '''Aetherworks quest book {version}: add-on for Farwritten
===================================================

Adds {quests} quests to the core book.

You need
  The core quest book, installed first, with everything that it needs
  Farwritten

Install
  1. Close the game, or stop the server. Back up config/ftbquests/quests if you have changed it.
  2. Copy the folder "config" from this zip into the game folder, the one that holds "mods".

Without Farwritten, leave this out: its quests could never be finished. The core book does not need it.
''',
}


def pack(out, chapters):
    addon_files = {'chapters/%s.snbt' % c.key: c.addon for c in chapters if c.addon}
    made = []
    for name in ('core', 'modular_arms', 'farwritten'):
        mine = [f for f in walk_files(os.path.join(out, BOOK)) if addon_files.get(f, 'core') == name]
        count = sum(len(c.quests) for c in chapters if (c.addon or 'core') == name)
        path = os.path.join(out, 'aetherworks_quests_%s.zip' % name)
        if os.path.exists(path):
            os.remove(path)
        if not count:
            continue
        with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED) as z:
            def put(where, data):
                info = zipfile.ZipInfo(where, (2026, 1, 1, 0, 0, 0))  # the same input gives the same zip
                info.compress_type, info.external_attr = zipfile.ZIP_DEFLATED, 0o644 << 16
                z.writestr(info, data)
            put('README.txt', README[name].format(version=VERSION, quests=count).replace('\n', '\r\n'))
            for f in mine:
                with open(os.path.join(out, BOOK, f), 'rb') as file:
                    put(BOOK + '/' + f, file.read())
        made.append('%s (%d quests)' % (os.path.basename(path), count))
    return made


# ---- Plan ----

def call(t):
    """A task or reward as it is written in a chapter file."""
    short = lambda i: i[len('aetherworks:'):] if i.startswith('aetherworks:') else i
    count = ', %d' % t['count'] if t.get('count', 1) != 1 else ''
    if t['type'] == 'advancement':
        return "adv('%s')" % short(t['name']).replace('progress/', '')
    if t['type'] == 'checkmark':
        return "check('%s')" % t['title']
    if t['type'] == 'xp':
        return 'xp(%d)' % t['xp']
    return "%s('%s'%s)" % ({'dimension': 'dim'}.get(t['type'], t['type']), short(t['name']), count)


def calls(tasks):
    some = ', '.join(map(call, tasks))
    return 'either(%s)' % some if tasks and tasks[0]['either'] else some


def skeleton(c):
    out = ['"""%s: %s."""' % (c.title, c.subtitle), 'from frame import *', '', 'QUESTS = [']
    for q in c.quests:
        out += ['    # ' + q.note, '    quest(%r, %r, [' % (q.key, q.title), "        '',", '    ], [%s],' % calls(q.tasks)]
        rewards = ', '.join(call(r) if r['type'] == 'xp' else call(r).replace('item(', 'gift(', 1) for r in q.rewards)
        out.append('        after=%r, rewards=[%s]%s%s),' % (q.after, rewards, ', side=True' if q.side else '', ', big=True' if q.big else ''))
    return '\n'.join(out + [']', ''])


def write_plan(chapters):
    with open(os.path.join(HERE, 'plan_head.md'), encoding='utf-8') as f:
        out = [f.read().rstrip(), '']
    count = lambda cs: sum(len(c.quests) for c in cs)
    out += ['## Chapters', '', '| Part | Chapter | File | Quests | Main | Zip |', '|---|---|---|---|---|---|']
    for c in chapters:
        out.append('| %s | %s | `chapters/%s.py` | %d | %d | %s |' % (c.part, c.title, c.key, len(c.quests), sum(not q.optional for q in c.quests), c.addon or 'core'))
    out += ['', '**%d quests** in %d chapters. ' % (count(chapters), len(chapters)) + ' '.join(
        'Part %s: %d (%s).' % (k, count([c for c in chapters if c.part == k]), v) for k, v in plan_file.PARTS.items()), '']
    for n, c in enumerate(chapters, 1):
        out += ['## %d. %s (`%s`, part %s)' % (n, c.title, c.key, c.part), '', '*%s.* Icon `%s`, group "%s"%s%s' % (
            c.subtitle, c.icon, dict(plan_file.GROUPS)[c.group], '. All quests are optional' if c.optional else '', '. Add-on: ' + c.addon if c.addon else ''), '',
            '| Key | Title | Task | After | Reward | Content |', '|---|---|---|---|---|---|']
        for q in c.quests:
            mark = ' **(big)**' if q.big else ''
            mark += ' *(side)*' if q.side else ''
            rewards = ', '.join(call(r).replace('item(', 'gift(', 1) for r in q.rewards)
            out.append('| `%s` | %s%s | `%s` | %s | `%s` | %s |' % (q.key, q.title, mark, calls(q.tasks), ', '.join('`%s`' % k for k in q.after) or 'nothing', rewards, q.note.replace('|', '/')))
        out.append('')
    with open(os.path.join(HERE, 'PLAN.md'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(out))


# ---- Start ----

def main(args):
    mode = args[0] if args else ''
    if mode not in ('', '--check', '--plan', '--skeleton') or mode in ('', '--plan') and len(args) > 1:
        print(__doc__)
        return 2
    keys = {c.key for c in plan_file.CHAPTERS}
    if [a for a in args[1:] if a not in keys]:
        print('Unknown chapter. There are: ' + ' '.join(c.key for c in plan_file.CHAPTERS))
        return 2
    if mode == '--skeleton':
        print('\n'.join(skeleton(c) for c in plan_file.CHAPTERS if c.key in args[1:]))
        return 0
    p, draft = Problems(), mode == '--plan'
    chapters = load(p, draft)
    known, making = truth.ids(), truth.Making()
    for c in chapters:
        layout(c)
    quests = check(chapters, p, making, known, draft)
    result = verify(chapters, known, p) if quests and not any('used twice' in t for _, t in p.bad) else 'not written'
    if mode == '':
        for c in chapters:
            if not c.quests and not any(k == c.key for k, _ in p.bad):
                p.note(c.key, 'is not written yet, so the book is not complete')
    wanted = set(args[1:])
    for name, found in (('PROBLEM', p.bad), ('note', p.notes)):
        for k, text in found:
            if not wanted or k in wanted or not k:
                print('%-8s %s%s' % (name, k + ': ' if k else '', text))
    print('%d of %d chapters, %d quests. %s' % (sum(bool(c.quests) for c in chapters), len(chapters), len(quests), result))
    if draft:
        write_plan(chapters)
        print('Written: PLAN.md')
    failed = [1 for k, _ in p.bad if not wanted or k in wanted or not k]
    if mode == '':
        out = os.path.join(HERE, 'out')
        if failed:
            print('%d problems. Nothing was written.' % len(p.bad))
            return 1
        shutil.rmtree(os.path.join(out, 'config'), ignore_errors=True)
        write_book(os.path.join(out, BOOK), chapters)
        if not all(c.quests for c in chapters):
            print('NOT COMPLETE: only the chapters that are written are in it.')
        print('Written: out/%s\n         ' % BOOK + '\n         '.join(pack(out, chapters)))
    return 1 if failed else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
