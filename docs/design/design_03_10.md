# Aetherworks 0.3 "The Network" and 1.0 "Ascendance": build specification

Read against the 0.1 source. Nothing here has been compiled or run. Numbers marked (T) are starting values to tune in the balance pass; all other rules are requirements.
"/t" is aether energy per tick. "Node aether" is the unit stored in nodes (1 = 60 energy at a tap). Package root is `com.aetherworks`; ids are `aetherworks:` unless another namespace is given.

**Materials, machine recipes and shared parts are in `design_materials.md`; the structure framework is in `design_02.md` section 6; who owns which file is in `design_order.md`.** Recipes here use the notation of `design_materials.md` section 5. Crafting patterns are free as long as the ingredients and amounts stay.

## 0. Rules shared by both versions

### 0.1 What 0.2 provides
`structure/` (FixedPattern, StructureIndex, PlantControllerBlock, PlantBlockEntity, PortBlockEntity, PortMode, StructureHelp, EssenceCharge), `SharedBlock`, `machine/Upgrades`, `datagen/Job` and `Steps`, `JeiFeature`, `ProgressRule`, `Hazards.add`, the Catalyst Bed and the circuits. The chamber and the reactor extend `PlantBlockEntity` and `FixedPattern`. They do not touch `multiblock/`, which stays the Aether Forge's own.

### 0.2 Hooks
- Every feature package has `XContent.register(IEventBus)`, `datagen/XData implements FeatureData`, a guide chapter class, a `JeiFeature` if needed, a `ProgressRule` if it makes items outside recipes, `client/x/XClient`, `gametest/XTests`, `tools/textures/x.py`. The groundwork step adds the one-line hooks for all of them against empty classes, so feature builders never touch shared files. `FeatureData` cannot write damage type tags; a feature that needs them adds its own provider, as `TarnishData` does.
- `DataGen` gains registry hooks in `FeatureData`: `BIOME`, `NOISE_SETTINGS`, `DENSITY_FUNCTION`, `DIMENSION_TYPE`, `LEVEL_STEM`, `CONFIGURED_CARVER`, `STRUCTURE`, `STRUCTURE_SET`, `TEMPLATE_POOL`, `PROCESSOR_LIST`, plus biome tags and chest loot. `DataPackRegistriesHooks.getDataPackRegistriesWithDimensions()` lets the provider emit level stems.

### 0.3 Changes to existing code (groundwork, done first; all old tests must still pass)
1. `PipeNetworks`: make `Endpoint.colour()` and `Object owner(Place)` public (owner already removes duplicates for double chests and ports). No behaviour change.
2. `NodeContents`: rename `MAX_CAPACITY` to `CATALYST_MAX` (3200, used by `improved()`) and add `ABSOLUTE_MAX` = 12,800. The codec has no upper limit today, so old saves load. `improved()` already never shrinks a larger node.
3. `RitualRecipe.Effect`: append `OPEN_RIFT` (1.0 appends `ASCEND` and `EVERWELL`). Append at the end, because the stream codec sends ordinals. Extract the effect code from `AltarBlockEntity` into `ritual/RitualEffects` (interface `obstacle`, `perform`), registered per effect by the feature that owns it. `tickRitual` rechecks the obstacle for every effect that asks for it, not only for SUMMON, and refunds when it fails.
4. `MobScaling` becomes public and gains `applyBoss(mob, baseHealth, healthKnob, damageKnob, players)`: wanted = base x knob x (1 + 0.4 x (players - 1), at most x3). Max health = min(1024, wanted). The rest becomes a saved `damageTaken` factor of 1024 / wanted applied in the boss's `hurt`. This gets past Minecraft's 1024 limit. The Hollow Engineer keeps its own scaling and its 3.4 limit in `Knob.max()`.
5. `Knob.BOSS_HEALTH` and `BOSS_DAMAGE` descriptions change from "Hollow Engineer" to "bosses".
6. `MachineBlockEntity.canAccept(MachineRecipe)`: whether one full set of inputs fits now. Used by the Foreman.
7. `GearSet.MURKSTEEL` (section 1).

### 0.4 Rules for every block here
- The server decides everything. Packets carry intent (key id, amount, button) and are checked for: menu open, distance or wireless range, amount limits.
- Never load a chunk. Use `PipeNetworks.isReady(Place)`.
- Transfers: simulate, extract, insert, and put the remainder back in the same call. If it cannot be put back, it goes to a saved buffer. Never drop or destroy it silently.
- Values above `int` are `long` on the server and in packets.
- No block entity does per-tick work proportional to its contents.

---

# Version 0.3

## 1. Materials, tools and order of progress

Materials: `design_materials.md` section 2.2 (35, 85 in total). Only murkite, dusksilver, vexalite and hollowite come from the Tarnish. Their ores replace the block tag `aetherworks:tarnish_ore_replaceables` (tarnstone, deep tarnstone, stone, deepslate), so the same veins also work in Farwritten ages that use these biomes. This file's Tarnish builder fills the tag and adds the four placed features to the biomes.

**Murksteel gear** (`GearSet.MURKSTEEL`, the nine usual shapes and recipes): durability 2400, speed 9.5, damage 4, enchantment 15, mines what netherite mines; armour 4/9/7/4, toughness 3.5, knockback 0.1, durability factor 40. The full set removes corruption damage below 900 and gives night vision in the Tarnish.

Plain items: `wellbone` (Wellmaw).

### 1.1 Crafting of 0.3

