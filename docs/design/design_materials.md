# Aetherworks materials: 15 to 120

Scope: the 105 new materials, their forms, sources, recipes and uses, and the code that carries them. Read against the 0.1 source.

| Version | New | Real | Magical | Total after |
|---|---|---|---|---|
| 0.1 (exists) | 15 | 13 | 2 | 15 |
| 0.2 Industry | 35 | 22 | 13 | 50 |
| 0.3 The network | 35 | 15 | 20 | 85 |
| 1.0 Ascendance | 35 | 15 | 20 | 120 |

New materials: 52 real, 53 magical.

Fixed decisions in this document:

1. **One enum.** `AetherMaterial` stays the only list and keeps its constructor. Non-metals are new `Base` factories. Rows are only ever appended, so nothing existing is renamed, reordered or removed, and old worlds load unchanged. Nothing is saved by ordinal.
2. **A material registers only the forms something uses.** There is no "every material gets everything".
3. **Byproducts are fixed amounts in nuggets, never chances.** `MachineRecipe` keeps its format, and autocrafting can plan with them.
4. **The acid stage adds no new fluid per ore.** It turns crushed ore straight into the existing clean slurry, at 4 dust per raw ore instead of 3.
5. **Oil fractions are not materials** (crude oil, petroleum gas, naphtha, diesel, lubricant, residue, brine, blight oil). `fluid/OilFluids` registers them (`design_02.md` section 4.1). `ethylene` is a material and is made in the Chemical Reactor from naphtha or petroleum gas.
6. **This file decides** materials, their ids, forms, sources, alloys, machine recipes and shared parts. `design_02.md` and `design_03_10.md` decide machines, structures and features, and use only the names in this file. `design_order.md` decides who edits which file and in what order.

---

## 0. Fit with the other two designs

The three files were written separately and checked against each other afterwards. Points settled in that check:

| Point | Settled as |
|---|---|
| Acid stage | Leaching Vat, then Crystalliser. No electrolytes and no anode slime |
| Sludge Reclaimer | Dropped. Leaching gives the byproducts |
| Catalyst Bed | Takes the place of a platinum gauze. It never wears out |
| `resonant_circuit`, `etched_circuit` | Need plastic, so nothing on the way to the first refinery uses them |
| First storage network | Needs no trip to the Tarnish. Autocrafting and larger drives do |
| Eclipsite | Needs blackfire, and the reactor needs eclipsite. `blackfire_first` makes a little blackfire without a reactor |
| Hot metals | Cannot skip their chemistry through dust in an alloy or through the Modular Arms Smeltery (sections 5.5 and 8) |
| Boss trophies | `wellbone`, `unfinished_plate`, `godspark` are plain items, not materials |

---

## 1. Code changes to the material system

### 1.1 Kinds

New file `material/MaterialKind.java`:

```java
public enum MaterialKind {
    METAL, ALLOY, CRYSTAL, MINERAL, POLYMER, LIQUID, GAS, ESSENCE;
    public boolean isMetal() { return this == METAL || this == ALLOY; }
    public boolean isFluid() { return this == LIQUID || this == GAS; }
}
```

`Base` gains the kind: `private record Base(MaterialKind kind, Set<Form> forms, Map<Form, Item> vanilla)`. The enum gains `public final MaterialKind kind`. The public constructor signature is unchanged. `miningTag` may be `null` only if the material has no block form; the constructor throws otherwise.

| Factory | Kind | Forms it gives |
|---|---|---|
| `vanilla(...)` | METAL | none (as now) |
| `ore()` | METAL | ORE, DEEPSLATE_ORE, BLOCK, RAW, CRUSHED, INGOT, NUGGET, DUST (as now) |
| `alloy()` | ALLOY | BLOCK, INGOT, NUGGET, DUST (as now; used only by the 0.1 alloys) |
| `farOre()` | METAL | BLOCK, RAW, CRUSHED, INGOT, NUGGET, DUST; the row adds the ore form of its own dimension |
| `metal()` | METAL | INGOT, NUGGET (byproduct metals) |
| `blend()` | ALLOY | INGOT (new alloys) |
| `crystal()` | CRYSTAL | CRYSTAL |
| `mineral()` | MINERAL | DUST |
| `polymer()` | POLYMER | none; the row says SHEET or FIBER |
| `liquid()` / `gas()` | LIQUID / GAS | none; one fluid called `<id>` |
| `mote()` | ESSENCE | MOTE |

Changed or new methods on `AetherMaterial`:

```java
public boolean isOre()             // unchanged: has(CRUSHED), so only metals with a slurry
public boolean hasOreBlock()       // any of ORE, DEEPSLATE_ORE, NETHER_ORE, END_ORE, TARN_ORE
public Form oreDrop()              // RAW if has(RAW), else CRYSTAL, else DUST
public boolean furnaceSmelts()     // has(INGOT) && (ordinal() <= VOIDSTEEL.ordinal() || meltingPoint <= 1300)
public boolean hasOwnMoltenFluid() // has(INGOT) && vanillaForms.isEmpty() && (ordinal() <= VOIDSTEEL.ordinal() || Cast.METALS.contains(this))
```

`Cast.METALS` is an `EnumSet` in a private nested holder class, because a static set cannot be read while the constants are being built. It lists only the new metals that make Modular Arms parts (section 8). All other new metals have no molten fluid.

### 1.2 Forms

Append to `Form`, after WIRE, in this order. Do not insert between existing ones, because registration and the creative tab follow the enum order.

```java
    NETHER_ORE("nether_%s_ore", "ores", "Nether %s Ore", true),
    END_ORE("end_%s_ore", "ores", "End %s Ore", true),
    TARN_ORE("tarnished_%s_ore", "ores", "Tarnished %s Ore", true),
    CRYSTAL("%s_crystal", "gems", "%s Crystal", false),
    SHEET("%s_sheet", "sheets", "%s Sheet", false),
    FIBER("%s_fiber", "fibers", "%s Fibre", false),
    MOTE("%s_mote", "motes", "%s Mote", false);
```

The first three also need `public boolean isOreBlock()` on `Form`. Tags follow the present rule: `c:gems/pyrelith`, `c:sheets/rubber`. Aluminium uses the id `aluminum`, because `c:ingots/aluminum` is what most mods use; the shown name is "Aluminium". The same goes for `sulfur` ("Sulphur") and `sulfuric_acid`.

**New machines and tools never add a form.** A new part shape goes in `PartItems` as one item.

### 1.3 Fluids

`ModFluids` gains `Look.LIQUID` and `Look.GAS`, and `Map<AetherMaterial, Entry> PLAIN` for LIQUID and GAS kinds, registered with the plain id (`oxygen`, `sulfuric_acid`). `ModFluids.of(AetherMaterial)` returns it.

- Gas type properties: density -100, viscosity 200, temperature 300. They are ordinary fluids, so pipes, tanks and filters work as they are.
- The filled container keeps the id `<id>_bucket`. For a gas it is called "Canister of Oxygen" and its model uses `flipGas(true)`. Emptying it gives the bucket back, as now.
- `AetherBucketItem` never places a fluid block. What happens on use comes from `fluid/Hazards` (`design_02.md` section 2.5): corrupting fluids spill as sludge does now, panacea cleanses, everything else does nothing. Ichor pools, if the dimension wants them, need a `LiquidBlock` that the dimension registers and that pumps read as `ichor`.
- New grey textures: `liquid.png`, `liquid_flow.png`, `gas.png`, `gas_flow.png`, tinted like the rest.

### 1.4 Generated data that must stop assuming "metal"

| File | Change |
|---|---|
| `MaterialData.smelt` | Return unless `furnaceSmelts()` and the form exists. Otherwise titanium could skip its chemistry |
| `MaterialData.pack` | Return unless both sizes exist. New packs: CRYSTAL to BLOCK, DUST to BLOCK for minerals |
| `MaterialData.blockLoot` | Ore blocks drop `oreDrop()` instead of RAW |
| `MaterialData.tags` | Choose ground tag by form: stone, deepslate, `ORES_IN_GROUND_NETHERRACK`, none for End and Tarnish. `BEACON_BASE_BLOCKS` only if `kind.isMetal()` |
| `MaterialItems.properties` | NETHER_ORE strength 3, 3 with nether ore sound; END_ORE 3, 9 with stone sound; TARN_ORE 4, 6 with deepslate sound; crystal blocks use amethyst sound and mineral blocks sand sound at strength 1.5 |
| `MachineData.crushing` | Raw and ore recipes for every ore block form, through the shared ore tag; ingot to dust only if both exist. Crystal ore gives 2 crystals, mineral ore 3 dust |
| `MachineData.in` | Forge-only set becomes STEEL, VOIDSTEEL, HUSHSTEEL, MURKSTEEL, DAWNSTEEL, ASCENDIUM, STILLGOLD, HEAVY_AETHERIUM. All magical materials use exact items rather than tags |
| `MachineData.alloys`, `slurries` | Unchanged for old metals. `slurries` covers new ones by itself. New alloys are in `AlloyData` and use the rule in 5.5 |
| `tools/textures/materials.py`, `tools/generate_modular_arms.py` | One new shared row pattern (section 7.3) |

`MachineTests`, `WorldgenTests.metalsSmeltAndPack`, `ModularArmsTests.smelteryMeltsEveryForm` and `GuideTests.everythingCanBeObtained` loop over all materials and must learn the same conditions (section 9).

---

## 2. The rows

Paste each block after `VOIDSTEEL(...)`, changing the closing `;` of the previous last row to `,`. The last row of the last block ends with `;`. Colours are final. Temperatures are real melting points in Celsius for real materials.

### 2.1 Version 0.2 (35)

