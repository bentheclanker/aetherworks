"""The Archive: All your things in one place."""
from frame import *

QUESTS = [
    quest('ar_solder', 'Hold It Together', [
        'The Archive is held together with **solder**. The Alloy Kiln makes 6 ingots from 4 tin, 1 bismuth and 1 indium. Both rare metals come from the Leaching Vat.',
        'Lead ore gives 4 bismuth nuggets from every 4 crushed. Zinc ore gives only 1 indium nugget from every 4, so one ingot takes 36 crushed zinc ore, and you should start that first.',
    ], [item('solder_ingot')],
        after=['oil_circuits'], rewards=[gift('raw_tin', 8)]),

    quest('ar_plastics', 'Better Plastics', [
        'Make two more plastics from ethylene and chlorine in the Chemical Reactor. With copper dust you get 3 **Polyvinyl Sheets**, and with caustic soda you get **epoxy**.',
        'Use a separate reactor for each, or at least keep the dusts apart with filters. Polyvinyl goes into every part of the Archive. Epoxy seals the circuit boards in its brain.',
    ], [item('polyvinyl_sheet'), item('epoxy_bucket')],
        after=['ar_solder'], rewards=[xp(20)]),

    quest('ar_logic', 'Now Think', [
        'The **Logic Core** is the brain of an Archive. The Infuser makes the Sealed Board from a Circuit Board, 2 glass panes and epoxy. The Chemical Reactor makes Gallium Nitride Crystals from gallium, nitrogen and hydrogen.',
        'The Leaching Vat finds tantalum in tin ore, gallium in aluminium ore and platinum in nickel ore. Leach plenty, because one platinum ingot takes 36 crushed nickel ore, and the next quest wants another tantalum ingot.',
    ], [item('logic_core')],
        after=['ar_plastics'], rewards=[xp(30)]),

    quest('ar_heart', 'Total Recall', [
        'Every archive needs exactly one **Archive Heart**. It takes a Logic Core, an Aether Core, a tantalum ingot, 4 stainless steel plates and 2 electrum wires. Put it where you have room around it, and bring aether to it with conduits.',
        'The Heart pays for all other devices, which only have to touch each other or be joined by conduits. Do not add a second Heart to the same network, or both stop.',
    ], [item('archive_heart')],
        after=['ar_logic'], rewards=[xp(50)], big=True),

    quest('ar_shelf', 'Room for Everything', [
        'Place an **Archive Shelf** against the Heart, or join them with conduits. It has room for 8 crystals and stores nothing without one. A **4k Memory Crystal** holds 4,096 items of up to 64 kinds.',
        'The crystal keeps its contents when you take it out. Only empty crystals that were never used can be crafted into bigger ones, so put a few new ones aside.',
    ], [item('archive_shelf'), item('memory_crystal_4k')],
        after=['ar_heart'], rewards=[xp(20)]),

    quest('ar_desk', 'At Your Service', [
        'The **Archive Desk** shows everything you own in one list. Its Display Panel needs duralumin plates, which start as 6 aluminium, 1 copper and 1 magnesium ingot in the Alloy Kiln. Join the desk to the Heart like the shelf.',
        'Click to take a stack, and shift-click things in your inventory to store them. In the search, @ finds a mod, # a tag and $ the text below a name.',
    ], [item('archive_desk')],
        after=['ar_shelf'], rewards=[xp(30)]),

    quest('ar_doors', 'In and Out', [
        'The **Archive Intake** takes things out of the block in front of it and stores them. The **Archive Dispatcher** sends out what you choose, always or up to an amount. For an amount it must touch the block itself, because it cannot count behind a conduit.',
        'Together they can feed your machines and collect the results. An **Archive Annex** on a chest, tank or giant tank makes its contents part of the storage.',
    ], [item('archive_intake'), item('archive_dispatcher')],
        after=['ar_desk'], rewards=[gift('minecraft:redstone', 8)], side=True),

    quest('ar_fluids', 'Liquid Memory', [
        'An archive can store fluids too. The **64 Fluid Crystal** goes into the same shelf and holds 64 buckets of up to 8 fluids. It needs 2 tideglass crystals in place of the Resonant Silicon.',
        'At the desk, click a fluid with a bucket or tank to fill it, and right-click the list to empty it. This is a tidy home for all your acids and gases.',
    ], [item('fluid_crystal_64')],
        after=['ar_shelf'], rewards=[xp(10)], side=True),
]
