"""The Aether Reactor: More aether than anything else, if you keep it cool."""
from frame import *

QUESTS = [
    quest('re_walls', 'Strong Walls', [
        'The **Aether Reactor** is a cube, 7 blocks long, wide and high. The floor, the roof and the four upright edges are Reactor Casing. The rest of the walls can be Reactor Windows, made from eclipsite and Aetherglass, which is 8 glass and a tideglass crystal.',
        'In all that is 117 casings and 99 windows, but this quest only asks for the first few. You can use casings in place of windows, and up to 8 casings may be Reactor Ports.',
    ], [item('reactor_casing', 4), item('reactor_window', 8)],
        after=['fe_dawnsteel', 'fe_superalloy', 'fe_eclipsite'], rewards=[xp(30)]),

    quest('re_coils', 'The Pillar', [
        'In the middle of the cube stands a pillar: two **Reactor Coils**, then the core, then two more coils. So you need four coils in all. The **Reactor Vent** goes on top of them, in the middle of the roof.',
        'Leave the rest of the inside empty. The Aether Guide shows every layer, so keep it at hand while you build.',
    ], [item('reactor_coil', 2), item('reactor_vent')],
        after=['re_walls', 'fe_coil'], rewards=[xp(30)]),

    quest('re_rods', 'Control', [
        '**Control Rods** decide how hard the reactor works. Each craft gives two and takes boron dust, eclipsite, an iridium ingot, dawnsteel rods and zirconium plates. The Chemical Reactor gets boron out of calcite with water and sulphuric acid.',
        'You need three: one for the core and two for the controller. Craft twice, and one is left over.',
    ], [item('control_rod', 2)],
        after=['re_walls'], rewards=[xp(30)]),

    quest('re_core', 'The Core', [
        'The **Reactor Core** needs an Aether Core, a Control Rod, a resonant circuit, 2 dawnsteel plates and 4 mirrorsteel plates. Place it in the very middle of the cube, in layer 4, between the coils.',
        'Look after it. If the reactor ever melts down, the core is ruined, and only a Core Repair Kit makes it whole again.',
    ], [item('reactor_core')],
        after=['re_coils', 're_rods'], rewards=[xp(40)]),

    quest('re_controller', 'In Charge', [
        'The block called **Aether Reactor** controls everything. It takes an Aether Core, a Machine Frame, 2 logic cores, a display panel, 2 Control Rods and 2 dawnsteel plates. The display panel is the same as in an Archive Desk: duralumin plates, indium, gallium nitride and an etched circuit, with solder and silver wire.',
        'Put it in the middle of the front wall, in layer 3 from the bottom, facing outwards. If the reactor does not start, sneak and right-click it with empty hands to see what is wrong.',
    ], [item('aether_reactor')],
        after=['re_core', 'ar_logic'], rewards=[xp(40)], big=True),

    quest('re_fuel', 'Heavy Fuel', [
        'Put a platinum plate into the lowest slot of an Electrolyser and give it plenty of water: 4,000 mB make 100 mB of deuterium. The Aether Forge turns 500 mB of that, 4 aetherium and a thorium ingot into 4 **heavy aetherium**.',
        'A **Fuel Cell** takes 4 heavy aetherium rods, a zirconium plate and a silicon carbide crystal, which is silicon and graphite from the Alloy Kiln. The Chemical Reactor makes graphite from coal, water and nitrogen. The reactor has room for nine cells, but two or three are enough to begin.',
    ], [item('heavy_aetherium_ingot'), item('fuel_cell')],
        after=['re_controller'], rewards=[xp(40)]),

    quest('re_quench', 'Just in Case', [
        'Craft 2 boron dust, a bucket of winterbreath and TNT together. Use the **Quench Charge** on any block of a reactor that has 5,000 heat or more, and it takes away 5,000 heat at once.',
        'All fuel cells become spent, so this is only for emergencies. It works even with a hole in the wall, when a shutdown can no longer stop the countdown. Keep one in a chest near the reactor.',
    ], [item('quench_charge')],
        after=['re_fuel'], rewards=[xp(20)], side=True),

    quest('re_start', 'Controlled Burn', [
        'Pipe water and winterbreath in through the ports until both tanks are full. Put in two or three fuel cells and leave the **automatic shutdown** on. Set the rods to 50 percent, watch the heat, and raise them slowly to 100.',
        'After 30 seconds at 100 percent this quest is done, if you stay near. A few cells stay cool with water alone, but with all nine, water is normally only enough for about 77 percent.',
    ], [adv('controlled_burn')],
        after=['re_fuel'], rewards=[xp(100)], big=True),

    quest('re_plasma', 'Bottled Star', [
        'With its rods at 50 percent or more, the reactor also makes **Aether Plasma**. More cells and higher rods make it faster. No other machine can make this gas.',
        'Set a Fluid Pipe at a Reactor Port to extract, lead it into a Portable Tank, and fill a bucket there. A full plasma tank does no harm, so the reactor just goes on.',
    ], [item('aether_plasma_bucket')],
        after=['re_start'], rewards=[xp(30)]),

    quest('re_ascendium', 'Ascendant', [
        'Give the Aether Forge 2 voidsteel, an empyrium ingot, an iridium ingot and 1,000 mB of Aether Plasma. You get 4 **ascendium**, the best metal there is.',
        'Everything that is still ahead of you needs it: the way to the last boss, the ascendant gear and the Everwell. Keep the reactor and the forge busy for a while.',
    ], [item('ascendium_ingot', 4)],
        after=['re_plasma'], rewards=[xp(50)], big=True),
]

