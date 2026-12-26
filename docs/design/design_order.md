# Aetherworks 0.2, 0.3, 1.0: who builds what, in what order

Paths are relative to `src/main/java/com/aetherworks` unless they start with `tools/` or `src/`. M = `design_materials.md`, D2 = `design_02.md`, D3 = `design_03_10.md`. If the files differ: M decides materials, machine recipes and parts; D2 and D3 decide features; this file decides ownership and order.

## 1. Rules for every version

1. **Groundwork first, by one builder.** It ends with all old tests passing and one commit. Feature packages start after that commit.
2. **Each file has one owner per version.** A builder who needs a change elsewhere asks the coordinator, who makes it. No builder edits "just one line" of a shared file.
3. **Shared files**, edited only by Groundwork, afterwards only by the coordinator:
   `Aetherworks`, `material/AetherMaterial`, `Form`, `MaterialKind`, `PartItems`, `registry/*`, `machine/*`, `network/*`, `structure/*`, `fluid/ModFluids`, `Hazards`, `AetherBucketItem`, `DrainHandler`, `config/*`, `recipe/*`, `ritual/*`, `datagen/DataGen`, `FeatureData`, `Job`, `Steps`, `MachineData`, `MaterialData`, `GuideData`, `guide/GuideBook`, `client/MachineScreen`, `MachineClient`, `TankRenderer`, `client/jei/AetherJeiPlugin`, `JeiFeature`, `gametest/GuideTests`, `Progress`, `ProgressRule`, `MachineTests`, `tools/texlib.py`, `tools/generate_textures.py`, `tools/make_test_arena.py`, `gradle.properties`, changelog.
   Exceptions are named in the tables below.
4. **Hooks instead of edits.** Groundwork creates a compiling stub of every class that a shared file names (`XContent`, `XData`, `XChapter`, `XJei`, `XProgress`, `XClient`). The feature builder then fills it and owns it.
5. **A feature package owns** its Java package, `client/<name>`, its `datagen/XData` (models, loot, tags, its crafting recipes from the tables, language, advancements), guide chapter, JEI class, `gametest/XTests` and `tools/textures/<name>.py`.
6. **Generated files** (`src/generated`, `en_us.json`, `tools/` output) are made and committed only by the coordinator. A duplicate language key stops `runData`, so keys start with the feature's name.
7. **Low memory.** One Gradle run at a time, only by the coordinator. `tools/check.sh <own folder>` needs no Gradle but up to 700 MB, so also one at a time. Two or three builders at once is the sensible limit.
8. **End of each version**, by the coordinator: `runData`, textures, all game tests with Modular Arms `none`, `core`, `all`; a look at every new screen in the sandbox client; a world of the version before opens with nothing missing; then version number, changelog and jar.

If a package fails its tests or proves too big, use the cut lists (D2 section 15, D3 section 11) and report it. The others do not wait.

---

## 2. Version 0.2 "Industry"

```
G1 Materials -> G2 Machines, hooks, structure base -> A Chemistry
                                                   -> B Oil       
                                                   -> C Plants
                                                   -> D Vaults
                                                   -> E Belts
                                                   all -> Finish
```

### Groundwork (one builder, two commits)

**G1 Materials.** `AetherMaterial` (35 rows of M 2.1), `MaterialKind`, `Form`, `registry/MaterialItems`, `fluid/ModFluids` (looks, material fluids), `material/PartItems` (all parts and plain items of M 5 for 0.2, `coke`, `coke_block`, `ward_upgrade`), `material/Leaching`, `datagen/MaterialData`, `FluidData`, `tools/materials_java.py` and the two tools that use it, `tools/textures/materials.py` and `fluids.py`, the loops over all materials in the tests (M 1.4, M 9). Done when old tests pass and every new item has a texture, name and tag.

**G2 Everything else shared**, in this order:
1. `machine/`: six rows, `catalyst`, `Kind.ENGINE`, `Upgrades`, Ward Upgrade, ingredient sets (M 7.4), essence rules (D2 2.1 to 2.3).
2. `network/`: `SharedBlock`, `tankTurn` (D2 2.4). `fluid/OilFluids`, `Hazards`, `TankRenderer` (D2 2.5).
3. `config/`: all knobs and switches of 0.2, the client file (D2 2.6).
4. `structure/` with tests `StructureTests`, blocks `plant_casing`, `plant_port`, `aetherglass`, `datagen/StructureData`, `client/StructureClient` (D2 6). Must handle 7 x 7 x 7.
5. Hooks and stubs (D2 2.7), `Layers` with width and depth, `arena_tall`.

Done when an empty test structure forms, breaks and pipes through its port, and all stubs compile.

### Packages

