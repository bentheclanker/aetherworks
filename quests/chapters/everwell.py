"""The Everwell: Aether for ever."""
from frame import *

QUESTS = [
    quest('ew_axiomite', 'Self-Evident', [
        'The Aether Forge makes **axiomite** from a quintessence mote, the godspark, 4 nullite crystals and 1,000 mB of coronium. Nothing is harder to come by.',
        'Every share of the Unfinished holds only one godspark. So do not use this crystal on your gear, even though you could: it is the heart of the Everwell.',
    ], [item('axiomite_crystal')],
        after=['uf_boss', 'as_horalite'], rewards=[xp(60)]),

    quest('ew_node', 'A Very Great Node', [
        'The Everwell needs a **bright node with a capacity of at least 12,000**, and only the Node Engineering Chamber can make one. Merge two nodes, and the new one has the larger capacity and 60 percent of the smaller.',
        'The operation Grow adds 200 more, and Reshape makes the node bright for two lumen motes. Then leave it in its Node Jar, because it gets smaller if you let it out and catch it again.',
    ], [check('I have a bright node with a capacity of 12,000')],
        after=['nc_merge', 'uf_boss'], rewards=[xp(60)]),

    quest('ew_offerings', 'All Set', [
        'Use an altar with eight pedestals, within 48 blocks of your reactor. Put the axiomite on the altar. On the pedestals go the jar with your great node, 2 Ascendant Cores, 2 canisters of coronium, a superconducting coil, a stillgold wire and a horalite crystal.',
        'The reactor must have run at 100 percent for 30 seconds before you begin. The nodes around the altar must hold 700 aether to spend.',
    ], [item('ascendant_core', 2), item('coronium_bucket', 2), item('superconducting_coil'), item('stillgold_wire'), item('horalite_crystal')],
        after=['ew_axiomite', 'ew_node', 'as_core'], rewards=[xp(60)]),

    quest('ew_everwell', 'Nothing Left to Prove', [
        'Use an Aether Wrench on the altar and touch nothing until the ritual ends. Then pick up your **Everwell** and place it where you like.',
        'Each of its six sides normally gives up to 100,000 aether in every tick, for ever, and it makes Liquid Aether too. Sneak and use the wrench if you want to move it. It all began with a burner and a handful of coal, and now nothing has to be fed: well done, and thank you for playing.',
    ], [adv('nothing_left_to_prove')],
        after=['ew_offerings'], rewards=[xp(100)], big=True),

    quest('ew_everfull', 'Always Full', [
        'Would you like armour that never needs charging? Make another axiomite crystal, for which you must beat the Unfinished once more. Then put it on a crafting grid with a piece of ascendant armour, the staff or the multitool.',
        'From then on that piece is **always full**. It keeps its name and its enchantments.',
    ], [check('I have a piece that is always full')],
        after=['ew_everwell'], rewards=[xp(50)], side=True),
]

