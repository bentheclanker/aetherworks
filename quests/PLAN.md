# Aetherworks quest book: the plan

This file is made by `python build.py --plan` from `plan.py` (the lists) and `plan_head.md` (this text). Change those, not this one.

## For writers

1. Write only the files of your part, `chapters/<file>.py`. `chapters/welcome.py` is the finished example. Leave `plan.py`, `build.py`, `frame.py` and `truth.py` alone and report what should change there.
2. Start with `python build.py --skeleton <file>`. It prints the chapter with keys, titles, tasks, dependencies and rewards filled in. You add the texts and remove the notes.
3. Check with `python build.py --check <file> <file>`. It writes nothing, so several writers can work at the same time. `PROBLEM` must go away. A `note` may stay if the text deals with it. "Not written yet" is normal while others are at work.
4. The full build, `python build.py`, comes last, when all chapters are there. It refuses to write while there is any problem.

### Texts

- 2 to 5 sentences, below 650 letters, in one or two paragraphs. British spelling, short plain words, "you", friendly. No long dashes.
- Say **what** to make or do, **how**, and **why** it is worth it. Mention the one mistake that people make here.
- The last column below is a reminder and **not a source**. It was partly written from memory. Look up every number, recipe and mechanism again:
  - texts and numbers of the guide: `src/generated/resources/assets/aetherworks/lang/en_us.json`, keys `guide.aetherworks.*`. A `%s` stands for a number from the code, see `src/main/java/com/aetherworks/guide`.
  - recipes: `src/generated/resources/data/aetherworks/recipe`, also `minecraft/recipe` for changed vanilla recipes. Rituals are recipes too.
- Numbers that a setting changes (aether use, speed, output, corruption, amounts of oil) belong in the text only if they help. Then say "normally".
- Item names exactly as in the lang file, `**in gold**` at the first important place. `&`, `{` and quotes need no care.
- If a quest needs something that this path has not taught (the check prints a note), say in one sentence where it comes from.

### Tasks

- `item(id, count)`, `adv(id)` (`adv('steel')` is `aetherworks:progress/steel`), `dim(id)`, `check(title)`, `kill(id, count)`, `either(...)` for "one of these". Items are never consumed.
- An item task remembers the highest number that was held at one time. Building parts are used up as they are made, so ask for a few only: 8 Forge Casings, not 32. Write the full number in the text.
- Boss advancements: the Wellmaw and the Unfinished count for everyone who fought. The Hollow Engineer counts only for the killer, so that quest also accepts the Hollow Core.
- Each Hollow Engineer drops one Hollow Core. The first Rift Anchor, the Node Catalyst and the Crucible Key each want one. Say so. He can be summoned again.
- Mutants, close calls in the reactor and the dangers of ages depend on settings. Such quests are optional and nothing waits for them.
- "Harder vanilla recipes" can be off. Never say that a vanilla recipe **must** need our materials, say "normally".
- Modular Arms: strong metals normally must be cast in the Smeltery, which is a module of its own. Core chapters never mention add-on items in tasks, rewards or icons.

### Rewards

Up to 100 experience points, or one or two basic things, up to 16 of each. Never something rare, a machine, a boss item, or all of what a later quest asks for. Things of the mod only after a quest has asked for them. The check knows the list. One reward for each quest is enough.

### Keys and places

- A key never changes after a release: the progress of players is stored under it. Titles and texts may change.
- Places are worked out: main path from left to right, side quests above and below. Use `at=(x, y)` only if the check asks for it.
- `big=True` marks milestones, `side=True` optional branches. In the optional chapters every quest is optional without it.

### Corrections, part a

Found while writing and put right in the lists below. Keys and tasks are unchanged.

- `ma_pickaxe`, `ma_stations`: with the Smeltery module, iron, copper and gold parts cannot be made in the Part Builder either (`part_builder: false`), so the first pickaxe is taught with flint and wood.
- `fs_wrench`: the wrench does not pick up blocks. It is a main quest between the Press and the conduits, because pipes and rituals need it.
- `nd_slurry`: a main quest after the Infuser. Murkite, tungsten, miasma and gloam resin cannot be had without these machines, so `ch_vat` and `ta_murkite` wait for it.
- `fs_press`, `nd_lens`: the Aether Lens needs an iron rod, so the Rod Die is needed right after the alloys. `nd_lens` says how to make it.
- `fg_altar`: Pearl Weaving makes 4 ender pearls, it does not use them. It uses obsidian on the altar and an Umbra Shard, a Gale Shard and 2 amethyst shards.

## Chapters

| Part | Chapter | File | Quests | Main | Zip |
|---|---|---|---|---|---|
| a | Welcome | `chapters/welcome.py` | 4 | 2 | core |
| a | Modular Arms | `chapters/modular_arms.py` | 6 | 5 | modular_arms |
| a | More Modular Arms | `chapters/modular_arms_modules.py` | 5 | 0 | modular_arms |
| a | Farwritten | `chapters/farwritten.py` | 10 | 7 | farwritten |
| a | First Steps | `chapters/first_steps.py` | 11 | 10 | core |
| a | Nodes and Aetherium | `chapters/nodes.py` | 10 | 7 | core |
| a | The Aether Forge | `chapters/aether_forge.py` | 11 | 7 | core |
| b | Acids and Gases | `chapters/chemistry.py` | 10 | 10 | core |
| b | Black Gold | `chapters/oil.py` | 11 | 9 | core |
| b | Big Machines | `chapters/big_machines.py` | 4 | 0 | core |
| b | The Archive | `chapters/archive.py` | 8 | 6 | core |
| b | The Tarnish | `chapters/tarnish.py` | 11 | 10 | core |
| b | Node Engineering | `chapters/node_chamber.py` | 5 | 5 | core |
| b | Autocrafting | `chapters/crafting.py` | 8 | 5 | core |
| c | Beyond the Dragon | `chapters/far_ores.py` | 10 | 10 | core |
| c | The Aether Reactor | `chapters/reactor.py` | 10 | 9 | core |
| c | The Unfinished | `chapters/unfinished.py` | 5 | 5 | core |
| c | Ascendant Gear | `chapters/ascendant.py` | 9 | 5 | core |
| c | The Everwell | `chapters/everwell.py` | 5 | 4 | core |
| c | Essences | `chapters/essences.py` | 4 | 0 | core |
| c | Corruption | `chapters/corruption.py` | 6 | 0 | core |
| c | Pipes and Belts | `chapters/logistics.py` | 7 | 0 | core |

**170 quests** in 22 chapters. Part a: 57 (Modular Arms, Farwritten, and Aetherworks up to the first boss). Part b: 57 (Industry (0.2) and the network, the Tarnish and the node chamber (0.3)). Part c: 56 (Ascendance (1.0) and the side chapters).

