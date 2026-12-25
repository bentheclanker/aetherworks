# Aetherworks 0.2 "Industry": build specification

Base: `E:/Minecraft Mods/Aetherworks`, package `com.aetherworks`, as read on 25 December 2026. Paths below are relative to `src/main/java/com/aetherworks` unless they start with `tools/` or `src/`. "t" is a tick, "/t" is per tick. All numbers are for the Challenging preset (every Knob 1.0).

Read section 1 (facts that shape the design) before building anything. **Materials, machine recipes and shared parts are in `design_materials.md`; who owns which file is in `design_order.md`.** Recipes here use the notation of `design_materials.md` section 5: `4 iron.plate`, `aw:` for our items, `mc:` for vanilla. Crafting patterns are free as long as the ingredients and amounts stay.

---

## 1. Facts from the 0.1 code that decide the design

1. **`MachineType` drives everything** for a single-block machine: block, model, loot, name, screen, JEI, guide entry, essence test. New single machines are new entries there. Structures with odd tanks (refinery, ore plant, pumpjack, giant tank) do not fit it and get their own block entities.
2. **Tank order matters.** `MachineRecipe.fluidInputs` entry N goes in tank N, and `fluidView().fill` puts a fluid in the first empty tank that accepts it. So in one machine a fluid may only ever be used at one index. A test enforces this.
3. **A recipe whose inputs are all contained in another's runs too early**: while the bigger one waits for its second ingredient, the small one eats the first. Existing cure: the die slot of the Press (`catalyst`). Electrolyser, Chemical Reactor and Air Separator get the same slot, so the electrode, Catalyst Bed or sieve chooses the recipe.
4. **Loops over `AetherMaterial.values()` assume metals.** Smelting, crushing, `ModFluids.MOLTEN`, `WorldgenTests.metalsSmeltAndPack` and three Modular Arms tests ask for `INGOT` or `BLOCK` and would throw for salt or plastic. `design_materials.md` sections 1.4 and 9 list every one.
5. **`Conduit.moveFluid` stops after the first tank that moved something.** From a block with five products, one pipe would only ever carry the first. Needs a turning start index (section 2.4).
6. **`PipeNetworks.owner`** makes all ports of one structure count as one block (no double counting in simulations, no pumping from a structure into itself). It knows only `ForgePartBlockEntity`. New ports must be included.
7. Two Python tools parse `AetherMaterial.java` with regular expressions that allow only `[A-Z]+` names, positive temperatures and the bases `ore|alloy|vanilla`. `tools/materials_java.py` replaces both. `generate_modular_arms.py` also reads the exact text of the four `press(out, m, ...)` lines in `MachineData`. Leave those four lines as they are.
8. **Steel and voidsteel come only from the Aether Forge.** Recipes that use them take the exact item, not the tag.
9. `everythingCanBeObtained` proves that every item can be made in survival. It must learn wells, refining and the ore plant.
10. Existing yields: 1 raw -> 2 crushed -> 600 mB dirty -> 600 mB clean -> 3 dust. Cost 28,800 aether for one raw.
11. Dynamic numbers in the guide come from code. Keep that.

---

## 2. Shared changes (Foundation, done alone and first)

### 2.1 `machine/MachineType`

Append after `AETHER_FORGE` (never reorder): `LEACHING_VAT`, `CENTRIFUGE`, `CHEMICAL_REACTOR`, `ELECTROLYSER`, `AIR_SEPARATOR` with the values and recipes of `design_materials.md` section 5.1, then

`FUEL_ENGINE("Fuel Engine", Kind.ENGINE, 2, 0, 0, 1, 0, 200_000)`.

New constructor argument `boolean catalyst` (default false), true for `PRESS`, `ELECTROLYSER`, `CHEMICAL_REACTOR`, `AIR_SEPARATOR`. New `Kind.ENGINE`; the compiler shows every `switch` that must learn it (`MachineScreen`, `MachineBlockEntity`, `EssenceBonus.describe`, `isSpent`).

All fit the present `MachineScreen` and `MachineCategory` columns. No new screen is needed.

### 2.2 `machine/MachineBlockEntity`

- `isIngredient`: replace `type == MachineType.PRESS` by `type.catalyst`.
- `isSource()` is also true for ENGINE.
- `tickEngine`: works in units of 10 mB. When `progress == 0`, there is room, and tank 0 holds at least 10 mB of an engine fuel: drain 10, set `progress = maxProgress = unitEnergy / output` (section 4.3), add its corruption. Each tick add `GENERATOR_OUTPUT.scale(output)`, then `pushEnergy(2000)`. A full buffer pauses it; a started unit is saved and finishes later, so nothing is lost. The output of the running unit is saved as `EngineOutput`, because the tank may be empty or hold another fuel after a reload.
- Upgrades: extract the two formulas in `duration` and `energyCost` to a new `machine/Upgrades` with static `count(IItemHandler, first, Item)`, `speedFactor(speedCount, fast)`, `energyFactor(speedCount, efficiencyCount, thrifty)`, `corruptionFactor(wardCount)`. Plants use the same class. Results must not change.
- **Ward Upgrade** (`ward_upgrade`): corruption from this machine x 0.6 for each one. Accepted by RECIPE, GENERATOR and ENGINE machines, and by plants. `cleaned()` multiplies by it.
- `mayGiveMore` adds the effect RICH_SPIN (same 25% roll for one more of the first output).
- `findRecipe` adds 1 to a recipe's size if it has a catalyst. `scaledFluids` applies `SLURRY_YIELD` and `MORE_SLURRY` to clean slurry in the Washer and the Leaching Vat, and to nothing else that is not a slurry.
- `MachineRecipes` also keeps the sets of valid items and fluids for each machine (`design_materials.md` section 7.4). Do this before the new recipes arrive.
- `emptyTank` uses `fluid/Hazards` (2.5) instead of the sludge check.

### 2.3 `machine/EssenceBonus`

| Machine | Bonus 1 | Bonus 2 |
|---|---|---|
| Leaching Vat | Tide: MORE_SLURRY | Ember: FAST |
| Centrifuge | Gale: FAST | Terra: RICH_SPIN "Has a 25% chance to give one more of its first product" |
| Chemical Reactor | Ember: FAST | Lumen: THRIFTY |
| Electrolyser | Lumen: THRIFTY | Gale: FAST |
| Air Separator | Gale: FAST | Tide: THRIFTY |
| Fuel Engine | Ember: LONG_BURN | Gale: CLEAN |

No machine that only moves fluids gets a chance of free fluid, because that could close a loop.

`helps`: RICH_SPIN only for recipes with an item output; MORE_SLURRY only for recipes that give slurry; SPARING only for recipes that use Liquid Aether. Uses for one shard: 16 jobs; Fuel Engine 100 units (its text: "%s units of fuel").

Plants are not `MachineType`s. New enum `structure/Plant { PUMPJACK, REFINERY, ORE_PLANT }` with id and two `EssenceBonus` each (section 7). `MachineClient.shardTooltips` and the guide list loop over `Plant` too.

### 2.4 `network/`

- New interface `SharedBlock { @Nullable BlockPos owner(); }`. `ForgePartBlockEntity` implements it, `PipeNetworks.owner` tests for it. New ports and valves implement it.
- `Conduit.moveFluid`: keep one transient `int tankTurn` for each conduit; start the loop at `tankTurn % tanks` and set `tankTurn = tank + 1` after a move. Test: one pipe on a tank block with three fluids moves all three.
- `PipeKind.carries` stays. Gases need nothing: they are fluids.

### 2.5 `fluid/`

