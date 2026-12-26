"""Node Engineering: Make the nodes you want."""
from frame import *

QUESTS = [
    quest('nc_brass', 'Hallowed Brass', [
        'With good tools you can improve nodes yourself. Start with **hallowbrass**, which is 4 starbrass and a Lumen Mote in the Alloy Kiln. The mote takes 8 lumen shards and an Aether Salt Dust in the Infuser.',
        'Lumen is most common in plains, deserts, snow and flowers. The whole chamber takes about 75 hallowbrass plates, so tap a lumen node early and let it run.',
    ], [item('hallowbrass_plate', 2)],
        after=['ta_ores', 'ta_mote', 'oil_resonant'], rewards=[xp(20)]),

    quest('nc_rare', 'Rare Earth', [
        'Dig for **monazite** under forests and plains, below height 0. Crush it, then put the dust in the Leaching Vat with Hydrochloric Acid. The Chemical Reactor makes that acid from Rock Salt Dust, water and Sulphuric Acid.',
        'You get neodymium for lenses and strong magnets. Keep the **thorium** that comes with it, because the Aether Reactor will need it.',
    ], [item('neodymium_nugget')],
        after=['nc_brass'], rewards=[xp(20)]),

    quest('nc_focus', 'A Clear View', [
        'A **Focus Lens** needs nodeglass, vexalite, neodymium, hallowbrass and a Gallium Nitride Crystal, which the Chemical Reactor makes from nitrogen, hydrogen and gallium, found in aluminium ore by the Leaching Vat. With a zephyrite crystal in its slot, the Air Separator catches argon. A Chemical Reactor turns argon, a Lumen Mote and Liquid Aether into radiance, and then radiance, argon, dawnglass and hollowite into nodeglass.',
        'Make 3 lenses, because the two **Chamber Focuses** take one each and the chamber itself takes the third. Their graphite rods start as coal, water and nitrogen in the Chemical Reactor.',
    ], [item('focus_lens'), item('chamber_focus', 2)],
        after=['nc_rare'], rewards=[xp(30)]),

    quest('nc_chamber', 'The Chamber', [
        'The **Node Engineering Chamber** is 5 by 5 by 5 blocks. It takes 60 Chamber Casings and 35 Chamber Windows, made from nodeglass and Aetherglass (8 glass and a tideglass crystal), with a Chamber Focus in the middle of the floor and of the roof. Up to 6 casings may be **Chamber Ports**.',
        'The chamber itself goes in the middle of the front, in layer 2. It needs 2 platinum plates, and all the casings together take 30 murksteel plates and 30 tungsten, so give it time.',
    ], [item('node_chamber'), item('chamber_casing', 4), item('chamber_window', 8)],
        after=['nc_focus', 'ta_murksteel'], rewards=[xp(60)], big=True),

    quest('nc_merge', 'Safe Hands', [
        'Put two filled Node Jars in the chamber and merge them. The new node has the larger capacity and 60 percent of the smaller. Bring aetherium plates, Liquid Aether and **stillwater**, which a Chemical Reactor makes from a Tide Mote, tideglass and water.',
        'The screen shows the risk before you start, and small, healthy nodes are the safest. A mishap never loses the node, but it can leave it troubled, and then this quest wants another try.',
    ], [item('stillwater_bucket'), adv('safe_hands')],
        after=['nc_chamber'], rewards=[xp(50)]),
]
