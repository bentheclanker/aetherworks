# Balance of 1.0

Written by `python tools/balance.py --markdown docs/design/balance_10.md`; do not edit by hand. R / C / H are Relaxed, Challenging and Hardcore. A point is one block of iron ore dug, or as much work; the tool takes 500 an hour. Each goal counts only what is new since the one before, without building space, exploring, learning or waiting. Machine hours are for one machine of each job after another.

## What each goal takes (Challenging)

| Goal | Target | Points | Digging | Aether | Machine hours R / C / H | Sludge, buckets | Corruption | Most of it |
|---|---|---|---|---|---|---|---|---|
| First Archive | 10-14 h | 576 | 1.2 h | 15.78 M | 2.5 / 3.4 / 4.0 | 26 | 187 | mc:deepslate_iron_ore 188, aluminum_ore 37, deepslate_tin_ore 32, mc:raw_copper 93 |
| Tarnish | 14-18 h | 175 | 0.3 h | 15.60 M | 0.9 / 1.1 / 1.4 | 2 | 164 | minutes of fighting 10, aetherium_ore 6, mc:deepslate_iron_ore 15, umbra_shard 29 |
| Wellmaw | 20 h | 132 | 0.3 h | 11.96 M | 0.7 / 1.0 / 1.3 | 4 | 114 | ember_shard 122, fluid:ichor 7,625, raw_murkite 13, mc:deepslate_iron_ore 10 |
| Reactor | 28 h | 2,677 | 5.4 h | 45.91 M | 6.1 / 8.6 / 9.0 | 17 | 408 | deepslate_tungsten_ore 170, deepslate_monazite_ore 83, deepslate_titanium_ore 151, mc:deepslate_iron_ore 204 |
| The Unfinished | 35 h | 312 | 0.6 h | 6.47 M | 0.4 / 0.5 / 0.6 | 1 | 36 | minutes of fighting 22, end_iridium_ore 2, deepslate_monazite_ore 2, end_nullite_ore 2 |
| Everwell | 45 h | 974 | 1.9 h | 33.64 M | 2.4 / 3.1 / 3.7 | 2 | 213 | minutes of fighting 22, deepslate_tungsten_ore 32, deepslate_monazite_ore 16, end_iridium_ore 10 |

## Power sources

| Source | Tier | Aether per tick, net, R / C / H | Points | Aether to build | Pays back its aether, minutes | Pays back digging too, minutes | Minutes for the source before to make its aether |
|---|---|---|---|---|---|---|---|
| Aether Burner, coal | 1 | 60 / 40 / 32 | 5 | 0.08 M | 1 / 2 / 2 | 2 / 5 / 8 | - |
| Node Tap, node of 800 alone | 2 | 7 / 3 / 2 | 7 | 0.11 M | 6 / 31 / 73 | 25 / 90 / 213 | - |
| Node Tap, 4 linked, 4 taps | 2 | 68 / 30 / 17 | 26 | 0.45 M | 2 / 13 / 29 | 10 / 36 / 85 | - |
| The same on Lumen nodes, 2 batteries | 2 | 180 / 63 / 31 | 39 | 0.66 M | 1 / 9 / 23 | 6 / 25 / 68 | - |
| The same on Umbra nodes, 2 batteries | 2 | 405 / 130 / 59 | 39 | 0.66 M | 1 / 4 / 12 | 2 / 12 / 36 | - |
| Oil: 1 well, tower of 8, 4 engines | 2 | 1,317 / 531 / 262 | 279 | 11.12 M | 3 / 17 / 57 | 7 / 31 / 95 | 15 / 58 / 117 |
| Reactor, 100%, first load | 5 | 36,000 / 24,000 / 19,200 | 2,677 | 45.91 M | 0 / 2 / 3 | 2 / 5 / 7 | 12 / 72 / 239 |
| Everwell, one side | 5 | 125,000 / 100,000 / 50,000 | 533 | 14.18 M | 0 / 0 / 0 | 0 / 0 / 1 | 0 / 0 / 1 |

## Aether needed against aether made, per tick (Challenging)

| Tier | Needed | What runs at once | Made | So it takes |
|---|---|---|---|---|
| 1, start | 140 | one of each machine of tier 1 | 40 for each burner | 3.5 burners |
| 2, industry | 820 | and of tier 2, with the forge | 531 for each well | 1.5 wells |
| 2, with a full ore plant | 5,428 | and 3 lanes that wash full stacks | 531 for each well | 10.2 wells |
| 3-4, network | 7,508 | and a node chamber at work | 531 for each well | 14.1 wells |
| 5, ascendance | 13,536 | and all but the chamber twice, and flight | 24,000 for a reactor | 0.6 reactors |