| | A Chemistry | B Oil | C Plants | D Vaults | E Belts |
|---|---|---|---|---|---|
| Read | M 3 to 5, 8, 9; D2 4.2 to 4.4 | D2 5 | D2 7, 8 | D2 9 | D2 10 |
| Code | - | `oil/` | `plant/` | `vault/` | `belt/` |
| Client | - | `client/OilClient`, `client/oil/` | `client/PlantClient`, `client/plant/` | `client/VaultClient`, `client/vault/` | `client/belt/` |
| Data | `ChemistryData`, `AlloyData`, `PartData`, `WorldgenData` *, `ModularArmsData` * | `OilData` | `PlantData` | `VaultData` | `BeltData` |
| Guide, JEI | `ChemistryChapter`, `EngineJei` | `OilChapter` | `PlantChapter`, `PlantJei` | `VaultChapter` | `BeltChapter`, `BeltJei` |
| Tests | `ChemistryTests`, `MaterialTests`, `EngineTests`, `WorldgenTests` *, `ModularArmsTests` * | `OilTests`, `OilProgress` | `PlantTests`, `PlantProgress` | `VaultTests` | `BeltTests` |
| Tools | `tools/generate_modular_arms.py` *, `textures/chemistry.py` | `textures/oil.py` | `textures/plants.py` | `textures/vaults.py` | `textures/belts.py` |
| Also owns | `compat/` Modular Arms hooks *; crafting of the five machines and the Fuel Engine | Ley Sounder, tar sand; its seep feature lives in `OilData`, not in `WorldgenData` | trays, flare, drums, racks | cells | tag `belt_material` |

\* existing shared file, lent to this package for this version.

**Dependencies.** All packages need G1 and G2 only. They test with items from `/give` or the test's own code, not with each other's recipes. `OilProgress` and `PlantProgress` make `everythingCanBeObtained` pass, so that test and `everyMaterialHasTwoUses` may fail until the Finish step.

**Order with three builders:** A, B and E first (E is the largest and least certain; its first day is the Sodium drawing test), then C and D.

**Finish (coordinator).** Turn the last two tests on; play oil from seep to full refinery once; check that the Modular Arms JSON is regenerated.

---

## 3. Version 0.3 "The Network"

```
G Groundwork -> A Archive storage -> B Autocrafting
             |                    -> C Archive screens
             -> D Node chamber
             -> E Tarnish world -> F Creatures and Wellmaw
                                 all -> Finish
```

### Groundwork (one builder)

1. Materials of M 2.2 with their fluids, `PartItems` for 0.3, `Leaching` rows, textures, tests, as G1 did.
2. D3 0.3, items 1 to 7. `ritual/RitualEffects` is a registry, so later packages do not edit the altar.
3. `FeatureData` registry hooks for biomes, noise, dimensions, structures (D3 0.2).
4. Knobs of 0.3 and the new config sections `archive` and `tarnish` (D3 10), **in the same commit**.
5. `Corruption.base(level, pos)` returning 0, called wherever the level decays or is cleansed. The Tarnish package supplies the real values through a registered function. So `corruption/*` needs no second owner.
6. `NodeGenerator`: odds per biome tag through a small table that the Tarnish package adds to.
7. `archive/Archive`, `ArchiveKey`, `Listener`, `JobBoard`, `Provider` as interfaces (D3 2.11), plus an in-memory `TestArchive` in `gametest/`. B and C build against it at once and need not wait for A.
8. Chemistry of the version: `ChemistryData`, `AlloyData`, `PartData`, `ModularArmsData`, `WorldgenData`. Done by the groundwork builder **after** the commit that frees the others.
9. Stubs for all classes below.

### Packages

| | Read | Code | Data, guide | Tests |
|---|---|---|---|---|
| **A Archive storage** | D3 2.1 to 2.5 | `archive/` except the parts of B and C, `archive/block/` (Heart, Shelf, Intake, Dispatcher, Annex), `CellStore`, commands | `ArchiveData`, `ArchiveChapter` | `ArchiveTests` |
| **B Autocrafting** | D3 2.7 to 2.10 | `archive/craft/` with the Foreman, Assembler, Planning Core blocks | `CraftData`, `CraftChapter` | `CraftTests` |
| **C Archive screens** | D3 2.6 and the preview and job screens | `archive/menu/` with both desks and Pocket Archive, packets, `client/archive/`, `client/jei/ArchiveTransfer` | `DeskData` | `DeskTests` |
| **D Node chamber** | D3 3 | `chamber/`, `client/chamber/` | `ChamberData`, `ChamberChapter` | `ChamberTests` |
| **E Tarnish world** | D3 4.1 to 4.3, 4.5 | `tarnish/`, `tarnish/world/`, `client/tarnish/`, `compat/farwritten/`, `tools/structures/` | `TarnishData`, `TarnishChapter` | `TarnishTests` |
| **F Creatures and Wellmaw** | D3 4.4, 4.6 | `entity/tarnish/`, `client/tarnish/entity/`, blocks `well_seal`, item `well_offering` | `TarnishMobData`, `WellmawChapter` | `WellmawTests` |

Each also owns `tools/textures/<name>.py`.