- `ModFluids.Look` gains `LIQUID`, `GAS` and `OIL`. `register` gives GAS density -100, viscosity 200, temperature 300 and no placing. Look texture files: `block/fluid/liquid`, `gas`, `oil` (each with `_flow`).
- Material fluids: `design_materials.md` section 1.3. New class `fluid/OilFluids` registers the fluids of 4.1 through `ModFluids.register`.
- New class `Hazards`: `float corruptionPerBucket(Fluid)` and `boolean blocked(Fluid)` (needs redstone in a Fluid Drain, like sludge now). Used by `emptyTank`, `DrainHandler`, `AetherBucketItem` and plants. `spill(level, pos, stack)` does everything.

| Fluid | Corruption for a bucket | Also |
|---|---|---|
| Aether Sludge, Blight Oil | 40 | blocked |
| Sulphuric Acid, Aqua Aetheris, Residue | 10 | blocked |
| Crude Oil | 5 | blocked |
| Chlorine | 0 | cloud: Poison I for 5 s within 3 blocks, if `gasHazards` is on |
| 0.3: Ichor 40; Miasma 20; Hydrochloric Acid 10 | | blocked |
| 1.0: Blackfire 60; Alkahest 20; Nitric Acid 10 | | blocked |
| 1.0: Panacea | -500 in each chunk of a 3 x 3 square, only by using the canister | in a Fluid Drain it does nothing |
| Everything else | 0 | |

The table is a map from fluid to entry that features add to while they register (`Hazards.add`), so later versions do not edit the class. Only the fluid that really leaves a tank counts, so a Drain fed 1 mB at a time gives the same total.

Buckets of all new fluids exist (needed by tanks, JEI and filters) and cannot be poured, except the corrupting ones, which spill as sludge does now.

- `TankRenderer`: a gas fills the whole height, with alpha 0.15 + 0.6 x share, instead of a level.
- `datagen/FluidData.FluidTags`: put all GAS fluids in `c:gaseous`.

### 2.6 Settings (`config/`)

| Knob | Section | Relaxed / Challenging / Hardcore | Text |
|---|---|---|---|
| `OIL_FREQUENCY` | worldgen | 1.4 / 1 / 0.75 | How often oil fields exist. Fields that were surveyed or drilled stay. |
| `OIL_FLOW` | fluids | 1.5 / 1 / 0.75 | How fast wells give oil. |
| `OIL_RESERVE` | fluids | 2 / 1 / 0.7 | How much oil a field holds. |

Server switches: `oilDepletes` (true), `gasHazards` (true), `beltsMoveCreatures` (true). Server number: `maxVaultSize` 5 to 32, default 24 (outer length of a side). New CLIENT spec: `beltItemDistance` 0 to 96, default 48; `beltModelDistance` 0 to 48, default 12; `beltItemLimit` 256 to 16384, default 4096. The configuration screen needs names for the client file (`section.aetherworks.client.toml` and `.title`).

### 2.7 Hooks so that builders never share a file

Foundation creates these as compiling stubs and wires them once. Each is then owned by one builder.

- `Aetherworks` constructor calls `OilContent`, `PlantContent`, `VaultContent`, `BeltContent`, `StructureContent` `.register(modBus)`. Each class registers its own capabilities, payloads and block entities, as `ForgeContent` does.
- `material/PartItems` registers all parts of the version at once, because O, P, V and B use them in recipes.
- `datagen/DataGen.FEATURES` gains `ChemistryData`, `AlloyData`, `PartData`, `StructureData`, `OilData`, `PlantData`, `VaultData`, `BeltData` **before** `GuideData`.
- `datagen/Job` (package-private): the `Job` builder moved out of `MachineData`, plus `in(m, form)`, `shard(e)`, `infusion(n)`, `shaped`, `save`, `machineShape`.
- `GuideData`'s advancement helpers become package-private statics in `datagen/Steps`. Parents in other files are referred to by id (`AdvancementSubProvider.createPlaceholder`).
- `guide/GuideBook.Writer` becomes package-private. `chapters()` inserts `ChemistryChapter`, `OilChapter`, `PlantChapter`, `VaultChapter`, `BeltChapter` (each `static Chapter build(RecipeManager)`) after `fluids`.
- `client/jei/JeiFeature` (interface with `categories`, `recipes`, `catalysts`, `gui`), listed in `AetherJeiPlugin`: `EngineJei`, `PlantJei`, `BeltJei`.
- `gametest/ProgressRule` (interface `apply(Progress)`), listed in `GuideTests`: `OilProgress`, `PlantProgress`. `GuideTests.Progress` becomes a package-private class of its own.
- `client/`: `StructureClient`, `OilClient`, `PlantClient`, `VaultClient`, `client/belt/BeltClient` are stubs with `@EventBusSubscriber`.
- `tools/textures/`: new files are found automatically by `generate_textures.py`; one per builder.
- Datagen output, `en_us.json` included, is one shared result. Only the coordinator runs `runData` and commits its output.

---

## 3. Materials

See `design_materials.md`: rows 2.1, forms and kinds 1, ore veins 3, alloys and parts 5, Modular Arms 8, tests 9. This file adds no material. Two plain items stay outside the list:

- `coke` and `coke_block`: fuel, 3,200 t and 28,800 t (data map `furnace_fuels`), crafted 9 to 1 and back. **Not** in `#minecraft:coals`, or it would match the ordinary steel recipe. Uses: fuel; `aether_forge/steel_coke`.
- `tar_sand`: section 5.2.

---

## 4. Fluids and gases

### 4.1 New fluids

Material fluids (acids, gases) are in `design_materials.md`. These are the others, registered by `fluid/OilFluids`:

| Id | Name | Look | Colour | From | Used in |
|---|---|---|---|---|---|
| `crude_oil` | Crude Oil | OIL | 1C1714 | wells, tar sand, blight oil | refinery |
| `petroleum_gas` | Petroleum Gas | GAS | C9C2A0 | wells, refinery | engine, ethylene, helium (1.0) |
| `naphtha` | Naphtha | OIL | D9B45A | refinery | ethylene, engine |
| `diesel` | Diesel | OIL | C98E2B | refinery, Reactor | engine |
| `lubricant` | Lubricant | OIL | E0C860 | refinery | ore plant (required), pumpjack (25% faster) |
| `residue` | Residue | OIL | 2A2018 | refinery | diesel in the Reactor, coke by Cracking Tray |
| `brine` | Brine | LIQUID | BFD8D2 | wells as they run dry | salt, magnesium, lithium (1.0) |
| `blight_oil` | Blight Oil | OIL | 3D1B4F | wells in corrupted land | engine, umbra shards |

Hydrogen, oxygen and deuterium are deliberately not engine fuels. With a Relaxed preset, efficiency upgrades and essences, splitting water and burning the hydrogen would otherwise make free aether.

### 4.2 Machine recipes

All in `design_materials.md` section 5.2, plus these of this version:

| Recipe id | Items in | Fluids in | Items out | Fluids out | Time, aether, corruption |
|---|---|---|---|---|---|
| alloy_kiln/coke | 2 mc:coal | | 1 aw:coke | | 100, 20, 0 |
| aether_forge/steel_coke | 4 iron.ingot, 2 aw:coke | oxygen 500 | 4 steel.ingot | | 1200, 160, 2 |
| infuser/ward_upgrade | 1 hushsteel.plate, 4 mc:lapis_lazuli, 1 shard.umbra | liquid_aether 500 | 1 aw:ward_upgrade | | 200, 50, 0.5 |

### 4.3 Engine fuels