```java
    // ---- 0.2, real ----
    ALUMINUM("Aluminium", 0xB4C2EE, 2, BlockTags.NEEDS_STONE_TOOL, 660, ore(), PLATE),
    TITANIUM("Titanium", 0x8F86A8, 2, BlockTags.NEEDS_IRON_TOOL, 1668, ore(), PLATE, ROD),
    TUNGSTEN("Tungsten", 0x3F4C45, 2, BlockTags.NEEDS_IRON_TOOL, 3422, ore()),
    CHROMIUM("Chromium", 0xB9E3E6, 2, null, 1907, metal()),
    MANGANESE("Manganese", 0xA88693, 2, null, 1246, metal()),
    MAGNESIUM("Magnesium", 0xE3DAC4, 2, null, 650, metal()),
    SILICON("Silicon", 0x4C5670, 2, null, 1414, crystal(), PLATE),
    SULFUR("Sulphur", 0xF0E04A, 1, BlockTags.NEEDS_STONE_TOOL, 115, mineral(), ORE, DEEPSLATE_ORE, NETHER_ORE, BLOCK),
    SALT("Rock Salt", 0xF3D9D2, 1, BlockTags.NEEDS_STONE_TOOL, 801, mineral(), ORE, DEEPSLATE_ORE, BLOCK),
    FLUORITE("Fluorite", 0x8FD0A0, 2, BlockTags.NEEDS_IRON_TOOL, 1418, crystal(), ORE, DEEPSLATE_ORE, BLOCK),
    STAINLESS_STEEL("Stainless Steel", 0x93A5B0, 2, null, 1510, blend(), PLATE),
    NICHROME("Nichrome", 0xB59E7C, 2, null, 1400, blend(), WIRE),
    DURALUMIN("Duralumin", 0x7FA6CC, 2, null, 640, blend(), PLATE),
    SULFURIC_ACID("Sulphuric Acid", 0xD9D36A, 2, null, 10, liquid()),
    CAUSTIC_SODA("Caustic Soda", 0xEDF2EC, 2, null, 318, mineral()),
    CHLORINE("Chlorine", 0xC5E05A, 2, null, -101, gas()),
    OXYGEN("Oxygen", 0x9CCBFF, 2, null, -218, gas()),
    HYDROGEN("Hydrogen", 0xFFD9E3, 2, null, -259, gas()),
    NITROGEN("Nitrogen", 0x7F95D6, 2, null, -210, gas()),
    ETHYLENE("Ethylene", 0xBFA98A, 2, null, -169, gas()),
    POLYETHYLENE("Polyethylene", 0xEAF0F2, 2, null, 120, polymer(), SHEET),
    RUBBER("Rubber", 0x35302E, 2, null, 180, polymer(), SHEET),
    // ---- 0.2, magical ----
    PYRELITH("Pyrelith", 0xFF6A1F, 2, BlockTags.NEEDS_IRON_TOOL, 1900, crystal(), NETHER_ORE, BLOCK),
    TIDEGLASS("Tideglass", 0x2F9BE0, 2, BlockTags.NEEDS_IRON_TOOL, 900, crystal(), ORE, DEEPSLATE_ORE, BLOCK),
    ZEPHYRITE("Zephyrite", 0xD6F3B8, 2, BlockTags.NEEDS_IRON_TOOL, 700, crystal(), ORE, BLOCK),
    HUSHSTEEL("Hushsteel", 0x3B4258, 3, null, 1600, blend(), PLATE),
    DAWNGLASS("Dawnglass", 0xFFC9A0, 2, null, 1450, crystal()),
    RESONANT_SILICON("Resonant Silicon", 0x3FA7B8, 2, null, 1450, crystal()),
    STARBRASS("Starbrass", 0xF7D774, 2, null, 980, blend(), GEAR),
    EMBERBRONZE("Emberbronze", 0xD2502A, 2, null, 1020, blend(), ROD),
    AETHER_SALT("Aether Salt", 0xA8F0E0, 2, null, 850, mineral()),
    PHLOGISTON("Phlogiston", 0xFF9540, 2, null, -40, gas()),
    AQUA_AETHERIS("Aqua Aetheris", 0x38E08C, 3, null, -60, liquid()),
    GLOAM_RESIN("Gloam Resin", 0x6B3F7E, 2, null, 210, polymer(), SHEET),
    LEYGOLD("Leygold", 0xFFE36B, 3, null, 1090, blend(), WIRE),
```

### 2.2 Version 0.3 (35)

```java
    // ---- 0.3, real ----
    COBALT("Cobalt", 0x2F55C8, 3, null, 1495, metal()),
    GALLIUM("Gallium", 0x9FB6C9, 3, null, 30, metal()),
    INDIUM("Indium", 0xCDBCE0, 3, null, 157, metal()),
    PLATINUM("Platinum", 0xEDEAE0, 3, null, 1768, metal(), PLATE, WIRE),
    MONAZITE("Monazite", 0xB5622F, 3, BlockTags.NEEDS_IRON_TOOL, 2050, mineral(), ORE, DEEPSLATE_ORE),
    NEODYMIUM("Neodymium", 0xC79BC4, 3, null, 1024, metal()),
    BISMUTH("Bismuth", 0xE59AB0, 3, null, 271, metal()),
    TANTALUM("Tantalum", 0x6A5F9E, 3, null, 3017, metal()),
    GRAPHITE("Graphite", 0x2B2D33, 3, null, 3600, mineral(), ROD),
    GALLIUM_NITRIDE("Gallium Nitride", 0xCFFF7A, 3, null, 2500, crystal()),
    HYDROCHLORIC_ACID("Hydrochloric Acid", 0xB8E8A0, 3, null, -30, liquid()),
    POLYVINYL("Polyvinyl", 0xD98B4F, 3, null, 160, polymer(), SHEET),
    EPOXY("Epoxy", 0xE0A93B, 3, null, 60, liquid()),
    ARGON("Argon", 0xB79BFF, 3, null, -189, gas()),
    SOLDER("Solder", 0xC6CBB0, 3, null, 138, blend(), WIRE),
    // ---- 0.3, magical ----
    EMBER("Ember", 0xFF6A2B, 3, null, 2000, mote()),
    TIDE("Tide", 0x3C8CFF, 3, null, 0, mote()),
    TERRA("Terra", 0x6FBF3A, 3, null, 1100, mote()),
    GALE("Gale", 0xF4F1A6, 3, null, -100, mote()),
    LUMEN("Lumen", 0xFFFFFF, 3, null, 3000, mote()),
    UMBRA("Umbra", 0x7A3FB5, 3, null, -200, mote()),
    MURKITE("Murkite", 0x5A6B4A, 4, BlockTags.NEEDS_DIAMOND_TOOL, 1350, farOre(), TARN_ORE, PLATE),
    VEXALITE("Vexalite", 0xD936C8, 4, BlockTags.NEEDS_DIAMOND_TOOL, 1200, crystal(), TARN_ORE, BLOCK),
    HOLLOWITE("Hollowite", 0x8E1F3C, 4, BlockTags.NEEDS_DIAMOND_TOOL, 2200, crystal(), TARN_ORE, BLOCK),
    DUSKSILVER("Dusksilver", 0x7C7FC4, 4, BlockTags.NEEDS_DIAMOND_TOOL, 940, farOre(), TARN_ORE, WIRE),
    ICHOR("Ichor", 0xB01E45, 4, null, -5, liquid()),
    MIASMA("Miasma", 0x83A03A, 4, null, -80, gas()),
    MURKSTEEL("Murksteel", 0x2F3B22, 4, null, 1700, blend(), PLATE, ROD),
    CHIMESILVER("Chimesilver", 0xA9D6F5, 4, null, 890, blend(), WIRE),
    NODEGLASS("Nodeglass", 0x8CFFF0, 4, null, 1900, crystal()),
    MNEMOSITE("Mnemosite", 0x6F5BFF, 4, null, 1300, crystal()),
    HALLOWBRASS("Hallowbrass", 0xFFF0B0, 4, null, 1150, blend(), PLATE),
    AETHERWEAVE("Aetherweave", 0x5FD9C4, 4, null, 400, polymer(), FIBER),
    STILLWATER("Stillwater", 0x9BE8F0, 4, null, -120, liquid()),
    RADIANCE("Radiance", 0xFFF6CC, 4, null, -250, gas()),
```

### 2.3 Version 1.0 (35)

```java
    // ---- 1.0, real ----
    IRIDIUM("Iridium", 0xC2E8C8, 4, BlockTags.NEEDS_DIAMOND_TOOL, 2446, farOre(), END_ORE),
    OSMIUM("Osmium", 0x6E93B5, 4, null, 3033, metal()),
    THORIUM("Thorium", 0x3E7A52, 4, null, 1750, metal()),
    ZIRCONIUM("Zirconium", 0xC9B7A4, 4, null, 1855, metal(), PLATE),
    BORON("Boron", 0x6A4B3A, 4, null, 2076, mineral()),
    LITHIUM("Lithium", 0xF0D3D3, 4, null, 180, metal()),
    NIOBIUM("Niobium", 0x86A6A0, 4, null, 2477, metal()),
    HELIUM("Helium", 0xFFE9A8, 4, null, -272, gas()),
    DEUTERIUM("Deuterium", 0xFF9FC0, 4, null, -254, gas()),
    NITRIC_ACID("Nitric Acid", 0xF0B45A, 4, null, -42, liquid()),
    POLYIMIDE("Polyimide", 0xC77A1E, 4, null, 520, polymer(), SHEET),
    SILICON_CARBIDE("Silicon Carbide", 0x355E5A, 4, null, 2730, crystal()),
    SUPERALLOY("Superalloy", 0xA39A86, 4, null, 1380, blend(), PLATE),
    NIOBIUM_TIN("Niobium-Tin", 0x9FC2BC, 4, null, 2130, blend(), WIRE),
    TUNGSTEN_CARBIDE("Tungsten Carbide", 0x4B5468, 4, null, 2870, blend(), PLATE),
    // ---- 1.0, magical ----
    EMPYRIUM("Empyrium", 0xFFB6E6, 5, BlockTags.NEEDS_DIAMOND_TOOL, 2600, farOre(), END_ORE),
    NULLITE("Nullite", 0x241A3D, 5, BlockTags.NEEDS_DIAMOND_TOOL, 3200, crystal(), END_ORE, BLOCK),
    HEAVY_AETHERIUM("Heavy Aetherium", 0x1F9E94, 5, null, 1500, blend(), ROD),
    SPENT_AETHERIUM("Spent Aetherium", 0x5B6E6B, 5, null, 1100, blend()),
    AETHER_PLASMA("Aether Plasma", 0xB0FFFA, 5, null, -270, gas()),
    QUINTESSENCE("Quintessence", 0xF2C8FF, 5, null, 4000, mote()),
    ASCENDIUM("Ascendium", 0xFFF3D6, 5, null, 3000, blend(), PLATE, ROD),
    DAWNSTEEL("Dawnsteel", 0xE8A15C, 5, null, 2100, blend(), PLATE, ROD),
    STARWEAVE("Starweave", 0x4E5FD9, 5, null, 900, polymer(), FIBER),
    ECLIPSITE("Eclipsite", 0x7A2A12, 5, null, 3100, crystal()),
    HORALITE("Horalite", 0xC9A2FF, 5, null, 1600, crystal()),
    ALKAHEST("Alkahest", 0x14C46A, 5, null, -150, liquid()),
    PANACEA("Panacea", 0xFFD35C, 5, null, -10, liquid()),
    STILLGOLD("Stillgold", 0xD9A800, 5, null, 1800, blend(), WIRE),
    SOARSTONE("Soarstone", 0xBFE9FF, 5, null, 1000, crystal()),
    AXIOMITE("Axiomite", 0xFF4FA3, 5, null, 5000, crystal()),
    BLACKFIRE("Blackfire", 0x2E0F2B, 5, null, -90, gas()),
    MIRRORSTEEL("Mirrorsteel", 0xFFE6F0, 5, null, 1750, blend(), PLATE),
    CORONIUM("Coronium", 0xFFFBE8, 5, null, -268, gas()),
    WINTERBREATH("Winterbreath", 0xCFF7FF, 5, null, -240, liquid()),
```