| Result | From |
|---|---|
| 1 aw:archive_heart | 4 stainless_steel.plate, 2 electrum.wire, 1 tantalum.ingot, 1 aw:aether_core, 1 aw:logic_core |
| 1 aw:archive_shelf | 4 steel.plate, 2 polyvinyl.sheet, 1 mc:chest, 1 aw:etched_circuit, 1 solder.wire |
| 1 aw:memory_crystal_4k | 2 resonant_silicon.crystal, 1 aw:etched_circuit, 2 solder.wire, 4 steel.plate |
| 1 aw:memory_crystal_32k | 3 aw:memory_crystal_4k, 1 mnemosite.crystal, 1 cobalt.ingot |
| 1 aw:memory_crystal_262k | 3 aw:memory_crystal_32k, 1 aw:data_matrix, 2 murksteel.plate |
| 1 aw:memory_crystal_2m | 3 aw:memory_crystal_262k, 2 aw:data_matrix, 2 murksteel.plate, 1 aw:wellbone |
| 1 aw:fluid_crystal_64 | 2 tideglass.crystal, 1 aw:etched_circuit, 2 solder.wire, 4 steel.plate |
| 1 aw:fluid_crystal_512 | 3 aw:fluid_crystal_64, 1 mnemosite.crystal, 1 cobalt.ingot |
| 1 aw:fluid_crystal_4k | 3 aw:fluid_crystal_512, 1 aw:data_matrix, 2 murksteel.plate |
| 1 aw:fluid_crystal_32k | 3 aw:fluid_crystal_4k, 2 aw:data_matrix, 2 murksteel.plate, 1 aw:wellbone |
| 1 aw:archive_desk | 4 steel.plate, 1 aw:display_panel, 1 solder.wire, 1 aw:machine_frame |
| 1 aw:crafting_archive_desk | 1 aw:archive_desk, 1 mc:crafting_table, 2 dusksilver.wire, 1 solder.wire |
| 1 aw:pocket_archive | 1 aw:archive_desk, 1 aw:battery, 2 chimesilver.wire, 1 cobalt.ingot, 1 tantalum.ingot |
| 1 aw:broadcast_upgrade | 2 chimesilver.wire, 1 gallium.ingot, 1 mc:ender_pearl, 1 vexalite.crystal |
| 1 aw:archive_intake | 1 mc:hopper, 1 brass.gear, 1 solder.wire, 1 aw:etched_circuit, 1 polyvinyl.sheet |
| 1 aw:archive_dispatcher | 1 mc:dropper, 1 brass.gear, 1 solder.wire, 1 aw:etched_circuit, 1 polyvinyl.sheet |
| 1 aw:archive_annex | 1 mc:chest, 1 bismuth.ingot, 1 solder.wire, 1 aw:etched_circuit, 1 polyvinyl.sheet |
| 1 aw:archive_foreman | 4 stainless_steel.plate, 1 aw:logic_core, 1 aw:aether_core, 1 aw:aether_motor, 2 dusksilver.wire |
| 1 aw:archive_assembler | 1 mc:crafting_table, 4 stainless_steel.plate, 2 aw:aether_motor, 1 aw:logic_core, 1 nichrome.wire |
| 1 aw:planning_core | 1 aw:logic_core, 2 platinum.plate, 4 hallowbrass.plate, 1 mnemosite.crystal |
| 8 aw:blueprint | 4 mc:paper, 1 mnemosite.crystal, 1 aetherweave.fiber, 1 solder.wire |
| 4 aw:chamber_casing | 4 hallowbrass.plate, 2 tungsten.ingot, 2 murksteel.plate, 1 aw:machine_frame |
| 1 aw:chamber_focus | 1 aw:focus_lens, 2 graphite.rod, 1 aw:aether_core, 4 hallowbrass.plate |
| 8 aw:chamber_window | 1 nodeglass.crystal, 8 aw:aetherglass |
| 1 aw:chamber_port | 1 aw:chamber_casing, 1 aw:aether_conduit, 1 aw:item_pipe, 1 aw:fluid_pipe |
| 1 aw:node_chamber | 1 aw:machine_frame, 2 aw:aether_core, 1 aw:focus_lens, 1 aw:resonant_circuit, 2 platinum.plate, 2 murksteel.plate |
| 1 aw:rift_anchor | 4 voidsteel.ingot, 1 aw:hollow_core, 1 mc:ender_eye |
| 1 aw:rift_anchor | 4 murkite.plate, 1 aw:aether_core, 1 mc:ender_eye |
| 1 aw:homeward_bell | 1 murkite.ingot, 1 gold.ingot, 1 mc:bell |
| 1 aw:rift_compass | 1 mc:compass, 1 murkite.ingot, 1 vexalite.crystal |
| 1 aw:quiet_lantern | 1 mc:lantern, 2 aether_salt.dust, 2 hallowbrass.plate |
| 1 aw:well_offering | 4 shard.umbra, 2 hollowite.crystal, 1 murkite.block |

`aw:battery` must be empty, storage crystals never used (see 2.2).

**Order of progress.** Heart, Shelf, the two smallest sizes of each crystal, Archive Desk, Intake, Dispatcher and Annex need only Overworld and Nether materials (cobalt, platinum, tantalum, indium, gallium and bismuth come from the Leaching Vat; mnemosite from grown vexalite). Larger crystals, the Crafting Archive Desk, Blueprints in practice, Foreman, Pocket Archive and the node chamber need the Tarnish. The first Rift Anchor needs voidsteel and a Hollow Core only.

## 2. The Archive (digital storage)

### 2.1 Idea
All five conduit lanes in a block are taken, so there is **no new cable and there are no channels**. Archive data runs over ordinary Aether Conduits.

- An archive is all archive devices on one power network whose touching conduit sides have the same **colour**. The 16 colours allow 16 archives on one grid.
- Any side that is not OFF carries data. Insert/extract mode, priority and redstone control of the side do not affect data.
- Devices that touch each other join directly, so a wall of shelves needs one conduit.
- Farwritten frames work without extra code: power networks already span `ConduitLinks`. Far devices whose chunk is unloaded are offline.
- Exactly one Heart. With two, both stop and each names the other's position.
- Only the Heart accepts energy. Other devices expose an energy capability with `canReceive=false, canExtract=false`, so conduit arms show but power is not spread to them.

**Finding devices** (`archive/ArchiveNet`): flood fill from the Heart over (a) touching archive devices and (b) `PipeNetworks.get(node).endpoints` with the same colour. Rebuild when: a network object identity differs from the remembered one (checked every 20 ticks, cheap), a device is placed, removed, loaded or unloaded (static `ArchiveNet.changed(level,pos)`), or `ConduitLinks.changed` fires. At most one rebuild per tick per Heart, and at most 4,096 devices; above that the Heart shows "too many devices".

### 2.2 Blocks and items

| Id | Name | Does | Power |
|---|---|---|---|
| archive_heart | Archive Heart | Controller; buffer 100,000; keeps jobs | 20/t |
| archive_shelf | Archive Shelf | 8 cell slots, priority -9..9, optional filter | 1/t + cells |
| memory_crystal_4k / _32k / _262k / _2m | Memory Crystal | Item cell, 64 / 64 / 96 / 128 kinds | 1 / 2 / 3 / 4 |
| fluid_crystal_64 / _512 / _4k / _32k | Fluid Crystal | Buckets, 8 kinds each | 1 / 2 / 3 / 4 |
| archive_desk | Archive Desk | Terminal | 2/t |
| crafting_archive_desk | Crafting Archive Desk | Terminal, 3x3 grid, blueprint writing | 2/t |
| pocket_archive | Pocket Archive | Wireless terminal, 200,000 aether | from item |
| broadcast_upgrade | Broadcast Upgrade | Pocket Archive works at any distance and in any dimension | - |
| archive_intake | Intake | Pulls from the block it faces | 1/t |
| archive_dispatcher | Dispatcher | Pushes to the block it faces | 1/t |
| archive_annex | Annex | Shows another inventory or tank as part of the archive | 2/t |
| archive_foreman | Foreman | Holds 9 blueprints, runs machines | 2/t |
| archive_assembler | Assembler | Runs crafting blueprints | 2/t, +40/t working |
| planning_core | Planning Core | +1 job at once each (base 1, max 8) | 5/t |
| blueprint | Blueprint | One recipe; blank stacks to 64 | - |

Recipes in 1.1. A cell that has an id cannot be used in crafting (ingredient test on the component), so contents cannot vanish in a recipe. The same test keeps a desk grid or an Assembler from using one.
A normal archive (Heart, 2 shelves, 4 cells, desk, 4 connectors) uses about 35/t, less than one burner.

