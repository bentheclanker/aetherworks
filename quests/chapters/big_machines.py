"""Big Machines: Ore plants, giant tanks and giant batteries."""
from frame import *

QUESTS = [
    quest('bm_plant', 'Bulk Order', [
        'The **Ore Plant** works up whole stacks of ore for half the aether of single machines. Put it in the middle of the front, in layer 2, with an **Ore Drum** behind it, and build the rest as the Aether Guide shows.',
        'It will not run without lubricant, so your Refinery needs at least 5 Fraction Trays. A Slurry Drum behind the Ore Drum washes the ore, and a Leaching Rack behind both uses acid. Fill it with full stacks, because 64 ores take no longer than one.',
    ], [item('ore_plant'), item('ore_drum')],
        after=['oil_circuits'], rewards=[xp(30)]),

    quest('bm_tank', 'Think Big', [
        'A giant tank is a hollow box of **Vault Casing**, with sides of 3 to 24 blocks. Eight casings take 4 steel plates, 4 duralumin plates and a Polyethylene Sheet, and duralumin is 6 aluminium, 1 copper and 1 magnesium ingot from the Alloy Kiln. Every empty block inside holds 64,000 mB. Put one **Tank Controller** (made with a new, empty Portable Tank) in a wall, not on an edge, and add a **Vault Valve** for pipes.',
        'The walls, but not the edges, can also be Aetherglass.',
    ], [item('vault_casing', 8), item('tank_controller')],
        after=['oil_circuits'], rewards=[xp(30)]),

    quest('bm_cells', 'Cell by Cell', [
        'A **Charge Cell** holds 2,500,000 aether inside a giant battery. It takes 4 Storage Cells, 4 aluminium plates and a Dawnglass Crystal.',
        'The Storage Cells need manganese, Aether Salt, Membranes (plastic, Aether Salt and tideglass) and plates of **hushsteel**. Hushsteel comes from the Aether Forge, out of 2 steel, 1 tungsten, an umbra shard and Liquid Aether. The Infuser makes Aether Salt from Rock Salt Dust.',
    ], [item('charge_cell')],
        after=['oil_resonant'], rewards=[xp(20)]),

    quest('bm_battery', 'Fully Charged', [
        'Make a **Battery Controller**, which takes a new, empty Aether Battery, and a **Dense Charge Cell**, which holds 10,000,000 aether. Build the same box of Vault Casing as for the giant tank in Think Big, and put the cells inside, wherever you like.',
        'Aether goes in and out through a **Battery Terminal** in the wall. A wrench can set it to Out, and then it also feeds the block in front of it. If a wall breaks, nothing is lost, and the box is only sealed until you mend it.',
    ], [adv('giant_battery')],
        after=['bm_cells'], rewards=[xp(50)], big=True),
]