Data map `aetherworks:engine_fuel` on the fluid registry (`machine/EngineFuel(int unitEnergy, int output, float corruption)`, synced), file `src/main/resources/data/aetherworks/data_maps/fluid/engine_fuel.json`, so packs can add fuels. A unit is 10 mB.

| Fuel | Aether for a unit | Output | Ticks | Aether for a bucket | Corruption for a bucket |
|---|---|---|---|---|---|
| Petroleum Gas | 600 | 120/t | 5 | 60,000 | 0.2 |
| Blight Oil | 800 | 100/t | 8 | 80,000 | 8 |
| Naphtha | 1,200 | 150/t | 8 | 120,000 | 0.3 |
| Diesel | 2,400 | 240/t | 10 | 240,000 | 0.4 |
| Phlogiston | 1,500 | 500/t | 3 | 150,000 | 0 |

For comparison the Aether Burner gives 40/t. Phlogiston is the fastest and cleanest fuel, not the richest: one ember shard makes a bucket of it. The codec refuses a fuel whose `unitEnergy` is not a multiple of `output`, so that a bucket gives exactly what the table says. Corruption is added up in a saved float and released at 0.5 or more, so that small amounts are not a chunk write every few ticks.

### 4.4 The acid stage

Crushed ore is dissolved in acid in the Leaching Vat, which gives clean slurry and byproduct nuggets directly. The Crystalliser then works as before. Details and byproducts: `design_materials.md` section 4.

| Route for one raw | Dust | Aether | Extra needs |
|---|---|---|---|
| Crusher | 2 | 2,400 | - |
| + Mixer, Washer, Crystalliser | 3 | 28,800 | 1,200 water; leaves 150 sludge |
| + Leaching Vat, Crystalliser | **4** and byproducts | 28,000 | 200 acid; no sludge |

With an essence in every machine the present chain reaches 5.0 and the new one 5.8. No loop: dust to ingot to dust is 1:1, and the vat takes only crushed ore, which nothing makes from ingots or dust.

### 4.5 Crafting of this version

Parts are in `design_materials.md`. Shapeless unless the builder chooses a pattern; never more than nine items.

| Result | From |
|---|---|
| 1 aw:fuel_engine | 4 steel.plate, 2 emberbronze.rod, 1 aw:aether_motor, 1 aw:machine_frame, 1 aw:rubber_gasket |
| 1 aw:ley_sounder | 2 starbrass.gear, 1 aw:aether_core, 4 leygold.wire, 1 resonant_silicon.crystal, 1 mc:comparator |
| 1 aw:pumpjack | 4 stainless_steel.plate, 1 aw:drill_head, 2 aw:aether_motor, 1 aw:machine_frame, 1 aw:aether_core |
| 4 aw:well_pipe | 6 steel.plate, 1 iron.rod |
| 4 aw:plant_casing | 4 stainless_steel.plate, 4 aluminum.plate, 1 aw:machine_frame |
| 1 aw:plant_port | 1 aw:plant_casing, 1 aw:aether_conduit, 1 aw:item_pipe, 1 aw:fluid_pipe |
| 8 aw:aetherglass | 8 mc:glass, 1 tideglass.crystal |
| 1 aw:refinery | 4 stainless_steel.plate, 1 mc:blast_furnace, 2 aw:heating_coil, 1 aw:machine_frame, 1 aw:aether_core |
| 1 aw:ember_coil | 4 emberbronze.ingot, 4 nichrome.wire, 1 mc:blaze_powder |
| 2 aw:fraction_tray | 5 stainless_steel.plate, 4 mc:iron_bars |
| 1 aw:washing_tray | 1 aw:fraction_tray, 2 titanium.plate, 1 tideglass.crystal, 1 aw:rubber_gasket |
| 1 aw:cracking_tray | 1 aw:fraction_tray, 1 aw:catalyst_bed, 2 gloam_resin.sheet |
| 1 aw:flare_stack | 6 steel.plate, 1 mc:flint_and_steel, 1 aw:fluid_pipe |
| 1 aw:ore_plant | 4 stainless_steel.plate, 2 aw:aether_motor, 1 aw:etched_circuit, 1 aw:machine_frame, 1 aw:aether_core |
| 1 aw:ore_drum | 4 tungsten.ingot, 2 steel.gear, 2 steel.plate, 1 aw:aether_motor |
| 1 aw:slurry_drum | 4 stainless_steel.plate, 2 aw:rubber_gasket, 1 mc:cauldron, 1 aw:aether_motor, 1 bronze.gear |
| 1 aw:leaching_rack | 1 aw:leaching_vat, 4 lead.plate, 2 aw:membrane, 2 titanium.plate |
| 8 aw:vault_casing | 4 duralumin.plate, 4 steel.plate, 1 polyethylene.sheet |
| 1 aw:tank_controller | 4 aw:vault_casing, 2 tideglass.crystal, 1 aw:etched_circuit, 1 aw:portable_tank |
| 1 aw:battery_controller | 4 aw:vault_casing, 2 hushsteel.plate, 1 aw:resonant_circuit, 1 aw:battery, 1 dawnglass.crystal |
| 1 aw:vault_valve | 1 aw:vault_casing, 1 stainless_steel.plate, 1 aw:rubber_gasket, 1 aw:fluid_pipe |
| 1 aw:battery_terminal | 1 aw:vault_casing, 1 hushsteel.plate, 2 leygold.wire, 1 aw:aether_conduit |
| 1 aw:charge_cell | 4 aw:storage_cell, 4 aluminum.plate, 1 dawnglass.crystal |
| 1 aw:dense_charge_cell | 1 aw:charge_cell, 4 hushsteel.plate, 2 leygold.wire, 1 aw:resonant_circuit, 1 dawnglass.crystal |
| 8 aw:conveyor_belt | 3 aw:belt_material, 2 iron.ingot, 1 bronze.gear, 1 mc:redstone |
| 16 aw:conveyor_belt | 3 rubber.sheet, 2 aluminum.plate, 1 bronze.gear, 1 mc:redstone |
| 4 aw:fast_conveyor_belt | 4 aw:conveyor_belt, 2 rubber.sheet, 1 zephyrite.crystal, 1 aw:aether_motor, 1 starbrass.gear |
| 1 aw:belt_loader | 3 aw:conveyor_belt, 1 mc:piston, 1 mc:hopper, 1 bronze.gear, 2 iron.ingot |
| 1 aw:belt_splitter | 5 aw:conveyor_belt, 2 duralumin.plate, 1 starbrass.gear, 1 mc:redstone |
| 1 aw:belt_sorter | 5 aw:conveyor_belt, 1 aw:pipe_filter, 1 resonant_silicon.crystal, 1 starbrass.gear, 1 mc:comparator |

`aw:belt_material` is the item tag of 10.1, not an item. Portable Tank and Battery are used only while **empty** (the ingredient tests the component), so that no stored fluid or aether vanishes.

Order that works in survival: sulfur and slime give gaskets; Reactor, Electrolyser, Air Separator, Leaching Vat; chromium gives stainless steel; brine gives magnesium, then titanium; drill head, plant casing, pumpjack, refinery; naphtha with a Catalyst Bed gives ethylene, then plastic, circuits and gloam resin; then vaults, ore plant, Cracking Tray, cells.

---

## 5. Oil: finding, surveying, drilling, pumping (`oil/`)

### 5.1 Fields

A field is worked out from the world seed, not from chunks, so **oil also exists in worlds and chunks made before 0.2**.