### 2.3 Saving
- A used cell item carries only `cell_id` (UUID) and a small synced summary (kinds, amount) for its tooltip.
- Contents live in `CellData extends SavedData`, one file per cell in overworld storage: `aetherworks_cell_<uuid>`. Flat name, because sub-folders are not created automatically. Loaded on first mount; saved only when dirty.
- Why not inside the item: component data is sent in full to clients (packet limits), stacks sent back by creative clients could erase it, and copying the item would copy the contents.
- The id is made at first insert and stays for the life of the cell. Used cells do not stack, are fireproof and do not despawn.
- The same id mounted twice in the server (creative copy): the first stays, the second is offline with a message. A set in `CellStore` tracks mounts. Unknown id (item from another world): offline, nothing is overwritten.
- `/aetherworks cells list` and `/aetherworks cells restore <id>` (permission level 2) recover the cell of a lost item. Restore gives a new item with the same id; the mount rule prevents a copy.
- File format: version int, list of (key NBT, long). A key that no longer decodes (mod removed) is kept as raw NBT, shown as "unknown item", counted, never deleted, and works again when the mod returns.
- Known limit: after a crash, vanilla may have saved a chunk or player and not the cell, or the reverse. The same can happen between chunks and players today. `CellStore` marks are flushed with each level save; nothing further is promised.

### 2.4 Keys and index
`archive/ArchiveKey`: sealed `ItemKey(Holder<Item>, DataComponentPatch)` and `FluidKey`, with cached hash. Make it from a copy with count 1. Items whose encoded components exceed 64 KB are refused ("too much detail to store"). Cells may be stored in cells, since each holds only an id.

`archive/ArchiveIndex`: `Object2LongOpenHashMap<ArchiveKey>` totals plus a list of `Store` (cell, annex).
- `long insert(key, amount, simulate)`: order is priority, then stores already holding the key, then the rest. Returns the amount taken.
- `long extract(key, amount, simulate)`: lowest priority first; prefers small amounts so kinds get freed.
- Totals change through the same call; there is no full recount except on rebuild. Rebuilding adds cell maps, at most 20,000 keys per tick; until done the archive is "starting" and accepts nothing.
- Listeners receive (key, new total). Terminals, Dispatchers and jobs subscribe by key.

**Annex** scan: 128 slots per tick at most, repeat every 20 ticks while things change and slow to 200 ticks when not. It trusts only the amount actually extracted. It skips a block with the same `owner()` as another Annex, and refuses any archive device, so there are no loops. An Annex, Intake or Dispatcher also refuses a block that a second archive already reads through an Annex, or both would count the same items.

### 2.5 Connectors
- Intake: every 10 ticks, up to 64 items or 4,000 mB; 9-slot filter with allow/deny and exact; redstone control. Backs off to 40 ticks after 5 empty tries. Speed upgrades double it (max 2).
- Dispatcher: 9 filter entries, each with "send always" or "keep N there"; round robin; same rate; optional "order when missing", which starts a job when autocrafting knows the item (one open order per entry).
- Both use the faced block's capability on the touched side.

### 2.6 Terminal
- One list for items and fluids. Search by name, `@mod`, `#tag`, `$tooltip`. Sort by name, amount or mod. Filter: all, items, fluids, craftable. Settings are saved per player.
- Opening: the server sends the list in packets of at most 1,000 entries and 256 KB, one per tick. Each key gets a session number. Every 5 ticks changed totals go out, at most 1,000 per packet; the rest waits. Searching and sorting happen on the client.
- Actions: left click takes a stack, right click half, shift to inventory, scroll one at a time, click with a carried stack to store. Fluids: click with a bucket or tank item. Every action is checked and answered by the server; the client never predicts amounts.
- Amounts shorten (12.3k, 4.1M); the tooltip shows the exact number.
- Crafting desk: the grid is saved in the block and dropped when broken. After crafting, the grid is refilled from the archive with the same key, or any key the recipe accepts if "allow substitutes" is on. Shift-click crafts at most one stack. JEI "+" fills the grid from the archive, then the inventory.
- Pocket Archive: right-click a Heart to bind. Works within 128 blocks in the same dimension; the Heart must be loaded. Uses 10/t while open; closes with a message when the link or power is lost.

### 2.7 Blueprints
`blueprint` component: `Crafting(recipeId, 9 keys, result, substitutes)` or `Processing(inputs, outputs, machine hint, catalyst)`. At most 9 inputs and 6 outputs, items or fluids, each up to 1,000,000.
- Written in the Crafting Archive Desk from its grid, from JEI, or by hand into ghost slots. JEI transfer for `MachineRecipe` also fills machine and catalyst.
- Clear with sneak-right-click. A blueprint whose recipe no longer exists shows as broken and is skipped.
- Blueprint contents are descriptions only; no real item is inside.

### 2.8 Foreman and machines
- Targets: machines touching the Foreman, and every machine reached by **item conduits** touching it on the same colour. If a recipe has fluids, the same machine must also be reached by a fluid conduit touching the Foreman (or touch it directly).
- For processing blueprints it picks a target that (a) has the hinted machine type if one is given, (b) has the catalyst in place (press die), (c) is idle and holds no input. "Press needs a Plate Die" is shown when only (b) fails. Dies are never moved.
- **One set, one machine.** The whole set goes to one target, never spread out. Rate over conduits equals the slowest conduit's rate, applied as a delay before the next set.
- For Aetherworks machines the Foreman calls `MachineBlockEntity.canAccept(recipe)`, so a set fits completely or is not sent. For other mods it inserts what fits and retries the rest every 10 ticks into the same target.
- "Sets at once" 1-16 per target, default 1. More than 1 only when the input slots hold only that recipe.
- Outputs: the Foreman takes results back from the same target every 10 ticks. In Aetherworks machines it empties all output slots, so by-products cannot block; in others only the listed outputs. An Intake on the machine also works.
- **Nothing is stored in the Foreman.** Items on their way are entries `inTransit(target, key, amount)` in the job, so there is only one saved place.

### 2.9 Planner
`craft/Planner`, on the server thread, 2,000 steps per tick for all planners together, at most 200,000 steps per plan ("too complicated").
1. Work on a snapshot of totals. `need(key, n)`: take from the snapshot, then from spare results of earlier steps, then use a blueprint for ceil(missing / output) runs.
2. Several blueprints: order by Foreman priority, then fewest missing items. Try at most 4 per key.
3. A key already being solved on the current path counts as missing by that route, which stops loops (nugget to ingot to nugget).
4. Catalysts and crafting remainders (buckets) are put back into spare results.
5. Result: items to take, runs per blueprint, missing list, estimated aether.

Preview screen: three groups, "from storage", "to be made", "missing" (red). Start is only possible with nothing missing. On start, all "from storage" amounts are reserved in one step; if something changed since, plan again.

### 2.10 Jobs
`craft/JobData extends SavedData`, one file per Heart: `aetherworks_jobs_<uuid>`. The Heart block and its dropped item carry that id, so moving a Heart keeps its jobs. If it holds jobs it also drops in creative mode, is fireproof and does not despawn. `/aetherworks jobs restore <id>` exists.