The six 0.3 motes repeat the colours and names of `Essence` on purpose. Their items are `ember_mote` and so on. `AetherMaterial.of(Essence)` gives the match.

---

## 3. Ore generation

Rule for the whole mod: **no biome may gain more than 0.40 new veins per chunk**, against about 1.6 in 0.1. Only 13 of the 105 materials have an ore in the Overworld, Nether or End, and 4 in the corrupted dimension (the Tarnish). Every other metal is a byproduct.

`WorldgenData` gets a second list, `REGIONAL`, with a biome set per entry, and one biome modifier per entry, `add_<id>_vein<suffix>`. It uses the existing `VeinFeature`, `VeinFrequency`, `VEIN_SIZE` and `ORE_FREQUENCY`. No new feature code is needed. Existing veins do not change.

| Ore | Version | Per chunk | Radius | Height | Density | Y range | Biomes | Host rock |
|---|---|---|---|---|---|---|---|---|
| aluminum | 0.2 | 0.14 | 7 | 3 | 0.50 | 32 to 110 | `IS_JUNGLE`, `IS_SAVANNA`, `IS_BADLANDS`, `Tags.Biomes.IS_SWAMP` | stone, deepslate |
| titanium | 0.2 | 0.14 | 7 | 3 | 0.45 | 0 to 60 | `IS_OCEAN`, `IS_BEACH`, `IS_RIVER` | stone, deepslate |
| tungsten | 0.2 | 0.10 | 5 | 3 | 0.45 | -60 to 32 | `IS_MOUNTAIN`, `IS_HILL` | stone, deepslate |
| sulfur | 0.2 | 0.08 | 5 | 3 | 0.50 | -50 to 40 | `IS_BADLANDS`, `Tags.Biomes.IS_DESERT` | stone, deepslate |
| sulfur `_nether` | 0.2 | 0.20 | 6 | 3 | 0.50 | 8 to 116 | `IS_NETHER` | netherrack |
| salt | 0.2 | 0.14 | 8 | 3 | 0.60 | 10 to 62 | `IS_OCEAN`, `IS_BADLANDS`, `Tags.Biomes.IS_DESERT` | stone, deepslate |
| fluorite | 0.2 | 0.08 | 4 | 3 | 0.40 | -40 to 30 | `IS_FOREST`, `IS_TAIGA` | stone, deepslate |
| pyrelith | 0.2 | 0.12 | 4 | 4 | 0.35 | 10 to 100 | `IS_NETHER` | netherrack, basalt |
| tideglass | 0.2 | 0.08 | 4 | 3 | 0.40 | -20 to 50 | `IS_OCEAN`, `IS_RIVER`, `Tags.Biomes.IS_SWAMP` | stone, deepslate |
| zephyrite | 0.2 | 0.20 | 4 | 3 | 0.40 | 90 to 220 | `IS_MOUNTAIN` (mostly open air, so about 0.05 real) | stone |
| monazite | 0.3 | 0.06 | 5 | 3 | 0.45 | -60 to 0 | `IS_FOREST`, `Tags.Biomes.IS_PLAINS` | stone, deepslate |
| murkite | 0.3 | 0.30 | 7 | 4 | 0.55 | 5 to 200 | the Tarnish | Tarnish rock |
| dusksilver | 0.3 | 0.16 | 6 | 3 | 0.50 | 5 to 100 | the Tarnish | Tarnish rock |
| vexalite | 0.3 | 0.14 | 4 | 4 | 0.40 | 20 to 160 | the Tarnish | Tarnish rock |
| hollowite | 0.3 | 0.05 | 3 | 3 | 0.35 | 5 to 40 | the Tarnish | Tarnish rock |
| nullite | 1.0 | 0.10 | 4 | 3 | 0.40 | 10 to 60 | `end_highlands`, `end_midlands` | end stone |
| iridium | 1.0 | 0.05 | 4 | 3 | 0.40 | 10 to 60 | `end_highlands`, `end_midlands` | end stone |
| empyrium | 1.0 | 0.06 | 4 | 3 | 0.35 | 10 to 60 | `end_highlands` | end stone |

Worst cases: ocean 0.36, badlands 0.36, desert 0.22, forest 0.14, Nether 0.32, End 0.21. The main End island has none.

Tarnish rock is the block tag `aetherworks:tarnish_ore_replaceables`. **The corrupted dimension fills this tag** and adds the four placed features to its own biomes; `WorldgenData` only defines the features. If the tag is empty the veins place nothing.

**Nobody gets stuck for a biome, but an old world needs new chunks.** Sulfur is in every Nether. Aluminium has a clay recipe. The three essence crystals and vexalite can be grown (section 5). Salt, titanium and fluorite lie in seas and forests, which every world has. New veins appear only in new chunks. A world whose explored part must supply everything cannot get past the first acid (no sulfur), nor to the drill head (no titanium, tungsten, fluorite). Going to unexplored Nether, sea, forest and mountain chunks solves it. The guide and changelog must say so.

---

## 4. Ore yields and the acid route

| Route | Machines | Dust per raw ore | Since |
|---|---|---|---|
| Furnace | none | 1 (only if `furnaceSmelts()`) | 0.1 |
| Crusher | Crusher | 2 | 0.1 |
| Slurry | Mixer, Washer, Crystalliser | 3, with 150 mB sludge | 0.1 |
| **Acid** | **Leaching Vat**, Crystalliser | **4, plus byproduct nuggets, no sludge** | 0.2 |

4 is the plain figure on Challenging and no other machine may beat it. The large ore plant uses the same yields and only saves aether. Essences add to it as they do in the older chain. `SLURRY_YIELD` applies to the clean slurry of the Washer **and** of the Leaching Vat, once per route. If only the Washer had it, the older route would beat the acid route on Relaxed (6.2 against 5.8 with every essence). `MORE_SLURRY` and `SLURRY_YIELD` change only fluids that are a clean slurry, so ichor from the vat is not multiplied.

**Leaching** (`leaching_vat/<ore>`), one recipe per ore: 4 crushed ore + 400 mB acid gives 1,600 mB clean slurry + the nuggets below. 320 ticks, 40 aether per tick, corruption 0.2.

| Crushed ore | Acid | Byproduct per 4 crushed | Version of byproduct |
|---|---|---|---|
| iron | sulfuric_acid | 4 chromium | 0.2 |
| zinc | sulfuric_acid | 4 manganese, 1 indium | 0.2, 0.3 |
| copper | sulfuric_acid | 1 gold | 0.2 |
| gold | sulfuric_acid | 2 silver | 0.2 |
| nickel | sulfuric_acid | 4 cobalt, 1 platinum | 0.3 |
| lead | sulfuric_acid | 4 bismuth | 0.3 |
| tin | sulfuric_acid | 2 tantalum | 0.3 |
| aluminum | sulfuric_acid | 2 gallium | 0.3 |
| silver | sulfuric_acid | none | |
| titanium | sulfuric_acid | 4 zirconium | 1.0 |
| tungsten | sulfuric_acid | 2 niobium | 1.0 |
| aetherium | aqua_aetheris | none | |
| murkite | aqua_aetheris | none | |
| dusksilver | aqua_aetheris | none | |
| iridium | nitric_acid | 4 osmium | 1.0 |
| empyrium | alkahest | none | |

Two further vat recipes have no slurry: see monazite and hollowite in section 5. The scaling for `MachineType.SLURRY_WASHER` in `scaledFluids` therefore tests the fluid (`ModFluids.isCleanSlurry`), not the machine alone.

A usual vein of 150 iron ore gives 300 crushed, so 300 chromium nuggets, or 33 ingots. That makes 264 stainless steel. A nickel vein of about 110 gives 6 platinum. Platinum is therefore the scarce metal of 0.3, as intended.

The table lives in `material/Leaching.java`: `record Leaching(AetherMaterial ore, AetherMaterial acid, List<Byproduct> byproducts)` and `record Byproduct(AetherMaterial metal, int nuggets)`. Recipes, the guide and the tests all read it.

**Metals that melt above 1,300 degrees** cannot be smelted in any furnace. As ores their dust becomes ingots only as follows: titanium and tungsten by the recipes below; iridium and empyrium by `alloy_kiln/<id>_sintered`, 1 dust to 1 ingot, 200 ticks, 80 aether per tick; murkite also by sintering. Byproduct metals come out as nuggets and need no smelting.

---

## 5. Recipes

Notation: `4 iron.ingot` is a material form, `mc:` a vanilla item, `aw:` an Aetherworks item, `shard.ember` an existing essence shard. Fluid amounts are in mB. In a cell with two fluids the first is tank 0 and the second tank 1. Times are ticks, then aether per tick, then corruption.

### 5.1 New machines this needs

| MachineType row | Role | Recipe to craft |
|---|---|---|
| `LEACHING_VAT("Leaching Vat", Kind.RECIPE, 2, 1, 3, 1, 1, 60_000)` | Ore and acid to clean slurry | 4 lead.plate, 1 aw:aether_core, 2 aw:rubber_gasket, 1 aw:machine_frame, 1 aluminum.plate |
| `CENTRIFUGE("Centrifuge", Kind.RECIPE, 2, 1, 3, 1, 1, 40_000)` | Brine, sea water, tar sand, blight oil | 4 stainless_steel.plate, 1 aw:aether_motor, 2 bronze.gear, 1 aw:machine_frame, 1 aw:aether_core |
| `CHEMICAL_REACTOR("Chemical Reactor", Kind.RECIPE, 2, 3, 1, 2, 1, 60_000)` | All other chemistry. Its last input slot is for a Catalyst Bed or an essence catalyst, not used up | 4 lead.plate, 1 aw:aether_core, 2 aw:rubber_gasket, 1 aw:machine_frame, 1 mc:cauldron |
| `ELECTROLYSER("Electrolyser", Kind.RECIPE, 2, 3, 2, 1, 2, 100_000)` | Splits liquids. Its last input slot holds an electrode, which is not used up | 2 silver.wire, 1 aw:aether_core, 2 aw:rubber_gasket, 1 aw:machine_frame, 2 copper.plate, 1 tideglass.crystal |
| `AIR_SEPARATOR("Air Separator", Kind.RECIPE, 2, 1, 0, 0, 2, 60_000)` | Gases from air. Its one input slot holds an optional sieve, which is not used up | 4 aluminum.plate, 1 aw:aether_core, 2 bronze.gear, 1 aw:machine_frame, 1 zephyrite.crystal |