## 1. Welcome (`welcome`, part a)

*Read this first.* Icon `aetherworks:aether_guide`, group "Start Here"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `welcome_hello` | Hello There **(big)** | `check('I am ready')` | nothing | `xp(5)` | How the quest book works: gold main path, diamonds are optional, rewards must be clicked, items are never taken. |
| `welcome_guide` | The Other Book | `item('aether_guide')` | `welcome_hello` | `gift('minecraft:bread', 4)` | The Aether Guide is given on the first join; it has numbers and pictures. Lost: book and copper ingot. |
| `welcome_settings` | Make It Yours *(side)* | `check('Good to know')` | `welcome_guide` | `xp(5)` | Presets Relaxed, Challenging, Hardcore; two sets of settings; where to find them. |
| `welcome_recipes` | Looking Things Up *(side)* | `check('Good to know')` | `welcome_guide` | `xp(5)` | JEI is optional and shows machine recipes and rituals; the guide shows the important ones without it. |

## 2. Modular Arms (`modular_arms`, part a)

*Build your own tools from parts.* Icon `modulararms:tool_station`, group "Other Mods". Add-on: modular_arms

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `ma_manual` | The Manual | `item('modulararms:manual')` | `welcome_hello` | `gift('minecraft:stick', 8)` | Book and flint. Every material and modifier is listed in it. |
| `ma_patterns` | Patterns | `item('modulararms:blank_pattern'), item('modulararms:stencil_table')` | `ma_manual` | `gift('minecraft:oak_planks', 8)` | Planks and sticks make 4 blank patterns; carve them at the Stencil Table, and carve them again if you change your mind. |
| `ma_stations` | Two More Tables | `item('modulararms:part_builder'), item('modulararms:tool_station')` | `ma_patterns` | `gift('minecraft:flint', 4)` | Part Builder makes parts (blades 2 material, axe and pickaxe heads 3, others 1), Tool Station puts them together. |
| `ma_pickaxe` | A Pickaxe of Your Own | `item('modulararms:pickaxe')` | `ma_stations` | `gift('minecraft:torch', 16)` | Head, binding and rod (Pickaxe Head, Binding, Tool Rod). With the Smeltery installed, iron, copper and gold parts must be cast. It never breaks for good: repair it with its head material. |
| `ma_weapon` | Something Sharp *(side)* | `either(item('modulararms:broadsword'), item('modulararms:rapier'), item('modulararms:dagger'), item('modulararms:battleaxe'))` | `ma_stations` | `gift('minecraft:cooked_beef', 4)` | One of the four weapons is enough. How they differ, from the manual. |
| `ma_modifiers` | Make It Better | `check('I have added a modifier')` | `ma_pickaxe` | `gift('minecraft:redstone', 5)` | 10 redstone for each level of Haste, lapis for Luck. 3 slots, one more for each level up to 10. An Upgrade Core (gold block and diamond) or a Writable Book gives one more slot. |

## 3. More Modular Arms (`modular_arms_modules`, part a)

*One quest for each extra module.* Icon `modulararms_smeltery:smeltery_controller`, group "Other Mods". All quests are optional. Add-on: modular_arms

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `mm_smeltery` | The Smeltery | `item('modulararms_smeltery:smeltery_controller'), item('modulararms_smeltery:seared_tank')` | `ma_stations` | `gift('minecraft:clay_ball', 8)` | Grout to seared bricks; controller, tank with lava, drain. The controller says what is missing. |
| `mm_casting` | Casting | `item('modulararms_smeltery:casting_table'), item('modulararms_smeltery:seared_faucet')` | `mm_smeltery` | `gift('minecraft:gold_nugget', 9)` | Casts of gold can be used again, clay ones break. Aetherium, steel and other strong Aetherworks metals must be cast. |
| `mm_power` | Batteries | `item('modulararms_power:generator')` | `ma_stations` | `gift('minecraft:coal', 8)` | Needs the Power module. Generator, batteries of three parts, installed in a tool at the Tool Station. Aether and FE are the same. |
| `mm_armour` | Armour | `item('modulararms_armour:armour_station')` | `ma_stations` | `gift('minecraft:leather', 4)` | Needs the Armour module. Core, plates and trim. |
| `mm_vault` | The Vault | `item('modulararms_vault:vault_controller')` | `ma_stations` | `gift('minecraft:redstone', 8)` | Needs the Vault module. One controller, storage blocks touching it in any shape. (It is not the giant tank of Aetherworks.) |

## 4. Farwritten (`farwritten`, part a)

*Write your own worlds.* Icon `farwritten:worldbook`, group "Other Mods". Add-on: farwritten

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `fw_ink` | Ink and Paper | `item('farwritten:ink_bottle'), item('farwritten:blank_page')` | `welcome_hello` | `gift('minecraft:paper', 4)` | Every page is one thing a world can have. Ink from an ink sac or two coal; 4 paper make 4 blank pages. The Scribe's Companion has the details. |
| `fw_page` | Your First Page | `adv('farwritten:page')` | `fw_ink` | `gift('minecraft:feather', 2)` | Draw simple ones: dirt for Hills, seeds for Plains, clay for Seas. Others are found in chests or bought from a Scrivener. |
| `fw_desk` | The Writing Desk | `item('farwritten:writing_desk'), item('farwritten:folio')` | `fw_page` | `gift('minecraft:leather'), gift('minecraft:string')` | Folio on the desk. It always keeps one page of each kind, so binding never costs a page for good. |
| `fw_waybook` | The Way Home First | `adv('farwritten:waybook')` | `fw_desk` | `xp(20)` | Blank Waybook: book, ender pearl, lapis, ink. Use it at home. A worldbook only leads one way. |
| `fw_worldbook` | Bind a World | `adv('farwritten:worldbook')` | `fw_waybook` | `gift('minecraft:torch', 16)` | Order of pages: colours and sizes before what they describe. What is left out is left to chance; contradictions make it unstable. |
| `fw_age` | Page One **(big)** | `adv('farwritten:age')` | `fw_worldbook` | `xp(40)` | Use the book, click the picture. The book falls to the ground where you stood. Take the waybook along. |
| `fw_rift` | There and Back Again *(side)* | `adv('farwritten:rift')` | `fw_age` | `xp(20)` | Every age has a Homeward Rift in a ring of standing stones (distance from the guide, around x 0, z 0). |
| `fw_anchor` | Hold Still *(side)* | `item('farwritten:anchor_stone')` | `fw_age` | `gift('minecraft:amethyst_shard', 2)` | Instability brings hazards. Anchor stone keeps them out; stabilising salt cleans decay. Say that a setting can switch hazards off. |
| `fw_frame` | A Door That Stays Open | `adv('farwritten:frame')` | `fw_age` | `xp(40)` | Portal crystals (amethyst, quartz, ender pearl), crystal frames, one book holder. The second frame needs crystals from your inventory. A waybook in a frame joins two places in one world. |
| `fw_loader` | Awake All Night *(side)* | `adv('farwritten:loader')` | `fw_frame` | `xp(20)` | A Frame Loader keeps both ends running. Pipes and conduits work through the frame blocks, not the opening. |

