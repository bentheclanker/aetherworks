"""Offline check of an FTB Quests 2101.1.x book.  python -I check_quests.py <quests folder> [item_ids.txt]
Follows the rules of FTB Library's own SNBT parser. item_ids.txt: one known item id per line (optional)."""
import os, re, sys
NUM = [(r'[+-]?\d+[bB]', lambda s: int(s[:-1])), (r'[+-]?\d+[sS]', lambda s: int(s[:-1])),
       (r'[+-]?\d+[lL]', lambda s: int(s[:-1])), (r'[+-]?\d+', int),
       (r'[+-]?(\d+\.?\d*|\.\d+)[dDfF]?', lambda s: float(s.rstrip('dDfF')))]
class P:
    def __init__(s, t):
        s.b = ''.join(('' if l.strip().startswith(('#', '//')) else l) + '\n' for l in t.splitlines()); s.i = 0
    def err(s, m): raise ValueError('%s at line %d' % (m, s.b.count('\n', 0, s.i) + 1))
    def ch(s):
        if s.i >= len(s.b): s.err('unexpected end of file')
        s.i += 1; return s.b[s.i - 1]
    def ns(s):
        while True:
            c = s.ch()
            if c > ' ': return c
    def word(s, c):
        while True:
            d = s.ch()
            if d.isalpha() or d.isdigit() or d in '._-+': c += d
            else: s.i -= 1; return c
    def quoted(s, q):
        o = ''
        while True:
            c = s.ch()
            if c == '\n': s.err('newline in string')
            if c == '\\':
                e = s.ch()
                if e not in '"\\tbnrf': s.err('bad escape \\' + e)
                o += {'t': '\t', 'b': '\b', 'n': '\n', 'r': '\r', 'f': '\f'}.get(e, e)
            elif c == q: return o
            else: o += c
    def tag(s, c):
        if c == '{':
            o = {}
            while True:
                c = s.ns()
                if c == '}': return o
                if c == ',': continue
                k = s.quoted(c) if c in '"\'' else s.word(c)
                if s.ns() not in ':=': s.err('expected : after ' + k)
                if k in o: s.err('double key ' + k)
                o[k] = s.tag(s.ns())
        if c == '[':
            o = []
            m = re.match(r'\s*[ILBilb]\s*;', s.b[s.i:])
            if m: s.i += m.end()
            while True:
                c = s.ns()
                if c == ']': return o
                if c != ',': o.append(s.tag(c))
                if len({type(x) for x in o}) > 1: s.err('mixed list')
        if c in '"\'': return s.quoted(c)
        w = s.word(c)
        if w in ('true', 'false'): return w == 'true'
        for r, f in NUM:
            if re.fullmatch(r, w): return f(w)
        return w
bad = []; ids = {'0000000000000001': 'file'}; tables = set(); deps = []; items = []
def rep(f, m): bad.append('%s: %s' % (f, m))
def load(root, rel):
    raw = open(os.path.join(root, rel), 'rb').read()
    if raw[:3] == b'\xef\xbb\xbf': rep(rel, 'has a BOM, FTB cannot read it')
    try:
        p = P(raw.decode('utf-8-sig')); return p.tag(p.ns())
    except ValueError as e: rep(rel, str(e)); return {}
def reg(f, o, kind):
    i = o.get('id')
    if not isinstance(i, str) or not re.fullmatch('[0-7][0-9A-F]{15}', i): rep(f, '%s has bad id %r' % (kind, i)); return
    if i in ids: rep(f, 'id %s used twice' % i)
    ids[i] = kind
    ic = o.get('icon')
    if ic is not None:
        if isinstance(ic, dict): items.append((f, i, ic.get('id')))
        else: rep(f, i + ': icon must be { id: ... }')
def item(f, o):
    if o.get('type', 'item') == 'item':
        it = o.get('item'); items.append((f, o.get('id'), it.get('id') if isinstance(it, dict) else it))
