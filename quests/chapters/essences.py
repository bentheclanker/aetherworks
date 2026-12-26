"""Essences: What the small shards are good for."""
from frame import *

QUESTS = [
    quest('es_shard', 'Essentially Yours', [
        'Now and then a working Node Tap makes an **essence shard**, always of the strongest essence in its node. Ember is common in the Nether, tide near water, terra in forests, gale in mountains, lumen in plains and deserts, and umbra deep underground.',
        'Put a shard into the lowest slot of the tab beside a machine, and it works better for a while. Each machine can use two of the six essences. The guide chapter "Machines" tells you which ones and what they do.',
    ], [adv('shard')],
        after=['nd_tap'], rewards=[xp(10)]),

    quest('es_crystals', 'Growing Crystals', [
        'You need not travel for every crystal. The Infuser turns 4 amethyst shards, one essence shard and a little Liquid Aether into 2 crystals.',
        'An ember shard gives **pyrelith**, a tide shard gives **tideglass** and a gale shard gives **zephyrite**. Any one of them is enough for this quest. Outside, they lie in the Nether, under water and high in the mountains.',
    ], [either(item('pyrelith_crystal', 2), item('tideglass_crystal', 2), item('zephyrite_crystal', 2))],
        after=['es_shard', 'nd_infuser'], rewards=[gift('minecraft:amethyst_shard', 4)]),

    quest('es_motes', 'Six in Hand', [
        'A **mote** is 8 shards of one essence and an aether salt, soaked in Liquid Aether in the Infuser. The Infuser makes aether salt too, from Liquid Aether and the dust of rock salt, which lies under oceans, deserts and badlands.',
        'Each mote makes something of its own: ember goes into murksteel, tide into stillwater and umbra into mnemosite, for example. Make one of all six, because a ritual binds them together later.',
    ], [adv('six_motes')],
        after=['es_crystals'], rewards=[xp(50)], big=True),

    quest('es_calm', 'Calm Down', [
        'Fading, volatile, tainted and ravenous nodes are troubled. The ritual **Node Stabilising** makes the nearest of them, within 16 blocks of the altar, stable and safe.',
        'Put an Aether Core on the altar. On the pedestals go a lumen shard, a terra shard, 2 electrum ingots and 2 silver ingots. The nodes near the altar must have 300 aether to spare, so a second node close by helps.',
    ], [check('I have stabilised a node')],
        after=['es_shard', 'fg_altar'], rewards=[xp(20)]),
]