## 5. First Steps (`first_steps`, part a)

*From the first ore to the first machines.* Icon `aetherworks:machine_frame`, group "Aetherworks: First Steps"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `fs_ores` | Dig In **(big)** | `item('minecraft:raw_copper', 9), item('raw_tin', 3), item('minecraft:raw_iron', 9)` | `welcome_guide` | `gift('minecraft:torch', 16)` | Heights of copper, tin and iron. Veins are large but further apart, so take plenty. |
| `fs_bronze` | Your First Alloy | `item('bronze_ingot', 4)` | `fs_ores` | `gift('minecraft:raw_copper', 6)` | 3 raw copper and 1 raw tin by hand make 2 bronze dust; smelt it. It wastes metal, the Alloy Kiln is better later. |
| `fs_frame` | The Heart of Every Machine | `item('machine_frame')` | `fs_bronze` | `gift('minecraft:iron_ingot', 4)` | 4 bronze, 4 iron, 1 copper. Every machine starts with one. |
| `fs_burner` | Light the Fire | `item('aether_burner')` | `fs_frame` | `gift('minecraft:coal', 8)` | Burns furnace fuel; feeds the machines that it touches; stops while it is full. |
| `fs_crusher` | Two for One | `item('crusher')` | `fs_burner` | `gift('raw_tin', 4)` | Raw ore gives two crushed ores, ingots give dust. Put it beside the burner. |
| `fs_kiln` | A Proper Kiln | `item('alloy_kiln')` | `fs_crusher` | `gift('minecraft:raw_copper', 6)` | 3 copper and 1 tin give 4 bronze here. Needs 6 brick BLOCKS (check the item: minecraft:bricks). |
| `fs_press` | Under Pressure | `item('press'), item('plate_die'), item('wire_die')` | `fs_kiln` | `gift('minecraft:iron_ingot', 4)` | Dies go in the lowest slot and never wear out; gear and rod dies come later, the rod die already for the Aether Lens. |
| `fs_wrench` | A Handy Wrench | `item('aether_wrench')` | `fs_press` | `xp(5)` | Sets machine sides, pipe sides, starts rituals. It does not pick up blocks. Sides: what the settings do. |
| `fs_conduits` | Joined Up | `item('aether_conduit', 8)` | `fs_wrench` | `gift('minecraft:redstone', 4)` | Bronze plates, copper wire, redstone. Conduits share aether between all machines. |
| `fs_alloys` | Three Good Alloys **(big)** | `adv('alloys')` | `fs_conduits` | `gift('minecraft:coal', 16)` | Brass (zinc), invar (nickel), electrum (gold, silver). Where these ores are; silver and nickel need an iron pickaxe. |
| `fs_battery` | Saved for Later *(side)* | `item('battery')` | `fs_alloys` | `gift('minecraft:redstone', 4)` | Capacity; gives out only through its front; charges items; keeps its aether when broken. The Aether Furnace is worth a line too: half the time, no fuel, no experience. |

## 6. Nodes and Aetherium (`nodes`, part a)

*Find aether where it gathers by itself.* Icon `aetherworks:aether_lens`, group "Aetherworks: First Steps"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `nd_lens` | Second Sight | `item('aether_lens')` | `fs_alloys` | `gift('minecraft:torch', 16)` | Use it to point at the nearest node, hold or wear it to see them; sneak and use to put it on. |
| `nd_aetherium` | Deep Glow | `item('raw_aetherium', 3)` | `nd_lens` | `gift('minecraft:amethyst_shard', 4)` | Heights -60 to -16, rare, iron pickaxe. |
| `nd_pickaxe` | Harder Diamonds *(side)* | `item('minecraft:diamond_pickaxe')` | `nd_aetherium` | `xp(20)` | With Harder vanilla recipes on, diamond tools need an aetherium plate. Needed later for the Tarnish and the End. True also when the setting is off: say "normally". |
| `nd_core` | Beating Heart **(big)** | `item('aether_core')` | `nd_aetherium` | `gift('minecraft:amethyst_shard', 4)` | Aetherium ingot, 4 amethyst, 4 electrum wire. Nearly every better machine needs one. The Infuser later makes two from the same. |
| `nd_tap` | On Tap | `item('node_tap')` | `nd_core` | `gift('aether_conduit', 4)` | Within range of a node. Stops at the last tenth so the node refills. Redstone makes it take everything: do not. |
| `nd_liquid` | Bottled Light | `item('liquid_aether_bucket')` | `nd_tap` | `xp(10)` | The tap also makes Liquid Aether; take it with a bucket or a fluid pipe set to extract. |
| `nd_infuser` | Soaked | `item('infuser'), item('umbra_shard')` | `nd_liquid` | `gift('minecraft:amethyst_shard', 4)` | Soaks items in Liquid Aether: umbra shards from ender pearls, cheaper cores, crystals, upgrades. |
| `nd_upgrade` | Fine Tuning *(side)* | `adv('upgrade')` | `nd_infuser` | `gift('minecraft:lapis_lazuli', 4)` | One of speed, efficiency or conduit upgrade. Two slots, two in each. They need a gale, terra or lumen shard, which the tap makes now and then. |
| `nd_jar` | Node to Go *(side)* | `item('node_jar')` | `nd_tap` | `xp(10)` | Carry a node home. Each move costs a little capacity. Several near each other refill faster. |
| `nd_slurry` | The Long Way Round | `item('slurry_mixer'), item('slurry_washer'), item('crystalliser')` | `nd_infuser` | `gift('minecraft:raw_iron', 8)` | More dust from each ore. Order: crush, mix, wash, grow. A full sludge tank stops the washer. A Purifier turns the sludge back into water. |

## 7. The Aether Forge (`aether_forge`, part a)