- `OilFields.fieldAt(ServerLevel, ChunkPos)`: the level is divided in cells of 12 x 12 chunks, each with at most one field. Random source: `RandomSource.create(mix(seed, dimension id hash, cellX, cellZ))`, values always drawn in the order below.
- Centre chunk at 3 to 8 within the cell on both axes, radius 1 or 2 chunks (distance between chunk centres <= radius + 0.5), so fields never cross a cell border.
- Chance 0.30 x `OIL_FREQUENCY`. The biome at the centre (`level.getUncachedNoiseBiome`, which never loads a chunk) must be in `#aetherworks:has_oil` (= `#minecraft:is_overworld`); in `#aetherworks:oil_rich` (deserts, badlands, oceans, swamps, `c:is_sandy`) the chance is x 1.8. Tag files are written by hand in `src/main/resources/data/aetherworks/tags/worldgen/biome`. Farwritten ages with overworld biomes get oil by themselves.
- Values: reserve 2,000 to 8,000 buckets (x radius share 0.7 or 1.3); flow 3 to 10 mB/t; depth 40 to 90 m; kind: 60% Plain (gas 10% of the oil), 25% Gassy (gas 40%), 15% Briny (brine 30% from the start).
- `OilFieldData extends SavedData` (`aetherworks_oil_fields`, one per level): fields that have been surveyed or drilled, with all values and `long extracted` in mB. Such a field is always read from here, so a changed setting never removes it. `OIL_RESERVE` is applied when read.
- A small cache (Long2Object, 512 cells, cleared on level unload) avoids asking the biome source again.

### 5.2 Finding

- **Tar seep** (feature `oil_seep`, in `oil/SeepFeature`): when the chunk that generates is the centre of a field, 12 to 24 `tar_sand` blocks replace the top layer of dirt, sand, gravel or stone within 5 blocks, on land or on the sea floor. Only in new chunks. Tar Sand: shovel, strength 0.8, slows like soul sand (speed factor 0.6), burns.
- **Ley Sounder** (`ley_sounder`, 200,000 aether buffer in `STORED_AETHER`, charged in a battery like the staff). Hold for 2 s, uses 5,000 aether, cooldown 5 s. Opens a map of 17 x 17 chunks around the player: every field in it with its kind, coloured by remaining pressure, the reserve in buckets, flow, depth, and wells drawing from it. If none is on the map it names the direction and distance of the nearest within 2 cells. Reading registers the shown fields in `OilFieldData`.
  - Server side only: `SurveyPayload(centre chunk, list of {chunk centre, radius, kind, reserve, left, flow, depth})`, at most 4 fields plus one direction. The client never computes fields, so nothing can be read out with an edited client.
  - Its recipe has no circuit, because circuits need oil.

### 5.3 Pumpjack

Fixed structure from `structure/FixedPattern`, 1 wide, 4 long, 3 high. Seen from the side, front at the left:

```
layer 3   .  .  .  .     must be empty (the beam)
layer 2   .  C  .  .
layer 1   W  C  C  P     W pumpjack, C plant casing, P plant port (any C in layer 1 may be a port, at most 2)
```

`oil/PumpjackBlock`, `PumpjackBlockEntity extends structure/PlantBlockEntity`. Buffer 100,000. Slots: 1 for Well Pipe, 2 upgrades, essence. Tanks 16,000 each, output only: crude oil, blight oil, petroleum gas, brine; input only: lubricant 4,000.

- **Drilling.** Needs a field under its own chunk, else status "No oil here". Drills 1 m in 10 t for 2,000 aether, and uses 1 `well_pipe` for every 10 m begun. No blocks are changed. `depth` and pipes used are saved. When it is broken it drops its slots and the used pipes; the well must be drilled again.
- **Pumping.** 60 aether/t. Total liquid each tick (kept as a remainder in 1/1000 mB): `flow x OIL_FLOW x pressure factor x well share x speed`.
  - `p = 1 - extracted / reserve`, at least 0. Pressure factor `0.25 + 0.75 p` while oil is left; 0.10 after that, for ever. With `oilDepletes` off, p is always 1.
  - Brine share of the liquid: `max(field brine, 0.6 x (1 - p))`. The rest is oil. Gas on top: gas share x oil.
  - Well share: n wells active in the field in the last 40 t together get 1, 1.5, 1.75, 1.75 ... times the flow, shared equally.
  - Only oil counts as `extracted`. An empty field therefore still trickles, and gives mostly brine for salt, magnesium and (1.0) lithium.
- **Stops** while the crude (or blight) tank or the brine tank is full. Gas that does not fit is burnt off at the wellhead with a small flame, corruption 0.3 a bucket.
- **Corruption.** 0.5 for 1,000 mB of oil. While its chunk has 450 or more corruption (the mutation stage) it brings up blight oil instead of crude.
- Essences: Terra SPARING_FIELD "Uses up the field 25% slower"; Gale FAST (+50% speed). Lubricant: 1 mB/s, +25% speed.
- **Look.** Block entity renderer draws beam, head and crank as boxes on one texture, turning with game time only while lit; static shape otherwise. Render box covers the structure.
- Comparator: remaining pressure, 1 to 15; 0 without a finished well.
- Its recipe uses nothing that comes from oil.

### 5.4 Edge cases

- Two pumpjacks in one tick: `OilFieldData.take(field, wanted)` runs on the server thread and returns what is left to take, so the sum never exceeds the reserve plus the trickle.
- Other end of the structure in an unloaded chunk: the structure keeps its state but does not tick unless every one of its chunks is ready.
- Dimension without `has_oil` biomes: no fields.
- Commands `/aetherworks oil here`, `/aetherworks oil set <buckets>` (operators), used by tests.

---

## 6. Structure framework (`structure/`)

The Aether Forge keeps its own classes; do not touch `multiblock/` apart from `SharedBlock`.

**Blocks** (`StructureContent`)

| Id | What |
|---|---|
| `plant_casing` | wall of pumpjack, refinery, ore plant |
| `plant_port` | way in and out for items, fluids and aether |
| `aetherglass` | clear wall for plants and vaults |

`aetherglass` is a plain block with hidden inner faces and no block entity; also nice for building. It lets light through and has light level 3.

**Classes**

- `StructureController` (interface): `boolean formed()`, `boolean contains(BlockPos)`, `Map<BlockPos, BlockState> missing()`, `List<PortMode> portModes()`, `items/fluids/energy(PortMode, Direction)`.
- `StructureIndex`: loaded controllers per `ServerLevel` in an identity map (added in `onLoad`, removed in `setRemoved` and on level unload). `changed(level, pos)` marks every controller whose area plus one block contains pos as due for a check. Called by `onPlace`/`onRemove` of all structure blocks. A level-tick handler runs at most two checks a tick.
- `FixedPattern`: layers of characters with a key, turned with the controller's facing, plus a variable middle part (used by the refinery). A key maps to a predicate and an example block, so "casing or glass or port" works. Every pattern names its own casing and port block. It must handle 7 x 7 x 7, because the node chamber (0.3) and the reactor (1.0) use this same class. `check` returns the misfits; works like `ForgePattern`, reads only loaded positions.
- `Cuboid`: finds the box of a vault (section 9).
- `PlantControllerBlock` (FACING, LIT) and abstract `PlantBlockEntity`: energy, upgrades through `machine/Upgrades`, essence, forming, save, `openMenu`, drops. Forming is saved; after loading it is only checked again once all chunks of the area are ready, so a structure over a chunk border does not flicker off.
- `PortBlock`/`PortBlockEntity implements SharedBlock`, one block entity type for all ports of all structures (`StructureContent.PORT_BE`, which later versions add blocks to through `BlockEntityTypeAddBlocksEvent`): finds its controller through the index, caches it until the index version changes. Wrench: step through the controller's `portModes()` (saved by id, shown in the action bar). `PortMode` is a record (id, item, fluid and energy views), not an enum, so later structures add their own. First mode is always "All". When a structure forms or breaks, the controller calls `level.invalidateCapabilities` for each port, so pipes notice.
- `StructureHelp`: sneak + use on an unfinished controller shows what is missing, with ghost blocks; as `ForgeAssembly`, for every `StructureController`.
- `EssenceCharge`: holds essence, uses and bonus for plants; same rules as in `MachineBlockEntity`.