Job = id, owner, wanted key and amount, steps (blueprint, runs left), **buffer** (key -> long), inTransit list, state RUNNING, WAITING, CANCELLING.
- Reserved items leave the cells and enter the buffer. A step runs when the buffer holds one full set.
- Arriving outputs are claimed by the oldest job that expects the key, up to the expected amount; the rest goes to storage.
- **Assembler:** 20 ticks per craft, 1 at once, speed upgrades x2 each. Uses `CraftingRecipe.assemble` with the real items and returns remainders to the buffer.
- **Waiting** is always explained: no power, no free machine, chunk not loaded, machine missing, not enough results. Shown per step in the job screen.
- **Cancel:** no more sets are sent. Buffer goes back to storage. Items inside machines finish and go to storage. If a target is gone or gives nothing for 1,200 ticks, the player may "forget" those items after a confirmation naming them. If storage is full, the rest stays in the buffer and the job stays listed as "waiting for room".
- **Machine broken:** its items dropped by its own rules, so the inTransit entry is removed and the job reports what is missing. Items are never made again out of nothing.
- **Unloaded chunk or no power:** the job pauses. Nothing times out while unloaded.
- "Keep in stock": up to 32 entries per Heart (key, amount), checked one per second; at most one job per entry.
- Jobs belong to the archive. Anyone who can use the desk can cancel. A finished job sends a short message to its owner if online.

### 2.11 Packages
`archive/` (ArchiveKey, ArchiveIndex, ArchiveNet, CellStore, CellData, ArchiveContent), `archive/block/` (Heart, Shelf, Intake, Dispatcher, Annex and entities), `archive/craft/` (Blueprint, Planner, Job, JobData, Foreman, Assembler), `archive/menu/` (server menus, packets), `client/archive/` (screens, search), `compat` transfer handlers in `client/jei/ArchiveTransfer`.
Interface agreed before work starts, so storage, crafting and screens can be built at once:
```java
interface Archive { boolean online(); long insert(ArchiveKey k,long n,boolean sim); long extract(ArchiveKey k,long n,boolean sim);
  long amount(ArchiveKey k); void listen(Listener l); void forget(Listener l); JobBoard jobs(); List<Provider> providers(); boolean usePower(int n); }
```

### 2.12 Tests
Insert/extract totals with 100,000 random actions equal a reference map. Cell removed, reinserted, moved to another archive. Duplicate id. Unknown key round trip. Two Hearts. Two colours on one grid. Annex on a double chest from two sides. Annex on a vault valve, a port and a machine. Full storage during insert. Power lost. Planner: chain of 5, loop, shared ingredient, remainder, two routes, missing list. Jobs: run, cancel at each state, save and load halfway, machine broken halfway, Foreman broken, storage full on cancel; after each, sum of items equals the start. Press die missing. Fluid and item recipe in one machine. Archive across a test `ConduitLinks` resolver, with one side then unavailable. Load: 200 shelves, 20,000 kinds, idle Heart tick below 0.1 ms and rebuild within 40 ticks (logged, not asserted tightly).

## 3. Node Engineering Chamber

### 3.1 Shape
5x5x5, controller `node_chamber` in the middle of the front face, layer 2. `C` chamber casing, `F` chamber focus, `G` chamber window, `.` empty, `K` controller.
```
layer 1: CCCCC CCCCC CCFCC CCCCC CCCCC
layer 2: CGKGC G...G G...G G...G CGGGC
layers 3, 4: CGGGC G...G G...G G...G CGGGC
layer 5: CCCCC CCCCC CCFCC CCCCC CCCCC
```
Count for the guide: read it from the pattern, not from this text. Up to 6 casings may be `chamber_port`. Buffer 2,000,000 energy. Tanks: Liquid Aether 16,000 mB, stillwater 8,000 mB, radiance 8,000 mB.
Recipes in 1.1. Needs `structure/FixedPattern`; the controller extends `PlantBlockEntity`.
Slots: jar A, jar B, 3 reagents, result, 2 upgrades, essence shard (LUMEN: risk -5 points; UMBRA: 25% cheaper, risk +5).

### 3.2 Operations
Work on filled `NodeJarItem` contents. The jar(s) stay in their slots until the end; the result replaces them in one step. If the structure breaks or power stops, the work pauses; if the controller is broken, both jars drop unchanged and only the reagents already used are lost.

Every operation also uses 250 mB stillwater for each 100 t. "LA" is Liquid Aether.

| Operation | Input | Cost | Result |
|---|---|---|---|
| Merge | A + B | 4,000 mB LA, 1 aetherium plate per 400 capacity of B, 600 t at 2,000/t | capacity = larger + 60% of smaller, max 12,800; type of A; essences averaged by capacity; aether 90% of the sum, capped; degraded if either is. Empty jar B is returned |
| Grow | A | 2,000 mB LA, 1 vexalite, 1 terra mote, 400 t at 1,500/t | +200 capacity, max 12,800 |
| Reshape | A | 2,000 mB LA, 1,000 mB radiance, reagents below, 600 t at 2,000/t | new type |
| Shift essence | A | 500 mB LA, 1 mote of that essence, 300 t at 1,000/t | +10 to that essence, -10 spread over the others in proportion; none below 0, the sum never changes. Refused if the others are all 0 |
| Mend | A (degraded) | 4,000 mB LA, 1 aetherium plate, 400 t at 1,500/t | degraded removed, nothing else. A catalyst used by hand mends too, and improves the node |

Reshape reagents: Stable = 1 terra mote; Bright = 2 lumen motes; Volatile = 1 ember mote; Fading = 1 tide mote; Tainted = 1 umbra mote; Ravenous = 1 umbra mote + 1 hollowite. Reshape changes only the type.

A result smaller than jar A is impossible: every operation keeps or raises capacity, and a node above 12,800 (command) is left as it is. Empty jars and unfilled jars are refused.

### 3.3 Risk
risk = base + 3 points per full 1,600 capacity of the result above 1,600 + 5 if A is troubled (NodeType.troubled); base Merge 8, Grow 2, Reshape 6, Shift 2, Mend 0. Times knob `CHAMBER_RISK` (0.5 / 1 / 1.5). Range 0-60%. The screen shows the exact chance and what may happen before starting.
On failure the operation still finishes, then one of: 60% the node becomes degraded; 30% it becomes Volatile; 10% it becomes Tainted. A degraded node regains aether at 75% speed (`NodeContents.DEGRADED_REGENERATION`) until it is mended. Always +40 corruption at the chamber, less with Ward Upgrades that were in at the start. **A node is never destroyed.** Ravenous nodes are refused in Merge as B.
Energy check: a 12,800 Bright node with 3 links gives 12,800/800 x 2 x 2.5 x 60 / 20 = 240/t. Good for Tier 3 upkeep, far below the reactor, so nodes do not replace it.

Package `chamber/`; owner builds its own menu, screen, JEI info and guide chapter `chamber`. Tests: each operation, limits, forced failure (inject `RandomSource`), break in the middle, jar full inventory, automation by ports cannot take jars during work.

## 4. The Tarnish (corrupted dimension)

Lore: the world of the Hollow Engineer's people. Their reactor failed. 1.0 lets the player build the same machine.