*Steel, rituals and the first boss.* Icon `aetherworks:aether_forge`, group "Aetherworks: First Steps"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `fg_casing` | Bricks for a Big Oven | `item('forge_casing', 8)` | `nd_infuser` | `gift('minecraft:brick', 8)` | All in all 32 are needed, up to 4 of them as Forge Ports. The task asks for 8 so that placing them early does no harm. Invar, bronze plates, bricks, deepslate bricks. |
| `fg_forge` | Some Assembly Required | `item('aether_forge'), item('forge_vent')` | `fg_casing` | `xp(20)` | 3 by 3, 4 high; picture in the guide. Controller in the middle of the front, layer 2; vent on top. Sneak and use it to see what is wrong. Keep a full battery beside it. |
| `fg_steel` | Forged **(big)** | `item('steel_ingot', 2)` | `fg_forge` | `gift('minecraft:coal', 16)` | 2 iron and 2 coal make 2 steel. Slow, much aether. |
| `fg_tools` | Better Than Iron *(side)* | `either(item('steel_pickaxe'), item('steel_sword'), item('steel_axe'), item('steel_chestplate'))` | `fg_steel` | `gift('minecraft:bread', 8)` | Between iron and diamond; plates and rods. Cannot mine obsidian. |
| `fg_voidsteel` | Darker Metal | `item('voidsteel_ingot', 2)` | `fg_steel` | `gift('minecraft:amethyst_shard', 4)` | 2 steel, 1 aetherium, 1 umbra shard, 500 mB Liquid Aether, which goes in through a port or the controller. |
| `fg_armour` | Dressed for the Void *(side)* | `adv('voidsteel_armour')` | `fg_voidsteel` | `xp(50)` | Set bonus against corruption (percent from code). Two pieces help in the rust storms of the Tarnish. |
| `fg_staff` | Point and Click *(side)* | `item('aether_staff')` | `fg_steel` | `xp(20)` | Damage, cost, capacity from code; charge it in an Aether Battery. Keep it: it becomes the Ascendant Staff. |
| `fg_altar` | Set the Stage | `item('ritual_altar'), item('ritual_pedestal', 2)` | `fg_voidsteel` | `gift('minecraft:amethyst_shard', 4)` | Eight pedestals in the end, within 4 blocks. Nodes within 16 blocks pay. Start with the wrench and touch nothing. Pearl Weaving (obsidian, umbra and gale shard, 2 amethyst; MAKES 4 ender pearls for 200 aether) is a cheap first ritual to practise with. |
| `fg_shards` | All Six | `adv('all_shards')` | `fg_altar` | `xp(30)` | Where each essence is common. A tap only gives the strongest essence of its node; umbra also from the Infuser. The chapter Essences has more. |
| `fg_boss` | Hollow Victory **(big)** | `either(adv('hollow_engineer'), item('hollow_core'))` | `fg_shards` | `xp(100)` | Ritual: aether core, six shards, 2 voidsteel, 700 aether. Three phases. Only one Hollow Core drops; keep the first for the rift. Can be summoned again. |
| `fg_catalyst` | Better Than Nature *(side)* | `item('node_catalyst')` | `fg_boss` | `xp(30)` | Needs a Hollow Core of its own, so beat the boss again or wait. Troubled to stable to bright. |

## 8. Acids and Gases (`chemistry`, part b)

*Get more out of every ore.* Icon `aetherworks:chemical_reactor`, group "Aetherworks: Industry"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `ch_rubber` | Seal It | `item('rubber_gasket', 2)` | `fg_steel` | `gift('minecraft:slime_ball', 4)` | Sulphur from the Nether or under deserts, slime (also from clay in the Infuser). Rubber in the Alloy Kiln. |
| `ch_reactor` | Mixed Results | `item('chemical_reactor')` | `ch_rubber` | `xp(20)` | Lowest slot chooses the reaction and is not used up. One job for each machine. |
| `ch_electrolyser` | Splitting Water | `item('electrolyser')` | `ch_reactor` | `gift('minecraft:copper_ingot', 4)` | Iron rod as electrode: hydrogen and oxygen. A tank that is full stops it; spare gas goes into a Fluid Drain. Tideglass crystal from under water or from the Infuser. |
| `ch_separator` | Out of Thin Air | `item('air_separator')` | `ch_reactor` | `gift('minecraft:redstone', 4)` | Nitrogen and oxygen from nothing but aether. Zephyrite from high mountains or the Infuser; aluminium. |
| `ch_acid` | Acid Test **(big)** | `item('sulfuric_acid_bucket')` | `ch_electrolyser` | `xp(20)` | Sulphur, water, oxygen. Spilling it corrupts the land. |
| `ch_vat` | Nothing Wasted | `item('leaching_vat'), item('chromium_nugget')` | `ch_acid`, `nd_slurry` | `gift('minecraft:raw_iron', 8)` | Crushed ore and acid, no sludge, and other metals: chromium from iron, cobalt and platinum from nickel ... Needs a Crystalliser for the slurry. |
| `ch_stainless` | Spotless | `item('stainless_steel_ingot')` | `ch_vat` | `gift('minecraft:coal', 16)` | 6 steel, 1 chromium, 1 nickel make 8. Needed for all oil machines. |
| `ch_salt` | Salt Water | `item('magnesium_nugget'), item('caustic_soda_dust')` | `ch_electrolyser` | `xp(20)` | Rock salt with water and a copper plate: chlorine, caustic soda, magnesium. Chlorine is poisonous if it gets out. |
| `ch_titanium` | Light and Strong | `item('titanium_ingot')` | `ch_salt`, `ch_stainless` | `xp(30)` | Dust from chlorine and hydrogen or from acid; 3 dust and 1 magnesium nugget in the kiln. Under oceans, only in new land. |
| `ch_tungsten` | Heavy and Stubborn | `item('tungsten_ingot', 2)` | `ch_titanium` | `xp(20)` | Under mountains. Added: the dust needs a vat (or slurry machines) and a Crystalliser. Dust and hydrogen in the reactor. |

## 9. Black Gold (`oil`, part b)