The Fuel Engine is in `design_02.md`. All five fit the present menu and screen, which have two input tanks, two output tanks and one column of slots each side. None but the Centrifuge needs stainless steel, because chromium first comes out of the vat.

Four small changes in `MachineBlockEntity` and `EssenceBonus`:

1. `isIngredient` tests `type == PRESS` to find the catalyst slot. Use the `type.catalyst` flag of `design_02.md`, true for PRESS, CHEMICAL_REACTOR, ELECTROLYSER and AIR_SEPARATOR.
2. `findRecipe` must add 1 to a recipe's size if it has a catalyst. Otherwise air and argon tie.
3. `mayGiveMore` reads `outputs().getFirst()`. An effect of that kind only `helps` a recipe that has an item output.
4. `SPARING` in the Infuser only `helps` a recipe whose fluid is Liquid Aether. Otherwise a tide shard would also save coronium, epoxy or panacea, and its text would be wrong.

Essences: Leaching Vat TIDE `MORE_SLURRY`, EMBER `FAST`. Chemical Reactor EMBER `FAST`, LUMEN `THRIFTY`. Electrolyser LUMEN `THRIFTY`, GALE `FAST`. Air Separator GALE `FAST`, TIDE `THRIFTY`. Centrifuge GALE `FAST`, TERRA `RICH_SPIN` (25% chance of one more of the first product). No `SPARING` here: a free fluid could close a loop.

**One job per machine.** Some recipes are part of a larger one: nichrome uses two of the three metals of stainless steel, and air is separated in the same machine as argon. The larger recipe always wins while its inputs are all there. If one input runs out, the smaller one starts, so the guide should advise one product per machine and exact filters on its pipes.

**Fluid order.** A fluid always enters the Chemical Reactor by the same tank, so pipes never block it. Tank 0: water, naphtha, petroleum_gas, ethylene, hydrogen, liquid_aether, aqua_aetheris, miasma, radiance, stillwater, ichor, alkahest, blackfire, aether_plasma. Tank 1: oxygen, chlorine, nitrogen, argon, helium, sulfuric_acid, hydrochloric_acid, nitric_acid, aether_sludge, phlogiston, residue. A test checks this.

**Full output tanks stop a machine**, as with sludge now. Spare gas goes into a Fluid Drain. Oxygen, hydrogen, nitrogen and ethylene are harmless there; `Hazards` lists what is not.

### 5.2 Version 0.2

| Recipe id | Items in | Fluids in | Items out | Fluids out | Time, aether, corruption |
|---|---|---|---|---|---|
| air_separator/air | | | | nitrogen 400, oxygen 100 | 100, 30, 0 |
| electrolyser/water | electrode iron.rod | water 1000 | | hydrogen 1000, oxygen 500 | 200, 40, 0 |
| electrolyser/brine | 4 salt.dust, electrode copper.plate | water 1000 | 2 caustic_soda.dust, 2 magnesium.nugget | hydrogen 500, chlorine 500 | 200, 40, 0.1 |
| chemical_reactor/sulfuric_acid | 1 sulfur.dust | water 500, oxygen 500 | | sulfuric_acid 500 | 100, 40, 0.1 |
| centrifuge/brine | | brine 2000 | 3 salt.dust, 1 magnesium.nugget | | 100, 30, 0 |
| centrifuge/sea_salt | | water 1000 | 1 salt.dust | | 200, 20, 0 |
| centrifuge/tar_sand | 4 aw:tar_sand | | 3 mc:sand | crude_oil 250 | 120, 20, 0 |
| centrifuge/blight_oil | | blight_oil 1000 | 1 shard.umbra | crude_oil 800 | 200, 40, 1 |
| chemical_reactor/ethylene | catalyst aw:catalyst_bed | naphtha 200 | | ethylene 160 | 60, 40, 0.1 |
| chemical_reactor/ethylene_from_gas | catalyst aw:catalyst_bed | petroleum_gas 400 | | ethylene 160 | 60, 40, 0.1 |
| chemical_reactor/diesel | catalyst aw:catalyst_bed | hydrogen 100, residue 200 | | diesel 160 | 100, 40, 0.1 |
| chemical_reactor/polyethylene | 1 aluminum.nugget | ethylene 500, oxygen 50 | 2 polyethylene.sheet | | 100, 40, 0.1 |
| chemical_reactor/rubber | 1 sulfur.dust | ethylene 500, oxygen 50 | 2 rubber.sheet | | 100, 40, 0.1 |
| alloy_kiln/rubber_from_slime | 1 sulfur.dust, 4 mc:slime_ball | | 2 rubber.sheet | | 160, 20, 0 |
| chemical_reactor/gloam_resin | | ethylene 250, aether_sludge 250 | 2 gloam_resin.sheet | | 100, 40, 0.2 |
| chemical_reactor/bone_meal | 1 sulfur.dust | hydrogen 300, nitrogen 100 | 8 mc:bone_meal | | 100, 40, 0 |
| chemical_reactor/tungsten | 2 tungsten.dust | hydrogen 500 | 2 tungsten.ingot | | 200, 60, 0 |
| chemical_reactor/phlogiston | 1 pyrelith.crystal | hydrogen 500 | | phlogiston 500 | 100, 40, 0.1 |
| chemical_reactor/titanium_dust | 2 titanium.crushed | hydrogen 100, chlorine 500 | 3 titanium.dust | | 200, 40, 0.1 |
| alloy_kiln/titanium | 3 titanium.dust, 1 magnesium.nugget | | 3 titanium.ingot | | 240, 60, 0 |
| chemical_reactor/aqua_aetheris | 1 tideglass.crystal | liquid_aether 250, sulfuric_acid 250 | | aqua_aetheris 500 | 160, 60, 0.3 |
| chemical_reactor/resonant_silicon | 2 silicon.crystal, 1 aetherium.dust | liquid_aether 100, nitrogen 200 | 2 resonant_silicon.crystal | | 300, 60, 0.3 |
| chemical_reactor/circuit_board | 2 polyethylene.sheet, 1 copper.plate | water 100, chlorine 100 | 2 aw:circuit_board | | 100, 40, 0 |
| chemical_reactor/aluminum_from_clay | 8 mc:clay_ball, 1 caustic_soda.dust | water 500 | 1 aluminum.dust | | 200, 40, 0 |
| chemical_reactor/paper | 2 mc:oak_log, 1 caustic_soda.dust | water 500 | 12 mc:paper | | 100, 20, 0 |
| chemical_reactor/sludge_recovery | | aqua_aetheris 100, aether_sludge 1000 | 2 aetherium.dust | water 900 | 200, 60, 0 |
| alloy_kiln/silicon | 2 mc:quartz, 1 mc:coal | | 2 silicon.crystal | | 200, 30, 0 |
| infuser/aether_salt | 2 salt.dust | liquid_aether 100 | 2 aether_salt.dust | | 100, 50, 0.1 |
| infuser/dawnglass | 1 fluorite.crystal, 1 shard.lumen, 1 mc:glass | liquid_aether 100 | 2 dawnglass.crystal | | 200, 50, 0.2 |
| infuser/pyrelith | 4 mc:amethyst_shard, 1 shard.ember | liquid_aether 100 | 2 pyrelith.crystal | | 200, 50, 0.2 |
| infuser/tideglass | 4 mc:amethyst_shard, 1 shard.tide | liquid_aether 100 | 2 tideglass.crystal | | 200, 50, 0.2 |
| infuser/zephyrite | 4 mc:amethyst_shard, 1 shard.gale | liquid_aether 100 | 2 zephyrite.crystal | | 200, 50, 0.2 |
| infuser/speed_upgrade_zephyrite | 1 brass.gear, 2 zephyrite.crystal, 4 mc:redstone | liquid_aether 500 | 2 aw:speed_upgrade | | 200, 50, 0.5 |
| aether_forge/steel_phlogiston | 4 iron.ingot, 2 mc:coal | phlogiston 250 | 4 steel.ingot | | 1200, 160, 2 |
| crafting/cleansing_salt_aether | 1 aether_salt.dust, 1 silver.dust, 2 mc:bone_meal | | 8 aw:cleansing_salt | | |
| crafting/gunpowder | 1 sulfur.dust, 1 mc:charcoal, 1 mc:flint | | 2 mc:gunpowder | | |
| crafting/rubber_gasket | 4 rubber.sheet, 1 iron.nugget | | 4 aw:rubber_gasket | | |
| crafting/membrane | 2 polyethylene.sheet, 1 tideglass.crystal, 1 aether_salt.dust | | 2 aw:membrane | | |
| crafting/aether_motor | 1 steel.rod, 4 copper.wire, 2 iron.plate, 1 rubber.sheet, 1 starbrass.gear | | 1 aw:aether_motor | | |
| crafting/heating_coil | 6 nichrome.wire, 1 emberbronze.rod | | 2 aw:heating_coil | | |
| crafting/etched_circuit | 1 aw:circuit_board, 2 silicon.plate, 3 copper.wire | | 1 aw:etched_circuit | | |
| crafting/resonant_circuit | 1 aw:etched_circuit, 2 resonant_silicon.crystal, 2 leygold.wire, 2 gloam_resin.sheet, 1 dawnglass.crystal | | 1 aw:resonant_circuit | | |
| crafting/storage_cell | 2 lead.plate, 1 manganese.ingot, 2 aether_salt.dust, 1 leygold.wire, 2 hushsteel.plate, 1 aw:membrane | | 2 aw:storage_cell | | |
| crafting/drill_head | 1 titanium.rod, 2 tungsten.ingot, 1 manganese.ingot, 2 stainless_steel.plate | | 1 aw:drill_head | | |
| crafting/catalyst_bed | 2 titanium.plate, 2 stainless_steel.plate, 2 pyrelith.crystal, 1 fluorite.crystal | | 2 aw:catalyst_bed | | |

`mc:coal` means the coals tag, `mc:oak_log` the logs tag, `mc:glass` cheap glass, `mc:quartz` the quartz gem tag. Silicon plate is pressed from a crystal: `press/silicon_plate`, 1 crystal to 1 plate. Graphite rod is pressed from dust, 1 to 1. `MachineData.press` therefore takes the material's main item: INGOT, else CRYSTAL, else DUST.

Progress without a dead end: sulfur, slime, lead and an Aether Core give the gasket and Chemical Reactor. The Air Separator or Electrolyser gives oxygen, then acid, then chromium in the Leaching Vat, then stainless steel. Brine gives magnesium, then titanium, then the drill head, the first Catalyst Bed, plant casing, pumpjack and refinery. Oil is needed first for ethylene (and from it plastic, gloam resin and circuits), so nothing up to and including the refinery, its heater, fraction trays and the Chemical Reactor uses those.

Pyrelith is also furnace fuel: 2,400 ticks a crystal, in the `neoforge:furnace_fuels` data map.

### 5.3 Version 0.3