**Rules for all structures**

1. All handlers return null or do nothing while not formed or while the controller's chunk is not ready. Contents stay in the controller.
2. Handlers check `isRemoved()`, since pipes may keep them for a moment.
3. Breaking the controller drops slots; fluids go through `Hazards.spill`; aether is lost, as with other machines. Vault controllers keep theirs (section 9).
4. A port that could belong to two structures belongs to the controller with the lowest `BlockPos.asLong`.

---

## 7. Oil refinery (`plant/`)

### 7.1 Shape

3 x 3 footprint, 5 to 14 high. Freely stackable: N tray layers, N from 3 to 12.

```
layer 0        CCC      C plant casing, E ember coil, R refinery controller (middle of the front)
               CEC
               CRC
layers 1..N    GGG      G casing, aetherglass or plant port
               GTG      T a tray: fraction, cracking or washing
               GGG
layer N+1      CCC      F flare stack or plant casing
               CFC
               CCC
```

At most N + 2 ports (layer 0 may hold ports too). N is read upwards from the coil: the first centre block that is not a tray must be the cap.

Blocks: `refinery` (controller), `ember_coil`, `fraction_tray`, `washing_tray`, `cracking_tray`, `flare_stack`. Recipes in 4.5. The first refinery needs only fraction trays; none of its parts comes from oil.

### 7.2 Working

Recipe type `aetherworks:refining` (`RefiningRecipe`: fluid input, `min_trays`, fluid outputs, corruption). The one with the highest `min_trays` that is <= the number of fraction trays F is used. Batch 100 mB of crude oil:

| F | Gas | Naphtha | Diesel | Lubricant | Residue | Sum |
|---|---|---|---|---|---|---|
| 3 | 10 | 20 | - | - | 60 | 90 |
| 4 | 12 | 23 | 25 | - | 35 | 95 |
| 5 to 7 | 13 | 25 | 33 | 6 | 20 | 97 |
| 8 or more | 14 | 27 | 37 | 8 | 14 | 100 |

- Speed 5 mB/t for each fraction tray (F = 8: 40 mB/t, four to eight wells). `work` accumulates; one batch each time it reaches 100, at most 4 batches a tick.
- Aether 20/t for each tray of any kind.
- **Cracking Tray**, each: 5 residue of the batch become 2 naphtha + 2 diesel + 1/10 coke. Trays without residue left do nothing.
- **Washing Tray**, at most 2 count: each uses 1/10 caustic soda dust a batch and gives 1/10 sulphur. Without caustic soda it does nothing. A dust is taken from the slot when the first tenth is needed, and the rest is saved. Tenths are saved as integers.
- Corruption 0.06 a batch, halved while at least one Washing Tray works; Ward Upgrades and Lumen (CLEAN) apply after that. Other essence: Ember FAST.
- One item input slot for caustic soda. Tanks: crude 16,000 + 2,000 for each tray; outputs 8,000 + 2,000 for each tray. Two item outputs (coke, sulphur). If N shrinks, tanks keep what they hold but take no more.
- A batch runs only if all its products fit. **Flare Stack**: gas that does not fit is burnt (corruption 0.2 a bucket), so gas never stops the refinery. Other products still can.
- Port modes: All, Input, Gas, Naphtha, Diesel, Lubricant, Residue, Items. Together with fact 5 (turning start) even a single "All" port works.
- At 5 mB/t of crude and F = 8, burning everything (residue made into diesel is extra) gives about 650 aether/t, less 60 for the pumpjack and 160 for the trays: about 430 net.

Screen `RefineryScreen` (own menu, 200 x 186): crude and caustic soda left, a drawing of the tower with its trays in the middle, five product gauges, three item slots, upgrades and essence tab, status line. Numbers above 16 bits are sent as two data values, as energy is now.

---

## 8. Large ore plant (`plant/`)

Fixed, 5 wide, 5 deep, 4 high. Controller `ore_plant` in the middle of the front in layer 1.

- Layer 0: 25 plant casings. Layer 3: 25 casings or aetherglass.
- Layers 1 and 2: the outer ring is casing, aetherglass or up to 8 ports; edges must be casing. Inner 3 x 3 in layer 2: empty.
- Inner 3 x 3 in layer 1: three lanes from front to back. Each lane holds `ore_drum`, then optionally `slurry_drum`, then optionally `leaching_rack`. At least one Ore Drum. The parts set the highest stage of that lane.

Recipes in 4.5.

**Working.** Recipe type `aetherworks:ore_plant` (`PlantRecipe`: ingredient, stage 1 to 3, result, byproduct nuggets for two raw, per item: count, water, acid fluid and amount, lubricant, sludge, energy; time for a batch). Generated for every `AetherMaterial.ores()` metal from the same constants as section 4 and from `material/Leaching`, so the ores of 0.3 and 1.0 join by themselves. Ingredient: raw or ore block of the metal.

| Stage | Result of one raw | Water | Acid | Lubricant | Sludge | Aether | Time for a batch of 1 to 64 |
|---|---|---|---|---|---|---|---|
| 1 Crush | 2 crushed | - | - | 1 | - | 1,200 | 200 t |
| 2 Wash | 3 dust | 1,200 | - | 2 | 150 | 14,400 | 600 t |
| 3 Leach | 4 dust and byproducts | - | 200 | 2 | - | 14,000 | 800 t |

Byproducts of a batch: `floor(raw x nuggets / 2)`, where nuggets is the figure for 4 crushed ore in `Leaching`.

Half the aether of the single machines, and a whole stack takes as long as one item, so it pays to wait for full stacks: button "Wait for full stacks" (off by default; a lane then starts at 64, or after 200 t without new items).

- 3 lanes work independently. 3 input slots, 18 output slots (a full batch of iron fills 4 with dust and 2 with nuggets), 2 upgrades, essence. The acid tank takes whichever acid the ores in the lanes need; lanes that need another acid wait.
- Tanks: water 128,000, two acid tanks of 16,000 that never hold the same acid, lubricant 8,000; out: sludge 64,000.
- **Start of a batch**: the lane picks the highest stage allowed by its parts, the "Stage" button and the fluids present; takes the whole stack out of the input slot into `lane.held`; fixes recipe, count and results (`SLURRY_YIELD` and `SLUDGE_AMOUNT` applied to the total, rounded down). Starts only if the results fit; the slots they need are reserved by counting all running lanes together.
- **During**: water, reagent, aether and sludge go in and out evenly: after tick t of T exactly `floor(total x t / T)` has been moved. Sums are `long` (stage 2 with 64 raw is 921,600 aether). If something is missing or the sludge tank is full the lane waits.
- **End**: results are placed, `held` cleared, in the same tick.
- Broken or controller removed while running: `held` drops as raw ore, full amount; fluids used so far are lost. So nothing can be copied, and no ore is lost.
- Saved lane data: held stack, recipe id, stage, tick, totals. If a data pack removed the recipe, `held` goes back to a free slot or drops.
- Essences: Terra RICH_LOAD "Gives 10% more dust" (rounded down, no more byproducts, one use for each batch), Lumen THRIFTY. A shard lasts 4 batches.
- Corruption: stage 2: 0.15 for each raw, stage 3: 0.05 (single Washer: 0.3, single Leaching Vat: 0.1).
- Port modes: All, Input, Results, Sludge.
- Look: drums turn while their lane works. One block entity renderer on the controller, seen through aetherglass; nothing is drawn if no wall block is aetherglass.