*Oil, plastic and circuits.* Icon `aetherworks:pumpjack`, group "Aetherworks: Industry"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `oil_motor` | Get Moving | `item('aether_motor')` | `ch_tungsten` | `gift('minecraft:copper_ingot', 6)` | Starbrass gear, steel rod, rubber, iron plates, copper wire. Later one strong magnet makes four. |
| `oil_centrifuge` | Round and Round *(side)* | `item('centrifuge')` | `oil_motor` | `xp(10)` | Salt from plain water, lithium and magnesium from brine, oil from tar sand. |
| `oil_sounder` | Deep Listening | `item('ley_sounder')` | `oil_motor`, `ch_separator` | `xp(20)` | Resonant silicon and leygold. Hold right-click for a map; charge in a battery. Tar sand marks fields only in new land. |
| `oil_drill` | Sharp End Down | `item('drill_head')` | `oil_sounder` | `gift('minecraft:iron_ingot', 8)` | Manganese from zinc in the Leaching Vat, titanium rod, tungsten, stainless plates. |
| `oil_pumpjack` | The Pumpjack | `item('pumpjack'), item('plant_casing', 4), item('plant_port'), item('well_pipe', 4)` | `oil_drill` | `xp(30)` | Layers in the guide. Drills first: one Well Pipe per so many metres. Must stand in a chunk of the field. |
| `oil_crude` | Black Gold **(big)** | `item('crude_oil_bucket')` | `oil_pumpjack` | `xp(40)` | Added: buckets do not work on the pumpjack, pipe the oil into a Portable Tank. Also gives gas and brine: a full brine or oil tank stops it. Pressure falls in time (setting). |
| `oil_refinery` | Boiling Point | `adv('refinery')` | `oil_crude` | `xp(30)` | At least three trays; one craft makes two. Added: lubricant needs five Fraction Trays, diesel four. Stops when any product has no room. Ember coil needs nichrome wire. |
| `oil_engine` | Internal Combustion *(side)* | `item('fuel_engine')` | `oil_refinery` | `gift('minecraft:cooked_beef', 8)` | Burns naphtha, diesel and more; list in the guide. Far more than a burner. Best use for spare products. Corrected: a bucket of diesel gives the most aether, phlogiston (pyrelith and hydrogen) the most each tick; it is needed for blackfire later. |
| `oil_plastic` | Noble Plastic **(big)** | `item('catalyst_bed'), item('polyethylene_sheet')` | `oil_refinery` | `xp(30)` | Catalyst Bed in the lowest slot turns naphtha or gas into ethylene; ethylene, oxygen and an aluminium nugget give polyethylene. |
| `oil_circuits` | Etched | `item('etched_circuit')` | `oil_plastic` | `gift('minecraft:quartz', 4)` | Circuit board (polyethylene, copper plate, chlorine), silicon plates from quartz, copper wire. |
| `oil_resonant` | In Tune | `item('resonant_circuit')` | `oil_circuits` | `xp(20)` | Gloam resin (ethylene and sludge), dawnglass (fluorite and lumen shard), resonant silicon. Needed for batteries, the node chamber and the reactor. |

## 10. Big Machines (`big_machines`, part b)

*Ore plants, giant tanks and giant batteries.* Icon `aetherworks:ore_plant`, group "Aetherworks: Industry". All quests are optional

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `bm_plant` | Bulk Order | `item('ore_plant'), item('ore_drum')` | `oil_circuits` | `xp(30)` | Whole stacks at once for half the aether. The middle lane needs an Ore Drum. Checked: it does not run without lubricant, so the refinery needs five Fraction Trays. Slurry Drum behind an Ore Drum, Leaching Rack behind both, for more dust. |
| `bm_tank` | Think Big | `item('vault_casing', 8), item('tank_controller')` | `oil_circuits` | `xp(30)` | A hollow box of any size (limits from code). Valves for pipes. Broken walls lose nothing. |
| `bm_cells` | Cell by Cell | `item('charge_cell')` | `oil_resonant` | `xp(20)` | Membrane, storage cells, hushsteel, aether salt. Values from code. |
| `bm_battery` | Fully Charged **(big)** | `adv('giant_battery')` | `bm_cells` | `xp(50)` | Dense Charge Cell and Battery Controller. Same box as the tank, with terminals. |

## 11. The Archive (`archive`, part b)

*All your things in one place.* Icon `aetherworks:archive_heart`, group "Aetherworks: The Network"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `ar_solder` | Hold It Together | `item('solder_ingot')` | `oil_circuits` | `gift('raw_tin', 8)` | Bismuth from lead, indium from zinc, in the Leaching Vat. |
| `ar_plastics` | Better Plastics | `item('polyvinyl_sheet'), item('epoxy_bucket')` | `ar_solder` | `xp(20)` | Both from ethylene and chlorine. Epoxy also needs caustic soda. |
| `ar_logic` | Now Think | `item('logic_core')` | `ar_plastics` | `xp(30)` | Sealed board, etched circuits, gallium nitride, tantalum, platinum wire. Which ore gives which. |
| `ar_heart` | Total Recall **(big)** | `item('archive_heart')` | `ar_logic` | `xp(50)` | Exactly one for each archive. Bring aether; it pays for all devices. With two both stop. |
| `ar_shelf` | Room for Everything | `item('archive_shelf'), item('memory_crystal_4k')` | `ar_heart` | `xp(20)` | Crystals hold the things and keep them when moved. |
| `ar_desk` | At Your Service | `item('archive_desk')` | `ar_shelf` | `xp(30)` | Display panel (duralumin, indium). Search with @, # and $. Clicks as in the guide. |
| `ar_doors` | In and Out *(side)* | `item('archive_intake'), item('archive_dispatcher')` | `ar_desk` | `gift('minecraft:redstone', 8)` | Intake brings in, Dispatcher sends out; amounts only when it touches the block itself. An Archive Annex shows a chest, tank or giant tank as part of the storage. |
| `ar_fluids` | Liquid Memory *(side)* | `item('fluid_crystal_64')` | `ar_shelf` | `xp(10)` | Fluids in the same shelf. |

## 12. The Tarnish (`tarnish`, part b)

*The place where corruption comes from.* Icon `aetherworks:rift_anchor`, group "Aetherworks: The Network"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `ta_anchor` | An Anchor for a Rift | `item('rift_anchor')` | `fg_boss` | `gift('minecraft:amethyst_shard', 4)` | Hollow Core, eye of ender, 4 voidsteel. Later ones from murkite. |
| `ta_rift` | Other Side **(big)** | `adv('other_side')` | `ta_anchor` | `xp(60)` | Ritual near a Tainted node (16 blocks), 500 aether, 3 by 3 flat ground beside the ring. Take food, armour, a diamond or voidsteel pickaxe. A Homeward Bell takes you home; every ruin chest holds one. |
| `ta_murkite` | No Furnace Will Do | `item('murkite_ingot', 2)` | `ta_rift`, `nd_slurry` | `gift('minecraft:coal', 16)` | Almost everywhere. Corrected: crushing gives crushed ore, not dust. It goes through Slurry Mixer, Washer and Crystalliser (or Leaching Vat with Aqua Aetheris), then the Alloy Kiln melts the dust. |
| `ta_ores` | Three Dark Treasures | `item('raw_dusksilver'), item('vexalite_crystal'), item('hollowite_crystal')` | `ta_murkite` | `xp(40)` | Heights below 100 and 40; hollowite lies deepest. Vexalite can later be grown from amethyst. |
| `ta_mote` | Eight Embers | `item('aether_salt_dust'), item('ember_mote')` | `ta_murkite` | `xp(20)` | Aether salt from rock salt; 8 shards make a mote. Ember is common in the Nether; Infuser. |
| `ta_miasma` | Foul Air | `item('miasma_bucket')` | `ta_murkite`, `ch_reactor` | `xp(20)` | Soul sand, water and 1000 mB of Aether Sludge from a Slurry Washer give 250 mB, so a canister takes four runs. Corrupts the land if it gets out. |
| `ta_murksteel` | Metal of the Mire **(big)** | `item('murksteel_ingot')` | `ta_mote`, `ta_miasma` | `xp(40)` | 2 murkite, 2 steel, ember mote, 500 mB miasma make 2 (corrected, not 4). |
| `ta_armour` | Dark Suit *(side)* | `either(item('murksteel_helmet'), item('murksteel_chestplate'), item('murksteel_leggings'), item('murksteel_boots'))` | `ta_murksteel` | `xp(30)` | Full set: corruption below a limit does no harm, and you see in the dark of the Tarnish. Boots help in the sludge. |
| `ta_compass` | Which Way Down | `item('rift_compass')` | `ta_ores`, `ta_murksteel` | `gift('minecraft:arrow', 16)` | Points to the nearest Last Well. |
| `ta_offering` | Something for the Well | `item('well_offering')` | `ta_compass` | `gift('minecraft:cooked_beef', 8)` | 2 hollowite, a block of murkite, 4 umbra shards. |
| `ta_wellmaw` | Well Fed **(big)** | `adv('wellmaw')` | `ta_offering` | `xp(100)` | Three phases; anchors, bite, pillars. Everyone who fought gets a share. Drops wellbone, needed for the last boss. |

