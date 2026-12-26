# Aetherworks quest book: the plan

This file is made by `python build.py --plan` from `plan.py` (the lists) and `plan_head.md` (this text). Change those, not this one.

## For writers

1. Write only the files of your part, `chapters/<file>.py`. `chapters/welcome.py` is the finished example. Leave `plan.py`, `build.py`, `frame.py` and `truth.py` alone and report what should change there.
2. Start with `python build.py --skeleton <file>`. It prints the chapter with keys, titles, tasks, dependencies and rewards filled in. You add the texts and remove the notes.
3. Check with `python build.py --check <file> <file>`. It writes nothing, so several writers can work at the same time. `PROBLEM` must go away. A `note` may stay if the text deals with it. "Not written yet" is normal while others are at work.
4. The full build, `python build.py`, comes last, when all chapters are there. It refuses to write while there is any problem.

### Texts

- 2 to 5 sentences, below 650 letters, in one or two paragraphs. British spelling, short plain words, "you", friendly. No long dashes.
- Say **what** to make or do, **how**, and **why** it is worth it. Mention the one mistake that people make here.
- The last column below is a reminder and **not a source**. It was partly written from memory. Look up every number, recipe and mechanism again:
  - texts and numbers of the guide: `src/generated/resources/assets/aetherworks/lang/en_us.json`, keys `guide.aetherworks.*`. A `%s` stands for a number from the code, see `src/main/java/com/aetherworks/guide`.
  - recipes: `src/generated/resources/data/aetherworks/recipe`, also `minecraft/recipe` for changed vanilla recipes. Rituals are recipes too.
- Numbers that a setting changes (aether use, speed, output, corruption, amounts of oil) belong in the text only if they help. Then say "normally".
- Item names exactly as in the lang file, `**in gold**` at the first important place. `&`, `{` and quotes need no care.
- If a quest needs something that this path has not taught (the check prints a note), say in one sentence where it comes from.

### Tasks

- `item(id, count)`, `adv(id)` (`adv('steel')` is `aetherworks:progress/steel`), `dim(id)`, `check(title)`, `kill(id, count)`, `either(...)` for "one of these". Items are never consumed.
- An item task remembers the highest number that was held at one time. Building parts are used up as they are made, so ask for a few only: 8 Forge Casings, not 32. Write the full number in the text.
- Boss advancements: the Wellmaw and the Unfinished count for everyone who fought. The Hollow Engineer counts only for the killer, so that quest also accepts the Hollow Core.
- Each Hollow Engineer drops one Hollow Core. The first Rift Anchor, the Node Catalyst and the Crucible Key each want one. Say so. He can be summoned again.
- Mutants, close calls in the reactor and the dangers of ages depend on settings. Such quests are optional and nothing waits for them.
- "Harder vanilla recipes" can be off. Never say that a vanilla recipe **must** need our materials, say "normally".
- Modular Arms: strong metals normally must be cast in the Smeltery, which is a module of its own. Core chapters never mention add-on items in tasks, rewards or icons.

### Rewards

Up to 100 experience points, or one or two basic things, up to 16 of each. Never something rare, a machine, a boss item, or all of what a later quest asks for. Things of the mod only after a quest has asked for them. The check knows the list. One reward for each quest is enough.

### Keys and places

- A key never changes after a release: the progress of players is stored under it. Titles and texts may change.
- Places are worked out: main path from left to right, side quests above and below. Use `at=(x, y)` only if the check asks for it.
- `big=True` marks milestones, `side=True` optional branches. In the optional chapters every quest is optional without it.

### Corrections, part a

Found while writing and put right in the lists below. Keys and tasks are unchanged.

- `ma_pickaxe`, `ma_stations`: with the Smeltery module, iron, copper and gold parts cannot be made in the Part Builder either (`part_builder: false`), so the first pickaxe is taught with flint and wood.
- `fs_wrench`: the wrench does not pick up blocks. It is a main quest between the Press and the conduits, because pipes and rituals need it.
- `nd_slurry`: a main quest after the Infuser. Murkite, tungsten, miasma and gloam resin cannot be had without these machines, so `ch_vat` and `ta_murkite` wait for it.
- `fs_press`, `nd_lens`: the Aether Lens needs an iron rod, so the Rod Die is needed right after the alloys. `nd_lens` says how to make it.
- `fg_altar`: Pearl Weaving makes 4 ender pearls, it does not use them. It uses obsidian on the altar and an Umbra Shard, a Gale Shard and 2 amethyst shards.