| Recipe id | Items in | Fluids in | Items out | Fluids out | Time, aether, corruption |
|---|---|---|---|---|---|
| air_separator/argon | sieve zephyrite.crystal | | | argon 200, oxygen 100 | 200, 40, 0 |
| electrolyser/ichor | electrode silver.wire | ichor 500 | | miasma 500 | 200, 40, 0.5 |
| leaching_vat/monazite | 4 monazite.dust | hydrochloric_acid 400 | 4 neodymium.nugget | | 320, 40, 0.2 |
| leaching_vat/ichor | 2 hollowite.crystal | aqua_aetheris 500 | | ichor 1000 | 320, 60, 1 |
| chemical_reactor/hydrochloric_acid | 2 salt.dust | water 500, sulfuric_acid 250 | | hydrochloric_acid 500 | 100, 40, 0.1 |
| chemical_reactor/polyvinyl | 1 copper.dust | ethylene 500, chlorine 250 | 3 polyvinyl.sheet | | 100, 40, 0.1 |
| chemical_reactor/epoxy | 1 caustic_soda.dust | ethylene 500, chlorine 250 | | epoxy 500 | 160, 40, 0.1 |
| chemical_reactor/gallium_nitride | 1 gallium.ingot | hydrogen 200, nitrogen 500 | 2 gallium_nitride.crystal | | 400, 60, 0 |
| chemical_reactor/silicon_from_sand | 4 mc:sand, 1 mc:coal | hydrogen 100, hydrochloric_acid 250 | 4 silicon.crystal | | 200, 60, 0.1 |
| chemical_reactor/graphite | 4 mc:coal | water 100, nitrogen 100 | 1 graphite.dust | | 200, 60, 0.2 |
| chemical_reactor/radiance | 1 lumen.mote | liquid_aether 250, argon 500 | | radiance 1000 | 200, 80, 0 |
| chemical_reactor/nodeglass | 4 dawnglass.crystal, 1 hollowite.crystal | radiance 250, argon 250 | 4 nodeglass.crystal | | 400, 80, 0.5 |
| chemical_reactor/stillwater | 1 tide.mote, 2 tideglass.crystal | water 1000 | | stillwater 1000 | 200, 60, 0 |
| chemical_reactor/vexalite | 2 mc:amethyst_shard | miasma 500 | 1 vexalite.crystal | | 400, 60, 0.5 |
| chemical_reactor/miasma | 1 mc:soul_sand | water 100, aether_sludge 1000 | | miasma 250 | 200, 40, 0.5 |
| infuser/ember_mote | 8 shard.ember, 1 aether_salt.dust | liquid_aether 250 | 1 ember.mote | | 400, 60, 0.5 |
| infuser/tide_mote | 8 shard.tide, 1 aether_salt.dust | liquid_aether 250 | 1 tide.mote | | 400, 60, 0.5 |
| infuser/terra_mote | 8 shard.terra, 1 aether_salt.dust | liquid_aether 250 | 1 terra.mote | | 400, 60, 0.5 |
| infuser/gale_mote | 8 shard.gale, 1 aether_salt.dust | liquid_aether 250 | 1 gale.mote | | 400, 60, 0.5 |
| infuser/lumen_mote | 8 shard.lumen, 1 aether_salt.dust | liquid_aether 250 | 1 lumen.mote | | 400, 60, 0.5 |
| infuser/umbra_mote | 8 shard.umbra, 1 aether_salt.dust | liquid_aether 250 | 1 umbra.mote | | 400, 60, 0.5 |
| infuser/umbra_from_ichor | 4 mc:amethyst_shard | ichor 250 | 4 shard.umbra | | 200, 50, 1 |
| infuser/mnemosite | 4 vexalite.crystal, 2 resonant_silicon.crystal, 1 umbra.mote | liquid_aether 1000 | 4 mnemosite.crystal | | 400, 80, 1 |
| infuser/aetherweave | 4 polyethylene.sheet, 1 terra.mote | liquid_aether 250 | 4 aetherweave.fiber | | 200, 60, 0.2 |
| infuser/glowstone_dust | 1 monazite.dust, 2 mc:redstone | liquid_aether 100 | 3 mc:glowstone_dust | | 100, 50, 0.1 |
| infuser/preservation_upgrade_still | 1 brass.plate, 2 silver.wire | stillwater 250 | 1 aw:preservation_upgrade | | 200, 50, 0 |
| infuser/sealed_board | 1 aw:circuit_board, 2 mc:glass_pane | epoxy 100 | 2 aw:sealed_board | | 100, 50, 0 |
| infuser/data_matrix | 2 mnemosite.crystal, 4 cobalt.nugget, 2 chimesilver.wire | epoxy 250 | 1 aw:data_matrix | | 200, 80, 0.2 |
| alloy_kiln/strong_magnet | 1 neodymium.ingot, 3 iron.ingot, 1 cobalt.ingot | | 2 aw:strong_magnet | | 300, 60, 0 |
| aether_forge/voidsteel_murkite | 2 steel.ingot, 2 murkite.ingot, 1 umbra.mote | liquid_aether 500 | 4 voidsteel.ingot | | 2400, 240, 6 |
| aether_forge/diamond | 8 graphite.dust | liquid_aether 1000 | 1 mc:diamond | | 2400, 240, 3 |
| crafting/logic_core | 2 aw:etched_circuit, 2 gallium_nitride.crystal, 1 platinum.wire, 1 tantalum.ingot, 1 gallium.nugget, 1 solder.wire, 1 aw:sealed_board | | 1 aw:logic_core | | |
| crafting/display_panel | 2 indium.nugget, 1 gallium_nitride.crystal, 1 solder.wire, 2 duralumin.plate, 1 aw:etched_circuit, 1 silver.wire | | 1 aw:display_panel | | |
| crafting/focus_lens | 1 nodeglass.crystal, 2 neodymium.nugget, 1 gallium_nitride.crystal, 2 hallowbrass.plate, 1 vexalite.crystal | | 1 aw:focus_lens | | |
| crafting/aether_motor_magnet | 1 steel.rod, 4 copper.wire, 1 aw:strong_magnet, 1 rubber.sheet, 1 starbrass.gear | | 4 aw:aether_motor | | |
| crafting/catalyst_bed_platinum | 2 titanium.plate, 2 stainless_steel.plate, 1 pyrelith.crystal, 1 platinum.ingot | | 6 aw:catalyst_bed | | |
| crafting/pipe_filter_weave | 4 mc:iron_nugget, 1 aetherweave.fiber, 4 mc:paper | | 8 aw:pipe_filter | | |
| crafting/aether_conduit_polyvinyl | 6 copper.wire, 2 polyvinyl.sheet, 1 mc:redstone | | 16 aw:aether_conduit | | |

### 5.4 Version 1.0

| Recipe id | Items in | Fluids in | Items out | Fluids out | Time, aether, corruption |
|---|---|---|---|---|---|
| leaching_vat/monazite (replaces the 0.3 one) | 4 monazite.dust | hydrochloric_acid 400 | 4 neodymium.nugget, 2 thorium.nugget | | 320, 40, 0.2 |
| electrolyser/deuterium | electrode platinum.plate | water 4000 | | deuterium 100, oxygen 2000 | 800, 60, 0 |
| chemical_reactor/nitric_acid | 1 platinum.nugget | water 1000, nitrogen 1000 | | nitric_acid 1000 | 200, 60, 0.1 |
| chemical_reactor/lithium | 4 mc:mud | water 250, sulfuric_acid 250 | 2 lithium.nugget | | 200, 40, 0 |
| chemical_reactor/boron | 4 mc:calcite | water 500, sulfuric_acid 250 | 1 boron.dust | | 200, 40, 0 |
| chemical_reactor/helium | 4 mc:end_stone | water 100 | 4 mc:sand | helium 200 | 200, 40, 0 |
| chemical_reactor/polyimide | 2 polyethylene.sheet | ethylene 1000, nitric_acid 250 | 2 polyimide.sheet | | 200, 60, 0.1 |
| chemical_reactor/heavy_aetherium_recovered | 4 spent_aetherium.ingot | alkahest 500 | 1 heavy_aetherium.ingot | | 600, 120, 2 |
| chemical_reactor/blackfire | 1 spent_aetherium.ingot | miasma 500, phlogiston 500 | | blackfire 1000 | 200, 80, 2 |
| chemical_reactor/blackfire_first | 1 nullite.crystal | miasma 1000, phlogiston 1000 | | blackfire 250 | 400, 80, 4 |
| centrifuge/helium | | petroleum_gas 2000 | | helium 50 | 200, 40, 0 |
| centrifuge/brine (replaces the 0.2 one) | | brine 2000 | 3 salt.dust, 1 magnesium.nugget, 1 lithium.nugget | | 100, 30, 0 |
| chemical_reactor/eclipsite | 2 nullite.crystal, 2 dawnglass.crystal | blackfire 250 | 2 eclipsite.crystal | | 400, 80, 1 |
| chemical_reactor/alkahest | 1 hollowite.crystal | ichor 500, nitric_acid 500 | | alkahest 500 | 400, 100, 1 |
| chemical_reactor/panacea | 1 quintessence.mote, 4 aether_salt.dust | stillwater 1000 | | panacea 1000 | 400, 100, 0 |
| chemical_reactor/winterbreath | | stillwater 500, helium 500 | | winterbreath 1000 | 200, 80, 0 |
| chemical_reactor/coronium | | aether_plasma 500, helium 500 | | coronium 250 | 400, 120, 0 |
| alloy_kiln/silicon_carbide | 1 silicon.crystal, 1 graphite.dust | | 1 silicon_carbide.crystal | | 300, 80, 0 |
| alloy_kiln/strong_magnet_boron | 1 neodymium.ingot, 3 iron.ingot, 1 boron.dust | | 3 aw:strong_magnet | | 300, 60, 0 |
| infuser/starweave | 4 aetherweave.fiber, 2 polyimide.sheet, 1 empyrium.ingot | liquid_aether 500 | 4 starweave.fiber | | 400, 80, 0.5 |
| infuser/soarstone | 4 zephyrite.crystal, 1 nullite.crystal, 1 gale.mote | radiance 500 | 2 soarstone.crystal | | 400, 100, 0.5 |
| infuser/horalite | 1 mc:clock, 4 mc:amethyst_shard, 1 lumen.mote | coronium 250 | 2 horalite.crystal | | 600, 100, 0.5 |
| infuser/superconducting_coil | 8 niobium_tin.wire, 2 polyimide.sheet, 1 mirrorsteel.plate | winterbreath 500 | 2 aw:superconducting_coil | | 400, 100, 0 |
| infuser/chronal_upgrade | 1 horalite.crystal, 2 aw:speed_upgrade, 2 stillgold.wire | liquid_aether 1000 | 1 aw:chronal_upgrade | | 400, 100, 0.5 |
| infuser/enchanted_golden_apple | 1 mc:golden_apple | panacea 1000 | 1 mc:enchanted_golden_apple | | 400, 80, 0 |
| infuser/elytra | 2 mc:phantom_membrane, 2 starweave.fiber, 1 soarstone.crystal | liquid_aether 1000 | 1 mc:elytra | | 600, 100, 0.5 |
| aether_forge/axiomite | 1 quintessence.mote, 1 aw:godspark, 4 nullite.crystal | coronium 1000 | 1 axiomite.crystal | | 4800, 400, 10 |
| crafting/storage_cell_lithium | 1 lithium.ingot, 1 cobalt.ingot, 2 aether_salt.dust, 1 leygold.wire, 1 graphite.dust, 1 aw:membrane, 2 aluminum.plate | | 6 aw:storage_cell | | |
| crafting/drill_head_carbide | 1 titanium.rod, 2 tungsten_carbide.ingot, 2 silicon_carbide.crystal, 1 stainless_steel.plate | | 4 aw:drill_head | | |
| crafting/fuel_cell | 4 heavy_aetherium.rod, 1 zirconium.plate, 1 silicon_carbide.crystal | | 1 aw:fuel_cell | | |
| crafting/control_rod | 2 boron.dust, 2 eclipsite.crystal, 1 iridium.ingot, 2 zirconium.plate, 2 dawnsteel.rod | | 2 aw:control_rod | | |
| crafting/flight_core | 2 soarstone.crystal, 1 osmium.ingot, 2 superalloy.plate, 2 starweave.fiber, 2 aw:superconducting_coil | | 1 aw:flight_core | | |
| crafting/ascendant_core | 2 ascendium.plate, 2 stillgold.wire, 1 heavy_aetherium.ingot, 1 horalite.crystal, 2 tungsten_carbide.plate, 1 aw:aether_core | | 1 aw:ascendant_core | | |
| ritual/quintessence | 1 nullite.crystal, 1 ember.mote, 1 tide.mote, 1 terra.mote, 1 gale.mote, 1 lumen.mote, 1 umbra.mote | | 1 quintessence.mote | | 700 aether |

