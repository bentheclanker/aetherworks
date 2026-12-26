"""What a chapter file may use. A chapter file starts with  from frame import *  and defines QUESTS = [quest(...), ...]."""


class Quest:
    def __init__(self, key, title, text, tasks, after, rewards, side, big, subtitle, icon, at):
        self.key, self.title, self.text, self.subtitle, self.icon, self.at = key, title, text, subtitle, icon, at
        self.after, self.side, self.big = after, side, big
        self.tasks, self.rewards = [], []
        for t in tasks:
            self.tasks.extend(t if isinstance(t, list) else [t])
        self.rewards.extend(rewards)
        # Filled in by build.py
        self.chapter = None
        self.x = self.y = 0.0

    @property
    def optional(self):
        return self.side or self.chapter.optional

    @property
    def size(self):
        return 1.5 if self.big else 1.0


def quest(key, title, text, tasks, after=(), rewards=(), side=False, big=False, subtitle='', icon=None, at=None):
    """key       fixed name, unique in the whole book. NEVER change it after a release: progress is stored under it.
    text      list of paragraphs, 2 to 5 sentences in all. **words** are shown in gold. & and { need no care.
    after     keys of the quests that must be done first, also from other chapters
    side      optional quest that branches off the main path
    big       a milestone, drawn larger
    icon      item id. Without one the first item task is shown.
    at        (x, y) to place it by hand. x grows to the right, y grows DOWN. Normally left out."""
    return Quest(key, title, [text] if isinstance(text, str) else list(text), list(tasks), list(after), list(rewards), side, big, subtitle, icon, at)


# ---- Tasks. An id without a namespace belongs to Aetherworks. ----

def full(id):
    return id if ':' in id else 'aetherworks:' + id


def _task(type, name, title='', **data):
    return dict(type=type, name=name, title=title, either=False, **data)


def item(id, count=1, title=''):
    """The player has this many at the same moment. Nothing is taken."""
    return _task('item', full(id), title, item=full(id), count=count)


def adv(id, title=''):
    """An advancement. adv('steel') is aetherworks:progress/steel, adv('farwritten:age') is farwritten:progress/age."""
    space, path = full(id).split(':')
    if '/' not in path:
        path = 'progress/' + path
    return _task('advancement', space + ':' + path, title, advancement=space + ':' + path)


def dim(id, title=''):
    return _task('dimension', full(id), title, dimension=full(id))


def kill(id, count=1, title=''):
    """Only for optional quests. For the bosses use adv(...), which every fighter gets."""
    return _task('kill', full(id), title, entity=full(id), count=count)


def check(title, name='check'):
    """The player clicks it. Only where nothing else works."""
    return _task('checkmark', name, title)


def either(*tasks):
    """One of these is enough. All tasks of a quest must then be in the same either(...)."""
    return [dict(t, either=True) for t in tasks]


# ---- Rewards ----

def gift(id, count=1):
    return dict(type='item', name=full(id), item=full(id), count=count)


def xp(points):
    return dict(type='xp', name='xp', xp=points)
