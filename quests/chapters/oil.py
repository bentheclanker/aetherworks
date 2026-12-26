"""Black Gold: Oil, plastic and circuits."""
from frame import *

QUESTS = [
    quest('oil_motor', 'Get Moving', [
        'Everything that turns needs an **Aether Motor**. It takes a starbrass gear, a steel rod, a Rubber Sheet, 2 iron plates and 4 copper wires. Starbrass is 3 brass and 1 aetherium from the Alloy Kiln, and the Press needs a **Gear Die** for the gear.',
        'You will want several. Once you have neodymium, a recipe with a Strong Magnet makes four motors at once.',
    ], [item('aether_motor')],
        after=['ch_tungsten'], rewards=[gift('minecraft:copper_ingot', 6)]),

    quest('oil_centrifuge', 'Round and Round', [
        'The **Centrifuge** spins things until they separate. It gets salt from plain water, and from the brine of an oil well also some magnesium and lithium.',
        'If you find dark tar sand on the ground, four blocks of it give 250 mB of crude oil, so you can have a little oil before you drill. It also cleans blight oil, which comes up where the land is badly corrupted.',
    ], [item('centrifuge')],
        after=['oil_motor'], rewards=[xp(10)], side=True),

    quest('oil_sounder', 'Deep Listening', [
        'The **Ley Sounder** hears the oil deep below the ground. Its leygold wires are 2 electrum and 1 aetherium from the Alloy Kiln, and 2 quartz and 1 coal make silicon there. The Chemical Reactor turns silicon, aetherium dust, nitrogen and Liquid Aether into the Resonant Silicon Crystal.',
        'Charge it in an Aether Battery, then hold right-click for a map of the fields around you. Deserts, badlands, swamps and oceans have the most.',
    ], [item('ley_sounder')],
        after=['oil_motor', 'ch_separator'], rewards=[xp(20)]),

    quest('oil_drill', 'Sharp End Down', [
        'The **Drill Head** needs a titanium rod, 2 tungsten, 2 stainless steel plates and a manganese ingot. Manganese comes out of crushed zinc ore in the Leaching Vat. Nine nuggets make the ingot, so leach 12 crushed zinc ore.',
        'Every Pumpjack takes one Drill Head to build. Keep the indium that the zinc leaves too, because the Archive needs it.',
    ], [item('drill_head')],
        after=['oil_sounder'], rewards=[gift('minecraft:iron_ingot', 8)]),

    quest('oil_pumpjack', 'The Pumpjack', [
        'Make a **Pumpjack**, 4 **Plant Casings**, a **Plant Port** from one of them (add an Aether Conduit, an Item Pipe and a Fluid Pipe), and some Well Pipes. Build it as the Aether Guide shows, in any chunk of a field, and keep the space around the beam free. All pipes and conduits connect to the port.',
        'The Pumpjack drills first and uses one Well Pipe for every 10 metres. Fields are 40 to 90 metres deep, so bring 9 pipes to be safe.',
    ], [item('pumpjack'), item('plant_casing', 4), item('plant_port'), item('well_pipe', 4)],
        after=['oil_drill'], rewards=[xp(30)]),

    quest('oil_crude', 'Black Gold', [
        'The Pumpjack brings up **Crude Oil**, along with petroleum gas and brine. A bucket does not work on the Pumpjack itself, so let a Fluid Pipe extract the oil from the port into a **Portable Tank** (tin plates and glass) and fill your bucket there.',
        'Give the brine somewhere to go as well, because the pump stops when its oil or brine tank is full. If blight oil comes up instead, cleanse the land around the well.',
    ], [item('crude_oil_bucket')],
        after=['oil_pumpjack'], rewards=[xp(40)], big=True),

    quest('oil_refinery', 'Boiling Point', [
        'The **Refinery** splits crude oil into naphtha, petroleum gas and thick residue. Build it as the Aether Guide shows, with an **Ember Coil** at the bottom and at least 3 **Fraction Trays** above it. It and the Heating Coils of the Refinery need two alloys: nichrome is 4 nickel and 1 chromium, and emberbronze is 3 bronze and a pyrelith crystal from the Nether.',
        'A fourth tray adds diesel and a fifth adds lubricant. The tower stops when any product has no room left, so store or use them all.',
    ], [adv('refinery')],
        after=['oil_crude'], rewards=[xp(30)]),

    quest('oil_engine', 'Internal Combustion', [
        'The **Fuel Engine** makes far more aether than an Aether Burner. It burns petroleum gas, naphtha or diesel, and diesel gives the most from each bucket. This is a good use for whatever your Refinery has too much of.',
        'For even more power at once, let a Chemical Reactor make **phlogiston** from a pyrelith crystal and hydrogen. The engine stops burning while it is full, so no fuel is lost.',
    ], [item('fuel_engine')],
        after=['oil_refinery'], rewards=[gift('minecraft:cooked_beef', 8)], side=True),

    quest('oil_plastic', 'Noble Plastic', [
        'Make a **Catalyst Bed** from pyrelith, titanium, stainless steel and fluorite, which lies under forests and taiga. In the lowest slot of a Chemical Reactor, it turns naphtha or petroleum gas into ethylene and is never used up.',
        'A second reactor makes 2 **Polyethylene Sheets** from ethylene, a little oxygen and an aluminium nugget. All plastics and circuits start here.',
    ], [item('catalyst_bed'), item('polyethylene_sheet')],
        after=['oil_refinery'], rewards=[xp(30)], big=True),

    quest('oil_circuits', 'Etched', [
        'The Chemical Reactor makes 2 **Circuit Boards** from 2 Polyethylene Sheets, a copper plate, a little water and chlorine. Add 2 silicon plates and 3 copper wires to a board for an **Etched Circuit**.',
        'Never let the kiln that makes your silicon run out of quartz, or it turns the coal into coke. You need these circuits for big machines and for the Archive, so make a good number.',
    ], [item('etched_circuit')],
        after=['oil_plastic'], rewards=[gift('minecraft:quartz', 4)]),

    quest('oil_resonant', 'In Tune', [
        'A **Resonant Circuit** carries aether as well as signals. It needs an Etched Circuit, 2 Resonant Silicon Crystals, 2 leygold wires, a Dawnglass Crystal and 2 Gloam Resin Sheets.',
        'The Infuser makes dawnglass from fluorite, glass and a lumen shard, which comes from a Node Tap in plains, deserts or snow. The resin comes from ethylene and Aether Sludge, which a Slurry Washer leaves behind. You need this circuit for giant batteries and for work on nodes.',
    ], [item('resonant_circuit')],
        after=['oil_circuits'], rewards=[xp(20)]),
]