---

## 9. Giant tanks and batteries (`vault/`)

### 9.1 Blocks

| Id | What |
|---|---|
| `vault_casing` | walls and edges of both |
| `tank_controller` | screen and memory of a tank |
| `battery_controller` | the same for a battery |
| `vault_valve` | fluid port |
| `battery_terminal` | aether port |
| `charge_cell` | 2,500,000 aether |
| `dense_charge_cell` | 10,000,000 aether |

Recipes in 4.5.

A tank holds 64,000 mB for each inner block. A battery holds the sum of its cells; inner blocks may be air or cells in any mix, at least one cell. (An Aether Battery holds 1,000,000.)

### 9.2 Shape

Any box from 3 x 3 x 3 to `maxVaultSize` on each side. Edges and corners: vault casing. Faces: casing, aetherglass, valves or terminals, controllers. Inside: air (tank) or air and cells (battery). The controller sits in a side, top or bottom face, facing out (it has all six facings), never on an edge.

`Cuboid.find(level, controller, facing, max)`: step one block inwards; from there move along each of the six directions until a shell block is met; that gives the inner box; then check every inner block and all of the shell. Stops at the first misfit and reports it for the help display. Cost is one look at each block, at most 32,768; run only when `StructureIndex` says something changed, plus once every 600 t (offset by position) to catch pistons and commands.

32 is the hard limit because 30^3 x 64,000 = 1,728,000,000 mB still fits the `int` of NeoForge's fluid handlers. Energy is a `long`; the energy handler reports `min(value, Integer.MAX_VALUE)` for both stored and maximum, and never says "full" while there is room.

### 9.3 Contents

**The controller holds the contents, nothing else does.** So there is exactly one copy, saved with one block entity.