**Dependencies**
- B and C code against the interfaces. They join A when A's Heart runs; then their tests also run on the real archive.
- F needs only registry names from E (biome keys, `tarnstone`): the groundwork stubs declare them in `tarnish/TarnishKeys`. The boss arena template belongs to E; F gives E the seal's position and size of the arena first. F tests in an ordinary arena.
- E owns the four Tarnish ore features and the ichor pool, in `TarnishData`.
- D needs `structure/` from 0.2 and `NodeContents` from the groundwork, nothing else.
- Blueprint recipes in the desk need `BlueprintData` (record and component), which the groundwork puts in `archive/craft/`.

**Order with three builders:** A, D, E; then B, C, F. E should start early: the terrain needs several looks in the client.

**Finish.** One full loop by hand: store, order an item over three machines, break one machine halfway, cancel; open the Tarnish, close the entrance, come back; open a 0.2 world. Try the waybook in a Farwritten frame and report, whatever comes out.

---

## 4. Version 1.0 "Ascendance"

```
G Groundwork -> A Reactor ------------> B Final boss -> E Balance and release
             -> C Ascendant gear -------------------------^
             -> D Everwell -------------------------------^
```

### Groundwork (one builder)

0. Write `data/aetherworks/ids_0_3.txt` from the 0.3.0 jar, in the form of `ids_0_2.txt`, and test it in `MachineTests`. The switches that let tests pass while a version was unfinished (`INDUSTRY_UNFINISHED`, `NETWORK_UNFINISHED`) are gone: all of 0.3 is always checked. If 1.0 needs such a switch, let it excuse only what is missing from `ids_0_3.txt` and materials of 1.0, and remove it in the Finish step.
1. Materials of M 2.3, `PartItems`, `Leaching`, textures, tests; `ChemistryData`, `AlloyData`, `PartData`, `ModularArmsData`, `WorldgenData` (End ores).
2. `RitualRecipe.Effect` gains `ASCEND`, `EVERWELL` at the end. Ritual recipe classes keep their format, so old data loads.
3. `machine/`: `chronal_upgrade` (M 5). `Hazards.cleanse` for panacea.
4. `reactor/ReactorAccess` interface: `runningNear(level, pos, radius)`, `takeEnergy(amount)`, with a fake for tests. B and D need no more of the reactor.
5. Knobs of 1.0 and sections `reactor`, `equipment` together. `ReactorModel` test first, since it has no Minecraft types.
6. Stubs; plain items `unfinished_plate`, `godspark`.

### Packages

| | Read | Code | Data, guide | Tests |
|---|---|---|---|---|
| **A Reactor** | D3 6 | `reactor/`, `client/reactor/` | `ReactorData`, `ReactorChapter` | `ReactorModelTests`, `ReactorTests` |
| **B Final boss** | D3 7 | `finale/`, `entity/finale/`, `client/finale/`, arena template | `FinaleData`, `FinaleChapter` | `FinaleTests` |
| **C Ascendant gear** | D3 8 | `equipment/ascendant/`, `client/ascendant/`, `compat/curios/` | `AscendantData`, `AscendantChapter` | `AscendantTests` |
| **D Everwell** | D3 9 | `everwell/`, `client/everwell/`, ingredient type `everwell_node` | `EverwellData`, `EverwellChapter` | `EverwellTests` |
| **E Balance and release** | D3 10 | `tools/balance.py`, no Java package | changelog, guide's last page | whole suite |

**Dependencies.** A, C and D can run together from the start. B needs the interface only and joins A for one shared test (the ritual takes 2,000,000 aether from a real reactor). D is small: the same builder can take C and D. E starts when all others are in; it changes numbers only in data and knobs, through the coordinator.

**Finish.** Meltdown with block damage on and off, with a restart in the middle; both bosses on all three presets; full set and flight in survival; worlds from 0.1, 0.2 and 0.3 open; dedicated server with two clients.

---

## 5. Order of progress in survival (checked by script)

All recipes in M 5, D2 4.5, D3 1.1 and D3 5 were read by a script that starts with 0.1 items and ores and applies recipes until nothing new appears. In every version, everything can be reached.
The script takes structures, bosses and the Tarnish as working once their blocks and keys can be made, and does not include the pedestal lists of `open_rift`, `ascend` and `everwell`. Those were checked by hand.

- 0.2: gasket (sulfur, slime) > Chemical Reactor > Electrolyser, Air Separator, Leaching Vat > acid > chromium > stainless steel; salt > magnesium > titanium > drill head > pumpjack, refinery > ethylene > plastic > circuits, vaults, ore plant.
- 0.3: byproducts and solder > data parts > first Archive. Voidsteel and Hollow Core > Tarnish > larger crystals, Crafting Desk, chamber.
- 1.0: End ores > `blackfire_first` > eclipsite > reactor > plasma > ascendium, coronium > final boss > gear, axiomite > Everwell.

The same rules must hold in the game: `everythingCanBeObtained` (GuideTests) is the real test.
