"""Nodes and Aetherium: Find aether where it gathers by itself."""
from frame import *

QUESTS = [
    quest('nd_lens', 'Second Sight', [
        'Aether gathers in **nodes**, which float above ground and in caves and are hard to see. Craft an **Aether Lens** from brass plates, electrum wire, glass and an iron rod. The Press makes the rod with a Rod Die, which you craft from 4 iron ingots and a stick.',
        'Hold or wear the lens to see nodes. Use it to point to the nearest natural one within 64 blocks, and if there is none, walk on and try again.',
    ], [item('aether_lens')],
        after=['fs_alloys'], rewards=[gift('minecraft:torch', 16)]),

    quest('nd_aetherium', 'Deep Glow', [
        'Go deep down with an iron pickaxe and dig for **aetherium** between heights -60 and -16. It is rare, so be patient and take torches and food.',
        'Crush it before you smelt it, to get twice as much. It is the key to all the better machines.',
    ], [item('raw_aetherium', 3)],
        after=['nd_lens'], rewards=[gift('minecraft:amethyst_shard', 4)]),

    quest('nd_pickaxe', 'Harder Diamonds', [
        'Diamond tools and armour normally need aetherium too. For the **pickaxe**, press an aetherium ingot into a plate, and put it between the three diamonds and a single stick.',
        'If the normal recipe works for you, somebody has switched off Harder vanilla recipes in the settings, and that is fine. You will want this pickaxe for obsidian now, and for the ores of other worlds later.',
    ], [item('minecraft:diamond_pickaxe')],
        after=['nd_aetherium'], rewards=[xp(20)], side=True),

    quest('nd_core', 'Beating Heart', [
        'Put an aetherium ingot in the middle of a crafting grid, amethyst shards on its four sides and electrum wire in the corners. That makes an **Aether Core**.',
        'Nearly every machine from here on needs one, so keep looking for aetherium and amethyst. Soon the Infuser will make two cores from the same things.',
    ], [item('aether_core')],
        after=['nd_aetherium'], rewards=[gift('minecraft:amethyst_shard', 4)], big=True),

    quest('nd_tap', 'On Tap', [
        'Place a **Node Tap** within 4 blocks of a node, and it draws aether without any fuel. You need silver wire, brass plates and lead plates for it, and lead lies between heights -40 and 40. Then lay conduits from the tap to your machines.',
        'The tap stops when a tenth of the aether is left, and the node slowly refills. Do not give it a redstone signal, or it takes everything, which corrupts the land and can weaken the node for good.',
    ], [item('node_tap')],
        after=['nd_core'], rewards=[gift('aether_conduit', 4)]),

    quest('nd_liquid', 'Bottled Light', [
        'While it works, a Node Tap also fills its tank with **Liquid Aether**. When there is enough for a bucket, right-click the tap with an empty one.',
        'Now and then it finds an essence shard too. Look inside from time to time and keep the shards, because you will need all six kinds later.',
    ], [item('liquid_aether_bucket')],
        after=['nd_tap'], rewards=[xp(10)]),

    quest('nd_infuser', 'Soaked', [
        'The **Infuser** soaks things in Liquid Aether to change them. Right-click it with your bucket to fill it, and connect it to your conduits.',
        'Put in an ender pearl and an amethyst shard to make an **Umbra Shard**, which you will soon need for a new metal. From now on, make your Aether Cores here as well. The same ingot, amethyst and wire give two cores instead of one.',
    ], [item('infuser'), item('umbra_shard')],
        after=['nd_liquid'], rewards=[gift('minecraft:amethyst_shard', 4)]),

    quest('nd_upgrade', 'Fine Tuning', [
        'Make an upgrade in the Infuser and put it in the tab beside a machine. A **Speed Upgrade** takes a brass gear, 4 redstone and a Gale Shard. An **Efficiency Upgrade** takes an invar gear, 4 lapis lazuli and a Terra Shard, and the Press makes gears with a **Gear Die** (4 iron and 1 bronze ingot).',
        'A **Conduit Upgrade** needs a Lumen Shard and lets aether pass through a tap as through a conduit. The shards come from your Node Tap, but each node gives only its strongest kind.',
    ], [adv('upgrade')],
        after=['nd_infuser'], rewards=[gift('minecraft:lapis_lazuli', 4)], side=True),

    quest('nd_jar', 'Node to Go', [
        'Is your node far from home? Use a **Node Jar** on it to pick it up, then use the jar again to place it where you want it. Each move costs the node a little of its capacity, normally 5 in 100.',
        'Put several nodes within 48 blocks of each other. Ley lines then join them, and each line makes a node refill faster.',
    ], [item('node_jar')],
        after=['nd_tap'], rewards=[xp(10)], side=True),

    quest('nd_slurry', 'The Long Way Round', [
        'These machines give 3 dust from each raw ore instead of 2, and some later metals need them. Crush the ore, mix it with water in the **Slurry Mixer**, clean it with more water in the **Slurry Washer**, and grow dust from it in the **Crystalliser**. Join them with **Fluid Pipes**, and use a wrench to set the side of the pipe that takes fluid out of a machine to extract.',
        'The washer also leaves Aether Sludge, and it stops when that tank is full. Pipe the sludge into a **Purifier**, which turns it back into water, and never spill it, because it corrupts the land.',
    ], [item('slurry_mixer'), item('slurry_washer'), item('crystalliser')],
        after=['nd_infuser'], rewards=[gift('minecraft:raw_iron', 8)]),
]