### 4.1 Dimension
Id `aetherworks:tarnish`. Type: height 0-256, `has_skylight` true, `ambient_light` 0.05, `fixed_time` 13000, beds and respawn anchors do not work, natural true, coordinate scale 1. Own `DimensionSpecialEffects`: dark rust sky, no sun, broken ring of light. Generator: vanilla `noise` with own noise settings (`tarnish`), sea level 48, default block `tarnstone`, `deep_tarnstone` below y 24, bedrock floor, multi-noise biome source over the four biomes. Aquifers off, noise caves on, ore veins off. Copy `NoiseRouterData.noNewCaves`-style routers through the density function registry in datagen; the vanilla helpers are protected, so build the router from public density functions.

**Base corruption.** The Tarnish has a natural level per biome instead of 0: Rust Flats 250, Weeping Spires 200, Drowned Works 420, Quiet Wood 350. `Corruption.base(level, pos)`: 0 everywhere else. Decay and cleansing go down to the base (cleansing up to 150 below it for a time); spread uses only the part above the base. No chunk data is written until something changes it. The 750 damage stage is therefore only reached by the player's own machines or hazards. `Corruption` is owned by the Tarnish builder during 0.3.

| Biome | Look | Special |
|---|---|---|
| Rust Flats | Plates of rust and ash, half-buried gears | Rust storms: every 10-20 min for 60-90 s; outside players without a roof get Slowness I and 1 damage per 4 s unless wearing any two pieces of voidsteel or murksteel |
| Weeping Spires | Tall pillars, crystal clusters, updraughts | Falling crystal: 1 s of dust, then 6 damage in a 1-block radius |
| Drowned Works | Flooded halls, sludge pools | `tarn_sludge` fluid block: slows, 1 damage per 2 s; murksteel and ascendant boots prevent it. It is a block of this feature, not the fluid Aether Sludge, and pumps get nothing from it |
| Quiet Wood | Pale trees, no sound | Sound damping (client); no lamps burn above light 9; mobs notice at half distance unless you sprint |

Blocks: tarnstone set (raw, polished, bricks, stairs, slab, wall), deep_tarnstone, rust_plate, ash_soil, hushwood set (log, stripped, planks, stairs, slab, door, trapdoor, leaves, sapling), vexalite_cluster (Spires, drops 1 vexalite), sludge_ice, dead_conduit (decoration, drops 2 iron nuggets).
Ichor pool: a small `LiquidBlock` of ichor (source blocks that do not flow or renew) in the Drowned Works, rare; a Pump takes it as `ichor`. It is the easy source once found, hollowite the sure one.
Quiet Lantern: no hazards of 4.1 within 16 blocks.

Nodes: `NodeGenerator` odds for the four biomes: 60% Tainted, 15% Ravenous, 15% Volatile, 10% Bright; average capacity +25%.

### 4.2 Way in
Ritual `open_rift` (effect OPEN_RIFT): centre `rift_anchor` (recipes in 1.1; murkite is only found inside, so the first anchor must not need it), pedestals: 4 umbra shards, 2 voidsteel, crying obsidian, ender pearl; aether 500. `obstacle()`: a Tainted node within 16 blocks, 3x3x4 free space 3 blocks from the altar, not already in the Tarnish. Hollow Engineer not strictly required beyond the Core.

- Places `tarnish_rift` (block with entity, two blocks tall, light 10, unbreakable, no item). It uses vanilla's `Portal` interface and `DimensionTransition`, 40 ticks of standing still inside, 100 ticks cooldown. Entities other than bosses may cross; vehicles with passengers are refused.
- Far side: same x and z. Search a 64-block radius for safe ground, a few columns per tick, before the first trip; the rift says "opening" meanwhile. If none, build a 5x5 tarnstone platform. Only air, plants and fluids are ever replaced. A return rift is placed.
- Pairs are in `RiftData` (overworld SavedData), both ends with dimension and position.
- The entrance needs its Tainted node: checked every 100 ticks while loaded; without it the entrance is dormant. **The return side always works**, so nobody is trapped. If the entrance is gone, the return leads to a safe spot at its old position, then to the player's spawn.
- Close: sneak and use the wrench twice. The return end is then removed when next loaded, and any player still there can use the Homeward Bell (10 s use; takes the player to the overworld end; found in every Tarnish structure chest).
- Death in the Tarnish works as in vanilla.

### 4.3 Farwritten
No compile-time link needed. `compat/farwritten/RiftBook`, only if `farwritten` is loaded: after `open_rift` the altar also gives a `farwritten:waybook` whose component `farwritten:target` is built through that component type's own codec from `{level:"aetherworks:tarnish", pos:[...], yaw:0}`, with the arrival spot. Put in a crystal frame's holder it gives the normal see-through portal (Immersive Portals when installed), and conduits run through the frame. If the component is missing or decoding fails, log once and give nothing; the rift still works.
- Pages: Farwritten makes a page for every biome of every mod, so four pages exist already.
- Small later change in Farwritten: a fixed symbol `tarnish` (kind of world, rare, high strain, only with Aetherworks) that selects these four biomes. If skipped, the plan's "a page for it" is met by the biome pages.
- Test: Farwritten opens a frame to a non-age dimension. The code reads `server.getLevel(target.level())`, so it should, but this has not been run.

### 4.4 Creatures

| Id | Health / damage | Behaviour | Drops |
|---|---|---|---|
| rustling | 12 / 3 | Swarm of 4-7, eats dropped metal items only if switch on (default off) | iron and murkite nuggets |
| slagwalker | 60 / 8 | Slow, armoured front, open back takes x2; leaves fire for 3 s | 0-2 pyrelith, 0-1 steel ingot |
| weeper | 26 / 5 | Floats, shoots crystal in 3s, flees at close range | 0-1 vexalite, tide shard |
| hushling | 34 / 7 | Quiet Wood, unseen until it moves; reacts to sprinting and block breaking | 0-2 aether salt, umbra shard |
| lampback | 40 / - | Peaceful, glows, eats hushwood leaves; can be bred; removes 1 corruption per minute around it, at most 4 counted per chunk | leather, glowstone dust |

All use `MobScaling.apply`. Caps: normal spawn rules, hostile limit unchanged, at most 2 swarms in 64 blocks.

### 4.5 Structures
Templates are written by `tools/structures/tarnish.py` into `.nbt`, so they can be checked and changed as text. The Outpost and the Foundry are jigsaw structures; the Last Well is a structure type of its own (`tarnish/world/LastWell`), because it needs a stair up to the surface.
- **Rusted Outpost**: 3-6 pieces; spacing 24, separation 8; Rust Flats and Quiet Wood. Chest: alloys, blueprint blanks, Homeward Bell, page of lore.
- **Drowned Foundry**: one piece 25x14x25; spacing 32, separation 12; two slagwalkers, a damaged Forge (4 forge casings).
- **The Last Well**: 41x24x41, spacing 48, separation 20, any biome, underground entrance; boss arena. The Rift Compass points to the nearest; search runs once per use, 100-chunk radius, cooldown 30 s.