## 13. Node Engineering (`node_chamber`, part b)

*Make the nodes you want.* Icon `aetherworks:node_chamber`, group "Aetherworks: The Network"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `nc_brass` | Hallowed Brass | `item('hallowbrass_plate', 2)` | `ta_ores`, `ta_mote`, `oil_resonant` | `xp(20)` | Lumen mote and 4 starbrass in the kiln. Lumen is common in plains, deserts and snow. |
| `nc_rare` | Rare Earth | `item('neodymium_nugget')` | `nc_brass` | `xp(20)` | Monazite, hydrochloric acid (salt and sulphuric acid). Thorium comes along: keep it for the reactor. |
| `nc_focus` | A Clear View | `item('focus_lens'), item('chamber_focus', 2)` | `nc_rare` | `xp(30)` | Nodeglass from radiance, argon, dawnglass, hollowite. Two Chamber Focuses, which use a lens each; graphite rods. A third lens for the controller. |
| `nc_chamber` | The Chamber **(big)** | `item('node_chamber'), item('chamber_casing', 4), item('chamber_window', 8)` | `nc_focus`, `ta_murksteel` | `xp(60)` | 5 by 5 by 5; numbers from the guide. The controller goes in the middle of the front, layer 2. |
| `nc_merge` | Safe Hands | `item('stillwater_bucket'), adv('safe_hands')` | `nc_chamber` | `xp(50)` | Merging two nodes: 60 percent of the smaller is added. Risk, troubled nodes first mended. If it goes wrong just try again; a node is never lost. |

## 14. Autocrafting (`crafting`, part b)

*Let the archive do the work.* Icon `aetherworks:crafting_archive_desk`, group "Aetherworks: The Network"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `au_memory` | It Remembers | `item('mnemosite_crystal')` | `ar_desk`, `ta_ores`, `ta_mote` | `xp(20)` | 4 vexalite, 2 resonant silicon, an umbra mote. Keep some for the bigger crystals. They also make 32k crystals out of empty, unused 4k ones, and so on; data matrices come after that. |
| `au_blueprint` | Written Down | `item('aetherweave_fiber'), item('blueprint')` | `au_memory` | `gift('minecraft:paper', 8)` | Aetherweave from polyethylene and a terra mote. One craft makes 8 blueprints. |
| `au_desk` | Everything Within Reach | `item('crafting_archive_desk')` | `au_blueprint` | `xp(20)` | Crafting grid that refills, and the blue sheet that writes blueprints. Dusksilver wire. |
| `au_assembler` | Busy Hands | `item('archive_assembler')` | `au_desk` | `xp(20)` | Works from crafting blueprints. Speed upgrades halve the time. |
| `au_order` | Delegation **(big)** | `adv('delegation')` | `au_assembler` | `xp(60)` | Middle-click a marked thing at the desk, read the plan, start. Keep things in stock. |
| `au_foreman` | The Foreman *(side)* | `item('archive_foreman')` | `au_assembler` | `xp(20)` | Runs machines that touch it or are joined by conduits. One set of things at a time. |
| `au_core` | Two Jobs at Once *(side)* | `item('planning_core')` | `au_order` | `xp(20)` | Each allows one more job. Hallowbrass and platinum plates. |
| `au_pocket` | Deep Pockets *(side)* | `item('pocket_archive')` | `au_desk` | `xp(20)` | Chimesilver wire (dusksilver, bismuth, gale mote), cobalt, tantalum. Broadcast Upgrade for any distance. |

## 15. Beyond the Dragon (`far_ores`, part c)

*Ores of the End and what they become.* Icon `aetherworks:iridium_ingot`, group "Aetherworks: Ascendance"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `fe_ores` | Beyond the Dragon **(big)** | `item('raw_iridium'), item('raw_empyrium'), item('nullite_crystal')` | `ta_wellmaw` | `xp(50)` | Outer islands, only new land, heights 10 to 60, empyrium in the highlands. Diamond pickaxe or better. |
| `fe_sinter` | Too Hot for a Furnace | `item('iridium_ingot'), item('empyrium_ingot')` | `fe_ores` | `xp(20)` | Crushed ore must go through the slurry machines or acid; only the dust goes into the Alloy Kiln (corrected: crushing alone is not enough). Alkahest gives more empyrium later. |
| `fe_osmium` | What Iridium Hides | `item('nitric_acid_bucket'), item('osmium_nugget')` | `fe_sinter`, `ch_tungsten`, `ch_separator` | `xp(20)` | Nitric acid from nitrogen, water and a platinum nugget. The vat leaves osmium. |
| `fe_dawnsteel` | It Holds the Heat | `item('dawnsteel_ingot')` | `fe_osmium`, `nc_brass` | `xp(30)` | Stainless steel, hallowbrass, zirconium from titanium ore, Liquid Aether: 6 at once. |
| `fe_superalloy` | Hard Enough | `item('superalloy_ingot')` | `fe_osmium`, `nc_rare` | `xp(30)` | 6 nichrome, niobium from tungsten ore, thorium from monazite. |
| `fe_blackfire` | Fire That Eats Light | `item('blackfire_bucket')` | `fe_ores`, `ch_electrolyser` | `xp(30)` | The first from nullite, miasma and phlogiston; later from spent aetherium. Corrupts the land. |
| `fe_eclipsite` | Total Eclipse | `item('eclipsite_crystal', 2)` | `fe_blackfire` | `xp(30)` | Nullite, dawnglass, 250 mB blackfire. |
| `fe_cold` | Winterbreath | `item('stillwater_bucket'), item('winterbreath_bucket')` | `fe_ores`, `ch_separator` | `xp(30)` | Helium from end stone, stillwater from a tide mote and tideglass. Also the better coolant of the reactor. |
| `fe_mirror` | Mirror, Mirror | `item('mirrorsteel_ingot')` | `fe_osmium` | `xp(30)` | 3 chimesilver (dusksilver, bismuth, gale mote) and 1 osmium. |
| `fe_coil` | Without Loss **(big)** | `item('superconducting_coil')` | `fe_cold`, `fe_mirror`, `oil_plastic` | `xp(40)` | Niobium-tin wire, polyimide, mirrorsteel plate, winterbreath: 2 at once. |

