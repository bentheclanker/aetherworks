"""More Modular Arms: One quest for each extra module."""
from frame import *

QUESTS = [
    quest('mm_smeltery', 'The Smeltery', [
        'Smelt **Grout**, made from sand, gravel and a clay ball, into Seared Bricks. They make a **Smeltery Controller**, a **Seared Tank** and the blocks for the building.',
        'Build a hollow box with a floor and walls of Seared Bricks, and set the controller, the tank and a **Seared Drain** into the walls. The block behind the controller must stay empty. Fill the tank with lava as fuel, and use the controller to see what is missing.',
    ], [item('modulararms_smeltery:smeltery_controller'), item('modulararms_smeltery:seared_tank')],
        after=['ma_stations'], rewards=[gift('minecraft:clay_ball', 8)]),

    quest('mm_casting', 'Casting', [
        'Put a **Seared Faucet** on the drain and a **Casting Table** below it. Lay a carved pattern on the table, which will be used up, and right-click the faucet to pour. Molten gold makes a cast that you can use again and again, while a cheap one of clay breaks after one use.',
        'Now pour another metal into the cast to get a part. Aetherium, steel and most of the better metals of Aetherworks normally have to be cast like this.',
    ], [item('modulararms_smeltery:casting_table'), item('modulararms_smeltery:seared_faucet')],
        after=['mm_smeltery'], rewards=[gift('minecraft:gold_nugget', 9)]),

    quest('mm_power', 'Batteries', [
        'A **Fuel Generator** burns furnace fuel to make power. Build a battery in the Tool Station from an Anode, a Battery Core and a Cathode, and charge it in the slot of the generator.',
        'Then put a tool and the battery in the Tool Station to join them. While the battery has charge, the tool uses that and does not wear down. Aether is the same kind of power, so Aether Conduits can carry it too.',
    ], [item('modulararms_power:generator')],
        after=['ma_stations'], rewards=[gift('minecraft:coal', 8)]),

    quest('mm_armour', 'Armour', [
        'Craft an **Armour Station** from a Tool Station, six iron ingots and a piece of leather. Each piece of armour needs a core, Armour Plates and an Armour Trim. You make these with patterns, just like tool parts.',
        'The core decides how long it lasts, the plates how well it protects, and the trim how tough it is. Worn armour gains levels from the damage you take, and each level gives another slot for modifiers.',
    ], [item('modulararms_armour:armour_station')],
        after=['ma_stations'], rewards=[gift('minecraft:leather', 4)]),

    quest('mm_vault', 'The Vault', [
        'The vault keeps all your things in one place. Craft a **Vault Controller**, for which you need a diamond and an ender pearl, and place storage blocks against it in any shape. **Wooden Storage** is the cheapest and holds 1,024 items.',
        'Open the controller to search, take and store items. Never let two controllers touch, or the vault stops working.',
    ], [item('modulararms_vault:vault_controller')],
        after=['ma_stations'], rewards=[gift('minecraft:redstone', 8)]),
]
