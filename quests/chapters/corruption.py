"""Corruption: Keep your land clean."""
from frame import *

QUESTS = [
    quest('co_gauge', 'Something in the Air', [
        'Spilt sludge, some machines, over-drained nodes and failed rituals **corrupt** the land. Craft a **Corruption Gauge** and right-click with it to measure this, from 0 to 1,000. If corruption is switched off in your world, the gauge tells you, and you can skip this chapter.',
        'From 150 on you see a purple haze, and from 300 crops grow slowly. From 450 mutated monsters may appear, and from 750 the air itself hurts you.',
    ], [item('corruption_gauge')],
        after=['fs_conduits'], rewards=[gift('minecraft:bone_meal', 4)]),

    quest('co_salt', 'A Pinch of Salt', [
        'Craft silver dust, 2 bone meal and an amethyst shard into 4 **Cleansing Salt**. Use it on the ground, and each one takes 25 corruption from that chunk. With aether salt in place of the amethyst you get 8.',
        'It is better not to spill anything. A Purifier turns Aether Sludge back into water, and it cleans its own chunk and the eight around it.',
    ], [item('cleansing_salt', 4)],
        after=['co_gauge'], rewards=[gift('minecraft:bone_meal', 4)]),

    quest('co_mutants', 'Side Effects', [
        'Where corruption reaches 450, **Aether Thralls** and **Shardlings** take the place of normal monsters. Kill one of either kind. They can drop essence shards and aetherium nuggets, so the trip pays off.',
        'A setting can switch these monsters off, and then this quest can stay open. The Hollow Engineer also calls thralls when you fight it.',
    ], [adv('mutant')],
        after=['co_gauge'], rewards=[xp(30)]),

    quest('co_ward', 'Good Filters', [
        'A **Ward Upgrade** cuts the corruption of a machine by 40 percent, and two cut it by 64 percent. Put them where you use the Aether Forge or strong acids.',
        'The Infuser makes it from a hushsteel plate, 4 lapis lazuli, an umbra shard and Liquid Aether. Forge the hushsteel from 2 steel, a tungsten ingot, an umbra shard and Liquid Aether. Tungsten is explained in the chapter "Acids and Gases".',
    ], [item('ward_upgrade')],
        after=['co_salt', 'fg_voidsteel'], rewards=[xp(20)]),

    quest('co_ritual', 'Spring Cleaning', [
        'The ritual **Land Cleansing** takes 400 corruption from every chunk in a square of 5 by 5 around the altar. It only works where there is something to clean.',
        'Put a block of amethyst on the altar. On the pedestals go a tide shard, a gale shard, 2 silver dust and 2 bone meal, and the nodes nearby pay 350 aether. Use an Aether Wrench on the altar and touch nothing until it ends.',
    ], [check('I have cleansed the land')],
        after=['co_salt', 'fg_altar'], rewards=[xp(20)]),

    quest('co_panacea', 'The Cure', [
        'Give the Chemical Reactor a quintessence mote, 4 aether salt and 1,000 mB of stillwater. You get a bucket of **panacea**, the strongest cure there is.',
        'Use the bucket on the ground, and it takes 500 corruption from the chunk that you stand in and from the eight around it. If your land is clean, soak a golden apple in panacea in the Infuser. That makes an enchanted golden apple.',
    ], [item('panacea_bucket')],
        after=['co_ritual', 'uf_motes'], rewards=[xp(50)]),
]

