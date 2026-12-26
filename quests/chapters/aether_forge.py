"""The Aether Forge: Steel, rituals and the first boss."""
from frame import *

QUESTS = [
    quest('fg_casing', 'Bricks for a Big Oven', [
        'The Aether Forge is not one block, but a small building of 32 **Forge Casings**. You get 4 at a time from invar ingots, bronze plates, deepslate bricks and a brick block.',
        'For all 32 you need 16 invar, 16 bronze plates, 32 deepslate bricks and 8 brick blocks. This quest is done when you hold the first 8.',
    ], [item('forge_casing', 8)],
        after=['nd_infuser'], rewards=[gift('minecraft:brick', 8)]),

    quest('fg_forge', 'Some Assembly Required', [
        'Craft the controller, called **Aether Forge**, from a Machine Frame, a blast furnace, 3 Aether Cores and 4 aetherium plates, and a **Forge Vent** with one more aetherium ingot. Build 3 by 3 blocks, 4 high, with the controller in the middle of the front in the second layer and the vent in the middle of the top.',
        'The two blocks below the vent stay empty. Sneak and use the controller with empty hands to see what is missing. Up to 4 casings may be **Forge Ports**, where pipes and conduits can connect.',
    ], [item('aether_forge'), item('forge_vent')],
        after=['fg_casing'], rewards=[xp(20)]),

    quest('fg_steel', 'Forged', [
        'Put 2 iron ingots and 2 coal in the forge to make 2 **Steel Ingots**. This is slow and takes a lot of aether, normally as much as four Aether Burners make in the same time.',
        'A full Aether Battery helps. Turn its front towards the controller, a port or a conduit that leads there. Leave the forge running while you do other things, because you will need plenty of steel.',
    ], [item('steel_ingot', 2)],
        after=['fg_forge'], rewards=[gift('minecraft:coal', 16)], big=True),

    quest('fg_tools', 'Better Than Iron', [
        'Press steel into plates and rods, and make a tool, a sword or a chestplate from them. Steel lies between iron and diamond, and it costs you no diamonds at all.',
        'There are other tools and pieces of armour too. A steel pickaxe is quick, but like an iron one it cannot mine obsidian.',
    ], [either(item('steel_pickaxe'), item('steel_sword'), item('steel_axe'), item('steel_chestplate'))],
        after=['fg_steel'], rewards=[gift('minecraft:bread', 8)], side=True),

    quest('fg_voidsteel', 'Darker Metal', [
        'Put 2 steel ingots, 1 aetherium ingot and 1 Umbra Shard in the forge, and pour in Liquid Aether with a bucket. One bucket lasts for two goes, and each makes 2 **Voidsteel Ingots**.',
        'Voidsteel is a little better than diamond. You need two for the ritual that calls the first boss, and more for good gear.',
    ], [item('voidsteel_ingot', 2)],
        after=['fg_steel'], rewards=[gift('minecraft:amethyst_shard', 4)]),

    quest('fg_armour', 'Dressed for the Void', [
        'Make all four pieces of **voidsteel armour** from plates and ingots. They take 24 voidsteel in all. It protects a little better than diamond.',
        'With the full set, corruption also hurts you only half as much. The boss at the end of this chapter hits hard, so this is a good time for new armour.',
    ], [adv('voidsteel_armour')],
        after=['fg_voidsteel'], rewards=[xp(50)], side=True),

    quest('fg_staff', 'Point and Click', [
        'The **Aether Staff** fires bolts that do 7 damage. Make it from an Aether Core, aetherium plates and steel rods, then put it in an Aether Battery to charge it. A full staff has enough aether for 50 shots.',
        'Keep it, even when you find something stronger. Much later it becomes part of the Ascendant Staff.',
    ], [item('aether_staff')],
        after=['fg_steel'], rewards=[xp(20)], side=True),

    quest('fg_altar', 'Set the Stage', [
        'Place a **Ritual Altar** with nodes within 16 blocks, because they pay for the ritual. Place **Ritual Pedestals** within 4 blocks of the altar. Two finish this quest, but you will want eight.',
        'Put the main item on the altar and one offering on each pedestal, use an Aether Wrench on the altar (3 iron and 1 bronze ingot make one), and touch nothing until it ends. A good first try is obsidian on the altar, with an Umbra Shard, a Gale Shard and 2 amethyst shards around it, which gives 4 ender pearls for 200 aether.',
    ], [item('ritual_altar'), item('ritual_pedestal', 2)],
        after=['fg_voidsteel'], rewards=[gift('minecraft:amethyst_shard', 4)]),

    quest('fg_shards', 'All Six', [
        'Collect a shard of each essence. A Node Tap only gives the strongest one of its node, so look at nodes through your lens and tap different ones. **Tide** is common near water, **Terra** in forests, **Gale** in mountains, **Lumen** in plains and snow, and **Ember** in hot lands and the Nether.',
        'You can make **Umbra** in the Infuser. Do not use them all up, because the next ritual needs one of each.',
    ], [adv('all_shards')],
        after=['fg_altar'], rewards=[xp(30)]),

    quest('fg_boss', 'Hollow Victory', [
        'In the open and far from your base, put an Aether Core on the altar, and the six shards and 2 Voidsteel Ingots on eight pedestals. The nodes nearby must hold 700 aether together. The ritual calls the **Hollow Engineer**, but not in Peaceful difficulty.',
        'It stands still before each attack, so watch and move, and kill its thralls when it hides behind a shield. Keep the **Hollow Core** that it drops, because it opens the way to the next world.',
    ], [either(adv('hollow_engineer'), item('hollow_core'))],
        after=['fg_shards'], rewards=[xp(100)], big=True),

    quest('fg_catalyst', 'Better Than Nature', [
        'A Hollow Core also makes 2 **Node Catalysts**. But save your first core for the Rift Anchor, and call the Hollow Engineer again to get another one.',
        'Use a catalyst on a node to improve it for good. A troubled node becomes stable, and a stable one becomes bright and refills twice as fast. It also mends and fills the node, and normally adds a quarter to its capacity.',
    ], [item('node_catalyst')],
        after=['fg_boss'], rewards=[xp(30)], side=True),
]
