"""Ascendant Gear: The last gear you will need."""
from frame import *

QUESTS = [
    quest('as_horalite', 'Stopped Clocks', [
        'Mix 500 mB of Aether Plasma with 500 mB of helium in the Chemical Reactor, and you get 250 mB of **coronium**. A full canister takes four rounds.',
        'Coronium stops time. Give the Infuser a clock, 4 amethyst shards, a lumen mote and 250 mB of it to get 2 **horalite crystals**. You need more of both later, so keep the reactor running.',
    ], [item('coronium_bucket'), item('horalite_crystal')],
        after=['re_plasma'], rewards=[xp(40)]),

    quest('as_core', 'Ascendant Core', [
        'First make stillgold in the Aether Forge from 2 leygold, an empyrium ingot, a nullite crystal and 250 mB of winterbreath, and press it into wire.',
        'The **Ascendant Core** takes 2 of these wires, an Aether Core, a horalite crystal, a heavy aetherium ingot, 2 ascendium plates and 2 tungsten carbide plates. The carbide is tungsten and graphite from the Alloy Kiln. Every big piece of ascendant gear needs a core of its own.',
    ], [item('stillgold_wire'), item('ascendant_core')],
        after=['as_horalite', 're_ascendium'], rewards=[xp(50)], big=True),

    quest('as_weave', 'Woven Stars', [
        'The Infuser makes all three. **Aetherweave** is 4 polyethylene sheets, a terra mote and Liquid Aether. **Starweave** is 4 aetherweave, 2 polyimide, an empyrium ingot and Liquid Aether.',
        '**Soarstone** takes 4 zephyrite, a nullite crystal, a gale mote and 500 mB of radiance, which the Chemical Reactor makes from a lumen mote, Liquid Aether and argon (from an Air Separator with a zephyrite crystal in its slot). The full armour uses 6 starweave and 4 soarstone, so make more than this quest asks for.',
    ], [item('aetherweave_fiber'), item('starweave_fiber', 2), item('soarstone_crystal', 2)],
        after=['re_ascendium'], rewards=[xp(40)]),

    quest('as_armour', 'Four Pieces', [
        'Each piece takes an Ascendant Core, 4 ascendium plates and one **unfinished plate** from the boss. Add a horalite crystal for the crown, 2 starweave for the greaves and 2 soarstone for the boots.',
        'The chestplate needs 2 starweave and a **Flight Core**, which is made of superconducting coils, superalloy plates, soarstone, starweave and osmium. The armour never breaks, but its powers need aether. Charge every piece in an Aether Battery.',
    ], [item('ascendant_crown'), item('ascendant_plate'), item('ascendant_greaves'), item('ascendant_boots')],
        after=['as_core', 'as_weave', 'uf_boss'], rewards=[xp(100)]),

    quest('as_flight', 'Off the Ground', [
        'Put on all four pieces while they are charged, press jump twice, and **fly** as in creative mode. As long as every piece has some aether, corruption cannot hurt you either.',
        'A full charge normally lasts for about 33 minutes in the air. If a piece runs empty, you float down slowly and land unhurt. Press Alt and G to switch single powers on and off, unless you have changed that key.',
    ], [adv('off_the_ground')],
        after=['as_armour'], rewards=[xp(100)], big=True),

    quest('as_tool', 'One for All', [
        'The **Ascendant Multitool** is pickaxe, axe and shovel in one. Craft it from an Ascendant Core, 3 ascendium ingots, 2 ascendium rods and an unfinished plate.',
        'It digs 3 by 3 blocks at once and leaves machines and chests alone. Sneak while you dig to take single blocks. Charge it in an Aether Battery, because it is slow when it is empty.',
    ], [item('ascendant_tool')],
        after=['as_core', 'uf_boss'], rewards=[xp(40)], side=True),

    quest('as_staff', 'A Brighter Staff', [
        'You need an **Aether Staff**, which is made from an Aether Core, aetherium plates and steel rods. Combine it with an Ascendant Core, a horalite crystal, 2 ascendium rods and an unfinished plate.',
        'The new staff keeps the aether of the old one. It shoots stronger bolts, or a beam that hits every creature on its line. Sneak and right-click to jump up to 12 blocks ahead.',
    ], [item('ascendant_staff')],
        after=['as_core', 'uf_boss'], rewards=[xp(40)], side=True),

    quest('as_ring', 'Come to Me', [
        'Craft the **Aether Ring** from an Aether Core, 2 ascendium ingots and 2 strong magnets. The Alloy Kiln makes the magnets from neodymium, 3 iron and cobalt.',
        'Keep the ring in your hotbar or off hand, and it pulls items to you from up to 8 blocks away. It needs no aether. Right-click switches it on and off, and sneaking pauses it.',
    ], [item('aether_ring')],
        after=['re_ascendium'], rewards=[xp(30)], side=True),

    quest('as_chronal', 'Borrowed Time', [
        'Give the Infuser a horalite crystal, 2 Speed Upgrades, 2 stillgold wires and 1,000 mB of Liquid Aether. The quest "Ascendant Core" tells you how to make the wire.',
        'A **Chronal Upgrade** makes a machine work 150 percent faster, but it uses as much more aether. Only one fits in each machine, and Speed Upgrades can go beside it. Try it in the machine that you wait for the most.',
    ], [item('chronal_upgrade')],
        after=['as_horalite'], rewards=[xp(30)], side=True),
]