In `ritual/quintessence` the nullite is on the altar and the six motes on pedestals; it uses the existing `Effect.CRAFT`. 700 is the most any ritual may ask, so that one common node of 800 can pay for it without harm.

The reactor makes two materials: `aether_plasma` while it runs, and `spent_aetherium` when a fuel cell runs out (2 ingots per cell, the same metal that went in as 4 rods).

The first reactor has no spent aetherium, so its control rods and windows are made with `blackfire_first`: 4 nullite for 1,000 mB, enough for 8 eclipsite. Reprocessing returns a quarter of it, so fuel never comes back whole.

### 5.5 Alloys

Metal in is never less than metal out. Crystals and motes do not count as metal. Kiln: 40 ticks per ingot made, 20 aether per tick for 0.2 rows, 40 for 0.3 and 60 for 1.0. All take ingots, and dust too where the metal has it **and** `furnaceSmelts()` is true. For titanium, tungsten, murkite, iridium and empyrium only the ingot works, or their own chemistry could be skipped.

| Alloy | Version | Machine | In | Fluid | Out | Time, aether, corruption |
|---|---|---|---|---|---|---|
| stainless_steel | 0.2 | alloy_kiln | 6 steel, 1 chromium, 1 nickel | | 8 | 320, 20, 0 |
| nichrome | 0.2 | alloy_kiln | 4 nickel, 1 chromium | | 5 | 200, 20, 0 |
| duralumin | 0.2 | alloy_kiln | 6 aluminum, 1 copper, 1 magnesium | | 8 | 320, 20, 0 |
| starbrass | 0.2 | alloy_kiln | 3 brass, 1 aetherium | | 4 | 160, 20, 0 |
| emberbronze | 0.2 | alloy_kiln | 3 bronze, 1 pyrelith.crystal | | 3 | 120, 20, 0 |
| leygold | 0.2 | alloy_kiln | 2 electrum, 1 aetherium | | 3 | 120, 20, 0 |
| hushsteel | 0.2 | aether_forge | 2 steel, 1 tungsten, 1 shard.umbra | liquid_aether 250 | 3 | 1800, 200, 3 |
| solder | 0.3 | alloy_kiln | 4 tin, 1 bismuth, 1 indium | | 6 | 240, 40, 0 |
| chimesilver | 0.3 | alloy_kiln | 3 dusksilver, 1 bismuth, 1 gale.mote | | 4 | 160, 40, 0.2 |
| hallowbrass | 0.3 | alloy_kiln | 4 starbrass, 1 lumen.mote | | 4 | 160, 40, 0 |
| murksteel | 0.3 | aether_forge | 2 murkite, 2 steel, 1 ember.mote | miasma 500 | 4 | 2400, 240, 5 |
| superalloy | 1.0 | alloy_kiln | 6 nichrome, 1 niobium, 1 thorium | | 8 | 320, 60, 0 |
| niobium_tin | 1.0 | alloy_kiln | 3 niobium, 1 tin | | 4 | 160, 60, 0 |
| tungsten_carbide | 1.0 | alloy_kiln | 2 tungsten, 1 graphite.dust | | 2 | 80, 60, 0 |
| mirrorsteel | 1.0 | alloy_kiln | 3 chimesilver, 1 osmium | | 4 | 160, 60, 0 |
| duralumin_lithium | 1.0 | alloy_kiln | 8 aluminum, 1 copper, 1 lithium | | 10 | 400, 60, 0 |
| dawnsteel | 1.0 | aether_forge | 4 stainless_steel, 1 hallowbrass, 1 zirconium | liquid_aether 500 | 6 | 2400, 300, 2 |
| heavy_aetherium | 1.0 | aether_forge | 4 aetherium, 1 thorium | deuterium 500 | 4 | 3000, 300, 4 |
| stillgold | 1.0 | aether_forge | 2 leygold, 1 empyrium, 1 nullite.crystal | winterbreath 250 | 3 | 3000, 300, 2 |
| ascendium | 1.0 | aether_forge | 2 voidsteel, 1 empyrium, 1 iridium | aether_plasma 1000 | 4 | 4800, 400, 8 |

`duralumin_lithium` is a second recipe that makes duralumin; it is not a material. Modular Arms' Smeltery gets no recipes for the new alloys (section 8).

### 5.6 Parts

Plain items in `material/PartItems.java`. They let many materials share few recipes. **Other 0.2 to 1.0 designs should use these instead of adding their own.**

| Version | Parts |
|---|---|
| 0.2 | rubber_gasket, membrane, aether_motor, heating_coil, circuit_board, etched_circuit, resonant_circuit, storage_cell, drill_head, catalyst_bed |
| 0.3 | sealed_board, logic_core, data_matrix, display_panel, strong_magnet, focus_lens |
| 1.0 | superconducting_coil, fuel_cell, control_rod, flight_core, chronal_upgrade, ascendant_core |

That is 22 in all. `chronal_upgrade` goes in an upgrade slot: 150% faster for 150% more aether, one per machine. The machine owner adds it in `MachineBlockEntity.duration`, `energyCost` and `acceptsItem`.

---

## 6. Uses

### 6.1 What other parts of the mod must ask for

Each line is a promise that the named feature's recipe uses that material. If a feature changes its recipe, it must keep the material or tell the materials owner. Section 6.2 already gives most materials two uses without these.

| Material | Version | Feature that must use it |
|---|---|---|
| aluminum | 0.2 | Conveyor belt, cheap recipe (plate); plant casing (plate) |
| stainless_steel | 0.2 | Plant casing, refinery, trays (plate) |
| nichrome | 0.2 | Ember Coil of the refinery (wire) |
| duralumin | 0.2 | Vault casing, for giant tanks and batteries (plate) |
| duralumin | 0.2 | Belt splitter body (plate) |
| tungsten | 0.2 | Ore Drum of the large ore plant (ingot) |
| polyethylene | 0.2 | Vault casing (sheet) |
| rubber | 0.2 | Conveyor belt surface (sheet) |
| tideglass | 0.2 | Aetherglass, tank controller, washing tray (crystal) |
| zephyrite | 0.2 | Fast conveyor belt (crystal) |
| hushsteel | 0.2 | Battery controller, battery terminal, dense charge cell, Ward Upgrade (plate) |
| resonant_silicon | 0.2 | Belt sorter, Ley Sounder (crystal) |
| starbrass | 0.2 | Belt splitter and sorter (gear) |
| emberbronze | 0.2 | Ember Coil (ingot), Fuel Engine (rod) |
| gloam_resin | 0.2 | Cracking Tray, which is optional: the first refinery must work without it (sheet) |
| leygold | 0.2 | Battery terminal, dense charge cell, Ley Sounder (wire) |
| caustic_soda | 0.2 | Used up by the Washing Tray of the refinery (dust) |
| dawnglass | 0.2 | Charge cells and battery controller (crystal) |
| phlogiston | 0.2 | Fastest and cleanest Fuel Engine fuel, 150 aether per mB |
| graphite | 0.3 | Chamber Focus of the node chamber (rod) |
| polyvinyl | 0.3 | Archive Shelf, Intake, Dispatcher, Annex (sheet) |
| tantalum | 0.3 | Archive Heart, Pocket Archive (ingot) |
| ember, tide, terra, gale, lumen, umbra | 0.3 | Node engineering chamber: change a node's essence, 1 mote each time |
| murkite | 0.3 | Later Rift Anchors (plate). The first one must not need it |
| dusksilver | 0.3 | Crafting Archive Desk, Foreman (wire) |
| murksteel | 0.3 | The larger storage crystals, chamber casing (plate) |
| murksteel | 0.3 | The 0.3 tools and armour (ingot, plate, rod) |
| chimesilver | 0.3 | Pocket Archive, Broadcast Upgrade (wire) |
| nodeglass | 0.3 | Chamber Window (crystal) |
| mnemosite | 0.3 | Blueprints, storage crystals (crystal) |
| hallowbrass | 0.3 | Chamber casing and focus (plate) |
| aetherweave | 0.3 | Blueprints (fibre) |
| stillwater | 0.3 | Node engineering chamber coolant |
| radiance | 0.3 | Node engineering chamber beam, for reshaping |
| hollowite | 0.3 | Well Offering, which calls the 0.3 boss (crystal) |
| ascendium | 1.0 | Top gear set (ingot, plate, rod) |
| dawnsteel | 1.0 | Reactor casing (plate) |
| starweave | 1.0 | Flight harness (fibre) |
| eclipsite | 1.0 | Reactor window (crystal) |
| mirrorsteel | 1.0 | Reactor reflector (plate) |
| superalloy | 1.0 | Reactor heat exchanger (plate) |
| niobium_tin | 1.0 | Reactor magnet ring (wire) |
| winterbreath | 1.0 | Best reactor coolant |
| panacea | 1.0 | Its canister, used on the ground, clears the corruption a meltdown leaves |
| deuterium | 1.0 | Reactor boost gas |
| blackfire | 1.0 | Crucible Key, which starts the final boss (canister) |
| axiomite | 1.0 | The Everwell, the final goal |
| axiomite | 1.0 | Top gear: permanent full charge |
| coronium | 1.0 | The Everwell (two canisters) |