## What fuels give and cost (Challenging, without bonuses)

| Fuel | Gives | Aether to make | Points | Aether left per point |
|---|---|---|---|---|
| mc:coal_block | 320,000 | 0 | 5.40 | 59,259 |
| phlogiston bucket | 150,000 | 26,000 | 4.60 | 26,957 |
| mc:dried_kelp_block | 80,020 | 18,000 | 1.80 | 34,456 |
| blight_oil bucket | 80,000 | 13,366 | 0.00 | - |
| pyrelith_crystal | 48,000 | 5,000 | 2.30 | 18,696 |
| mc:blaze_rod | 48,000 | 0 | 4.00 | 12,000 |
| mc:coal | 32,000 | 0 | 0.60 | 53,333 |
| mc:charcoal | 32,000 | 2,000 | 0.50 | 60,000 |
| umbra_shard | 24,000 | 0 | 0.50 | 48,000 |
| lumen_shard | 8,000 | 0 | 0.50 | 16,000 |
| mc:oak_log | 6,000 | 0 | 0.50 | 12,000 |
| mc:oak_planks | 6,000 | 0 | 0.12 | 48,000 |
| mc:stick | 2,000 | 0 | 0.06 | 32,000 |

## Ladders, in points with aether and time (Challenging)

| From low to high | Cost |
|---|---|
| storage_cell < charge_cell < dense_charge_cell | 5.6 / 29.1 / 66.7 |
| conveyor_belt < fast_conveyor_belt | 0.4 / 2.9 |
| speed_upgrade < chronal_upgrade | 3.9 / 30.3 |
| aether_staff < ascendant_staff | 7.8 / 212.5 |
| memory_crystal_4k < memory_crystal_32k < memory_crystal_262k < memory_crystal_2m | 22.7 / 90.8 / 325.0 / 1,072.8 |
| fluid_crystal_64 < fluid_crystal_512 < fluid_crystal_4k < fluid_crystal_32k | 23.9 / 94.5 / 336.1 / 1,105.9 |
| steel_helmet < voidsteel_helmet < murksteel_helmet < ascendant_crown | 9.8 / 34.5 / 71.9 / 264.3 |
| steel_chestplate < voidsteel_chestplate < murksteel_chestplate < ascendant_plate | 15.7 / 55.1 / 114.9 / 510.9 |
| steel_leggings < voidsteel_leggings < murksteel_leggings < ascendant_greaves | 13.8 / 48.3 / 100.6 / 262.6 |
| steel_boots < voidsteel_boots < murksteel_boots < ascendant_boots | 7.8 / 27.5 / 57.4 / 275.0 |
| archive_desk < crafting_archive_desk | 55.9 / 61.3 |
| plant_casing < chamber_casing < reactor_casing | 4.8 / 11.4 / 17.7 |
| steel_ingot < voidsteel_ingot < ascendium_ingot | 1.9 / 6.8 / 19.8 |
| steel_ingot < stainless_steel_ingot < dawnsteel_ingot < ascendium_ingot | 1.9 / 2.6 / 8.2 / 19.8 |
| node_tap < fuel_engine < aether_reactor < everwell | 10.3 / 18.0 / 328.1 / 969.8 |
| steel_sword < voidsteel_sword < murksteel_sword | 4.9 / 17.3 / 36.0 |
| steel_pickaxe < voidsteel_pickaxe < murksteel_pickaxe | 7.8 / 27.6 / 57.5 |
| steel_axe < voidsteel_axe < murksteel_axe | 7.8 / 27.6 / 57.5 |
| steel_shovel < voidsteel_shovel < murksteel_shovel | 4.0 / 13.8 / 28.8 |
| steel_hoe < voidsteel_hoe < murksteel_hoe | 5.9 / 20.7 / 43.1 |
| aether_conduit < improved_aether_conduit < advanced_aether_conduit | 0.2 / 0.4 / 1.3 |
| fluid_pipe < improved_fluid_pipe < advanced_fluid_pipe | 0.2 / 0.5 / 1.3 |
| item_pipe < improved_item_pipe < advanced_item_pipe | 0.3 / 0.5 / 1.4 |
| liquid_aether_conduit < improved_liquid_aether_conduit < advanced_liquid_aether_conduit | 0.4 / 0.6 / 1.5 |