### 4.6 Boss 1: the Wellmaw (`wellmaw`)
A creature grown round a Ravenous node, fixed in the middle of the Last Well. Base health 600, damage 12, boss bar. Called by using a `well_offering` on the `well_seal` block. The seal can be used again after 20 minutes, so every group and player gets a turn. Arena blocks are unbreakable by survival players while the boss lives, by a per-structure flag, not by changed blocks.

| Phase | Health | Attacks |
|---|---|---|
| Roots | 100-66% | Root line (0.8 s warning, 10 damage), slam ring to jump over, 3 rustlings |
| Shield | 66-33% | 4 anchor nodes round the wall hold a shield (no damage taken). Each has 60 health or can be drained with a staff. They come back once after 25 s if not all are broken |
| Hunger | 33-0% | Pull towards the mouth for 3 s every 12 s (stand behind a pillar), bite 16, bolts in a circle; +5 corruption per second in its chunk, at most +200 |

- No safe places. Whoever the root lines cannot reach (further than 17 blocks, high up, deep down) is answered by roots that break out where they stood when the warning began (1.1 s, 10 damage). Nothing blocks these; stepping 2 blocks aside avoids them. Everyone within 32 blocks can be hit this way, except passers-by outside the arena who took no part.
- Damage from more than 32 blocks away is ignored, with smoke and a message. Pets count from where their owner is; golems and machines count only while a player who can fight is within 32 blocks. For anchors the distance to the boss counts.
- A player who joins after it has risen raises its health; the share it has left stays.
- It has no path to leave and cannot be pushed or moved by portals.
- No player within 40 for 400 ticks: full reset, offering returned on the seal.
- Loot per player who dealt or took damage: 4-6 wellbone, 2 hollowite, 1 mnemosite and one trophy. First kill: advancement.
- Players who join later raise its health (`MobScaling.growBoss`), because they get a full share too. The boss of 1.0 should do the same.

Packages: `tarnish/` (dimension, blocks, biomes, rift), `tarnish/world/` (features, structures, hazards), `entity/tarnish/` (creatures, Wellmaw), `client/tarnish/`.
Tests: rift both ways with and without safe ground, node removed, entrance removed, two players, base corruption cleanses only to its floor, old overworld chunks keep their level, ores in replaceable stone, boss phases, reset, 1024 limit with 5 players, structure pieces load.

**First opening of a world:** Minecraft marks any world with an extra dimension as experimental and may show its warning when creating or first opening a world. This is vanilla and cannot be cleanly removed. Mention it in the release note.

---

# Version 1.0

## 5. Materials and crafting

Materials: `design_materials.md` section 2.3 (35, 120 in total). Iridium, empyrium and nullite come from the outer End islands, so the Tarnish and its chunks do not change in 1.0. Plain items: `unfinished_plate`, `godspark` (final boss).

| Result | From |
|---|---|
| 4 aw:reactor_casing | 4 dawnsteel.plate, 2 superalloy.plate, 2 stainless_steel.plate, 1 aw:machine_frame |
| 8 aw:reactor_window | 1 eclipsite.crystal, 8 aw:aetherglass |
| 1 aw:reactor_core | 4 mirrorsteel.plate, 1 aw:control_rod, 2 dawnsteel.plate, 1 aw:aether_core, 1 aw:resonant_circuit |
| 1 aw:reactor_coil | 6 niobium_tin.wire, 1 aw:superconducting_coil, 2 superalloy.plate |
| 1 aw:reactor_vent | 1 aw:reactor_casing, 4 superalloy.plate, 4 mc:iron_bars |
| 1 aw:reactor_port | 1 aw:reactor_casing, 1 aw:aether_conduit, 1 aw:item_pipe, 1 aw:fluid_pipe |
| 1 aw:aether_reactor | 1 aw:machine_frame, 2 aw:control_rod, 2 aw:logic_core, 1 aw:display_panel, 2 dawnsteel.plate, 1 aw:aether_core |
| 1 aw:quench_charge | 2 boron.dust, 1 aw:winterbreath_bucket, 1 mc:tnt |
| 1 aw:reactor_core_repair | 4 dawnsteel.plate, 1 aw:aether_core |
| 1 aw:crucible_key | 1 aw:blackfire_bucket, 1 aw:hollow_core, 1 aw:wellbone, 2 mirrorsteel.plate, 1 quintessence.mote |
| 1 aw:ascendant_crown | 4 ascendium.plate, 1 aw:ascendant_core, 1 aw:unfinished_plate, 1 horalite.crystal |
| 1 aw:ascendant_plate | 4 ascendium.plate, 1 aw:ascendant_core, 1 aw:unfinished_plate, 1 aw:flight_core, 2 starweave.fiber |
| 1 aw:ascendant_greaves | 4 ascendium.plate, 1 aw:ascendant_core, 1 aw:unfinished_plate, 2 starweave.fiber |
| 1 aw:ascendant_boots | 4 ascendium.plate, 1 aw:ascendant_core, 1 aw:unfinished_plate, 2 soarstone.crystal |
| 1 aw:ascendant_staff | 1 aw:aether_staff, 2 ascendium.rod, 1 aw:ascendant_core, 1 aw:unfinished_plate, 1 horalite.crystal |
| 1 aw:ascendant_tool | 3 ascendium.ingot, 2 ascendium.rod, 1 aw:ascendant_core, 1 aw:unfinished_plate |
| 1 aw:aether_ring | 2 ascendium.ingot, 2 aw:strong_magnet, 1 aw:aether_core |

Ring of recipes checked: the first reactor needs nothing that only a reactor makes (eclipsite comes from `blackfire_first`). Ascendium, coronium, axiomite and so the gear, the key's ritual and the Everwell come after it.

---

## 6. Aether Reactor

### 6.1 Shape
7x7x7 fixed pattern. Outer shell `reactor_casing`; the inner 5x5 of each side wall is `reactor_window` or casing, free choice; the inner 5x5x5 is empty except the middle column (y 2-6): `reactor_core` at the centre, `reactor_coil` in the other four. Controller in the front wall, layer 3. Up to 8 `reactor_port` (item, fluid, energy, or redstone, set by wrench). The top centre is `reactor_vent`.
The controller `aether_reactor` extends `structure/PlantBlockEntity`.
Slots: 9 fuel cells, 9 spent. Tanks in: water 32,000 mB, winterbreath 16,000 mB, deuterium 4,000 mB. Tank out: aether plasma 16,000 mB. Energy buffer 10,000,000.

### 6.2 Model (once per tick, all doubles, no randomness)
n = working fuel cells (0-9), r = control rod setting 0-150% (moves at most 2 points per tick), H = heat 0-10,000.
- Power = 24,000 x (n/9) x r x `REACTOR_OUTPUT`.
- Heat gained = 10 x (n/9) x r² x `REACTOR_HEAT`; plus afterheat: 10% of the average of the last 60 s, fading to 0 over 60 s after shutdown.
- Coolant: water up to 100 mB/t removes 0.05 each (5 in all); Winterbreath up to 0.2 mB/t removes 100 each (20 in all). Winterbreath is used first and only as much as needed to hold the chosen target heat (default 3,000).
- Passive loss = 2 x H / 10,000.
- Amounts of fluid below 1 mB are kept as saved remainders.
- Cell life 72,000 cell-ticks at r = 100%, using r per tick; the used part is saved per slot and travels with the item as a component, so taking a cell out and putting it back changes nothing. One cell = 192,000,000 energy. A spent cell becomes exactly 2 spent aetherium. A cell only starts if its 2 ingots fit in the spent slots.
- Plasma: 1 mB/t x (n/9) x r while r is 50% or more. A full tank stops the plasma, not the reactor.
- Deuterium boost (button, off by default): 0.05 mB/t, power +10%, heat +5%. Without fuel cells it does nothing, so it is no fuel by itself: 1,000 mB cost 480,000 aether and give at most 48,000,000 more from the same cells.
- Fuel cell: `design_materials.md` section 5.4.