## 16. The Aether Reactor (`reactor`, part c)

*More aether than anything else, if you keep it cool.* Icon `aetherworks:aether_reactor`, group "Aetherworks: Ascendance"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `re_walls` | Strong Walls | `item('reactor_casing', 4), item('reactor_window', 8)` | `fe_dawnsteel`, `fe_superalloy`, `fe_eclipsite` | `xp(30)` | 7 by 7 by 7, build it slowly. 117 casings (up to 8 may be ports) and 99 windows (may be casings), counted from the pattern. |
| `re_coils` | The Pillar | `item('reactor_coil', 2), item('reactor_vent')` | `re_walls`, `fe_coil` | `xp(30)` | Four coils, two above and two below the core (checked in the pattern), one vent on top. |
| `re_rods` | Control | `item('control_rod', 2)` | `re_walls` | `xp(30)` | Boron from calcite, eclipsite, iridium, dawnsteel rods, zirconium plates. Three are needed: core 1, controller 2; a craft gives 2. |
| `re_core` | The Core | `item('reactor_core')` | `re_coils`, `re_rods` | `xp(40)` | Resonant circuit, mirrorsteel plates, a control rod. Sits in the middle. |
| `re_controller` | In Charge **(big)** | `item('aether_reactor')` | `re_core`, `ar_logic` | `xp(40)` | Two logic cores and a display panel. Middle of the front, layer 3. Sneak and use it with empty hands or a wrench to see what is missing (corrected: its window does not say). |
| `re_fuel` | Heavy Fuel | `item('heavy_aetherium_ingot'), item('fuel_cell')` | `re_controller` | `xp(40)` | Deuterium from water with a platinum plate, thorium; silicon carbide. Up to nine cells. |
| `re_quench` | Just in Case *(side)* | `item('quench_charge')` | `re_fuel` | `xp(20)` | Takes away heat at once but all cells become spent. Keep one nearby. |
| `re_start` | Controlled Burn **(big)** | `adv('controlled_burn')` | `re_fuel` | `xp(100)` | 100 percent for 30 seconds. Fill the coolant, leave the automatic shutdown on, raise the rods slowly. Water alone is enough for 77 percent with nine cells, and for 100 percent with few cells (checked). |
| `re_plasma` | Bottled Star | `item('aether_plasma_bucket')` | `re_start` | `xp(30)` | Only at 50 percent or more. Take it from a port with a pipe (corrected: a bucket does not work on the reactor itself). |
| `re_ascendium` | Ascendant **(big)** | `item('ascendium_ingot', 4)` | `re_plasma` | `xp(50)` | 2 voidsteel, empyrium, iridium, 1000 mB plasma make 4. |

## 17. The Unfinished (`unfinished`, part c)

*The last and hardest fight.* Icon `aetherworks:crucible_key`, group "Aetherworks: Ascendance"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `uf_motes` | The Fifth Element | `item('quintessence_mote')` | `re_ascendium` | `xp(40)` | Ritual with a mote of every essence around a nullite crystal, 700 aether. |
| `uf_key` | The Key | `item('crucible_key')` | `uf_motes` | `xp(30)` | Hollow Core (summon the Engineer again), wellbone, blackfire, mirrorsteel plates, quintessence. |
| `uf_offerings` | Eight Offerings | `item('ascendium_plate', 4), item('eclipsite_crystal', 2), item('murksteel_plate', 2)` | `uf_key` | `gift('minecraft:cooked_beef', 16)` | The altar must stand within 48 blocks of a reactor that has run at 100 percent for 30 seconds and holds 2,000,000 aether. |
| `uf_crucible` | Into the Crucible | `dim('crucible')` | `uf_offerings` | `xp(40)` | Say yes in time. Nothing can be built there. What happens when you die depends on a setting: say how to look it up in the guide. |
| `uf_boss` | Finished **(big)** | `adv('unfinished')` | `uf_crucible` | `xp(100)` | Four phases, shards in the hand, valves. Share: 6 unfinished plates and a godspark, in a chest of your own. |

## 18. Ascendant Gear (`ascendant`, part c)

*The last gear you will need.* Icon `aetherworks:ascendant_core`, group "Aetherworks: Ascendance"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `as_horalite` | Stopped Clocks | `item('coronium_bucket'), item('horalite_crystal')` | `re_plasma` | `xp(40)` | Coronium from plasma and helium; a clock in it stops. |
| `as_core` | Ascendant Core **(big)** | `item('stillgold_wire'), item('ascendant_core')` | `as_horalite`, `re_ascendium` | `xp(50)` | Stillgold wire, tungsten carbide plates, heavy aetherium, horalite, ascendium plates. |
| `as_weave` | Woven Stars | `item('aetherweave_fiber'), item('starweave_fiber', 2), item('soarstone_crystal', 2)` | `re_ascendium` | `xp(40)` | Aetherweave, polyimide, empyrium; zephyrite, nullite, gale mote, radiance. |
| `as_armour` | Four Pieces | `item('ascendant_crown'), item('ascendant_plate'), item('ascendant_greaves'), item('ascendant_boots')` | `as_core`, `as_weave`, `uf_boss` | `xp(100)` | One unfinished plate each; the chestplate also needs a Flight Core. Charge them in an Aether Battery. |
| `as_flight` | Off the Ground **(big)** | `adv('off_the_ground')` | `as_armour` | `xp(100)` | All four charged: fly as in creative mode. Cost, time and slow landing from the guide. |
| `as_tool` | One for All *(side)* | `item('ascendant_tool')` | `as_core`, `uf_boss` | `xp(40)` | Pickaxe, axe and shovel; 3 by 3 or single. |
| `as_staff` | A Brighter Staff *(side)* | `item('ascendant_staff')` | `as_core`, `uf_boss` | `xp(40)` | Made from your Aether Staff and keeps its aether. |
| `as_ring` | Come to Me *(side)* | `item('aether_ring')` | `re_ascendium` | `xp(30)` | Magnet ring; strong magnets from neodymium. |
| `as_chronal` | Borrowed Time *(side)* | `item('chronal_upgrade')` | `as_horalite` | `xp(30)` | Percent from code. One in each machine, beside a speed upgrade. |

