"""The Tarnish: The place where corruption comes from."""
from frame import *

QUESTS = [
    quest('ta_anchor', 'An Anchor for a Rift', [
        'The corruption comes from somewhere, and now you can go there. Make a **Rift Anchor** from the Hollow Core of the Hollow Engineer, an eye of ender and 4 voidsteel ingots.',
        'Do not spend your only Hollow Core on a Node Catalyst. If you have, summon him again. Later anchors are easier, because murkite plates and an Aether Core take the place of the Hollow Core.',
    ], [item('rift_anchor')],
        after=['fg_boss'], rewards=[gift('minecraft:amethyst_shard', 4)]),

    quest('ta_rift', 'Other Side', [
        'Raise a Ritual Altar within 16 blocks of a **Tainted node** and place the Rift Anchor on it. You can carry such a node there in a Node Jar. The offerings are 4 umbra shards, 2 voidsteel ingots, an ender pearl and crying obsidian, and the nodes nearby must hold 500 aether.',
        'Leave 3 by 3 blocks of flat, free ground beside the pedestals. Bring food, armour and a diamond or voidsteel pickaxe, then stand in the rift, which also takes you back.',
    ], [adv('other_side')],
        after=['ta_anchor'], rewards=[xp(60)], big=True),

    quest('ta_murkite', 'No Furnace Will Do', [
        '**Murkite** lies almost everywhere in the Tarnish. Crush it, but do not look for a furnace, because no furnace can melt it. Send the crushed ore through the Slurry Mixer, Slurry Washer and Crystalliser of The Long Way Round to get dust.',
        'The Alloy Kiln then turns each dust into an ingot. Bring home a good load, since the best armour, a compass and an offering all need it.',
    ], [item('murkite_ingot', 2)],
        after=['ta_rift', 'nd_slurry'], rewards=[gift('minecraft:coal', 16)]),

    quest('ta_ores', 'Three Dark Treasures', [
        '**Dusksilver** lies below height 100 and melts in any furnace. **Vexalite** is found from height 20 to 160, and as clusters in the Weeping Spires. **Hollowite** is rare and lies below height 40.',
        'Every chest in the ruins of the Tarnish holds a Homeward Bell. Ring it for 10 seconds, and it takes you back to your rift from anywhere here, which is a great help when you are deep down with full pockets.',
    ], [item('raw_dusksilver'), item('vexalite_crystal'), item('hollowite_crystal')],
        after=['ta_murkite'], rewards=[xp(40)]),

    quest('ta_mote', 'Eight Embers', [
        'A **mote** is eight shards of one essence pressed together. Put 8 ember shards and 1 **Aether Salt Dust** in the Infuser with Liquid Aether. The Infuser also makes the salt from Rock Salt Dust, which you find under oceans, deserts and badlands.',
        'Ember is most common in the Nether, in badlands and in hot lands, so put a Node Tap on a node there. The other five motes are made in the same way, and each has a use of its own.',
    ], [item('aether_salt_dust'), item('ember_mote')],
        after=['ta_murkite'], rewards=[xp(20)]),

    quest('ta_miasma', 'Foul Air', [
        '**Miasma** is a foul gas from the Chemical Reactor. It takes soul sand, a little water and 1,000 mB of **Aether Sludge**, the waste of your Slurry Washers. One run gives 250 mB, so a full canister takes four.',
        'You need it for murksteel, and it can also turn amethyst into vexalite. It corrupts the land if it gets out, so empty the tanks before you break anything.',
    ], [item('miasma_bucket')],
        after=['ta_murkite', 'ch_reactor'], rewards=[xp(20)]),

    quest('ta_murksteel', 'Metal of the Mire', [
        'Now the best metal for tools and armour. The Aether Forge makes 2 **murksteel** from 2 murkite, 2 steel, an Ember Mote and 500 mB of miasma. The miasma goes in through a Forge Port or the controller, like Liquid Aether.',
        'It takes a lot of aether, so keep a full battery beside the forge. A murksteel pickaxe digs everything, and its plates go into the Node Engineering Chamber.',
    ], [item('murksteel_ingot')],
        after=['ta_mote', 'ta_miasma'], rewards=[xp(40)], big=True),

    quest('ta_armour', 'Dark Suit', [
        'Murksteel armour is a little better than netherite. With the full set, corruption below 900 does not hurt you, and you can see in the dark of the Tarnish.',
        'Any piece completes this quest. The boots are a good start, because the sludge of the Drowned Works then does you no harm. Two pieces are enough to keep the rust storms off.',
    ], [either(item('murksteel_helmet'), item('murksteel_chestplate'), item('murksteel_leggings'), item('murksteel_boots'))],
        after=['ta_murksteel'], rewards=[xp(30)], side=True),

    quest('ta_compass', 'Which Way Down', [
        'A **Rift Compass** finds the nearest Last Well, where the worst creature of the Tarnish sleeps. Make it from a compass, 2 murkite ingots and a vexalite crystal.',
        'Use it in the Tarnish. It searches 1,600 blocks around you, and then needs 30 seconds to settle. Look for a small house with a stair that leads down.',
    ], [item('rift_compass')],
        after=['ta_ores', 'ta_murksteel'], rewards=[gift('minecraft:arrow', 16)]),

    quest('ta_offering', 'Something for the Well', [
        'The boss only wakes for a gift. Make a **Well Offering** from 2 hollowite crystals, a block of murkite and 4 umbra shards. The block takes 9 ingots.',
        'Before you go, pack good food, strong armour and something to shoot with. An Aether Staff is a fine choice, because its bolts do much more damage to the anchors that protect the boss.',
    ], [item('well_offering')],
        after=['ta_compass'], rewards=[gift('minecraft:cooked_beef', 8)]),

    quest('ta_wellmaw', 'Well Fed', [
        'Use the Well Offering on the seal in the middle of the Last Well to wake the **Wellmaw**. Keep moving, and step out of any ring of light under your feet. When nothing hurts it, break every anchor by the walls.',
        'Near the end it pulls you in and bites, so stand behind a pillar. Everyone who fought gets a share of the loot, and the **Wellbone** in it is needed for the last boss.',
    ], [adv('wellmaw')],
        after=['ta_offering'], rewards=[xp(100)], big=True),
]