| Setup (9 cells) | Result |
|---|---|
| Water, r = 77% | Holds near 5,000, about 18,500/t |
| Winterbreath, 100% | Holds target, 24,000/t, about 0.1 mB/t used (6,800 mB an hour: 4 tide motes and 70 end stone) |
| Winterbreath, 140% | Holds near target, 33,600/t |
| Winterbreath, 150% | 22.5 in, 20 + at most 2 out: slowly rises, about 10-15 min to the limit |
| No coolant, 100% | About 1,000 ticks to the limit |

When the energy buffer is full, extra power is lost and heat still comes; "throttle when full" (default on) sets r to 0. Cell count and settings can be read by comparator and set by redstone (0-15 = 0-150%).

### 6.3 Safety and stages
"Automatic shutdown" is **on** by default: at 8,500 it moves r to 0. It must be off to go above 100%. So a meltdown needs a decision by the player.

| Heat | Stage | Signs |
|---|---|---|
| 5,000 | Warm | yellow light, screen note |
| 7,000 | Alarm | siren within 48 blocks, message to players within 64, redstone 8 |
| 8,500 | Critical | shaking, steam damages within 3 blocks, +5 corruption/min, redstone 15 |
| 10,000 | Meltdown | 600-tick countdown on screen for players within 96 |

During the countdown: if H falls below 9,000 it stops. A `quench_charge` used on any reactor block removes 5,000 heat at once and turns all cells into spent aetherium.
Paused while any part of the pattern is in an unloaded chunk: heat and countdown stay as they are and continue later. If a shell block is missing: r = 0, no coolant flows, afterheat goes on.
Controller broken while H > 7,000: counts as meltdown at once. Below that, it drops with its contents, heat lost.

### 6.4 Meltdown
- Switch `REACTOR_MELTDOWN` (default on). Off: at 10,000 all cells become spent, the core becomes a `ruined_core` (mended by using a `reactor_core_repair` on it), nothing else.
- Switch `REACTOR_BLOCK_DAMAGE` (default on). On: 1 centre and 12 ring calls of `level.explode` with power 8 x `MELTDOWN_POWER`, 4 ticks apart, using the ordinary block interaction so claim mods and `ExplosionEvent` work. Radius about 20. Off: the same with interaction NONE; the reactor itself becomes ruined but stays.
- Damage to creatures: 60 at the centre falling to 0 at 32 blocks, stopped by walls as for normal explosions.
- Corruption added by chunk distance 0-4: 1000 / 700 / 450 / 300 / 150, times `CORRUPTION_GAIN`, only in loaded chunks.
- 4-8 nullite crystals at the centre (after the blasts, protected for 5 s). Less than the reactor costs, so a meltdown is never a farm.
- Panacea canisters clear the corruption afterwards (`design_02.md` section 2.5).
- State `melting` is saved with the list of blasts left, so a restart in the middle continues and never repeats.
- One meltdown per level at a time; others wait.

Package `reactor/` with `ReactorModel` as a plain class without Minecraft types, so the table above is a fast test. Tests: every table row within 5%, auto shutdown saves a coolant loss at 100%, countdown cancel, quench, save/load at each stage, meltdown with block damage on and off, unloaded part, ports, buffer full.

## 7. Final boss: the Unfinished (`the_unfinished`)

The machine-god the Hollow Engineer was ordered to build.
**Start:** ritual `ascend` (effect ASCEND): centre `crucible_key`; pedestals 4 ascendium plates, 2 eclipsite, 2 murksteel plates; aether 700; `obstacle()`: a working reactor within 48 blocks at 100% or more for the last 30 s. The ritual takes 2,000,000 energy from it.
Players within 12 blocks see a question and go only if they accept within 20 s. The key is used up only if someone goes.

**Arena:** dimension `aetherworks:crucible`: void, flat generator without layers, height 0-128, no weather, no spawns. `CrucibleData` gives each fight a slot 1,024 blocks from the next; slots are reused after clearing. The arena template (61 wide disc, 4 pillars, rim) is placed over several ticks before anyone is moved. Blocks can be neither placed nor broken by survival players there. Falling off: 10 damage and back to the edge.

Base health 1,000 (`MobScaling.applyBoss`), damage 16.

| Phase | Health | What happens |
|---|---|---|
| Assembly | 100-70% | Two hands with 150 health each attack; body is only open for 8 s after both are stunned. Beam sweep, plate rain |
| Current | 70-40% | Takes one of six essences every 15 s, shown by colour: that one heals it, the opposite one (ember-tide, terra-gale, lumen-umbra) does x1.5. Staff shots count by loaded shard. Normal weapons always work |
| Overload | 40-15% | Its heat rises. Four coolant valves on the rim must be opened (2 s hold) or an arena blast of 24 follows after 40 s; ends with a 10 s stun |
| Unfinished | 15-0% | Faster, floor segments fall and return, no new helpers |

- Every attack has at least 0.7 s warning. No attack kills a player with full health and murksteel armour in one hit on Challenging.
- **Death there:** switch `KEEP_ITEMS_IN_CRUCIBLE` (default on): drops are kept in `CrucibleData` and given back after respawn (inventory first, rest dropped at the player). Handled at lowest priority in `LivingDropsEvent`; if a grave mod already cancelled the event, do nothing. The player may not go back into the same fight.
- **Leaving:** all dead or gone for 200 ticks: the fight ends, slot cleared, everyone and every loose item goes back to the altar. Logging out: on next login the player is returned to the altar if the slot is over. Server restart in a fight: the boss is saved in the slot and continues when a player comes back. If nobody does within 5 minutes, it ends and the key goes back to the altar.
- Return point saved per player: altar position, then own spawn if not safe.
- Win: a chest per player that took part (6 unfinished_plate, 1 godspark, trophy); a rift back opens. Can be repeated with a new key.

Packages `finale/` (ritual, CrucibleData, arena), `entity/finale/`, `client/finale/`. Tests: two fights at once in different slots, death and return of items, logout, restart, no blocks placed, health above 1024 through the damage factor, valve failure.

## 8. Ascendant gear

Recipes in section 5. All pieces hold aether (`STORED_AETHER`, charged as the staff is). Empty pieces keep armour and lose powers; they never break. **An axiomite crystal** used on a piece in a crafting grid keeps it charged for ever (component `everfull`; the piece keeps its enchantments and other data).