def text(f, k, s):
    t = s.strip()
    if t[:1] + t[-1:] in ('[]', '{}') and not t.startswith(('{image:', '{open_url:', '{@pagebreak}')):
        import json
        try: json.loads(t)
        except ValueError as e: rep(f, '%s: line in brackets is not JSON (%s)' % (k, e))
        return
    if re.search(r'(?<!\\)[&\u00a7](?!#[0-9A-Fa-f]{6}|[0-9a-fklmnorz])', s): rep(f, '%s: bad & code in %r' % (k, s[:60]))
def main(root, known):
    d = load(root, 'data.snbt')
    if d.get('version') != 13: rep('data.snbt', 'version is not 13')
    for g in load(root, 'chapter_groups.snbt').get('chapter_groups', []): reg('chapter_groups.snbt', g, 'chapter_group')
    n = q = 0
    for sub in ('reward_tables', 'chapters'):
        p = os.path.join(root, sub)
        for fn in sorted(os.listdir(p)) if os.path.isdir(p) else []:
            f = sub + '/' + fn
            if not re.fullmatch(r'[a-z0-9][a-z0-9_]*\.snbt', fn): rep(f, 'bad file name'); continue
            o = load(root, f); 
            if sub == 'reward_tables':
                reg(f, o, 'reward_table'); tables.add(int(o.get('id') or '0', 16))
                for r in o.get('rewards', []): reg(f, r, 'reward'); item(f, r)
                continue
            n += 1; reg(f, o, 'chapter')
            if o.get('filename') != fn[:-5]: rep(f, 'filename key differs from file name')
            if o.get('group'): deps.append((f, o['group'], 'chapter_group'))
            if 'default_quest_size' in o and not isinstance(o['default_quest_size'], float): rep(f, 'default_quest_size must be a double')
            for x in o.get('quests', []):
                q += 1; reg(f, x, 'quest')
                if 'icon_scale' in x and not isinstance(x['icon_scale'], float): rep(f, x['id'] + ': icon_scale must be a double')
                deps.extend((f, i, None) for i in x.get('dependencies', []) if not i.startswith('#'))
                if not x.get('tasks'): rep(f, '%s has no tasks' % x.get('id'))
                for t in x.get('tasks', []): reg(f, t, 'task'); item(f, t)
                for r in x.get('rewards', []):
                    reg(f, r, 'reward'); item(f, r)
                    if r.get('type') in ('choice', 'random', 'loot', 'all_table') and r.get('table_id') not in tables: rep(f, '%s: unknown table_id' % r['id'])
            for x in o.get('quest_links', []): reg(f, x, 'quest_link'); deps.append((f, x.get('linked_quest'), 'quest'))
            for x in o.get('images', []): reg(f, x, 'image')
    for f, i, kind in deps:
        if i not in ids or (kind and ids[i] != kind): rep(f, 'refers to unknown %s %s' % (kind or 'object', i))
    lang = os.path.join(root, 'lang')
    for fn in sorted(os.listdir(lang)):
        for k, v in load(root, 'lang/' + fn).items():
            m = re.fullmatch(r'([a-z_]+)\.([0-9A-F]{16})\.(title|quest_subtitle|quest_desc|chapter_subtitle)', k)
            if not m: rep('lang/' + fn, 'bad key ' + k); continue
            if ids.get(m[2]) != m[1]: rep('lang/' + fn, 'no such object: ' + k)
            if isinstance(v, list) != (m[3] in ('quest_desc', 'chapter_subtitle')): rep('lang/' + fn, 'string/list mix-up: ' + k)
            for s in v if isinstance(v, list) else [v]: text('lang/' + fn, k, str(s))
    for f, i, it in items:
        if not it or not re.fullmatch('[a-z0-9_.-]+:[a-z0-9_./-]+', it): rep(f, '%s: bad item id %r' % (i, it))
        elif known and it not in known: rep(f, '%s: unknown item %s' % (i, it))
    print('\n'.join(bad)); print('%d chapters, %d quests, %d reward tables, %d problems' % (n, q, len(tables), len(bad)))
    return 1 if bad else 0
if __name__ == '__main__':
    sys.exit(main(sys.argv[1], set(open(sys.argv[2]).read().split()) if len(sys.argv) > 2 else None))
