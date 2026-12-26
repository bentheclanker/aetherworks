"""Beyond the Dragon: Ores of the End and what they become."""
from frame import *

QUESTS = [
    quest('fe_ores', 'Beyond the Dragon', [
        'Beat the Ender Dragon and go on to the **outer islands of the End**. **Iridium** and **nullite** lie there between heights 10 and 60, and **empyrium** only under the highlands.',
        'All three need a diamond pickaxe or better. They only appear in land that nobody has visited before, so fly on if the first islands are empty. Bring home a few stacks of end stone too, because you will need it soon.',
    ], [item('raw_iridium'), item('raw_empyrium'), item('nullite_crystal')],
        after=['ta_wellmaw'], rewards=[xp(50)], big=True),

    quest('fe_sinter', 'Too Hot for a Furnace', [
        'No furnace can melt these two. Crush the raw ore, send it through the Slurry Mixer, the Slurry Washer and the Crystalliser, and melt the dust in the **Alloy Kiln**. Crushed ore cannot go straight into the kiln, so do not skip the slurry.',
        'Keep some raw iridium for the next quest. An acid gets even more out of it.',
    ], [item('iridium_ingot'), item('empyrium_ingot')],
        after=['fe_ores'], rewards=[xp(20)]),

    quest('fe_osmium', 'What Iridium Hides', [
        'Make **nitric acid** in the Chemical Reactor from 1,000 mB of water, 1,000 mB of nitrogen and a platinum nugget, which is used up. Platinum hides in nickel ore, and the Leaching Vat finds it.',
        'Now dissolve crushed iridium ore with this acid in the vat. Every 4 of them leave 4 **osmium nuggets**, and the slurry still becomes iridium dust. You will soon need whole ingots of osmium, so do this with all your iridium.',
    ], [item('nitric_acid_bucket'), item('osmium_nugget')],
        after=['fe_sinter', 'ch_tungsten', 'ch_separator'], rewards=[xp(20)]),

    quest('fe_dawnsteel', 'It Holds the Heat', [
        'The Aether Forge makes 6 **dawnsteel** from 4 stainless steel, a hallowbrass ingot, a zirconium ingot and 500 mB of Liquid Aether. Zirconium comes from crushed titanium ore: treat it with sulphuric acid in the Leaching Vat.',
        'Dawnsteel holds the heat of a reactor. The whole shell takes about 120 plates of it, so let the forge run while you do other things.',
    ], [item('dawnsteel_ingot')],
        after=['fe_osmium', 'nc_brass'], rewards=[xp(30)]),

    quest('fe_superalloy', 'Hard Enough', [
        'Melt 6 nichrome, a niobium ingot and a thorium ingot together in the Alloy Kiln to get 8 **superalloy**. It is hard enough to work inside a reactor.',
        'Nichrome is 4 nickel and 1 chromium. Niobium comes out of crushed tungsten ore in the Leaching Vat with sulphuric acid. Thorium comes out of monazite together with the neodymium that you already know.',
    ], [item('superalloy_ingot')],
        after=['fe_osmium', 'nc_rare'], rewards=[xp(30)]),

    quest('fe_blackfire', 'Fire That Eats Light', [
        'Put a **nullite crystal** into the Chemical Reactor, with 1,000 mB of miasma and 1,000 mB of phlogiston. Phlogiston is made in the same kind of machine from hydrogen and a pyrelith crystal.',
        'One crystal gives only 250 mB, so a full canister takes four. Empty the tanks before you break a machine that holds **blackfire**, because it corrupts the land badly. Later, the spent fuel of your reactor makes much more of it.',
    ], [item('blackfire_bucket')],
        after=['fe_ores', 'ch_electrolyser'], rewards=[xp(30)]),

    quest('fe_eclipsite', 'Total Eclipse', [
        'Put 2 nullite and 2 dawnglass crystals into the Chemical Reactor with 250 mB of blackfire. Out come 2 **eclipsite crystals**, which stop what would leak out of a reactor. Dawnglass comes from the Infuser: fluorite, a lumen shard and glass.',
        'One eclipsite crystal makes 8 Reactor Windows, and all 99 windows take 13. You also need 4 for the Control Rods and 2 for a later ritual.',
    ], [item('eclipsite_crystal', 2)],
        after=['fe_blackfire'], rewards=[xp(30)]),

    quest('fe_cold', 'Winterbreath', [
        'The Chemical Reactor makes **stillwater** from 1,000 mB of water, a tide mote and 2 tideglass crystals. It also gets 200 mB of helium out of 4 end stone and a little water.',
        'Mix 500 mB of each and you have 1,000 mB of **winterbreath**, the coldest of all liquids. You need it for the next parts, and it cools a reactor far better than water does. Start a good supply now.',
    ], [item('stillwater_bucket'), item('winterbreath_bucket')],
        after=['fe_ores', 'ch_separator'], rewards=[xp(30)]),

    quest('fe_mirror', 'Mirror, Mirror', [
        'First make chimesilver in the Alloy Kiln from 3 dusksilver, a bismuth ingot and a gale mote. Bismuth comes out of crushed lead ore in the Leaching Vat.',
        'Then melt 3 chimesilver and an osmium ingot together to get 4 **mirrorsteel**. The ingot takes 9 osmium nuggets. You need mirrorsteel plates for the coils, for the Reactor Core and later for a very special key.',
    ], [item('mirrorsteel_ingot')],
        after=['fe_osmium'], rewards=[xp(30)]),

    quest('fe_coil', 'Without Loss', [
        'Melt 3 niobium and 1 tin in the Alloy Kiln, and press the metal into wire. Make polyimide in the Chemical Reactor from polyethylene, ethylene and nitric acid.',
        'Now give the Infuser 8 niobium-tin wires, 2 polyimide sheets, a mirrorsteel plate and 500 mB of winterbreath. You get 2 **superconducting coils**, which carry power without loss. The reactor needs four of them, and three more are useful later.',
    ], [item('superconducting_coil')],
        after=['fe_cold', 'fe_mirror', 'oil_plastic'], rewards=[xp(40)], big=True),
]