| Piece | Armour | Power (each can be switched off with a key or in the item screen) |
|---|---|---|
| Crown | 4 | sight: nodes, corruption and ores of a held material within 24; no blindness |
| Plate | 9 | heart: at 4 health or less heals 10, 60 s cooldown, 100,000 |
| Greaves | 7 | tide and earth: fast in fluids, step height 1, no knockback |
| Boots | 4 | no fall damage, speed +20% |
| Full set | - | **Flight** through NeoForge's `CREATIVE_FLIGHT` attribute as a temporary modifier: 200/t while flying, half speed below 10% charge, 5 s of slow fall when it runs out. Corruption cannot hurt |

Toughness 4, knockback .15, capacity 2,000,000 each. Flight is removed the moment a piece is taken off, in creative or spectator nothing is changed, and other mods' flight is untouched because the attribute adds up.
- **Ascendant Staff:** 10,000,000; bolt 18; beam mode 400/t; blink 12 blocks for 20,000 with safe landing check.
- **Ascendant Tool:** pick, axe and shovel in one, speed 14, 3x3 mode, 200 per block, respects block break events for every block.
- **Aether Ring** (Curios only if installed; else works in the hotbar): pulls items within 8 blocks.
Balance rule: best armour stays inside vanilla's armour limits; the powers make the difference.
Package `equipment/ascendant/`. Tests: set on and off while flying, empty charge, death, dimension change, reload, tool on protected blocks.

## 9. Final goal: the Everwell

One block, `everwell`, made by ritual `everwell` (new effect `EVERWELL`, appended in 1.0: gives the result like CRAFT, but has an obstacle): centre 1 axiomite; pedestals: 2 `ascendant_core`, 1 `superconducting_coil`, 1 stillgold wire, 1 horalite, 2 coronium canisters (the empty buckets stay on the pedestals), and a filled Node Jar with **at least 12,000 capacity and Bright** (custom ingredient `everwell_node` that tests the contents); aether 700. The altar must stand within 48 blocks of a reactor at 100%, checked through `ReactorAccess.runningNear`.
- Gives 100,000/t for ever, up to the conduit limit (128,000/t), from all sides; a slider sets less. No fuel, no corruption. Needs no node after it is made.
- One switch, `EVERWELL_POWER` knob: 1.25 / 1 / 0.5. One face can give at most the 128,000/t of an advanced conduit; other faces give as much again.
- It also makes 1 bucket of Liquid Aether per second out of nothing, so creative-like power also feeds the Infuser.
- Can be picked up with the wrench; fireproof, no despawn. Advancement "Nothing Left to Prove" and a last guide page.
Every system is needed for it: chamber (node), reactor (coronium), both later bosses (wellbone for the key, godspark for the axiomite), Tarnish and End ores, and in practice autocrafting.

## 10. Balance pass for 1.0

New knobs (Relaxed / Challenging / Hardcore). The first four are added in 0.3, the others in 1.0. `AetherConfig` lists its sections by name in a fixed array, so the new sections (`archive`, `tarnish`, `reactor`, `equipment`) must be added there, or their knobs have no config value and crash on CUSTOM:

| Knob | Values | Section |
|---|---|---|
| ARCHIVE_POWER | 0.5 / 1 / 1.5 | archive |
| CRAFT_SPEED | 2 / 1 / 0.75 | archive |
| CHAMBER_RISK | 0.5 / 1 / 1.5 | nodes |
| TARNISH_HAZARDS | 0.5 / 1 / 1.5 | tarnish |
| REACTOR_OUTPUT | 1.5 / 1 / 0.8 | reactor |
| REACTOR_HEAT | 0.75 / 1 / 1.2 | reactor |
| MELTDOWN_POWER | 0.6 / 1 / 1.4 | reactor |
| FLIGHT_COST | 0.5 / 1 / 2 | equipment |
| EVERWELL_POWER | 1.25 / 1 / 0.5 | machines |

Hardcore check: at REACTOR_HEAT 1.2 winterbreath still holds 100% (12 gained against 20), and water holds about 70%.

Target times for one player on Challenging, 0.1 to the end (T): first Archive 10-14 h, Tarnish 14-18 h, Wellmaw 20 h, reactor 28 h, the Unfinished 35 h, Everwell 45 h. Relaxed about x0.6, Hardcore about x1.6.

Method, in this order:
1. `tools/balance.py` (new, reads generated recipes): for every item, raw cost, aether, machine time, sludge and corruption per preset. Fails on: loops that gain material or energy, an item costing less at a higher tier, a material without a use, a recipe that needs its own result.
2. Table of energy made against energy needed for each tier; for a new tier's power source, the source before it needs 30 to 90 minutes to make its aether.
3. Play each stage in the sandbox client with `/give` start kits: three runs, one per preset, noting deaths, waiting times and boss length (target 3-6 min Wellmaw, 6-10 min Unfinished).
4. Change numbers only in data or knobs, then repeat 1.
5. Load worlds from 0.1, 0.2 and 0.3.

---

## 11. Who builds what

See `design_order.md`. Low memory: write in parallel, but only one Gradle run at a time, by the coordinator (`tools/check.sh`, then `tools/gametest.sh`).

Order if time gets short, leaving out from the bottom: Annex "order when missing" and keep-in-stock; rust storms and falling crystals; Aether Ring; Broadcast upgrade. Not to be cut: loss-free cancel, job saving, return rift, meltdown switches, item return in the Crucible.

ChatGPT images worth using here: Wellmaw concept, the Unfinished concept, Tarnish key art. Everything else is scripted.

## 12. Advancements and guide
0.3 chapters: `archive`, `autocrafting`, `chamber`, `tarnish`, `wellmaw`. Advancements: Total Recall (Heart), Written Down (blueprint), Delegation (first job), Safe Hands (merge), Other Side (enter), Well Fed (Wellmaw), Long Distance (Pocket Archive with Broadcast).
1.0 chapters: `reactor`, `finale`, `ascendant`, `everwell`. Advancements: Controlled Burn (reactor at 100%), Close Call (stop a countdown), That Was Load-Bearing (meltdown), Finished (boss), Off the Ground (flight), Nothing Left to Prove.

## 13. Open problems
1. Cell contents are kept in one file per cell in the world folder, not literally inside the drive item (reasons in 2.3). They still follow the cell, but a cell cannot be carried to another world.
2. The two larger storage crystals of each kind and the Everwell depend on boss drops, so in multiplayer a group must share them or fight again (the bosses can be repeated).
3. The Reactor costs about 116 casings with full windows. That is 116 dawnsteel and so about 20 zirconium, or 90 raw titanium through the vat. Nine fuel cells, one hour at full load, need 9 zirconium, or about 40 raw titanium. The first draft needed eight times that much. If play shows it is still dull work, make 8 casings per craft.
4. Minecraft's experimental-world warning because of the new dimensions.
5. Farwritten frame to a non-age dimension: read in code, not run.
6. Noise router must be rebuilt from public parts; expect several rounds in the sandbox client to get good terrain.
7. Reactor, boss and time numbers are calculated or estimated, not played.
8. Autocrafting with other mods' machines is best effort: a machine that spreads or voids its input cannot be checked. Works fully with Aetherworks machines.