- **Wall broken**: the structure is no longer whole, handlers close, contents wait in the controller ("Sealed: 812,000 mB"). Repairing it opens it again. No spill, no corruption.
- **Controller broken**: the item keeps the contents (data components `aetherworks:fluid` and the new `aetherworks:stored_energy` as long), as the Portable Tank does; also for creative players and explosions (blast resistance 1200, and its loot has no explosion condition). An item with contents does not stack and has no fluid or energy capability, so it is not a portable tank to pump from.
- **Smaller than before**: it may hold more than its size. Then it only gives, until it is below its capacity.
- **Merging two tanks**: when a box has several controllers, the one with the lowest `BlockPos.asLong` leads. If all contents are the same fluid (or empty) and the sum fits an `int` (for batteries: a `long`), they move to the leader in one step on the server thread: leader set first, others cleared, all marked for saving in the same tick. The others then show the same screen. With different fluids the structure does not form: "Two different fluids: water, diesel".
- **Splitting**: a leader keeps everything; the other controllers are empty.
- **Unloaded part**: handlers work only while the controller's chunk is ready. A valve in a loaded chunk whose controller is not loaded does nothing.
- Shift-click on the gauge throws the fluid away, after the confirmation that machines use now, through `Hazards.spill` (corruption is capped at the chunk's maximum anyway).

### 9.4 Valves, terminals, comparators, looks

- `vault_valve` and `battery_terminal`: wrench steps Both, In, Out. Terminals set to Out also push up to 50,000 aether/t to the block in front, as the battery does. Valves do not push; pipes extract. Limit for each terminal 50,000/t; valves have none.
- Comparator on controller, valve and terminal: 0 empty, 15 full, computed as in the Portable Tank.
- Sync: no payload of its own; the controller's update packet with box, fluid, amount; sent when the drawn level changes by 1/128 of the height or the fluid changes, at most every 10 t.
- `VaultRenderer`: only for tanks with at least one aetherglass. The client lists the glass positions once for each new box. Draws fluid quads behind glass only, plus the surface if any glass is above it, 1 x 1 tiles; gases as in 2.5. `getRenderBoundingBox` is the box; `shouldRenderOffScreen` true. Batteries: cells are ordinary blocks with a glowing strip; no renderer.
- Screen: gauge, contents, capacity, size, flow in and out over the last second, number of valves.

---

## 10. Conveyor belts (`belt/`)

### 10.1 Blocks

| Id | Speed |
|---|---|
| `conveyor_belt` | 16/256 block a tick (1.25 blocks/s, up to 80 items/s) |
| `fast_conveyor_belt` | 32/256 (2.5 blocks/s, up to 160 items/s) |
| `belt_loader` | moves a pile every 4 t |
| `belt_splitter` | belt speed of its input |
| `belt_sorter` | as above |

Recipes in 4.5. Tag `aetherworks:belt_material`: leather, dried kelp block, rubber sheet.

Belts need no aether, because the first one belongs to Tier 1. Belts and Loaders are available from the start; rubber and aluminium make belts cheaper. Splitters and Sorters are Tier 2 but need no oil.

State: `FACING` (4, direction of travel), `SHAPE`: STRAIGHT, LEFT, RIGHT, UP, DOWN. LEFT and RIGHT are corners: nothing feeds from behind and exactly one side does. Set in `updateShape` from the neighbours; slopes are set by the player and never change by themselves. Height 5 pixels.

- **Next belt** `next(pos)`: UP: one step forward and one up. Otherwise one step forward; if there is no belt that accepts, one forward and one down if that is a DOWN belt with the same facing. A belt accepts from behind and from both sides, never from its front. Slopes accept only from behind.
- **Placing**: facing the player's look; against the front or back of a belt it continues that belt; on the front of a belt one higher or lower it becomes a slope. Wrench: turn; sneak + wrench: STRAIGHT, UP, DOWN. Holding a belt and using it on a belt's end places the next one, so lines are quick to build.
- **Vertical transport** is left to slopes and item pipes.

### 10.2 Items on belts

`BeltBlockEntity` (no ticker): `List<Pile>` of at most 4, front first. `Pile`: `int id` (session only, not saved), `ItemStack` (1 to 16 items), `short pos` 0 to 255. Piles are at least 64 apart, also across the border to the next belt.

`BeltEngine` (one for each level, server and client run the **same** code):

- Belts are grouped in **chains**: follow `next` while the target is loaded and this belt is its feeder from behind or round a corner. Rebuilt for the affected belts when one is placed, removed, changed, loaded or unloaded. A ring is cut at the belt with the lowest `asLong`. Splitters and sorters are links of a chain with several exits, so chains end there.
- Each tick, for each **awake** chain, from its end to its start, for each belt front to back: `pos = min(pos + speed, limit)`, limit = position of the pile ahead - 64, or the entry gap of the next belt. A pile that reaches 256 moves to the next belt with `pos - 256`. Front first means that full lines move together with no gaps.
- **Side feeding**: enters at 128 if there are 64 free on both sides, else waits. Piles coming from behind have the right of way every other time (a bit in the block entity), so neither side starves.
- **Sleeping**: a chain in which nothing moved sleeps. It is woken by an insert, a removed pile, a topology change, or its exit (below). Empty and jammed lines cost nothing.
- **Exit into a block**: if the last belt has no next belt, the block in front is asked for an item handler through `BlockCapabilityCache`. The pile is offered with `insertItemStacked` for real, and shrinks by what was taken: no simulate-then-insert, so nothing can be lost or doubled between the two. After a refusal it tries again after 8 t; the capability listener and `neighborChanged` wake it at once. Machine side settings apply, because it uses the same `itemView`.
- With no belt and no inventory ahead, piles stop at the end. They never fall off, which would create item entities by the thousand.

**Saving**: piles are saved with their belt. A pile moves between two lists within one tick and both belts are marked. A belt whose next chunk is not loaded treats it as blocked. Breaking a belt drops its piles. Items that do not stack travel as piles of one.

**Creatures and dropped items**: anything standing on a belt is carried at belt speed (not while sneaking; switch `beltsMoveCreatures`). A dropped item that touches a belt with a free spot becomes a pile: at most 16 are taken from the stack, the entity shrinks by exactly that.

### 10.3 Loader, splitter, sorter

- **Loader**: takes from what is behind it, gives to what is in front. Either may be a belt, an inventory or a pipe. So the same block loads belts from a chest, and takes chosen items off a passing belt into a machine. Buffer: one pile. Filter of 9 samples with allow/block and exact/item, pile size 1, 4, 8 or 16, redstone always/with/without. When taking from a belt it takes the first matching pile that passes the middle of the belt. Behind and sides accept items from pipes and hoppers (item capability, insert only, into the buffer).
- **Splitter**: from behind to front, left and right in turn, skipping what is blocked or missing. Wrench: "Even" or "Front first".
- **Sorter**: 3 exits, 6 samples for each, and "Everything else" for each. Order: exits whose filter matches, in turn; else exits marked "everything else"; else it waits. A blocked matching exit waits too, so items never end up in the wrong place. Default: front is "everything else".
- Splitter and Sorter are belts of one block length with a decision at position 128.
- Filters are ghost slots as in `ConduitMenu` (the sample is a copy, `clicked` is overridden). Menus: `LoaderMenu`, `SorterMenu`; common part `belt/GhostSlots`.

### 10.4 Next to pipes

**Belts, splitters and sorters offer no item capability.** Item pipes default to "insert", and a pipe laid along a belt would otherwise connect to every piece and pour its items onto it. Pipes connect to Loaders only. So pipes and belts can run side by side, over and under each other.

### 10.5 Keeping clients right

The client runs the same engine, so ordinary movement needs no packets.

- `BeltEventsPayload(section, list)`, at most one for each 16 x 16 x 16 section and tick, to players tracking the chunk and within 80 blocks. Events: ADD (belt, id, pos, stack), REMOVE (id, belt), SHRINK (id, count), MOVE (id, belt, pos: decided by a splitter or side feeding).
- A section that comes into range is sent whole. After that every occupied belt within range is sent whole once in 200 t, spread over the ticks. The client applies differences under 32 units by moving a little faster or slower, larger ones at once.
- The client never moves a pile past an exit that the server decides (inventory, splitter, sorter, side feeding): it waits there for the event.
- Piles on a belt whose block is not known yet are kept for 20 t, then dropped from view.
- Expected traffic with 2,000 full belts in view and 40 inserts a second: under 25 KB/s.

### 10.6 Drawing (`client/belt/`)

- The belt itself is an ordinary block model with an animated texture (one for each speed). No block entity renderer, so thousands cost no more than stone.
- `BeltItemRenderer` on `RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES`: goes through the client's belts by chunk section, skips sections outside the frustum or `beltItemDistance`, and writes all piles into shared buffers. It uses the event's level and camera, so it also works in worlds drawn through portals.
  - Up to `beltModelDistance`: the item's baked model. Block items always use their model (few quads).
  - Farther: one flat quad with the item's sprite lying on the belt. Generated item models have well over a hundred quads each, so this is the main saving.
  - Items with their own renderer (chests, shields, tridents): real rendering for the nearest 64 in a frame, a flat quad for the rest.
  - At most `beltItemLimit` in a frame, nearest sections first. Light is read once for each belt. 1, 2 or 3 copies for piles of 1, 2 to 8, 9 to 16.
  - Positions are interpolated with the partial tick; slopes and corners by formula in `BeltPath.point(shape, pos)`, which server and client share.
- Models are cached by item and components in a map cleared on resource reload.

### 10.7 Speed targets

- Server: 4,000 belts with 16,000 moving piles under 1.5 ms a tick on this PC; the same jammed under 0.05 ms.
- Client: 2,000 belts with 8,000 piles in view: less than 15% lower frame rate than without the items, with Sodium.
- `/aetherworks belts bench <n>` (development only, not in the released jar's help) builds a loop and prints the time.

---

## 11. Corruption: summary of new sources

| Source | Amount |
|---|---|
| Pumpjack | 0.5 for 1,000 mB of oil; 0.3 for a bucket of gas burnt off |
| Refinery | 0.6 for 1,000 mB of crude; half with washing |
| Flare Stack | 0.2 for a bucket |
| Fuel Engine | 0.2 to 0.4 for a bucket; blight oil 8 |
| Ore plant | 0.15 (washing) or 0.05 (leaching) for each raw |
| Leaching Vat, Reactor, Electrolyser | figures in `design_materials.md` |
| Spills | table in 2.5 |

Example to check in play: one well at 5 mB/t gives 360 buckets of oil an hour. That causes about 180 (well) + 216 (refinery) + 100 (engines) = 500 corruption an hour, before washing, Ward Upgrades and natural fading (72 an hour in each corrupted chunk, plus a share). A Purifier removes 2 a second (7,200 an hour) while it has aether, so one is plenty; without any the chunk reaches the mutation stage in about an hour and the well turns to blight oil. Corruption turned off: all of it is skipped by `Corruption.enabled()`.

---

## 12. Guide, advancements, JEI

**Guide chapters** (one class each, text in the builder's `FeatureData.lang`, keys `guide.aetherworks.<chapter>.*`):

- `chemistry`: gases are fluids; which electrode, sieve or bed does what; one machine for each product; the acid stage with its byproducts and its yield computed by a new `GuideBook.dustPerRawLeached`; plastics; engine fuels as a list made from the data map.
- `oil`: seeps, Ley Sounder, pumpjack layers, depletion, brine, corrupted wells.
- `plants`: refinery layers (uses `Layers`), trays and what each count of trays gives, flare; ore plant layers and stages.
- `vaults`: building a box, windows, valves, what happens when it breaks, merging, cells.
- `belts`: placing, slopes, corners, feeding machines, loader, splitter, sorter, side by side with pipes.

Change in existing text: "All nine ores" becomes "All ores"; one line for each new ore; new machine keys for the six machines of 2.1; upgrade text for the Ward Upgrade.

`GuideBook.Layers` draws 3 x 3 only. Foundation adds a `width` and `depth` to `Layers` (default 3) and scales the cells; the ore plant needs 5 x 5, the pumpjack 1 x 4, the reactor of 1.0 needs 7 x 7.

**Advancements** (id `progress/...`; none after `hollow_engineer`, and the path to the boss stays as the test expects):

| Id | Parent | Title | Asks for |
|---|---|---|---|
| belt | machine_frame | Moving Along | conveyor belt |
| sorter | belt | A Place for Everything | sorter |
| reactor_chem | infuser | Mixed Results | Chemical Reactor |
| acid | reactor_chem | Acid Test | sulphuric acid bucket |
| byproduct | acid | Nothing Wasted | chromium nugget |
| stainless | byproduct | Spotless | stainless steel ingot |
| titanium | stainless | Light and Strong | titanium ingot |
| sounder | infuser | Deep Listening | Ley Sounder |
| oil | titanium | Black Gold | crude oil bucket |
| refinery | oil | Boiling Point | Refinery, Ember Coil, fraction tray (goal) |
| plastic | refinery | Noble Plastic | polyethylene sheet |
| engine | refinery | Internal Combustion | Fuel Engine |
| ore_plant | plastic | Bulk Order | ore plant controller (challenge, 100 experience) |
| giant_tank | plastic | Think Big | tank controller |
| giant_battery | plastic | Fully Charged | battery controller, dense charge cell (goal) |
| phlogiston | engine | Fire Without Smoke | phlogiston canister (goal) |

This list replaces the 0.2 advancements in `design_materials.md` section 10.

**JEI**: categories Refining, Ore Plant, Engine Fuel; clickable arrows in the new screens; sides of belts and wells explained with ingredient info for crude oil, brine, blight oil and tar sand.

---

## 13. Who builds what

See `design_order.md`. The class lists below stay valid.

**Class lists**

- `structure/`: StructureContent, StructureController, StructureIndex, FixedPattern, Cuboid, PlantControllerBlock, PlantBlockEntity, PortBlock, PortBlockEntity, PortMode, StructureHelp, EssenceCharge, Plant.
- `oil/`: OilContent, OilField (record), OilFields, OilFieldData, OilCommand, SeepFeature, TarSandBlock, LeySounderItem, SurveyPayload, PumpjackBlock, PumpjackBlockEntity, PumpjackMenu. Client: SurveyScreen, PumpjackRenderer, PumpjackScreen.
- `plant/`: PlantContent, TrayBlock (enum FRACTION, WASHING, CRACKING), FlareBlock, RefineryPattern, RefineryBlockEntity, RefineryMenu, RefiningRecipe, OrePlantPattern, OrePlantBlockEntity, Lane, OrePlantMenu, PlantRecipe. Client: RefineryScreen, OrePlantScreen, DrumRenderer.
- `vault/`: VaultContent, VaultShellBlock, VaultControllerBlock, VaultBlockEntity (abstract), TankVaultBlockEntity, BatteryVaultBlockEntity, VaultPortBlock, VaultPortBlockEntity, CellBlock, VaultMenu. Client: VaultScreen, VaultRenderer.
- `belt/`: BeltContent, BeltBlock, BeltShape, BeltPath, BeltBlockEntity, Pile, BeltEngine, BeltChain, BeltLinks (next, feeders), BeltDeviceBlock and BlockEntity, SplitterLogic, SorterLogic, LoaderBlock, LoaderBlockEntity, GhostSlots, LoaderMenu, SorterMenu, BeltSync, BeltEventsPayload, BeltSectionPayload. Client: BeltClient, ClientBelts, BeltItemRenderer, BeltModelCache, LoaderScreen, SorterScreen.

`BeltPath`, `BeltChain` and the movement step take plain values, no `Level`, so they can be tested without a world.

---

## 14. Tests

Existing arenas: 9 x 6 x 9 and 17 x 12 x 17. Add `arena_tall` 17 x 20 x 17 in `tools/make_test_arena.py` (F). All tests assume Challenging, as now.

**Foundation**: all old tests; the tests of `design_materials.md` section 9; three products through one pipe; ports of one structure are one owner; Drain and bucket hazards; engine: aether for a bucket equals the table, saved mid-unit and loaded gives the same total; 0.1 machine data loads.

**Structures**: forming in all four directions; one wrong block; ports open and close with pipes attached; port in another chunk; help lists exactly what is missing.

**Chemistry**: one job of each new recipe; the whole acid stage from two raw iron: exactly 8 dust and 4 chromium nuggets, 400 acid used, no sludge; wrong electrode does nothing; coke does not match the ordinary steel recipe; no aether gain from water at Relaxed with every upgrade and essence; vat at `SLURRY_YIELD` 1.25; RICH_SPIN; SPARING ignores fluids other than Liquid Aether.

**Oil**: same seed gives the same fields, another dimension others; fields never cross cells (10,000 cells); changing the frequency keeps a drilled field; drilling uses the right pipes and drops them; output over 1,000 t equals the formula within 1 mB; two and three wells share; depletion to 0 then trickle; `oilDepletes` off; blight oil in corrupted land; save and load mid-drill; full tanks stop it; survey reports what the code says.

**Refinery**: 3 to 12 trays; the output table for F = 3, 4, 5, 8; mass never above the input; cracking and washing; missing caustic soda; blocked product stops, gas with a flare does not; shrinking while full; port modes.

**Ore plant**: yields of all stages equal the single-machine chain for every ore; 64 raw in one batch; exact sums of water, acid, aether, sludge and byproducts; a battery or tank with contents is refused in crafting; three lanes that compete for output slots; pause and resume; broken halfway: 64 raw back, no dust; save and load halfway; recipe removed.

**Vaults**: 3 x 3 x 3, uneven box, maximum size; wrong edge, hole, block inside; fill, break a wall, repair: same amount; break the controller and place it in a smaller box: gives only; merge two (same fluid, different fluids, sum too large); battery above the int limit; valve modes; comparator; pipe from an Out valve into an In valve of the same tank moves nothing; box over a chunk border; explosion.

**Belts**: a pile travels 10 belts in the expected ticks; corners, both slopes, rings; a full line moves without gaps and a jammed one sleeps (counter); side feeding is fair; feeding a Crusher, a full chest, a machine side set to Off; loader from chest, from belt with filter, into a machine, from a pipe; splitter shares 90 items 30/30/30, with one exit blocked 45/45; sorter never sends a wrong item; no pipe connects to a belt; break, save and load: item count always the same (random test: 60 belts, 5 inserts, 2,000 t, blocks removed and placed, count of all items constant); next chunk not loaded; client engine and server engine give the same positions after 1,000 t with the same events; dropped items picked up once.

**Guide and data**: new chapters pass `everyGuideTextExists`; recipes shown exist; `everythingCanBeObtained` with the new rules (pumpjack gives crude, gas, brine, blight oil; tar sand is mined; Refining and Ore Plant recipes are followed).

**In the client, by hand**: every screen; pumpjack and drums moving; fluid and gas behind windows; 2,000 belts with Sodium; a 24 x 24 x 24 tank; belts seen through an Immersive Portal; joining a dedicated server in the middle of a running factory; Jade and JEI.

---

## 15. Order of cuts if something is too big

The user has agreed to simpler versions that are reported. Cut in this order: drum animation in the ore plant; Ley Sounder map (keep text: nearest field and its values); two- and three-well sharing (every well the full flow); items beyond `beltModelDistance` not drawn; bent items on corners. Never cut: conservation rules, sealed vaults, sleeping chains, the sync of belts.

## 16. Open points

1. **Balance is calculated, not played.** Check first: aether from one well (about 430/t net; an Aether Burner gives 40/t), corruption an hour (section 11), acid supply (one well with one or two Washing Trays gives 6 to 12 sulphur a minute, enough to leach about 15 to 30 raw a minute; mined sulfur adds to that).
2. **New ores need new chunks.** Aluminium, salt and the three essence crystals each have a second source. Sulfur, titanium, tungsten and fluorite do not: without sulfur there is no gasket and no Chemical Reactor, without the others no drill head and no oil. In an old world the player must visit unexplored Nether, sea, forest and mountain chunks. Oil itself does not have this problem. Tell the user.
3. The **exact effect of Sodium 0.8.15 on `AFTER_BLOCK_ENTITIES` drawing** was not tested. Builder B should draw one test quad with the user's Sodium on the first day. Fallback: a block entity renderer on every eighth belt that draws for its neighbours.
4. **Tick order**: `StructureIndex` and `BeltEngine` run in `LevelTickEvent.Post`. Machines have ticked by then, so inserts arrive one tick later. Harmless, but tests must allow it.
