"""Acids and Gases: Get more out of every ore."""
from frame import *

QUESTS = [
    quest('ch_rubber', 'Seal It', [
        'The machines of this chapter hold gas and acid, so they have to be tight. Put 1 **Sulphur Dust** and 4 slime balls in the Alloy Kiln for 2 **Rubber Sheets**. Four sheets around an iron nugget make 4 **Rubber Gaskets**.',
        'You find sulphur in the Nether, and under deserts and badlands. If there are no slimes near you, the Infuser makes 4 slime balls from 4 clay balls and a terra shard.',
    ], [item('rubber_gasket', 2)],
        after=['fg_steel'], rewards=[gift('minecraft:slime_ball', 4)]),

    quest('ch_reactor', 'Mixed Results', [
        'The **Chemical Reactor** lets items and fluids react with each other. Build it from a Machine Frame, an Aether Core, a cauldron, 2 Rubber Gaskets and 4 lead plates.',
        'Its lowest input slot is only for a Catalyst Bed, which comes much later, so leave it empty for now. Build one reactor for each job if you can. A reactor that holds the ingredients of two recipes may pick the wrong one.',
    ], [item('chemical_reactor')],
        after=['ch_rubber'], rewards=[xp(20)]),

    quest('ch_electrolyser', 'Splitting Water', [
        'The **Electrolyser** splits water into hydrogen and oxygen, with an iron rod in its lowest slot that never wears out. The Press makes rods with a **Rod Die**. For the tideglass in the recipe, look under oceans, rivers and swamps, or infuse amethyst with a tide shard.',
        'A full tank stops the machine, even if you do not want what is in it. Pipe spare gas into a **Fluid Drain**, where it does no harm.',
    ], [item('electrolyser')],
        after=['ch_reactor'], rewards=[gift('minecraft:copper_ingot', 4)]),

    quest('ch_separator', 'Out of Thin Air', [
        'The **Air Separator** makes nitrogen and a little oxygen from plain air. It needs nothing but aether, and its slot can stay empty.',
        'The recipe takes aluminium from jungles, savannas, badlands or swamps, and a zephyrite crystal from high in the mountains. The Infuser can also make zephyrite from 4 amethyst shards and a gale shard. You will need nitrogen for the finer electronics.',
    ], [item('air_separator')],
        after=['ch_reactor'], rewards=[gift('minecraft:redstone', 4)]),

    quest('ch_acid', 'Acid Test', [
        'Give a Chemical Reactor **Sulphur Dust**, water and oxygen from your Electrolyser. It makes **Sulphuric Acid**, which gets more metal out of almost every ore.',
        'Click the reactor with an empty bucket to take some acid out. Never pour it on the ground, and empty the tanks before you break a machine, because spilt acid corrupts the land.',
    ], [item('sulfuric_acid_bucket')],
        after=['ch_electrolyser'], rewards=[xp(20)], big=True),

    quest('ch_vat', 'Nothing Wasted', [
        'The **Leaching Vat** dissolves crushed ore in Sulphuric Acid. It needs an aluminium plate, and that ore lies under jungles, savannas, badlands and swamps. Pipe the slurry into a **Crystalliser**, and you normally get 4 dust from each raw ore instead of 3, without any sludge.',
        'The vat also finds other metals, and every 4 crushed iron ore give 4 **Chromium Nuggets**. Nickel ore gives cobalt and the scarce platinum, so keep it for the vat.',
    ], [item('leaching_vat'), item('chromium_nugget')],
        after=['ch_acid', 'nd_slurry'], rewards=[gift('minecraft:raw_iron', 8)]),

    quest('ch_stainless', 'Spotless', [
        'Put 6 steel, 1 chromium ingot and 1 nickel ingot in the Alloy Kiln for 8 **Stainless Steel**. The chromium takes 9 nuggets, so leach 12 crushed iron ore first. Almost everything that handles oil is made of this.',
        'Always put the steel in first. A kiln that holds only nickel and chromium makes nichrome instead.',
    ], [item('stainless_steel_ingot')],
        after=['ch_vat'], rewards=[gift('minecraft:coal', 16)]),

    quest('ch_salt', 'Salt Water', [
        'Find rock salt under oceans, deserts or badlands. Give the **Electrolyser** 4 Rock Salt Dust and water, with a copper plate in its lowest slot. Out come caustic soda, magnesium nuggets, hydrogen and chlorine.',
        'Titanium needs the magnesium and the chlorine, and plastics need the soda. Chlorine poisons whoever is near when it gets out, so empty the tanks before you move the machine.',
    ], [item('magnesium_nugget'), item('caustic_soda_dust')],
        after=['ch_electrolyser'], rewards=[xp(20)]),

    quest('ch_titanium', 'Light and Strong', [
        'Titanium lies under oceans, beaches and rivers, and no furnace can melt it. Crush the ore, then let the Chemical Reactor turn it into dust with chlorine and a little hydrogen. The Alloy Kiln makes 3 ingots from 3 dust and 1 magnesium nugget.',
        'In an older world, look in land that nobody has visited before. You need titanium for drills and for the Catalyst Bed that makes plastic.',
    ], [item('titanium_ingot')],
        after=['ch_salt', 'ch_stainless'], rewards=[xp(30)]),

    quest('ch_tungsten', 'Heavy and Stubborn', [
        'Tungsten lies under mountains and hills, below height 32. Crush the ore and send it through the Leaching Vat and the Crystalliser to get dust. The Chemical Reactor then makes 2 ingots from 2 dust and 500 mB of hydrogen.',
        'It is a hard metal for drills and Ore Drums, so make a few more than you need now.',
    ], [item('tungsten_ingot', 2)],
        after=['ch_titanium'], rewards=[xp(20)]),
]