### 6.2 Uses by material

Recipe names refer to section 5; leaching to section 4; "‡" to section 6.1. Source and temperature are in sections 2 to 5.

**0.2**

| Material | Comes from | Uses |
|---|---|---|
| aluminum | ore; clay | duralumin; polyethylene; Air Separator; Leaching Vat; plant casing and belts ‡ |
| titanium | ore | drill_head; catalyst_bed; washing tray ‡ |
| tungsten | ore | drill_head; hushsteel; ore plant wheel ‡; tungsten_carbide (1.0) |
| chromium | leached iron | stainless_steel; nichrome |
| manganese | leached zinc | drill_head; storage_cell |
| magnesium | salt water; oil well brine | duralumin; titanium |
| silicon | quartz and coal; sand and acid (0.3) | etched_circuit; resonant_silicon; silicon_carbide (1.0) |
| sulfur | ore, two dimensions; refinery | sulfuric_acid; rubber; gunpowder; bone meal |
| salt | ore; sea water; oil well brine | brine (chlorine, caustic soda, magnesium); aether_salt; hydrochloric_acid (0.3) |
| fluorite | ore | dawnglass; catalyst_bed |
| stainless_steel | alloy | drill_head; catalyst_bed; plant casing and trays ‡; dawnsteel (1.0) |
| nichrome | alloy | heating_coil; refinery heater ‡; superalloy (1.0) |
| duralumin | alloy | vault casing ‡; belt splitter ‡; display_panel (0.3) |
| sulfuric_acid | sulfur, oxygen | leaching 11 ores; aqua_aetheris; hydrochloric_acid (0.3) |
| caustic_soda | brine | paper; aluminium from clay; epoxy (0.3); refinery ‡ |
| chlorine | brine | circuit_board; titanium_dust; polyvinyl and epoxy (0.3) |
| oxygen | air; water | sulfuric_acid; polyethylene; rubber |
| hydrogen | water; brine | tungsten; phlogiston; bone meal; titanium_dust |
| nitrogen | air | resonant_silicon; bone meal; gallium_nitride (0.3) |
| ethylene | naphtha or petroleum gas | polyethylene; rubber; gloam_resin |
| polyethylene | ethylene | circuit_board; membrane; vault casing ‡ |
| rubber | ethylene or slime | rubber_gasket; aether_motor; belt surface ‡ |
| pyrelith | Nether ore; grown | phlogiston; emberbronze; catalyst_bed; furnace fuel |
| tideglass | ore; grown | aqua_aetheris; membrane; Electrolyser; aetherglass ‡ |
| zephyrite | mountain ore; grown | speed upgrade; Air Separator; fast belt ‡; argon sieve (0.3) |
| hushsteel | forge | storage_cell; battery controller ‡; Ward Upgrade ‡ |
| dawnglass | infused | resonant_circuit; nodeglass (0.3); eclipsite (1.0). In 0.2 also: charge cells ‡ |
| resonant_silicon | chemical reactor | resonant_circuit; belt sorter ‡; mnemosite (0.3) |
| starbrass | alloy | aether_motor; belt splitter and sorter ‡ |
| emberbronze | alloy | heating_coil; refinery burner ‡ |
| aether_salt | infused | storage_cell; membrane; cleansing salt |
| phlogiston | chemical reactor | faster steel; best engine fuel ‡; blackfire (1.0) |
| aqua_aetheris | chemical reactor | leaching magical ores; aetherium from sludge |
| gloam_resin | sludge and ethylene | resonant_circuit; Cracking Tray ‡ |
| leygold | alloy | storage_cell; resonant_circuit; battery terminal ‡ |

**0.3**

| Material | Comes from | Uses |
|---|---|---|
| cobalt | leached nickel | data_matrix; strong_magnet; storage_cell (1.0) |
| gallium | leached aluminium | gallium_nitride; logic_core |
| indium | leached zinc | solder; display_panel |
| platinum | leached nickel | logic_core; catalyst_bed; deuterium electrode and nitric_acid (1.0) |
| monazite | ore | neodymium; glowstone dust; thorium (1.0) |
| neodymium | leached monazite | strong_magnet; focus_lens |
| bismuth | leached lead | solder; chimesilver |
| tantalum | leached tin | logic_core; Archive Heart ‡ |
| graphite | coal | diamond; chamber electrode ‡; silicon_carbide, tungsten_carbide (1.0) |
| gallium_nitride | chemical reactor | logic_core; display_panel; focus_lens |
| hydrochloric_acid | salt, sulfuric acid | monazite (neodymium, thorium); silicon from sand |
| polyvinyl | ethylene, chlorine | cheap Aether Conduit; Archive Shelf and connectors ‡ |
| epoxy | ethylene, chlorine | sealed_board; data_matrix |
| argon | air | radiance; nodeglass |
| solder | alloy | logic_core; display_panel |
| ember | 8 shards | murksteel; node essence ‡; quintessence (1.0) |
| tide | 8 shards | stillwater; node essence ‡; quintessence (1.0) |
| terra | 8 shards | aetherweave; node essence ‡; quintessence (1.0) |
| gale | 8 shards | chimesilver; node essence ‡; soarstone (1.0) |
| lumen | 8 shards | hallowbrass; radiance; node essence ‡; horalite (1.0) |
| umbra | 8 shards | mnemosite; voidsteel; node essence ‡ |
| murkite | corrupted ore | murksteel; voidsteel; Rift Anchor ‡ |
| vexalite | corrupted ore; grown | mnemosite; focus_lens |
| hollowite | corrupted ore, rare | nodeglass; ichor; boss summoning ‡; alkahest (1.0) |
| dusksilver | corrupted ore | chimesilver; Crafting Archive Desk ‡ |
| ichor | hollowite; pools if the dimension has them | umbra shards; miasma; alkahest (1.0) |
| miasma | ichor; sludge | murksteel; growing vexalite; blackfire (1.0) |
| murksteel | forge | larger storage crystals ‡; chamber casing ‡; tools and armour ‡ |
| chimesilver | alloy | data_matrix; Pocket Archive ‡; mirrorsteel (1.0) |
| nodeglass | chemical reactor | focus_lens; chamber window ‡ |
| mnemosite | infused | data_matrix; Blueprints ‡ |
| hallowbrass | alloy | focus_lens; chamber frame ‡; dawnsteel (1.0) |
| aetherweave | infused | pipe filters; Blueprints ‡; starweave (1.0) |
| stillwater | chemical reactor | preservation upgrade; chamber coolant ‡; winterbreath, panacea (1.0) |
| radiance | chemical reactor | nodeglass; chamber beam ‡; soarstone (1.0) |

The first nodeglass needs radiance, which needs no nodeglass, so there is no circle.

**1.0**

| Material | Comes from | Uses |
|---|---|---|
| iridium | End ore | ascendium; control_rod |
| osmium | leached iridium | mirrorsteel; flight_core |
| thorium | leached monazite | heavy_aetherium; superalloy |
| zirconium | leached titanium | fuel_cell; control_rod; dawnsteel |
| boron | calcite | control_rod; strong_magnet |
| lithium | mud; oil well brine | storage_cell; duralumin |
| niobium | leached tungsten | niobium_tin; superalloy |
| helium | End stone; petroleum gas | winterbreath; coronium |
| deuterium | water, platinum electrode | heavy_aetherium; reactor boost ‡ |
| nitric_acid | water, nitrogen | leaching iridium; polyimide; alkahest |
| polyimide | polyethylene, nitric acid | starweave; superconducting_coil |
| silicon_carbide | silicon, graphite | fuel_cell; drill_head |
| superalloy | alloy | flight_core; heat exchanger ‡ |
| niobium_tin | alloy | superconducting_coil; reactor magnet ring ‡ |
| tungsten_carbide | alloy | drill_head; ascendant_core |
| empyrium | End ore | ascendium; stillgold; starweave |
| nullite | End ore | eclipsite; soarstone; stillgold; axiomite; quintessence |
| heavy_aetherium | forge; recovered | fuel_cell; ascendant_core |
| spent_aetherium | reactor | blackfire; recovered heavy aetherium |
| aether_plasma | reactor | ascendium; coronium |
| quintessence | ritual | panacea; axiomite |
| ascendium | forge | ascendant_core; top gear ‡ |
| dawnsteel | forge | control_rod; reactor casing ‡ |
| starweave | infused | flight_core; elytra; flight harness ‡ |
| eclipsite | chemical reactor | control_rod; reactor window ‡ |
| horalite | infused | chronal_upgrade; ascendant_core |
| alkahest | chemical reactor | leaching empyrium; recovering heavy aetherium |
| panacea | chemical reactor | enchanted golden apple; clears corruption ‡ |
| stillgold | forge | chronal_upgrade; ascendant_core |
| soarstone | infused | flight_core; elytra |
| axiomite | forge | the Everwell ‡; gear charge ‡ |
| blackfire | chemical reactor, first without and later with spent aetherium | eclipsite; Crucible Key ‡ |
| mirrorsteel | alloy | superconducting_coil; reactor reflector ‡ |
| coronium | chemical reactor | horalite; axiomite; the Everwell ‡ |
| winterbreath | chemical reactor | stillgold; superconducting_coil; reactor coolant ‡ |

---

## 7. How forms and work stay limited

### 7.1 Rules

1. A form is listed only if a recipe uses or makes it. A test enforces it (section 9).
2. Nuggets only where metal arrives as nuggets or a recipe takes them. New alloys have an ingot and at most two shapes, with no block, nugget or dust.
3. A storage block only for materials that are mined in bulk.
4. Slurries only for metals with a crushed form.
5. Molten fluids only for the metals in `Cast.METALS`.
6. Crushing an ingot to dust exists only where dust does.

### 7.2 Totals

Counted from the rows above. "Items" includes the block items; buckets and canisters come on top, one per fluid.

| Version | Material items | Of those, blocks | Fluids |
|---|---|---|---|
| 0.1 (exists) | 105 | 24 | 32 |
| 0.2 | 79 | 26 | 20 |
| 0.3 | 63 | 10 | 16 |
| 1.0 | 56 | 6 | 18 |

So the 105 new materials add 198 items, an average of 1.9 each. If every new material had all twelve 0.1 forms, that would be 1,260.

### 7.3 Textures and scripts

