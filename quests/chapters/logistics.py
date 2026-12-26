"""Pipes and Belts: Let things move by themselves."""
from frame import *

QUESTS = [
    quest('lo_items', 'Moving Things', [
        '**Item Pipes** carry things between chests and machines. Make 8 of them from 2 bronze plates, a tin plate and glass.',
        'Chests and machines do not push anything out. Use an Aether Wrench on the side of the pipe that touches the chest, and set that side to **extract**. Pipes and conduits of different kinds can share one block, so your walls stay tidy.',
    ], [item('item_pipe', 8)],
        after=['fs_conduits'], rewards=[gift('minecraft:iron_nugget', 8)]),

    quest('lo_filter', 'Only What You Want', [
        'Craft paper, string and iron nuggets into **Pipe Filters**. Hold one, take a sample of an item in your other hand, and right-click a side of the pipe. Now only that item passes there.',
        'Use a wrench on that side for more: up to nine samples, or a list of things to keep out. Sides with a higher priority are filled first, and sixteen colours keep separate routes in one line.',
    ], [item('pipe_filter')],
        after=['lo_items'], rewards=[gift('minecraft:paper', 4)], at=(2.5, -3)),

    quest('lo_fluids', 'Moving Liquids', [
        '**Fluid Pipes** work just like Item Pipes, so set a side to extract here as well. Place a **Pump** on top of a pool, and it pushes the fluid into tanks and pipes beside or above it. It needs a little aether.',
        'A **Portable Tank** holds 32,000 mB and keeps it when you break it. For Liquid Aether there is a conduit of its own, which never mixes it with anything else.',
    ], [item('fluid_pipe', 8), item('portable_tank'), item('pump')],
        after=['lo_items'], rewards=[gift('minecraft:glass', 4)], at=(2.5, -1.5)),

    quest('lo_redstone', 'Signals', [
        'A **Redstone Conduit** carries sixteen signals at once, one for each colour. Set one side to read a signal, and the other sides send it on.',
        '**Conduit Facades** hide your lines. Hold one, take a full block in your other hand, and right-click the conduit: the block is not used up. To take a facade off, break the block once.',
    ], [item('redstone_conduit', 8), item('conduit_facade', 8)],
        after=['lo_items'], rewards=[gift('minecraft:redstone', 4)], at=(2.5, 0)),

    quest('lo_faster', 'More at Once', [
        'Put 8 pipes or conduits of one kind around an aetherium plate. The **improved** ones carry four times as much, and any one kind is enough for this quest. Later, voidsteel plates make them advanced, with sixteen times as much.',
        'A line is only as fast as its slowest piece, so change all of it. Sneak and use the better pipe on an old one to swap them.',
    ], [either(item('improved_item_pipe', 8), item('improved_aether_conduit', 8), item('improved_fluid_pipe', 8), item('improved_liquid_aether_conduit', 8))],
        after=['lo_items', 'nd_aetherium'], rewards=[xp(20)], at=(2.5, 1.5)),

    quest('lo_belt', 'Moving Along', [
        '**Conveyor Belts** are made from leather, iron, a bronze gear and redstone, and need no aether. They run the way you look. Use a belt on the last one to add the next, and let it meet a belt one block higher to make a slope.',
        'A **Belt Loader** takes items out of the chest behind it and puts them on the belt in front. At the other end, the belt fills a chest or a machine by itself.',
    ], [item('conveyor_belt', 8), item('belt_loader')],
        after=['lo_items'], rewards=[gift('minecraft:leather')], at=(2.5, 3)),

    quest('lo_sorter', 'A Place for Everything', [
        'The **Belt Sorter** has six samples for each way out. Tick a way to send it everything that no sample asks for. If the right way is blocked, the pile waits, so nothing ends up in the wrong place.',
        'Craft it from 5 belts, a comparator, a Pipe Filter, a starbrass gear and a resonant silicon crystal. A Belt Splitter shares things out evenly instead, and Fast Conveyor Belts move twice as fast.',
    ], [item('belt_sorter')],
        after=['lo_belt', 'oil_sounder'], rewards=[xp(20)], at=(5, 3)),
]

