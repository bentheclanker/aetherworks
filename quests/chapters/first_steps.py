"""First Steps: From the first ore to the first machines."""
from frame import *

QUESTS = [
    quest('fs_ores', 'Dig In', [
        'Take a stone pickaxe and look for three ores: **copper** between heights 0 and 96, **tin** between 8 and 84, and **iron** almost anywhere, most often in mountains.',
        'Veins are normally large, but further apart than you are used to. When you find one, take plenty of it. You will need a lot of copper and iron.',
    ], [item('minecraft:raw_copper', 9), item('raw_tin', 3), item('minecraft:raw_iron', 9)],
        after=['welcome_guide'], rewards=[gift('minecraft:torch', 16)], big=True),

    quest('fs_bronze', 'Your First Alloy', [
        'Put 3 raw copper and 1 raw tin together on a crafting grid. You get 2 **Bronze Dust**. Smelt the dust in a furnace to get ingots.',
        'This wastes some of the metal, so only make what you need for your first few machines. The Alloy Kiln will soon do it better.',
    ], [item('bronze_ingot', 4)],
        after=['fs_ores'], rewards=[gift('minecraft:raw_copper', 6)]),

    quest('fs_frame', 'The Heart of Every Machine', [
        'Craft a **Machine Frame** from 4 bronze ingots, 4 iron ingots and a copper ingot in the middle. Every machine in this mod starts with one.',
        'You need four of them for the next four quests, so it is worth making a small stock of bronze now.',
    ], [item('machine_frame')],
        after=['fs_bronze'], rewards=[gift('minecraft:iron_ingot', 4)]),

    quest('fs_burner', 'Light the Fire', [
        'Machines run on **aether**. Craft an **Aether Burner**, place it and put in coal or any other furnace fuel. It passes its aether on to every machine that touches it.',
        'When it is full, it stops burning, so it does not waste your fuel.',
    ], [item('aether_burner')],
        after=['fs_frame'], rewards=[gift('minecraft:coal', 8)]),

    quest('fs_crusher', 'Two for One', [
        'Build a **Crusher**, which also takes 3 flint and a piston, and place it right beside the burner. The piston needs redstone, so dig deep with an iron pickaxe. It turns each piece of raw ore into 2 crushed ores, and each of those smelts into an ingot, so you get twice as much metal.',
        'It also grinds ingots into dust. From now on, crush your ore before you smelt it.',
    ], [item('crusher')],
        after=['fs_burner'], rewards=[gift('raw_tin', 4)]),

    quest('fs_kiln', 'A Proper Kiln', [
        'The **Alloy Kiln** needs a furnace and 6 brick blocks, so find some clay first. Place it where it touches the burner too.',
        'It melts 3 copper and 1 tin into 4 bronze, and nothing is lost. Ingots and dusts both work, but raw ore does not. Stop mixing bronze by hand now.',
    ], [item('alloy_kiln')],
        after=['fs_crusher'], rewards=[gift('minecraft:raw_copper', 6)]),

    quest('fs_press', 'Under Pressure', [
        'The **Press** shapes ingots, and a die tells it which shape to make. Craft a **Plate Die** around a stone pressure plate and a **Wire Die** around a string. Put the die in the lowest slot, where it never wears out.',
        'An ingot gives 1 plate or 3 wires. You will soon need a **Rod Die** (4 iron ingots around a stick) and a **Gear Die** (4 iron ingots around a bronze ingot) too.',
    ], [item('press'), item('plate_die'), item('wire_die')],
        after=['fs_kiln'], rewards=[gift('minecraft:iron_ingot', 4)]),

    quest('fs_wrench', 'A Handy Wrench', [
        'An **Aether Wrench** takes 3 iron ingots and 1 bronze ingot. Right-click a side of a machine with it to choose whether things may go in, out, both or neither. Sneak to change the far side.',
        'It sets the sides of pipes and conduits as well, and later you start rituals with it. So keep it with you from now on.',
    ], [item('aether_wrench')],
        after=['fs_press'], rewards=[xp(5)]),

    quest('fs_conduits', 'Joined Up', [
        'Not every machine can touch the burner, so **Aether Conduits** carry aether further. Press 2 copper ingots into 6 wires and 2 bronze ingots into plates. Together with one redstone they make 8 conduits.',
        'Lay them from the burner to your machines. Everything on the same line shares its aether, so you can add more burners when the machines get slow.',
    ], [item('aether_conduit', 8)],
        after=['fs_wrench'], rewards=[gift('minecraft:redstone', 4)]),

    quest('fs_alloys', 'Three Good Alloys', [
        'Make three new metals in the Alloy Kiln. **Brass** is 3 copper and 1 zinc, **Invar** is 2 iron and 1 nickel, and **Electrum** is 1 gold and 1 silver.',
        'Look for zinc between heights -16 and 64, nickel below 16, silver between -48 and 24, and gold below 20. All of them but zinc need an iron pickaxe. The machines ahead use all three alloys, so bring home plenty.',
    ], [adv('alloys')],
        after=['fs_conduits'], rewards=[gift('minecraft:coal', 16)], big=True),

    quest('fs_battery', 'Saved for Later', [
        'An **Aether Battery** holds 1,000,000 aether, and keeps it even when you break it. It takes aether in on every side but its front, and gives it out only there, so turn the front towards your machines. You need lead for it, which lies between heights -40 and 40.',
        'Build an **Aether Furnace** as well if you like. It smelts in half the time without fuel, but gives no experience.',
    ], [item('battery')],
        after=['fs_alloys'], rewards=[gift('minecraft:redstone', 4)], side=True),
]