`tools/textures/materials.py` reads the Java rows, and so does `generate_modular_arms.py`. Both use patterns that allow only capital letters in names, positive temperatures and three factories, so `SULFURIC_ACID` would fail. Move one reader to `tools/materials_java.py` and use it in both:

```python
ENTRY = re.compile(r'^    ([A-Z_]+)\("([^"]+)", 0x([0-9A-F]{6}), (\d), ([\w.]+), (-?\d+), '
                   r'(\w+)\((?:\w+\(\))?\)((?:, [A-Z_]+)*)\)[,;]', re.M)
```

The number of matches must equal the number of lines matching `^    [A-Z_]+\("`. Each row stays on one line.

New shapes: CRYSTAL (three by-position variants), SHEET, FIBER, MOTE (the essence glow of the shards in a round drop); new host rocks: netherrack, end stone, Tarnish rock, all drawn by our own code. The deposit pattern is chosen by position among ores, so appended ores do not change the look of old ones. Alloys keep the braced look only where they have a block. Quintessence gets a hand-made texture with all six colours.

### 7.4 Performance

`MachineBlockEntity.acceptsItem` and `acceptsFluid` go through every recipe of a machine for every item that a pipe offers. With several times as many recipes, `MachineRecipes` should also keep, per machine, a `Set<Item>` of valid ingredients (with a separate one for the catalyst slot) and a `Set<Fluid>` per input tank, built with the same grouping and dropped on reload. No recipe here depends on item components, so testing the item alone is right. This is worth doing first in 0.2.

---

## 8. Modular Arms

Each version adds its part metals to `ModularArmsHooks.PART_MATERIALS`, `TOOLS` and `TRAITS`. These are exactly the metals in `Cast.METALS`:

| Version | Metals |
|---|---|
| 0.2 | titanium, tungsten, stainless_steel, hushsteel, starbrass, emberbronze |
| 0.3 | cobalt, murkite, dusksilver, murksteel, hallowbrass |
| 1.0 | iridium, superalloy, dawnsteel, empyrium, ascendium |

Smeltery temperature is `min(meltingPoint, 1800)`, because Liquid Aether burns at 1,800 and a test requires that it melts everything. Tier 2 and up are cast only, by the existing rule.

**Hot metals:** titanium, tungsten, murkite, iridium and empyrium melt in the Smeltery only from ingot, nugget, block, plate and rod. Ore, raw, crushed and dust get no melting recipe, or casting would skip their chemistry. The script needs the same test as `furnaceSmelts()`, and `ModularArmsTests.smelteryMeltsEveryForm` the same exception. Other metals melt from every form they have.

 No smeltery alloy recipes for new alloys: they would skip the kiln's crystals or the forge. `ALLOYS` in the script stays as it is. Melting recipes are written only for the forms that exist.

Suggested `TOOLS` values (durability, attack, handle, extra, speed, harvest, enchantability, sort, trait):

```python
    "titanium":        (820, 3.5, 1.25, 160, 8.0, "diamond", 14, 110, "modulararms:aquadynamic"),
    "tungsten":        (1100, 4.5, 0.8, 260, 5.5, "diamond", 6, 111, "modulararms:heavy"),
    "stainless_steel": (1000, 4.0, 1.2, 200, 7.5, "diamond", 11, 112, "modulararms:aquadynamic"),
    "hushsteel":       (1250, 4.3, 1.1, 240, 7.5, "diamond", 12, 114, "modulararms:dense"),
    "starbrass":       (600, 3.3, 1.2, 140, 10.0, "diamond", 22, 107, "aetherworks:aetheric"),
    "emberbronze":     (650, 3.8, 1.1, 130, 8.0, "diamond", 15, 106, "modulararms:superheat"),
    "cobalt":          (780, 3.7, 1.05, 130, 11.0, "diamond", 13, 115, "modulararms:magnetic"),
    "murkite":         (1200, 4.4, 0.95, 220, 7.5, "netherite", 9, 118, "modulararms:heavy"),
    "dusksilver":      (700, 4.0, 1.0, 120, 9.5, "netherite", 24, 119, "modulararms:insightful"),
    "murksteel":       (1700, 5.0, 1.1, 300, 8.5, "netherite", 12, 126, "aetherworks:voidbound"),
    "hallowbrass":     (900, 4.0, 1.2, 160, 10.0, "netherite", 26, 121, "modulararms:holy"),
    "iridium":         (1900, 4.8, 1.0, 340, 8.0, "netherite", 12, 128, "modulararms:dense"),
    "superalloy":      (1800, 4.6, 1.25, 280, 9.0, "netherite", 12, 127, "modulararms:superheat"),
    "dawnsteel":       (2000, 5.2, 1.2, 320, 9.5, "netherite", 18, 130, "modulararms:holy"),
    "empyrium":        (1500, 5.5, 1.1, 240, 12.0, "netherite", 28, 131, "aetherworks:aetheric"),
    "ascendium":       (2600, 6.5, 1.3, 420, 12.0, "netherite", 25, 140, "aetherworks:voidbound"),
```

Traits for the other modules (`TRAITS`) must also be filled for each: choose only from names already in that table, which are known to exist.

---

## 9. Balance rules and tests

**No energy loop.** `electrolyser/water` costs 8,000 aether for 1,000 mB hydrogen. With the Relaxed preset, four Efficiency Upgrades and Lumen this falls to `8000 x 0.6 x 0.41 x 0.7`, about 1,378, while generators give 1.5 times as much. So **hydrogen, oxygen and deuterium are never fuel**, as `design_02.md` also says. Phlogiston uses up pyrelith, which costs an ember shard, so it makes no loop. One ember shard gives two crystals and 1,000 mB, so at 150 aether per mB 150,000 aether. The first draft had 300, which made one Node Tap near an ember node, with amethyst, worth more than an oil well. A crystal burnt in the Aether Burner gives 48,000, so the engine still pays.

**No metal from nothing.** `worth` in `MachineTests` changes: RAW and ore blocks 4 (was 3), CRUSHED 2 (was 1.5), slurry still 1/200 per mB, all shapes as they are. CRYSTAL, SHEET, FIBER and MOTE are not metal. The test skips a recipe's output if `Leaching` lists it as a byproduct of that recipe, and skips the listed sources: `aluminum_from_clay`, `sludge_recovery`, `leaching_vat/monazite`, `lithium`, `centrifuge/brine`, `electrolyser/brine`. For everything else, metal out must not exceed metal in.

**Smeltery.** Raw ore of a metal that a furnace can smelt keeps giving 2 ingots, the same as the Crusher. Hot metals: section 8. The acid route remains better, so nothing needs to change.

| Test | Class | Checks |
|---|---|---|
| everyMaterialHasTwoUses | `gametest/MaterialTests` (new) | Counts recipes that consume any form or fluid of the material. Reshaping (press, packing, crushing, smelting into itself) does not count. Uses that are no recipe (engine fuel, coolant, boost, tray, ritual condition, gear) are named in one map `MaterialTests.OTHER_USES`, each with the class that does it. At least 2 for all, once the version's features are in |
| everyFormIsUsed | same | Each registered form is the input or output of a recipe other than packing |
| kindsMatchForms | same | A metal has an ingot; a crystal, mineral, polymer or mote has none; a fluid has no items; a null mining tag has no blocks |
| coloursDiffer | same | No two materials of one kind have the same colour |
| hotMetalsNeedMachines | same | No smelting or blasting recipe gives titanium, tungsten, murkite, iridium or empyrium |
| leachingGivesFour | same | Runs 4 crushed iron through a real vat and crystalliser: 8 dust and 4 chromium nuggets. Stops, without loss, when either output is full, and after a save and load mid-way |
| fluidsKeepTheirTank | same | Each fluid has one input tank per machine |
| noRecipeHidesAnother | same | If everything one recipe needs is also part of another recipe of that machine, the other must be the larger one, so it is chosen |
| gasesCannotBePoured | `FluidTests` | A canister of chlorine does nothing in the world and keeps its contents |
| regionalVeins | `WorldgenTests` | Each regional vein is in its biomes and not in plains; the sum in any biome is at most 0.40 |
| everythingCanBeObtained | `GuideTests` | Start set also gets `oreDrop()` and ore blocks of all ores. Fluids that a structure makes (oil products, `aether_plasma`) and `spent_aetherium` are read from that structure's own output list, not written by hand |
| oldWorldLoads | manual, per version | A 0.1 world with filled machines, tanks and chests opens with nothing missing |

`WorldgenTests.biomesUseVeinsInsteadOfVanillaOres` must ask for the nine 0.1 ores only, no longer `AetherMaterial.ores()`. The guide's "All nine ores" becomes "All ores".

**Edge cases.** Machines already finish a job only if every output fits, so a full byproduct slot pauses the vat and nothing is lost. A job cut off by a chunk unload continues from its saved progress. Two players share one machine as they do now. No material code runs per tick.

---

## 10. Work steps

The steps below say what belongs together. **`design_order.md` says who does them and wins if the two differ.** Step A goes first, since everything waits for it.

| Step | Files | Content |
|---|---|---|
| **A. Core** | `material/AetherMaterial`, `Form`, `MaterialKind`, `registry/MaterialItems`, `fluid/ModFluids`, `datagen/MaterialData`, `datagen/Job` (moved out of `MachineData`, package-private, unchanged), `tools/materials_java.py` | Kinds, forms, fluids, rows of this version. `material/PartItems` registers all parts of the version here too, because every other builder uses them |
| **B. Recipes** | `material/Leaching`, `datagen/ChemistryData` (sections 5.2 to 5.4 except crafting), `datagen/AlloyData` (5.5), `datagen/PartData` (parts, crafting) | All recipes here |
| **C. World** | `datagen/WorldgenData`, `gametest/WorldgenTests` | Section 3 |
| **D. Look and text** | `tools/textures/materials.py`, `client/FluidClient`, `FluidData.itemModels` and names, guide chapter "Materials" and new chapter "Chemistry" | Section 7.3 |
| **E. Checks and Modular Arms** | `gametest/MaterialTests`, changes to the four loops in 1.4, `tools/generate_modular_arms.py`, `ModularArmsHooks`, `ModularArmsData` | Sections 8 and 9 |
| **Machines** (0.2 machine builder) | `MachineType`, `MachineBlockEntity`, `EssenceBonus`, `MachineRecipes`, `datagen/MachineData` | Section 5.1 and 7.4 |

Rows are added version by version, not all at once: a material must not appear before its uses. In 0.2 only block 2.1 is pasted.

The guide lists ores and alloys from data. Every new ore needs one line of text, `materials.<id>`, saying where it is found. Chemistry pages show recipes with the existing `job(...)` pictures. Advancements: 0.2 see `design_02.md` section 12; 0.3 "Rare Earth" (neodymium), "Six in Hand" (all six motes); 1.0 "The Fifth Element" (quintessence), "Ascendant" (ascendium).