## 19. The Everwell (`everwell`, part c)

*Aether for ever.* Icon `aetherworks:everwell`, group "Aetherworks: Ascendance"

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `ew_axiomite` | Self-Evident | `item('axiomite_crystal')` | `uf_boss`, `as_horalite` | `xp(60)` | Another quintessence mote, the godspark, 4 nullite, 1000 mB coronium. One godspark in every share. |
| `ew_node` | A Very Great Node | `check('I have a bright node with a capacity of 12,000')` | `nc_merge`, `uf_boss` | `xp(60)` | Only from the chamber: merge, grow, reshape to bright. Leave it in the jar. |
| `ew_offerings` | All Set | `item('ascendant_core', 2), item('coronium_bucket', 2), item('superconducting_coil'), item('stillgold_wire'), item('horalite_crystal')` | `ew_axiomite`, `ew_node`, `as_core` | `xp(60)` | With the node jar they fill eight pedestals. Reactor within 48 blocks as for the Crucible. |
| `ew_everwell` | Nothing Left to Prove **(big)** | `adv('nothing_left_to_prove')` | `ew_offerings` | `xp(100)` | Power on six sides, Liquid Aether, how to move it. A friendly end. |
| `ew_everfull` | Always Full *(side)* | `check('I have a piece that is always full')` | `ew_everwell` | `xp(50)` | Another axiomite with a piece of ascendant gear: never needs charging again. |

## 20. Essences (`essences`, part c)

*What the small shards are good for.* Icon `aetherworks:lumen_shard`, group "Aetherworks: Good to Know". All quests are optional

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `es_shard` | Essentially Yours | `adv('shard')` | `nd_tap` | `xp(10)` | A tap makes a shard now and then, always of the strongest essence of the node. Where each is common. A shard in the lowest slot of the tab of a machine makes it better for a while; each machine takes two of the six. |
| `es_crystals` | Growing Crystals | `either(item('pyrelith_crystal', 2), item('tideglass_crystal', 2), item('zephyrite_crystal', 2))` | `es_shard`, `nd_infuser` | `gift('minecraft:amethyst_shard', 4)` | 4 amethyst and a shard give 2 crystals, so there is no need to travel. |
| `es_motes` | Six in Hand **(big)** | `adv('six_motes')` | `es_crystals` | `xp(50)` | 8 shards and an aether salt each. What each mote is for. |
| `es_calm` | Calm Down | `check('I have stabilised a node')` | `es_shard`, `fg_altar` | `xp(20)` | Ritual Node Stabilising for a troubled node: 300 aether and offerings. |

## 21. Corruption (`corruption`, part c)

*Keep your land clean.* Icon `aetherworks:corruption_gauge`, group "Aetherworks: Good to Know". All quests are optional

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `co_gauge` | Something in the Air | `item('corruption_gauge')` | `fs_conduits` | `gift('minecraft:bone_meal', 4)` | What causes it, the four stages with numbers. Say that a setting can switch corruption off. A Fluid Drain destroys sludge only with a redstone signal, and that corrupts the land: use a Purifier. |
| `co_salt` | A Pinch of Salt | `item('cleansing_salt', 4)` | `co_gauge` | `gift('minecraft:bone_meal', 4)` | Silver dust, bone meal, amethyst. How much one takes away. |
| `co_mutants` | Side Effects | `adv('mutant')` | `co_gauge` | `xp(30)` | Thralls and Shardlings appear from a certain level on, if the settings allow it; the Hollow Engineer calls thralls too. |
| `co_ward` | Good Filters | `item('ward_upgrade')` | `co_salt`, `fg_voidsteel` | `xp(20)` | 40 percent less from one, 64 from two. Needs hushsteel (steel, tungsten, umbra shard). |
| `co_ritual` | Spring Cleaning | `check('I have cleansed the land')` | `co_salt`, `fg_altar` | `xp(20)` | Ritual Land Cleansing, 350 aether, offerings. |
| `co_panacea` | The Cure | `item('panacea_bucket')` | `co_ritual`, `uf_motes` | `xp(50)` | Quintessence, aether salt, stillwater. Use the bucket on the ground. |

## 22. Pipes and Belts (`logistics`, part c)

*Let things move by themselves.* Icon `aetherworks:item_pipe`, group "Aetherworks: Good to Know". All quests are optional

| Key | Title | Task | After | Reward | Content |
|---|---|---|---|---|---|
| `lo_items` | Moving Things | `item('item_pipe', 8)` | `fs_conduits` | `gift('minecraft:iron_nugget', 8)` | Set the side that touches a chest or machine to extract, with the wrench. Different kinds share a block. |
| `lo_filter` | Only What You Want | `item('pipe_filter')` | `lo_items` | `gift('minecraft:paper', 4)` | Nine samples, or block them. Priority 0 to 9. Sixteen colours make separate routes. |
| `lo_fluids` | Moving Liquids | `item('fluid_pipe', 8), item('portable_tank'), item('pump')` | `lo_items` | `gift('minecraft:glass', 4)` | Pump on top of a pool; tank keeps its contents; Liquid Aether Conduit never mixes. |
| `lo_redstone` | Signals | `item('redstone_conduit', 8), item('conduit_facade', 8)` | `lo_items` | `gift('minecraft:redstone', 4)` | Sixteen signals in one line. Facades hide everything. |
| `lo_faster` | More at Once | `either(item('improved_item_pipe', 8), item('improved_aether_conduit', 8), item('improved_fluid_pipe', 8), item('improved_liquid_aether_conduit', 8))` | `lo_items`, `nd_aetherium` | `xp(20)` | One aetherium plate improves eight; voidsteel plates make them advanced. A line is only as fast as its slowest piece. |
| `lo_belt` | Moving Along | `item('conveyor_belt', 8), item('belt_loader')` | `lo_items` | `gift('minecraft:leather')` | No aether. Laid the way you look; slopes; loader takes things out of chests. |
| `lo_sorter` | A Place for Everything | `item('belt_sorter')` | `lo_belt`, `oil_sounder` | `xp(20)` | Six samples for each way out; ticked ways get the rest. Needs resonant silicon and starbrass. Also splitter and fast belt. |
