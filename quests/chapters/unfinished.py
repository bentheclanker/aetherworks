"""The Unfinished: The last and hardest fight."""
from frame import *

QUESTS = [
    quest('uf_motes', 'The Fifth Element', [
        'Put a nullite crystal on a Ritual Altar and lay one mote of every essence on six pedestals. The ritual takes 700 aether from the nodes nearby and binds them into a **quintessence mote**.',
        'Each mote is 8 shards of one essence and an aether salt, soaked in Liquid Aether in the Infuser. You will need a second quintessence for the Everwell, so go on collecting shards.',
    ], [item('quintessence_mote')],
        after=['re_ascendium'], rewards=[xp(40)]),

    quest('uf_key', 'The Key', [
        'The **Crucible Key** takes your quintessence mote, a Hollow Core, a wellbone, a canister of blackfire and 2 mirrorsteel plates. The wellbone came from the Wellmaw.',
        'Have you used up your Hollow Core? Summon the Hollow Engineer again, because it drops one each time. A key opens the way to one fight, and it is lost if all of you die or leave before the end.',
    ], [item('crucible_key')],
        after=['uf_motes'], rewards=[xp(30)]),

    quest('uf_offerings', 'Eight Offerings', [
        'Build a Ritual Altar within 48 blocks of your reactor, with eight pedestals around it. Lay out 4 ascendium plates, 2 eclipsite crystals and 2 murksteel plates, one on each pedestal.',
        'The reactor must have run at 100 percent for the last 30 seconds and hold 2,000,000 aether, which the ritual takes. The nodes near the altar pay 700 more. Pack good armour, a weapon that shoots, food and **a shard of every essence**, but do not rely on a shield: it stops one blow and then fails for a while.',
    ], [item('ascendium_plate', 4), item('eclipsite_crystal', 2), item('murksteel_plate', 2)],
        after=['uf_key'], rewards=[gift('minecraft:cooked_beef', 16)]),

    quest('uf_crucible', 'Into the Crucible', [
        'Put the key on the altar and use an Aether Wrench on it. Everyone within 12 blocks is asked and has 20 seconds to choose **Go**, and must stay there until the way opens. The ritual does not work on Peaceful, and the key comes back if nobody goes.',
        'What happens to your things if you die there depends on a setting. The chapter "The Unfinished" in the Aether Guide tells you the rule for your world.',
    ], [dim('crucible')],
        after=['uf_offerings'], rewards=[xp(40)]),

    quest('uf_boss', 'Finished', [
        'It is **shut** at first, so beat both godhands until they hang limp, then strike while its plates are open. Below 70 percent health its rings take the colour of an essence: hold a shard of the **opposite** one, as ember and tide, terra and gale, or lumen and umbra.',
        'When it overheats, hold each of the four valves at the edge until it opens, because no shield stops what follows if you are too late. When the floor breaks at the end, keep to the middle or the edge. Everyone who did not give up gets 6 unfinished plates and a godspark, in a chest of their own or sent home if they died.',
    ], [adv('unfinished')],
        after=['uf_crucible'], rewards=[xp(100)], big=True),
]

