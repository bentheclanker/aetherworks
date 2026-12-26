"""Autocrafting: Let the archive do the work."""
from frame import *

QUESTS = [
    quest('au_memory', 'It Remembers', [
        'Your archive can learn to craft, but first it needs something that remembers. Put 4 vexalite, 2 Resonant Silicon Crystals and an Umbra Mote in the Infuser with Liquid Aether for 4 **Mnemosite Crystals**.',
        'They are also the way to bigger storage. One of them, a cobalt ingot and 3 empty, unused 4k Memory Crystals make a **32k Memory Crystal**.',
    ], [item('mnemosite_crystal')],
        after=['ar_desk', 'ta_ores', 'ta_mote'], rewards=[xp(20)]),

    quest('au_blueprint', 'Written Down', [
        'A **Blueprint** holds one recipe. The Infuser makes 4 **Aetherweave Fibres** from 4 Polyethylene Sheets and a Terra Mote. A fibre, a Mnemosite Crystal, 4 paper and a solder wire make 8 blueprints.',
        'Terra is most common in forests, jungles and taiga. If you write a wrong one, sneak and right-click to clear it.',
    ], [item('aetherweave_fiber'), item('blueprint')],
        after=['au_memory'], rewards=[gift('minecraft:paper', 8)]),

    quest('au_desk', 'Everything Within Reach', [
        'The **Crafting Archive Desk** is an Archive Desk with a crafting grid that fills itself again from storage. Your old desk goes into the recipe, along with a crafting table, a solder wire and 2 dusksilver wires.',
        'It also writes blueprints. Switch to the blue sheet, lay out a recipe, put in a blank blueprint and press the pen. JEI can fill in the recipe for you.',
    ], [item('crafting_archive_desk')],
        after=['au_blueprint'], rewards=[xp(20)]),

    quest('au_assembler', 'Busy Hands', [
        'The **Archive Assembler** crafts from blueprints for the crafting table. Join it to your archive like any other device and put up to 9 written blueprints inside.',
        'Give it the steps in between as well. With blueprints for planks and for chests, it can make a chest from logs. Speed Upgrades make it faster, and each one halves the time.',
    ], [item('archive_assembler')],
        after=['au_desk'], rewards=[xp(20)]),

    quest('au_order', 'Delegation', [
        'Things that the archive can craft are marked in the list. Middle-click one at a desk, choose how many you want and press Make. You see what it takes and what is missing, and nothing is used until you press Start.',
        'Stay in the world until the order is finished, and this quest completes by itself. You can also keep an amount in stock, and the archive then makes more whenever there is less.',
    ], [adv('delegation')],
        after=['au_assembler'], rewards=[xp(60)], big=True),

    quest('au_foreman', 'The Foreman', [
        'The **Archive Foreman** does for machines what the Assembler does for the crafting table. It brings things into every machine that touches it, or that item and fluid conduits join to it, and takes the results back.',
        'Write its blueprints for machines on the blue sheet. Each machine must be empty and powered, with its die in place. If other pipes empty the machine first, the job has to wait, so leave the results to the Foreman.',
    ], [item('archive_foreman')],
        after=['au_assembler'], rewards=[xp(20)], side=True),

    quest('au_core', 'Two Jobs at Once', [
        'An archive normally works on one job at a time. Each **Planning Core** that you join to it allows one more, up to 8 jobs in all.',
        'It takes a Logic Core, a Mnemosite Crystal, 4 hallowbrass plates and 2 platinum plates. Hallowbrass is 4 starbrass and a Lumen Mote in the Alloy Kiln, and the Infuser makes that mote from 8 lumen shards and Aether Salt. This is worth it once a long order keeps you waiting for a small one.',
    ], [item('planning_core')],
        after=['au_order'], rewards=[xp(20)], side=True),

    quest('au_pocket', 'Deep Pockets', [
        'The **Pocket Archive** is a desk that you carry with you. Use it on your Heart to connect it, and charge it in an Aether Battery. It works within 128 blocks of the Heart, or at any distance with a **Broadcast Upgrade**.',
        'It needs a new Archive Desk, an empty Aether Battery, cobalt, tantalum and 2 chimesilver wires. Chimesilver is 3 dusksilver, 1 bismuth and a Gale Mote in the Alloy Kiln.',
    ], [item('pocket_archive')],
        after=['au_desk'], rewards=[xp(20)], side=True),
]
