#!/usr/bin/env python3
"""Balance checker for Aetherworks (docs/design/design_03_10.md, section 10, steps 1 and 2).

    python tools/balance.py                 self-test, all checks and the tables; exit code 1 if a check fails
    python tools/balance.py --csv FILE      also writes every item and fluid for all three presets
    python tools/balance.py --item ID       what one of that item takes, down to the raw things
    python tools/balance.py --markdown FILE also writes the tables as Markdown
    python tools/balance.py --self-test     only feeds the checks small broken examples

It reads the generated recipes and tags, the fuel tables in src/main/resources, the numbers it needs from the Java sources,
and the recipes of Minecraft and NeoForge from build/moddev/artifacts (made by any Gradle run). It never writes to the
project unless asked to. If a number cannot be found in the Java sources any more it stops with exit code 2, rather than go
on with an old one.

Units. Fluids are in mB, times in ticks. "Points" measure digging and gathering: 1 is one block of iron ore, and other ores
cost more the rarer their veins are (the square root of the abundance). An item that comes together with others from one job
is charged the whole job, unless the others are needed too.
"""
import argparse
import glob
import itertools
import json
import math
import os
import re
import sys
import zipfile
from collections import Counter, defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = os.path.join(ROOT, "src/main/java/com/aetherworks")
GENERATED = os.path.join(ROOT, "src/generated/resources/data")
RESOURCES = os.path.join(ROOT, "src/main/resources/data")
ARTIFACTS = os.path.join(ROOT, "build/moddev/artifacts")
PRESETS = ("Relaxed", "Challenging", "Hardcore")
AW, MC = "aetherworks:", "minecraft:"
AETHER, WATER, LIQUID = "aether", "fluid:minecraft:water", "fluid:aetherworks:liquid_aether"
BUCKET = 1000

# ---- What this script has to assume. Everything else is read. ------------------------------------------------------------

# Points for one piece of what is gathered in the vanilla world. Ores of the mod are priced by their veins instead.
GATHERED = {"coal": .6, "redstone": .4, "lapis_lazuli": .4, "quartz": 1, "diamond": 10, "emerald": 15, "amethyst_shard": 1, "flint": .5, "clay_ball": .2, "sand": .2,
            "red_sand": .2, "gravel": .2, "cobblestone": .1, "cobbled_deepslate": .15, "netherrack": .1, "soul_sand": .3, "end_stone": .2, "calcite": .3, "mud": .2, "dirt": .1,
            "blackstone": .1, "basalt": .1, "obsidian": 1.5, "crying_obsidian": 3, "ancient_debris": 30, "oak_log": .5, "string": 1, "slime_ball": 2, "ender_pearl": 4,
            "blaze_rod": 4, "gunpowder": 2, "feather": .5, "leather": 1.5, "bone": 1, "sugar_cane": .2, "wheat": .3, "apple": 2, "phantom_membrane": 5, "glowstone_dust": .5,
            "bell": 15, "white_wool": 1, "ink_sac": 1, "kelp": .2, "nether_wart": .5, "honeycomb": 1, "elytra": 60}
# Points for what only this mod gathers and has no vein.
FOUND = {"tar_sand": .3, "hushwood_log": .7, "tarnstone": .2, "deep_tarnstone": .2, "vexalite_cluster": 4}
SHARD_POINTS, LIQUID_POINTS, ICHOR_POINTS = .5, 1 / 1000, 3 / 1000
# Only to choose between recipes: a piece of coal in a burner gives 32,000 aether, and machines do not cost much attention.
AETHER_PER_POINT, TICKS_PER_POINT = 40_000, 2_400
# Points that a player digs and gathers in an hour, for the estimate of playing time.
POINTS_PER_HOUR = 500
# Minutes for a fight, with getting ready for it. They count as digging that was not done.
FIGHT, FIGHTS = "minutes of fighting", {"hollow_engineer": 5, "wellmaw": 10, "unfinished": 15}
# Burn times of vanilla fuels worth looking at, in furnace ticks.
VANILLA_FUEL = {"coal": 1600, "charcoal": 1600, "coal_block": 16000, "lava_bucket": 20000, "blaze_rod": 2400, "dried_kelp_block": 4001, "oak_log": 300, "oak_planks": 300, "stick": 100}
# An ordinary oil field: the middle of the dice in OilFields.roll, at three quarters of its pressure.
FIELD_FLOW, FIELD_PRESSURE = 6.5, .75

# Loops in which a thing grows by using up other goods. Each was looked at; the recipe named is left out of the strict check.
PAID_GROWTH = {
    "aetherworks:pearl_weaving": "one umbra and one gale shard, 200 node aether, obsidian and amethyst give four pearls, and so four umbra shards; it is how shards of umbra are made without an umbra node",
}
# Materials that may be made from water, air, stone and aether alone, and why.
FREE_MATERIALS = {
    "salt": "sea salt, 4,000 aether each", "caustic_soda": "from sea salt", "chlorine": "from sea salt", "magnesium": "from sea salt; a planned source",
    "hydrogen": "from water", "deuterium": "from water", "oxygen": "from air or water", "nitrogen": "from air", "argon": "from air", "aether_salt": "from sea salt and Liquid Aether",
}
# Uses that are not a recipe and that a search of the Java sources would miss.
OTHER_USES = {}
# From low to high. Each must cost more than the one before it. The families of pipes, gear and crystals are found by name.
LADDERS = [
    ["storage_cell", "charge_cell", "dense_charge_cell"], ["conveyor_belt", "fast_conveyor_belt"], ["speed_upgrade", "chronal_upgrade"], ["reinforced_machine_kit", "aetheric_machine_kit", "umbral_machine_kit"],
    *[[f"{u}_upgrade", f"{u}_upgrade_2", f"{u}_upgrade_3"] for u in ("speed", "efficiency", "siphon", "ward")], ["aether_staff", "ascendant_staff"],
    ["memory_crystal_4k", "memory_crystal_32k", "memory_crystal_262k", "memory_crystal_2m"], ["fluid_crystal_64", "fluid_crystal_512", "fluid_crystal_4k", "fluid_crystal_32k"],
    ["steel_helmet", "voidsteel_helmet", "murksteel_helmet", "ascendant_crown"], ["steel_chestplate", "voidsteel_chestplate", "murksteel_chestplate", "ascendant_plate"],
    ["steel_leggings", "voidsteel_leggings", "murksteel_leggings", "ascendant_greaves"], ["steel_boots", "voidsteel_boots", "murksteel_boots", "ascendant_boots"],
    ["archive_desk", "crafting_archive_desk"], ["plant_casing", "chamber_casing", "reactor_casing"],
    ["steel_ingot", "voidsteel_ingot", "ascendium_ingot"], ["steel_ingot", "stainless_steel_ingot", "dawnsteel_ingot", "ascendium_ingot"],
    ["node_tap", "fuel_engine", "aether_reactor", "everwell"],
] + [[f"steel_{t}", f"voidsteel_{t}", f"murksteel_{t}"] for t in ("sword", "pickaxe", "axe", "shovel", "hoe")]


class Broken(Exception):
    """Something this script relies on is not there any more."""


# ---- Reading -------------------------------------------------------------------------------------------------------------

def java(path):
    with open(os.path.join(JAVA, path), encoding="utf-8") as f:
        return f.read()


def number(path, pattern):
    """A number from the Java sources. The pattern has one group."""
    found = re.search(pattern, java(path), re.S)
    if not found:
        raise Broken(f"{path} has nothing that matches {pattern}")
    return float(found.group(1).replace("_", "").rstrip("fFdDL"))


NUM = r"(-?[\d_.]+)[fFdDL]?"


class Numbers:
    """Everything that comes from the Java sources."""

    def __init__(self):
        self.knobs = {k: tuple(float(x) for x in v) for k, *v in re.findall(r"^\s+([A-Z_]+)\(\"\w+\", ([\d.]+), ([\d.]+), ([\d.]+),", java("config/Knob.java"), re.M)}
        if "MACHINE_SPEED" not in self.knobs:
            raise Broken("config/Knob.java")
        self.efficiency = number("machine/Upgrades.java", r"LEAST_USE = (0\.\d+)")  # all efficiency upgrades together, in any number
        self.thrifty = number("machine/Upgrades.java", r"thrifty \? (0\.\d+)")
        be = "machine/MachineBlockEntity.java"
        self.burner = number(be, r"BURNER_OUTPUT = " + NUM)
        self.tap_draw = number(be, r"TAP_AETHER = " + NUM)
        self.tap_energy = number(be, r"TAP_ENERGY_PER_AETHER = " + NUM)
        self.charge = number(be, r"ESSENCE_CHARGE = " + NUM)
        self.shard_draws = number(be, r"random\.nextInt\((\d+)\) == 0\) \{\s+insertOutput\(new ItemStack\(ModItems\.essenceShard")
        more = re.search(r"amount \* (\d+) / (\d+);\s+out\.add", java(be))
        if not more:
            raise Broken(be + ": more slurry")
        self.more_slurry = int(more.group(1)) / int(more.group(2))
        self.rich = 1 / number(be, r"mayGiveMore\(\) && level\.random\.nextInt\((\d+)\)")
        self.sparing = 1 - 1 / number(be, r"Effect\.SPARING && level\.random\.nextInt\((\d+)\)")
        self.purifier_cost = number(be, r"ENERGY_USE\.scale\((\d+)\)")
        self.long_burn = number(be, r"burn = burn \* (\d+) / 2") / 2
        self.smelting = number("machine/MachineRecipes.java", r"SMELTING_ENERGY = " + NUM)
        bonus = java("machine/EssenceBonus.java")
        self.bonus = {m.lower(): {a, b} for m, a, b in re.findall(r"case (\w+) -> two\(\w+, Effect\.(\w+), \w+, Effect\.(\w+)\)", bonus)}
        self.battery_uses = number("machine/EssenceBonus.java", r"case BATTERY -> (\d+);")
        self.dark = number(be, r"DARK_CHARGE \? (\d+) \* ESSENCE_CHARGE")
        self.machines = {m.lower(): (kind, int(tier)) for m, kind, tier in re.findall(r"^\s+([A-Z_]+)\(\"[^\"]+\", Kind\.(\w+), (\d)", java("machine/MachineType.java"), re.M)}
        self.materials = {}
        for name, tier, base in re.findall(r"^\s+([A-Z_]+)\(\"[^\"]+\", 0x\w+, (\d), [^\n]*?(\w+)\((?:Map|COPPER_ITEMS|IRON_ITEMS|GOLD_ITEMS|\))", java("material/AetherMaterial.java"), re.M):
            self.materials[name.lower()] = (int(tier), base)
        if len(self.materials) != len(re.findall(r"^\s+[A-Z_]+\(\"[^\"]+\", 0x", java("material/AetherMaterial.java"), re.M)):
            raise Broken("material/AetherMaterial.java: some rows cannot be read")
        self.parts = re.findall(r"= part\(\"(\w+)\"\)", java("material/PartItems.java"))
        self.veins = self.read_veins()
        self.unit = number("machine/EngineFuel.java", r"UNIT = " + NUM)
        r = "reactor/ReactorModel.java"
        self.cells = number(r, r"CELLS = (\d+)")
        self.reactor_power = number(r, r"double POWER = " + NUM)
        self.cell_ticks = number(r, r"CELL_LIFE = " + NUM)
        self.plasma = number(r, r"PLASMA = " + NUM)
        self.spent = number("reactor/ReactorBlockEntity.java", r"SPENT_PER_CELL = (\d+)")
        w = "everwell/EverwellBlockEntity.java"
        self.everwell = number(w, r"int POWER = " + NUM)
        self.everwell_liquid = number(w, r"FLUID_PER_SECOND = " + NUM)
        p = "oil/PumpjackBlockEntity.java"
        self.pump_energy, self.weakest, self.late_brine = number(p, r"PUMP_ENERGY = " + NUM), number(p, r"WEAKEST = " + NUM), number(p, r"LATE_BRINE = " + NUM)
        f = "oil/refinery/RefineryBlockEntity.java"
        self.tray_speed, self.tray_energy = number(f, r"int SPEED = " + NUM), number(f, r"TRAY_ENERGY = " + NUM)
        self.cracked, self.cracked_into = number(f, r"CRACKED = " + NUM), number(f, r"CRACKED_INTO = " + NUM)
        self.field_gas = number("oil/OilField.java", r"PLAIN\((0\.\d+)f")
        self.per_regeneration = number("node/NodeBlockEntity.java", r"CAPACITY_PER_REGENERATION = " + NUM)
        self.rich_load = number("plant/Lane.java", r"main\(r, count\) / (\d+);")

    def knob(self, name, preset):
        return self.knobs[name][preset]

    @staticmethod
    def read_veins():
        """Ore blocks for each chunk, roughly, for every material that has a vein."""
        found = defaultdict(float)
        world, land = java("datagen/WorldgenData.java"), java("datagen/TarnishLand.java")
        shapes = {m: [float(x) for x in v] for m, *v in re.findall(r"new Vein\((\w+), ([\d.]+)f?, ([\d.]+)f?, ([\d.]+)f\)", world)}
        for m, often in re.findall(r"new Spread\((\w+), \"\w*\", ([\d.]+)f", world):
            r, h, d = shapes[m]
            found[m.lower()] += float(often) * r * r * h * d
        for m, _, often, r, h, d in re.findall(r"new Regional\((\w+), \"(\w*)\", ([\d.]+)f, ([\d.]+)f?, ([\d.]+)f?, ([\d.]+)f", world):
            found[m.lower()] = max(found[m.lower()], float(often) * float(r) ** 2 * float(h) * float(d))
        for m, often, r, h, d in re.findall(r"new Vein\((\w+), ([\d.]+)f, ([\d.]+)f?, ([\d.]+)f?, ([\d.]+)f, \d+, \d+\)", land):
            found[m.lower()] = float(often) * float(r) ** 2 * float(h) * float(d)
        if len(found) < 20:
            raise Broken("the ore veins")
        return dict(found)


def pattern_blocks(path, blocks, repeats=1):
    """Counts the blocks of a FixedPattern. blocks gives an item for each letter."""
    count = Counter()
    text = java(path)
    for times, layer in re.findall(r"\.(layer|repeat)\(([^\n]*)\)", text):
        rows = re.findall(r"\"([A-Za-z.]+)\"", layer)
        for letter in "".join(rows):
            if letter in blocks:
                count[AW + blocks[letter]] += repeats if times == "repeat" else 1
    if not count:
        raise Broken(path + ": pattern")
    return count


# ---- Recipes -------------------------------------------------------------------------------------------------------------

class Recipe:
    __slots__ = ("id", "kind", "ins", "outs", "energy", "ticks", "corruption", "needs", "bonus")

    def __init__(self, id, kind, ins, outs, energy=0, ticks=0, corruption=0, needs=(), bonus=()):
        self.id, self.kind = id, kind
        self.ins = [(tuple(o), n) for o, n in ins]  # each: things that will do, and how many
        self.outs = dict(outs)
        self.energy, self.ticks, self.corruption = energy, ticks, corruption  # energy for the whole job
        self.needs = [tuple(n) for n in needs]  # must exist, is not used up
        self.bonus = set(bonus)


class Data:
    """Recipes and tags as the game would load them."""

    def __init__(self, numbers):
        self.n = numbers
        self.tags = defaultdict(list)
        self.recipes = []
        self.skipped = Counter()
        jars = [j for j in sorted(glob.glob(os.path.join(ARTIFACTS, "neoforge-*.jar"))) if "-merged" not in j and "-sources" not in j]
        extra, forge = [j for j in jars if "client-extra" in j], [j for j in jars if "client-extra" not in j]
        if not extra or not forge:
            raise Broken("build/moddev/artifacts has no Minecraft jars; run any Gradle task once")
        files = {}
        for jar in (extra[-1], forge[-1]):
            with zipfile.ZipFile(jar) as z:
                for name in z.namelist():
                    if name.startswith("data/") and name.endswith(".json") and ("/recipe/" in name or "/tags/item/" in name or "/tags/fluid/" in name):
                        self.take(files, name[5:], json.loads(z.read(name).decode("utf-8")))
        gating = os.path.join(RESOURCES, "aetherworks/datapacks/gating/data")
        for base in (RESOURCES, GENERATED, gating):
            for path in glob.glob(os.path.join(base, "**/*.json"), recursive=True):
                name = os.path.relpath(path, base).replace(os.sep, "/")
                if "/recipe/" in name and "/datapacks/" not in name or "/tags/item/" in name or "/tags/fluid/" in name:
                    with open(path, encoding="utf-8") as f:
                        self.take(files, name, json.load(f))
        for jar in glob.glob(os.path.join(ROOT, "libs/modulararms_smeltery-*.jar")):
            with zipfile.ZipFile(jar) as z:
                for name in z.namelist():
                    if name.startswith("data/modulararms_smeltery/recipe/") and name.endswith(".json"):
                        self.take(files, name[5:], json.loads(z.read(name).decode("utf-8")))
        for name, j in files.items():
            space, _, id = name.partition("/recipe/")
            self.read(f"{space}:{id[:-5]}", j)
        if sum(r.id.startswith(AW) for r in self.recipes) < 100:
            raise Broken("src/generated/resources has no recipes")
        with open(os.path.join(RESOURCES, "aetherworks/data_maps/fluid/engine_fuel.json")) as f:
            self.engine = {"fluid:" + k: v["unit_energy"] / numbers.unit for k, v in json.load(f)["values"].items()}
            f.seek(0)
            self.engine_rate = {"fluid:" + k: v["output"] for k, v in json.load(f)["values"].items()}
        with open(os.path.join(RESOURCES, "neoforge/data_maps/item/furnace_fuels.json")) as f:
            self.furnace = {k: v["burn_time"] for k, v in json.load(f)["values"].items()}
        self.furnace.update({MC + k: v for k, v in VANILLA_FUEL.items()})
        self.structures()

    def take(self, files, name, j):
        space, _, rest = name.partition("/")
        if rest.startswith("tags/"):
            _, kind, tag = rest.split("/", 2)
            key = ("fluid:" if kind == "fluid" else "") + f"{space}:{tag[:-5]}"
            if j.get("replace"):
                self.tags[key] = []
            self.tags[key] += [(v if isinstance(v, str) else v["id"]) for v in j["values"]]
        else:
            files[name] = j

    def tag(self, key, fluid=False, seen=()):
        found = []
        for v in self.tags.get(("fluid:" if fluid else "") + key, ()):
            if v.startswith("#"):
                if v[1:] not in seen:
                    found += self.tag(v[1:], fluid, seen + (key,))
            else:
                found.append(("fluid:" if fluid else "") + v)
        return list(dict.fromkeys(found))

    def options(self, j):
        if isinstance(j, list):
            return list(dict.fromkeys(itertools.chain.from_iterable(self.options(x) for x in j)))
        if "item" in j:
            return [j["item"]]
        if "tag" in j:
            return self.tag(j["tag"])
        kind = j.get("type", "").split(":")[-1]
        if kind == "compound":
            return self.options(j["children"])
        if kind == "difference":
            less = self.options(j["subtracted"])
            return [o for o in self.options(j["base"]) if o not in less]
        if kind == "components":
            items = j["items"]
            return self.tag(items[1:]) if isinstance(items, str) and items.startswith("#") else [items] if isinstance(items, str) else items
        if kind == "everwell_node":
            return [AW + "node_jar"]
        raise Broken(f"an ingredient of an unknown kind: {j}")

    def fluid(self, j):
        if "fluid" in j:
            return ["fluid:" + j["fluid"]]
        return self.tag(j["tag"], True)

    @staticmethod
    def left(ins):
        """What a crafting grid gives back."""
        back = Counter()
        for options, n in ins:
            if all(o.endswith("_bucket") for o in options):
                back[MC + "bucket"] += n
            elif options[0] in (MC + "honey_bottle", MC + "dragon_breath"):
                back[MC + "glass_bottle"] += n
        return back

    def read(self, id, j):
        kind = j["type"].split(":")[-1]
        if j["type"] == "aetherworks:machine":
            machine = j["machine"]
            ins = [(self.options(i), i.get("count", 1)) for i in j.get("inputs", ())] + [(self.fluid(f), f["amount"]) for f in j.get("fluid_inputs", ())]
            outs = Counter()
            for o in j.get("outputs", ()):
                outs[o["id"]] += o.get("count", 1)
            for o in j.get("fluid_outputs", ()):
                outs["fluid:" + o["id"]] += o["amount"]
            needs = [[AW + machine]] + ([self.options(j["catalyst"])] if "catalyst" in j else [])
            if machine == "aether_forge":
                needs += [[AW + "forge_casing"], [AW + "forge_vent"]]
            self.add(Recipe(id, machine, ins, outs, j["energy"] * j["time"], j["time"], j.get("corruption", 0), needs, self.n.bonus.get(machine, ())))
        elif kind in ("crafting_shaped", "ascendant_staff"):
            letters = Counter("".join(j["pattern"]))
            letters.pop(" ", None)
            self.craft(id, [(self.options(j["key"][k]), n) for k, n in letters.items()], j["result"])
        elif kind == "crafting_shapeless":
            self.craft(id, [(self.options(i), 1) for i in j["ingredients"]], j["result"])
        elif kind == "stonecutting":
            self.craft(id, [(self.options(j["ingredient"]), 1)], j["result"])
        elif kind == "smithing_transform":
            self.craft(id, [(self.options(j[k]), 1) for k in ("template", "base", "addition") if j.get(k)], j["result"])
        elif kind == "smelting":
            self.add(Recipe(id, "aether_furnace", [(self.options(j["ingredient"]), 1)], {j["result"]["id"]: j["result"].get("count", 1)},
                            self.n.smelting * j["cookingtime"] / 2, j["cookingtime"] / 2, 0, [[MC + "furnace"]], self.n.bonus["aether_furnace"]))
        elif kind in ("blasting", "smoking", "campfire_cooking"):
            self.add(Recipe(id, "furnace", [(self.options(j["ingredient"]), 1)], {j["result"]["id"]: j["result"].get("count", 1)}, self.n.smelting * j["cookingtime"], j["cookingtime"]))
        elif kind == "ritual":
            ins = [(self.options(j["center"]), 1)] + [(self.options(p), 1) for p in j["pedestals"]] + [(["node aether"], j["aether"])]
            outs = Counter()
            if "result" in j:
                outs[j["result"]["id"]] += j["result"].get("count", 1)
                for options, n in ins:
                    if options[0].endswith("_bucket"):
                        outs[MC + "bucket"] += n
            elif j["effect"] == "summon":
                ins.append(([FIGHT], FIGHTS["hollow_engineer"]))
                outs = self.loot("hollow_engineer")
            elif j["effect"] == "ascend" and os.path.exists(os.path.join(GENERATED, "aetherworks/loot_table/entities/unfinished.json")):
                ins.append(([FIGHT], FIGHTS["unfinished"]))
                self.add(Recipe(id, "boss", ins, self.loot("unfinished"), number("finale/AscendRitual.java", r"ENERGY = " + NUM), 0, 0, [[AW + "aether_reactor"], [AW + "ritual_altar"]]))
                return
            elif j["effect"] == "open_rift":
                outs["the Tarnish"] = 1
            else:
                self.skipped["rituals without a result"] += 1
                return
            self.add(Recipe(id, "ritual " + j["effect"], ins, outs, 0, 100, 0, [[AW + "ritual_altar"], [AW + "ritual_pedestal"]]))
        elif kind == "ore_plant":
            stage = j["stage"]
            ins = [(self.options(j["ingredient"]), 1), (["fluid:aetherworks:lubricant"], j.get("lubricant", 0))]
            if j.get("water"):
                ins.append(([WATER], j["water"]))
            if j.get("acid"):
                ins.append((["fluid:" + j["acid"]["id"]], j["acid"]["amount"]))
            outs = Counter({j["result"]["id"]: j["result"].get("count", 1)})
            for b in j.get("byproducts_of_two", ()):
                outs[b["id"]] += b.get("count", 1) / 2
            if j.get("sludge"):
                outs["fluid:aetherworks:aether_sludge"] += j["sludge"]
            parts = {"crush": 1, "wash": 2, "leach": 3}[stage]
            needs = [[AW + "ore_plant"], [AW + "plant_casing"], [AW + "plant_port"]] + [[AW + p] for p in ("ore_drum", "slurry_drum", "leaching_rack")[:parts]]
            # A full stack is worked in the time of one, so a single ore has a share of it.
            self.add(Recipe(id, "ore_plant " + stage, ins, outs, j["energy"], j["time"] / 64, j.get("corruption", 0), needs, {"RICH_LOAD", "THRIFTY"}))
        elif kind == "refining":
            self.refining(id, j)
        elif j["type"].startswith("modulararms_smeltery:"):
            if kind == "melting":
                self.add(Recipe(id, "smeltery", [(self.options(j["ingredient"]), 1)], {"fluid:" + j["result"]["id"]: j["result"]["amount"]}))
            elif kind in ("casting_table", "casting_basin"):
                cast = [([AW + "cast"], 0)] if "cast" in j else []
                self.add(Recipe(id, "smeltery", [(self.fluid(j["fluid"]), j["amount"])] + cast, {j["result"]["id"]: j["result"].get("count", 1)}))
            elif kind == "alloy":
                self.add(Recipe(id, "smeltery", [(["fluid:" + i["id"]], i["amount"]) for i in j["inputs"]], {"fluid:" + j["result"]["id"]: j["result"]["amount"]}))
        else:
            self.skipped[j["type"]] += 1

    def craft(self, id, ins, result):
        outs = Counter({result["id"]: result.get("count", 1)})
        outs.update(self.left(ins))
        self.add(Recipe(id, "crafting", ins, outs))

    def add(self, r):
        r.ins = [(o, n) for o, n in r.ins if n > 0]
        empty = [n for o, n in r.ins if not o]
        if empty:
            self.skipped["with an empty tag"] += 1
            if r.id.startswith(AW) and "modulararms" not in r.id:
                raise Broken(f"{r.id} asks for a tag that is empty")
            return
        self.recipes.append(r)

    @staticmethod
    def loot(creature):
        """What a creature drops on average, without Looting."""
        with open(os.path.join(GENERATED, f"aetherworks/loot_table/entities/{creature}.json")) as f:
            table = json.load(f)
        mean = lambda v: v if isinstance(v, (int, float)) else (v["min"] + v["max"]) / 2
        outs = Counter()
        for pool in table["pools"]:
            chance = mean(pool["rolls"])
            for c in pool.get("conditions", ()):
                chance *= c.get("chance", 1)
            weight = sum(e.get("weight", 1) for e in pool["entries"])
            for e in pool["entries"]:
                count = 1
                for fn in e.get("functions", ()):
                    if fn["function"].endswith("set_count"):
                        count = mean(fn["count"])
                outs[e["name"]] += chance * count * e.get("weight", 1) / weight
        return outs

    def refining(self, id, j):
        n, trays = self.n, j["min_trays"]
        crude = ["fluid:" + j["input"]["fluid"]]
        size = j["input"]["amount"]
        plain = {"fluid:" + o["id"]: o["amount"] for o in j["outputs"]}
        needs = [[AW + p] for p in ("refinery", "ember_coil", "fraction_tray", "plant_casing", "plant_port")]
        time = size / (n.tray_speed * trays)
        self.add(Recipe(id, "refinery", [(crude, size)], plain, time * n.tray_energy * trays, time, j.get("corruption", 0), needs))
        residue = "fluid:aetherworks:residue"
        cracking = min(12 - trays, int(plain.get(residue, 0) // n.cracked))
        if cracking > 0:
            outs = Counter(plain)
            outs[residue] -= cracking * n.cracked
            for more in ("naphtha", "diesel"):
                outs["fluid:aetherworks:" + more] += cracking * n.cracked_into
            outs[AW + "coke"] += cracking / 10
            self.add(Recipe(id + "+cracking", "refinery", [(crude, size)], {k: v for k, v in outs.items() if v > 0}, time * n.tray_energy * (trays + cracking), time,
                            j.get("corruption", 0), needs + [[AW + "cracking_tray"]]))
        outs = Counter(plain)
        outs[AW + "sulfur_dust"] += .2
        self.add(Recipe(id + "+washing", "refinery", [(crude, size), ([AW + "caustic_soda_dust"], .2)], outs, time * n.tray_energy * (trays + 2), time, j.get("corruption", 0) / 2,
                        needs + [[AW + "washing_tray"]]))

    def structures(self):
        """What is made by something other than a recipe file."""
        n = self.n
        for r in list(self.recipes):
            for thing in list(r.outs) + [o for options, _ in r.ins for o in options]:
                if thing.startswith(AW) and thing.endswith("_bucket"):
                    self.bucket("fluid:" + thing[:-7])
        for m, (tier, base) in n.materials.items():
            if base in ("gas", "liquid"):
                self.bucket("fluid:" + AW + m)
        # Per 1,000 ticks of one well.
        liquid = 1000 * FIELD_FLOW * (n.weakest + (1 - n.weakest) * FIELD_PRESSURE)
        brine = liquid * n.late_brine * (1 - FIELD_PRESSURE)
        self.add(Recipe("(oil well)", "pumpjack", [], {"fluid:aetherworks:crude_oil": liquid - brine, "fluid:aetherworks:brine": brine, "fluid:aetherworks:petroleum_gas": (liquid - brine) * n.field_gas},
                        1000 * n.pump_energy, 1000, .5 * (liquid - brine) / 1000, [[AW + "pumpjack"], [AW + "well_pipe"], [AW + "plant_casing"], [AW + "plant_port"]]))
        self.add(Recipe("(blighted oil well)", "pumpjack", [], {"fluid:aetherworks:blight_oil": liquid - brine}, 1000 * n.pump_energy, 1000, .5 * (liquid - brine) / 1000,
                        [[AW + "pumpjack"], [AW + "well_pipe"], [AW + "plant_casing"], [AW + "plant_port"]]))
        self.add(Recipe("(purifier)", "purifier", [(["fluid:aetherworks:aether_sludge"], 1000)], {AW + "aetherium_dust": 1, WATER: 900}, 10 * n.purifier_cost, 200, 0, [[AW + "purifier"]], {"PANNING"}))
        plasma = n.plasma * n.cell_ticks / n.cells
        reactor = [[AW + p] for p in ("aether_reactor", "reactor_casing", "reactor_core", "reactor_coil", "reactor_vent", "reactor_port")]
        self.add(Recipe("(reactor)", "aether_reactor", [([AW + "fuel_cell"], 1)], {AW + "spent_aetherium_ingot": n.spent, "fluid:aetherworks:aether_plasma": plasma}, 0, n.cell_ticks / n.cells, 0, reactor))
        self.add(Recipe("(Wellmaw)", "boss", [([AW + "well_offering"], 1), ([FIGHT], FIGHTS["wellmaw"])], self.loot("wellmaw"), 0, 0, 0, [["the Tarnish"]]))
        # The last boss is still being written: its numbers are those of the design until its files are there.
        made = {o for r in self.recipes for o in r.outs}
        self.provisional = []
        if AW + "crucible_key" not in made:
            self.provisional.append("crucible_key")
            self.craft("(crucible_key, from the design)", [([AW + i], c) for i, c in (("blackfire_bucket", 1), ("hollow_core", 1), ("wellbone", 1), ("mirrorsteel_plate", 2), ("quintessence_mote", 1))],
                       {"id": AW + "crucible_key"})
        if AW + "godspark" not in made:
            self.provisional.append("the drops of the Unfinished")
            self.add(Recipe("(the Unfinished, from the design)", "boss", [([AW + i], c) for i, c in (("crucible_key", 1), ("ascendium_plate", 4), ("eclipsite_crystal", 2), ("murksteel_plate", 2))]
                            + [(["node aether"], 700), ([FIGHT], FIGHTS["unfinished"])], {AW + "unfinished_plate": 6, AW + "godspark": 1}, 2_000_000, 0, 0, reactor))

    def bucket(self, fluid):
        filled = fluid[6:] + "_bucket"
        if any(r.id == f"(fill {filled})" for r in self.recipes[-400:]):
            return
        self.recipes.append(Recipe(f"(fill {filled})", "bucket", [([fluid], BUCKET), ([MC + "bucket"], 1)], {filled: 1}))
        self.recipes.append(Recipe(f"(empty {filled})", "bucket", [([filled], 1)], {fluid: BUCKET, MC + "bucket": 1}))


# ---- World settings and bonuses ------------------------------------------------------------------------------------------

SLUDGE = "fluid:aetherworks:aether_sludge"


def played(r, n, preset, best=False):
    """(ins, outs, energy, ticks, corruption) of a recipe in a world with that preset, with every bonus at once if best."""
    speed, use = n.knob("MACHINE_SPEED", preset), n.knob("ENERGY_USE", preset)
    outs, ins, energy, ticks = dict(r.outs), r.ins, r.energy, r.ticks
    if r.kind not in ("crafting", "bucket", "smeltery", "boss", "furnace", "aether_reactor", "purifier") and not r.kind.startswith("ritual"):
        ticks /= speed
        energy *= use / speed
    elif r.kind == "purifier":
        energy *= use
    clean = r.kind in ("slurry_washer", "leaching_vat")
    for o in outs:
        slurry = "clean_" in o and o.endswith("_slurry")
        if clean and slurry:
            outs[o] *= n.knob("SLURRY_YIELD", preset)
        if r.kind in ("slurry_washer", "ore_plant wash") and o == SLUDGE:
            outs[o] *= n.knob("SLUDGE_AMOUNT", preset)
        if best and "MORE_SLURRY" in r.bonus and o.endswith("_slurry"):
            outs[o] *= n.more_slurry
    if r.kind in ("ore_plant wash", "ore_plant leach"):
        first = next(iter(outs))
        outs[first] *= n.knob("SLURRY_YIELD", preset) * (1 + 1 / n.rich_load if best else 1)
    if best:
        if outs:
            first = next(iter(outs))
            solid = sum(v for k, v in r.outs.items() if not k.startswith("fluid:"))
            if {"RICH_SPIN", "RICH_CRYSTAL"} & r.bonus and not first.startswith("fluid:") or "RICH_ORE" in r.bonus and solid > sum(c for _, c in r.ins):
                outs[first] += n.rich
        if "PANNING" in r.bonus:
            outs[AW + "aetherium_dust"] *= 2
        if "SPARING" in r.bonus:
            ins = [(o, c * n.sparing) if o[0].startswith("fluid:") else (o, c) for o, c in ins]
        if r.kind in n.bonus or r.kind.startswith("ore_plant") or r.kind in ("refinery", "pumpjack"):
            energy *= n.efficiency * (n.thrifty if "THRIFTY" in r.bonus else 1)
    return ins, outs, energy, ticks, r.corruption * n.knob("CORRUPTION_GAIN", preset)


def power_recipes(data, preset, best):
    """Everything that turns goods into aether, as recipes whose energy is negative."""
    n = data.n
    gain, long = n.knob("GENERATOR_OUTPUT", preset), n.long_burn if best else 1
    made = []
    for item, burn in data.furnace.items():
        back = {MC + "bucket": 1} if item.endswith("_bucket") else {}
        made.append(([((item,), 1)], back, -burn / 2 * n.burner * gain * long, f"(burn {item})"))
    for fluid, each in data.engine.items():
        made.append(([((fluid,), BUCKET)], {}, -each * BUCKET * gain * long, f"(burn {fluid[6:]})"))
    lasts = n.battery_uses * n.knob("ESSENCE_DURATION", preset) * n.charge * gain
    made.append(([((AW + "lumen_shard",), 1)], {}, -lasts, "(lumen shard in a battery)"))
    made.append(([((AW + "umbra_shard",), 1)], {}, -lasts * n.dark, "(umbra shard in a battery)"))
    cell = n.reactor_power / n.cells * n.cell_ticks * n.knob("REACTOR_OUTPUT", preset)
    made.append(([((AW + "fuel_cell",), 1)], {AW + "spent_aetherium_ingot": n.spent}, -cell, "(fuel cell in a reactor)"))
    return made


# ---- Loops ---------------------------------------------------------------------------------------------------------------

def simplex(columns, gain, eps=1e-8):
    """
    Finds how often to run each recipe so that no thing is used up and the gain is largest, with all runs together at most 1.
    columns: for each recipe {row: net change}. gain: for each recipe its share in the goal. Returns (gain, runs).
    """
    rows = sorted({k for c in columns for k in c}, key=str)
    index = {k: i for i, k in enumerate(rows)}
    m, size = len(rows), len(columns)
    table = [dict() for _ in range(m + 1)]
    for j, c in enumerate(columns):
        for k, v in c.items():
            if v:
                table[index[k]][j] = -v
        table[m][j] = 1.0
    right = [0.0] * m + [1.0]
    # A tiny different amount for each row keeps it from going round in circles. The answer is checked without it.
    right = [r + 1e-9 * (1 + (i * 7919 % 1009) / 1009) for i, r in enumerate(right[:-1])] + [1.0]
    for i in range(m + 1):
        table[i][size + i] = 1.0
    goal = {j: -g for j, g in enumerate(gain) if g}
    basis = [size + i for i in range(m + 1)]
    for _ in range(20000):
        enter = min(goal, key=lambda j: (goal[j], j), default=None)
        if enter is None or goal[enter] > -eps:
            break
        best, leave = None, None
        for i, row in enumerate(table):
            a = row.get(enter, 0)
            if a > eps:
                ratio = right[i] / a
                if best is None or ratio < best - 1e-15 or abs(ratio - best) <= 1e-15 and basis[i] < basis[leave]:
                    best, leave = ratio, i
        if leave is None:
            raise Broken("the search for loops has no limit")
        pivot = table[leave]
        a = pivot[enter]
        table[leave] = pivot = {j: v / a for j, v in pivot.items() if abs(v) > 1e-13}
        right[leave] /= a
        for i, row in enumerate(table):
            f = row.get(enter)
            if i == leave or not f:
                continue
            for j, v in pivot.items():
                new = row.get(j, 0) - f * v
                if abs(new) > 1e-13:
                    row[j] = new
                else:
                    row.pop(j, None)
            right[i] -= f * right[leave]
        f = goal[enter]
        for j, v in pivot.items():
            new = goal.get(j, 0) - f * v
            if abs(new) > 1e-13:
                goal[j] = new
            else:
                goal.pop(j, None)
        basis[leave] = enter
    else:
        raise Broken("the search for loops did not finish")
    runs = [0.0] * size
    for i, b in enumerate(basis):
        if b < size:
            runs[b] = max(0.0, right[i])
    return sum(g * x for g, x in zip(gain, runs)), runs


def groups(edges):
    """Strongly connected groups of a graph {thing: things made from it}, without recursion."""
    index, low, stack, on, found, count = {}, {}, [], set(), [], 0
    for start in list(edges):
        if start in index:
            continue
        work = [(start, iter(edges.get(start, ())))]
        index[start] = low[start] = count
        count += 1
        stack.append(start)
        on.add(start)
        while work:
            v, more = work[-1]
            for w in more:
                if w not in index:
                    index[w] = low[w] = count
                    count += 1
                    stack.append(w)
                    on.add(w)
                    work.append((w, iter(edges.get(w, ()))))
                    break
                if w in on:
                    low[v] = min(low[v], index[w])
            else:
                work.pop()
                if work:
                    low[work[-1][0]] = min(low[work[-1][0]], low[v])
                if low[v] == index[v]:
                    group = set()
                    while True:
                        w = stack.pop()
                        on.discard(w)
                        group.add(w)
                        if w == v:
                            break
                    if len(group) > 1:
                        found.append(group)
    return found


def closure(jobs, free):
    """Everything that can be made from the free things alone. jobs: (ins, outs, aether, id)."""
    known = set(free)
    waiting = list(jobs)
    changed = True
    while changed:
        changed = False
        rest = []
        for j in waiting:
            if all(any(o in known for o in options) for options, _ in j[0]):
                new = set(j[1]) - known
                if new:
                    known |= new
                    changed = True
            else:
                rest.append(j)
        waiting = rest
    return known


def columns_for(jobs, wanted, free, strict):
    """
    Turns jobs into columns over the wanted things. An ingredient that several things will do for becomes a row of its own.
    strict: goods from outside are ignored, so growth at their expense counts too. Otherwise jobs that need them are left out.
    """
    columns, names, choices = [], [], {}
    for ins, outs, energy, id in jobs:
        column = defaultdict(float)
        good, touches = True, False
        for options, n in ins:
            if any(o in free for o in options):
                continue
            inside = [o for o in options if o in wanted]
            if not inside:
                good &= strict
                continue
            touches = True
            if len(inside) == 1:
                column[inside[0]] -= n
            else:
                key = tuple(sorted(inside))
                choices[key] = True
                column[key] -= n
        if not good or not touches:
            continue
        for o, n in outs.items():
            if o in wanted:
                column[o] += n
        if any(v > 0 for v in column.values()):
            columns.append(dict(column))
            names.append(id)
    for key in choices:
        for o in key:
            columns.append({o: -1.0, key: 1.0})
            names.append(None)
    # Fluids are counted in mB and items in pieces, so bring them to one scale.
    for c in columns:
        for k in c:
            if isinstance(k, str) and k.startswith("fluid:"):
                c[k] /= 144
            elif isinstance(k, tuple) and k[0].startswith("fluid:"):
                c[k] /= 144
    return columns, names


def growing(jobs, free, strict, skip=()):
    """Loops that give more than they take: a list of (things that grow, recipes)."""
    jobs = [j for j in jobs if j[3] not in skip]
    edges = defaultdict(set)
    for ins, outs, energy, id in jobs:
        sources = {o for options, _ in ins if not any(o in free for o in options) for o in options}
        for s in sources:
            # What grows at the expense of others is looked for along main products only. Byproducts tie nearly everything
            # together, and then the goods that pay for the growth would look like a part of it.
            edges[s].update(o for o in (list(outs)[:1] if strict else outs) if o not in free)
    found = []
    for group in groups(edges):
        columns, names = columns_for(jobs, group, free, strict)
        if not columns:
            continue
        gains = [sum(v for k, v in c.items() if isinstance(k, str)) + sum(v for k, v in c.items() if not isinstance(k, str)) for c in columns]
        best, runs = simplex(columns, gains)
        # The answer again without the tiny amounts that kept it moving.
        net = defaultdict(float)
        for c, x in zip(columns, runs):
            for k, v in c.items():
                net[k] += v * x
        up = [k for k, v in net.items() if v > 1e-5 and isinstance(k, str)]
        # A real gain can be had again and again, so it always uses up all the runs there are.
        if best > 1e-4 and sum(runs) > .9 and up:
            used = sorted({names[i] for i, x in enumerate(runs) if x > 1e-4 and names[i]})
            found.append((up, used))
    return found


def endless_aether(jobs, power, free):
    """Whether aether can be made from the free things and aether alone. Returns (aether for each run, recipes)."""
    known = closure(jobs, free)
    all_jobs = [j for j in jobs + power if all(any(o in known for o in options) for options, _ in j[0]) and (j[1] or j[2] < 0)]
    # Only what leads to a fuel matters.
    useful = set()
    fuels = [j for j in power if j in all_jobs]
    queue = [o for j in fuels for options, _ in j[0] for o in options]
    makers = defaultdict(list)
    for j in all_jobs:
        for o in j[1]:
            makers[o].append(j)
    keep = list(fuels)
    ids = {j[3] for j in fuels}
    while queue:
        thing = queue.pop()
        if thing in useful or thing in free:
            continue
        useful.add(thing)
        for j in makers[thing]:
            if j[3] not in ids:
                ids.add(j[3])
                keep.append(j)
            queue += [o for options, _ in j[0] for o in options if o in known]
    if not keep:
        return 0, []
    columns, gains, names, choices = [], [], [], set()
    for ins, outs, energy, id in keep:
        c = defaultdict(float)
        for options, n in ins:
            if any(o in free for o in options):
                continue
            inside = tuple(sorted(o for o in options if o in known))
            scale = 144 if inside[0].startswith("fluid:") else 1
            if len(inside) > 1:
                choices.add(inside)
            c[inside if len(inside) > 1 else inside[0]] -= n / scale
        for o, n in outs.items():
            if o in useful and o not in free:
                c[o] += n / (144 if o.startswith("fluid:") else 1)
        columns.append(dict(c))
        gains.append(-energy / 10000)
        names.append(id)
    for key in choices:
        for o in key:
            columns.append({o: -1.0, key: 1.0})
            gains.append(0)
            names.append(None)
    best, runs = simplex(columns, gains)
    return best * 10000, sorted({names[i] for i, x in enumerate(runs) if x > 1e-4 and names[i]}) if best > 1e-4 and sum(runs) > .9 else []


# ---- Costs ---------------------------------------------------------------------------------------------------------------

class Costs:
    """The cheapest way to everything, for one preset, from the given sources."""

    def __init__(self, data, preset, sources, without=(), only=None):
        self.sources, self.preset = sources, preset
        self.jobs = []
        for r in data.recipes:
            if r.kind in ("smeltery", "furnace") or r.kind in without or r.id in without or only and not only(r):
                continue
            ins, outs, energy, ticks, corruption = played(r, data.n, preset)
            self.jobs.append((ins, outs, energy, ticks, corruption, r))
        self.reach()
        self.value = {k: v for k, v in sources.items()}
        self.choice = {}
        self.pick = {}
        users = defaultdict(list)
        for i, job in enumerate(self.jobs):
            if job[5].id in self.usable:
                for options, _ in job[0]:
                    for o in options:
                        users[o].append(i)
        queue = [i for i, job in enumerate(self.jobs) if job[5].id in self.usable]
        waiting = set(queue)
        rounds = 0
        while queue:
            rounds += 1
            if rounds > 3_000_000:
                raise Broken("costs keep falling: there is a loop that gains")
            following = []
            for i in queue:
                waiting.discard(i)
                ins, outs, energy, ticks, _, r = self.jobs[i]
                total = energy / AETHER_PER_POINT + ticks / TICKS_PER_POINT + 1e-5
                for options, n in ins:
                    total += n * min(self.value.get(o, math.inf) for o in options)
                    if total == math.inf:
                        break
                if total == math.inf:
                    continue
                for o, n in outs.items():
                    each = total / n
                    if each < self.value.get(o, math.inf) - 1e-9 * max(1, each):
                        self.value[o] = each
                        self.choice[o] = i
                        for u in users[o]:
                            if u not in waiting:
                                waiting.add(u)
                                following.append(u)
            queue = following
            rounds += len(queue)

    def reach(self):
        """Works out what can be had at all, one step at a time, with the machines and dies that each recipe needs."""
        known, self.usable, self.round = set(self.sources), set(), {}
        for k in known:
            self.round[k] = 0
        step, left = 0, self.jobs
        while True:
            step += 1
            new, rest = set(), []
            for job in left:
                r = job[5]
                if all(any(o in known for o in options) for options, _ in job[0]) and all(any(o in known for o in options) for options in r.needs):
                    self.usable.add(r.id)
                    new.update(o for o in job[1] if o not in known)
                else:
                    rest.append(job)
            if len(rest) == len(left):
                break
            for o in new:
                self.round[o] = step
            known |= new
            left = rest
        self.known, self.stuck = known, left

    def bill(self, wanted):
        """What it takes to make all of that, with byproducts put to use. Returns None if something cannot be had."""
        if any(k not in self.value for k in wanted):
            return None
        need, runs = dict(wanted), {}
        for _ in range(400):
            fresh = defaultdict(float, wanted)
            for i, x in runs.items():
                for options, n in self.jobs[i][0]:
                    fresh[min(options, key=lambda o: (self.value.get(o, math.inf), o))] += n * x
            wants = defaultdict(float)
            for thing, amount in fresh.items():
                i = self.choice.get(thing)
                if i is not None:
                    wants[i] = max(wants[i], amount / self.jobs[i][1][thing])
            same = len(wants) == len(runs) and all(abs(wants[i] - runs.get(i, 0)) <= 1e-9 * max(1, wants[i]) for i in wants)
            runs, need = dict(wants), fresh
            if same:
                break
        raw = {k: v for k, v in need.items() if k not in self.choice}
        points = sum(self.sources[k] * v for k, v in raw.items())
        total = lambda f: sum(f(self.jobs[i]) * x for i, x in runs.items())
        machine = Counter()
        for i, x in runs.items():
            job = self.jobs[i]
            if job[3] and not job[5].kind.startswith("ritual"):
                machine[job[5].kind] += job[3] * x
        return {"points": points, "aether": total(lambda j: j[2]), "ticks": sum(machine.values()), "sludge": total(lambda j: j[1].get(SLUDGE, 0)), "corruption": total(lambda j: j[4]),
                "raw": raw, "runs": {self.jobs[i][5].id: x for i, x in runs.items()}, "machines": machine}


def ore_prices(n):
    iron = n.veins["iron"]
    return {m: max(.5, min(10, math.sqrt(iron / v))) for m, v in n.veins.items()}


def sources_of(data, leave_out=()):
    """Raw things and their points. leave_out names places that cannot be reached yet: tarnish, end, oil."""
    n, prices, out = data.n, ore_prices(data.n), {}
    for k, v in GATHERED.items():
        out[MC + k] = v
    for k, v in FOUND.items():
        out[AW + k] = v
    tarnish, end = {"murkite", "dusksilver", "vexalite", "hollowite"}, {"nullite", "iridium", "empyrium"}
    for m, price in prices.items():
        if m in tarnish and "tarnish" in leave_out or m in end and "end" in leave_out:
            continue
        for block in data.tag(f"c:ores/{m}") or [AW + f"tarnished_{m}_ore", AW + f"end_{m}_ore"]:
            out[block] = price
        drop = {"copper": (MC + "raw_copper", 3.5), "iron": (MC + "raw_iron", 1), "gold": (MC + "raw_gold", 1)}.get(m)
        if not drop:
            base = n.materials[m][1]
            drop = (AW + (f"raw_{m}" if base in ("ore", "farOre") else f"{m}_crystal" if base == "crystal" else f"{m}_dust"), 1)
        out[drop[0]] = price / drop[1]
    if "tarnish" in leave_out:
        for k in ("hushwood_log", "tarnstone", "deep_tarnstone", "vexalite_cluster"):
            out.pop(AW + k)
    else:
        out["fluid:aetherworks:ichor"] = ICHOR_POINTS
    if "end" in leave_out:
        for k in ("end_stone", "elytra"):
            out.pop(MC + k)
    out.update({WATER: 0, "node aether": 0, LIQUID: LIQUID_POINTS, FIGHT: POINTS_PER_HOUR / 60})
    for e in ("ember", "tide", "terra", "gale", "lumen", "umbra"):
        out[f"{AW}{e}_shard"] = SHARD_POINTS
    return out


def short(id):
    return id.replace(AW, "").replace(MC, "mc:")


# ---- Checks --------------------------------------------------------------------------------------------------------------

def check_needs_itself(recipes, sources):
    """Recipes that use their own result, and things that can only be made with what they make possible."""
    wrong = []
    for r in recipes:
        if r.kind in ("ritual summon", "boss"):
            continue  # A fight pays for what it gives.
        for options, n in r.ins:
            for o in r.outs:
                if len(options) == 1 and options[0] == o and not o.startswith("minecraft:") and o != WATER:
                    wrong.append(f"{r.id} uses its own result {short(o)}" + ("" if r.outs[o] > n else ", and does not even give more of it"))
        for options in r.needs:
            if set(options) <= set(r.outs):
                wrong.append(f"{r.id} needs a finished {short(options[0])} to make one")
    known = set(sources)
    left = list(recipes)
    while True:
        rest = [r for r in left if not (all(any(o in known for o in options) for options, _ in r.ins) and all(any(o in known for o in options) for options in r.needs))]
        if len(rest) == len(left):
            break
        ids = {id(r) for r in rest}
        for r in left:
            if id(r) not in ids:
                known.update(r.outs)
        left = rest
    lost = defaultdict(set)
    for r in left:
        for o in r.outs:
            if o not in known:
                for options in [o2 for o2, _ in r.ins] + r.needs:
                    if not any(x in known for x in options):
                        lost[o].add(options[0])
    makeable = set(lost)
    for thing, missing in sorted(lost.items()):
        if missing & makeable:
            wrong.append(f"{short(thing)} can only be had with {', '.join(sorted(map(short, missing)))}, which needs it first or cannot be had either")
        else:
            wrong.append(f"{short(thing)} cannot be had: nothing gives {', '.join(sorted(map(short, missing)))}")
    return wrong


def family(material, things):
    pattern = re.compile(rf"^(fluid:)?\w+:((raw|crushed|deepslate|nether|end|tarnished|molten|dirty|clean)_)?{material}(_(ore|block|ingot|nugget|dust|plate|gear|rod|wire|sheet|fiber|crystal|mote|slurry|bucket))?$")
    return {t for t in things if pattern.match(t) and not (material == "gold" and "golden" in t)}


def check_uses(materials, recipes, other):
    """Materials that nothing asks for. Turning one into another shape of itself does not count."""
    things = {o for r in recipes for options, _ in r.ins for o in options} | {o for r in recipes for o in r.outs} | {o for r in recipes for options in r.needs for o in options}
    wrong, count = [], {}
    for m in materials:
        own = family(m, things)
        uses = 0
        for r in recipes:
            asked = [options for options, _ in r.ins] + list(r.needs)
            if any(set(options) & own for options in asked) and not set(r.outs) <= own | {MC + "bucket"}:
                uses += 1
        count[m] = uses + other.get(m, 0)
        if not count[m]:
            wrong.append(f"{m} has no use")
    return wrong, count


def check_ladders(ladders, value):
    wrong = []
    for ladder in ladders:
        for low, high in zip(ladder, ladder[1:]):
            a, b = value.get(low), value.get(high)
            if a is None or b is None:
                wrong.append(f"{short(low)} or {short(high)} has no cost, so their order cannot be checked")
            elif b <= a:
                wrong.append(f"{short(high)} costs {b:.1f} points and the lower {short(low)} costs {a:.1f}")
    return wrong


def check_tiers(materials, value, mined=()):
    """
    A metal or crystal that is made, not mined, must cost more than the cheapest one like it of the tiers below. This is a
    coarse net: byproducts are left out, as they are charged for all that comes with them.
    """
    kinds, wrong = defaultdict(lambda: defaultdict(list)), []
    for m, (tier, base) in materials.items():
        form = {"alloy": "ingot", "blend": "ingot", "crystal": "crystal"}.get(base)
        if not form or m in mined:
            continue
        v = value.get(f"{AW}{m}_{form}", value.get(f"{MC}{m}_{form}"))
        if v is not None:
            kinds[form][tier].append((v, m))
    for form, tiers in kinds.items():
        for tier in sorted(tiers):
            below = [x for t in tiers if t < tier for x in tiers[t]]
            if below:
                low, name = min(below)
                for v, m in tiers[tier]:
                    if v <= low:
                        wrong.append(f"{m} (tier {tier}) costs {v:.2f} points, less than every {form} of a lower tier (the cheapest is {name}, {low:.2f})")
    return wrong


def java_uses(materials):
    """Counts classes that use a material by name and only do things in the world, such as coolant or reagents."""
    skip = ("datagen", "gametest", "client", "guide", "material", "registry", "compat", "config")
    found = Counter()
    for path in glob.glob(os.path.join(JAVA, "**/*.java"), recursive=True):
        if os.path.relpath(path, JAVA).replace(os.sep, "/").split("/")[0] in skip:
            continue
        with open(path, encoding="utf-8") as f:
            for m in set(re.findall(r"AetherMaterial\.([A-Z_]+)\b", f.read())):
                if m.lower() in materials:
                    found[m.lower()] += 1
    return found


def free_things(data):
    """Water, stone from a generator, node aether and Liquid Aether, which nodes give for ever."""
    return {WATER, "node aether", LIQUID, MC + "cobblestone"}


def jobs_for(data, preset, smeltery=True):
    jobs = []
    for r in data.recipes:
        if r.kind == "boss" or r.kind == "ritual summon" or r.kind == "pumpjack" or not smeltery and r.kind == "smeltery":
            continue
        ins, outs, energy, _, _ = played(r, data.n, preset, best=True)
        jobs.append((ins, outs, energy, r.id))
    return jobs


def check_loops(jobs, power, free, allowed_free, materials, paid):
    """All four kinds of loop for one preset."""
    wrong = []
    made = closure(jobs, free)
    for m in materials:
        if m not in allowed_free and family(m, {t for t in made if t not in free and ("aetherworks" in t or "minecraft" in t)}):
            wrong.append(f"{m} comes out of water, air, stone and aether alone: {', '.join(sorted(map(short, family(m, made)))[:3])}")
    for up, used in growing(jobs, made, strict=False):
        wrong.append(f"{', '.join(sorted(map(short, up))[:4])} grows without end, from nothing but aether: {' > '.join(map(short, used[:8]))}")
    if not wrong:
        for up, used in growing(jobs, made, strict=True, skip=paid):
            wrong.append(f"{', '.join(sorted(map(short, up))[:4])} grows at the expense of other goods, which PAID_GROWTH does not list: {' > '.join(map(short, used[:8]))}")
    gain, used = endless_aether(jobs, power, free)
    if used:
        wrong.append(f"aether out of nothing, {gain:,.0f} for each run: {' > '.join(map(short, used[:8]))}")
    return wrong


# ---- Self-test -----------------------------------------------------------------------------------------------------------

def self_test():
    """Small broken examples. Each check must find its own, and must leave a sound example alone."""
    a = lambda x: AW + x
    job = lambda id, ins, outs, energy=0: ([((k,) if isinstance(k, str) else k, n) for k, n in ins], outs, energy, id)
    free = {WATER, "node aether", LIQUID}
    sound = [job("pack", [(a("tin_ingot"), 9)], {a("tin_block"): 1}), job("unpack", [(a("tin_block"), 1)], {a("tin_ingot"): 9}),
             job("grind", [(a("tin_ingot"), 1)], {a("tin_dust"): 1}, 1600), job("smelt", [((a("tin_dust"), a("raw_tin")), 1)], {a("tin_ingot"): 1}, 2000),
             job("split", [(WATER, 1000)], {"fluid:aetherworks:hydrogen": 1000}, 8000)]
    loops = lambda jobs, power=(), paid=(), allowed=("hydrogen",): check_loops(jobs, list(power), free, allowed, ["tin", "hydrogen", "umbra"], paid)
    burn = lambda e: [job("burn", [("fluid:aetherworks:hydrogen", 1000)], {}, -e)]
    recipe = lambda id, ins, outs, needs=(): Recipe(id, "crafting", [((k,), n) for k, n in ins], outs, needs=needs)
    chain = [recipe("frame", [(a("tin_ingot"), 4)], {a("frame"): 1}), recipe("press", [(a("frame"), 1)], {a("press"): 1})]
    umbra = [job("weave", [(a("umbra_shard"), 1), ("minecraft:obsidian", 1)], {"minecraft:ender_pearl": 4}), job("infuse", [("minecraft:ender_pearl", 1)], {a("umbra_shard"): 1})]
    steel = {"a": (2, "blend"), "b": (3, "blend")}
    cases = [
        ("sound recipes pass", loops(sound, burn(7000)), None),
        ("a block that unpacks into 10", loops(sound + [job("unpack10", [(a("tin_block"), 1)], {a("tin_ingot"): 10})]), "grows without end"),
        ("a loop only through a tag", loops(sound + [job("bad", [((a("tin_dust"), "minecraft:dirt"), 1)], {a("raw_tin"): 2})]), "grows without end"),
        ("a loop only by a bonus of a quarter", loops([job("grind", [(a("tin_ingot"), 1)], {a("tin_dust"): 1.25})] + sound), "grows without end"),
        ("two products that together make more", loops(sound + [job("part", [(a("tin_ingot"), 2)], {a("tin_dust"): 1, a("tin_nugget"): 10}), job("join", [(a("tin_nugget"), 9)], {a("tin_ingot"): 1})]), "grows without end"),
        ("growth that uses up other goods", loops(umbra), "at the expense"),
        ("the same once it is allowed", loops(umbra, paid=("weave",)), None),
        ("metal from water", loops([job("magic", [(WATER, 1000)], {a("tin_dust"): 1}, 100)]), "alone"),
        ("hydrogen that burns for more than it costs", loops(sound, burn(9000)), "aether out of nothing"),
        ("a recipe with its own result", check_needs_itself([recipe("seed", [(a("press"), 1)], {a("press"): 2})] + chain, {a("tin_ingot")}), "uses its own result"),
        ("a machine that needs itself", check_needs_itself([recipe("press", [(a("tin_ingot"), 1)], {a("press"): 1}, [[a("press")]])], {a("tin_ingot")}), "needs a finished"),
        ("a ring over two items", check_needs_itself([recipe("x", [(a("y"), 1)], {a("x"): 1}), recipe("y", [(a("x"), 1)], {a("y"): 1})], {a("tin_ingot")}), "needs it first"),
        ("a sound chain", check_needs_itself(chain, {a("tin_ingot")}), None),
        ("a material that is only packed", check_uses(["zinc"], [recipe("pack", [(a("zinc_ingot"), 9)], {a("zinc_block"): 1})], {})[0], "has no use"),
        ("a material with a use", check_uses(["tin"], chain, {})[0], None),
        ("a higher pipe for less", check_ladders([["pipe", "better_pipe"]], {"pipe": 3, "better_pipe": 2}), "the lower"),
        ("ladders in order", check_ladders([["pipe", "better_pipe"]], {"pipe": 2, "better_pipe": 3}), None),
        ("a higher metal for less", check_tiers(steel, {a("a_ingot"): 5, a("b_ingot"): 4}), "less than every"),
        ("metals in order", check_tiers(steel, {a("a_ingot"): 5, a("b_ingot"): 6}), None),
    ]
    failed = 0
    for name, found, expected in cases:
        good = not found if expected is None else any(expected in f for f in found)
        failed += not good
        print(f"  {'ok  ' if good else 'FAIL'} {name}" + ("" if good else f": {found}"))
    print(f"Self-test: {len(cases) - failed} of {len(cases)} as expected")
    return failed == 0


# ---- Tables --------------------------------------------------------------------------------------------------------------

def structures(n):
    """Blocks of each large machine, as small as is sensible."""
    forge = {AW + "forge_casing": 30, AW + "forge_port": 3, AW + "forge_vent": 1, AW + "aether_forge": 1}
    well = pattern_blocks("oil/PumpjackBlockEntity.java", {"P": "plant_port", "C": "plant_casing", "S": "plant_casing", "W": "pumpjack"})
    well[AW + "well_pipe"] += 7
    tower = pattern_blocks("oil/refinery/RefineryBlockEntity.java", {"C": "plant_casing", "G": "plant_casing", "E": "ember_coil", "R": "refinery", "T": "fraction_tray", "F": "plant_casing"}, 8)
    tower[AW + "plant_casing"] -= 6
    tower[AW + "plant_port"] += 6
    plant = pattern_blocks("plant/OrePlantBlockEntity.java", {"C": "plant_casing", "W": "plant_casing", "G": "plant_casing", "O": "ore_plant", "D": "ore_drum", "d": "ore_drum", "S": "slurry_drum", "L": "leaching_rack"})
    chamber = pattern_blocks("chamber/NodeChamberBlockEntity.java", {"C": "chamber_casing", "F": "chamber_focus", "G": "chamber_window", "K": "node_chamber"})
    reactor = pattern_blocks("reactor/ReactorBlockEntity.java", {"C": "reactor_casing", "W": "reactor_window", "M": "reactor_coil", "O": "reactor_core", "V": "reactor_vent", "K": "aether_reactor"})
    reactor[AW + "reactor_casing"] -= 4
    reactor[AW + "reactor_port"] += 4
    archive = Counter({AW + k: v for k, v in {"archive_heart": 1, "archive_shelf": 1, "memory_crystal_4k": 2, "archive_desk": 1}.items()})
    return {"forge": Counter(forge), "well": well, "refinery": tower, "ore plant": plant, "chamber": chamber, "reactor": reactor, "archive": archive}


def milestones(built):
    """Name, hours of the design, what is made for it since the last one, and what is not within reach yet."""
    before = ("tarnish", "end")
    chemistry = Counter({AW + k: 1 for k in ("chemical_reactor", "electrolyser", "air_separator", "leaching_vat", "centrifuge", "infuser", "crystalliser", "press", "alloy_kiln", "crusher", "node_tap")})
    chemistry[AW + "aether_burner"] = 4
    gear = lambda metal: Counter({f"{AW}{metal}_{p}": 1 for p in ("helmet", "chestplate", "leggings", "boots", "sword", "pickaxe")})
    ascendant = Counter({AW + "ascendant_" + p: 1 for p in ("crown", "plate", "greaves", "boots")})
    return [
        ("First Archive", (10, 14), chemistry + built["forge"] + built["well"] + built["refinery"] + Counter({AW + "fuel_engine": 2}) + built["archive"], before),
        ("Tarnish", (14, 18), gear("voidsteel") + Counter({AW + "rift_anchor": 1, "the Tarnish": 1}), before),
        ("Wellmaw", (20, 20), gear("murksteel") + Counter({AW + "well_offering": 1}), ("end",)),
        ("Reactor", (28, 28), built["reactor"] + Counter({AW + "fuel_cell": 9}), ()),
        ("The Unfinished", (35, 35), Counter({AW + "godspark": 1}), ()),
        ("Everwell", (45, 45), Counter({AW + "everwell": 1}) + ascendant, ()),
    ]


def minutes(ticks):
    return ticks / 1200


def tables(data, costs, early):
    n, built = data.n, structures(data.n)
    out = []

    rows = []
    last = [0, 0, 0]
    for name, hours, wanted, gone in milestones(built):
        bills = [(early[p] if gone == ("tarnish", "end") else early[3 + p] if gone else costs[p]).bill(wanted) for p in range(3)]
        if any(b is None for b in bills):
            raise Broken(f"{name}: something cannot be had: " + ", ".join(short(k) for k in wanted if k not in (early[1] if gone else costs[1]).value))
        b = bills[1]
        rows.append([name, f"{hours[0]}-{hours[1]} h" if hours[0] != hours[1] else f"{hours[0]} h", f"{b['points']:,.0f}", f"{b['points'] / POINTS_PER_HOUR:.1f} h", f"{b['aether'] / 1e6:,.2f} M",
                     " / ".join(f"{minutes(x['ticks']) / 60:.1f}" for x in bills), f"{b['sludge'] / 1000:,.0f}", f"{b['corruption']:,.0f}",
                     ", ".join(f"{short(k)} {v:,.0f}" for k, v in sorted(b["raw"].items(), key=lambda kv: -costs[1].sources[kv[0]] * kv[1])[:4] if not k.startswith("node"))])
    out.append(("What each goal takes (Challenging)", ["Goal", "Target", "Points", "Digging", "Aether", "Machine hours R / C / H", "Sludge, buckets", "Corruption", "Most of it"], rows))

    # Power. The price of a source is what its machines used up, and the same with digging valued at a coal for each point.
    coal = data.furnace[MC + "coal"] / 2 * n.burner
    oil = n.knob
    rows = []

    def source(name, tier, wanted, table, output, fuel_points=0.0, before=None):
        """output: aether per tick for each preset. before: the source whose aether builds this one."""
        cells, pays = [], []
        for p in range(3):
            b = table[p].bill(wanted)
            made = output[p]
            net = made - fuel_points * coal
            pays.append(((b["aether"]) / made / 1200, (b["aether"] + b["points"] * coal) / net / 1200))
        b = table[1].bill(wanted)
        rows.append([name, str(tier), " / ".join(f"{o:,.0f}" for o in output), f"{b['points']:,.0f}", f"{b['aether'] / 1e6:,.2f} M", " / ".join(f"{x[0]:,.0f}" for x in pays), " / ".join(f"{x[1]:,.0f}" for x in pays),
                     " / ".join(f"{table[p].bill(wanted)['aether'] / before[p] / 1200:,.0f}" for p in range(3)) if before else "-"])

    gen = n.knobs["GENERATOR_OUTPUT"]
    source("Aether Burner, coal", 1, {AW + "aether_burner": 1}, early, [n.burner * g for g in gen])
    flat = n.tap_draw / 5 * n.tap_energy
    source("Node Tap, node of 800 alone", 2, {AW + "node_tap": 1}, early, [min(flat, 800 / n.per_regeneration * r / 20 * n.tap_energy) * g for g, r in zip(gen, n.knobs["NODE_REGEN"])])
    source("Node Tap, 4 linked, 4 taps", 2, {AW + "node_tap": 4}, early, [4 * min(flat, 800 / n.per_regeneration * 2.5 * r / 20 * n.tap_energy) * g for g, r in zip(gen, n.knobs["NODE_REGEN"])])
    # The least that comes of it: a tap also gives a shard for one draw in 60 if it finds less than a full draw.
    drawn = [4 * 800 / n.per_regeneration * 2.5 * r / 20 for r in n.knobs["NODE_REGEN"]]
    shards = [d / n.tap_draw / n.shard_draws * n.battery_uses * n.knob("ESSENCE_DURATION", p) * n.charge * gen[p] for p, d in enumerate(drawn)]
    for name, more in (("Lumen", 1), ("Umbra", n.dark)):
        batteries = math.ceil(shards[1] / (n.charge * gen[1]) - 1e-9)
        source(f"The same on {name} nodes, {batteries} batteries", 2, {AW + "node_tap": 4, AW + "battery": batteries}, early, [s * more + d * n.tap_energy * g for s, d, g in zip(shards, drawn, gen)])
    # One well through a tower of 8 trays, everything that burns goes into engines.
    crude = next(r for r in data.recipes if r.id == "(oil well)").outs["fluid:aetherworks:crude_oil"] / 1000
    gas = crude * n.field_gas
    tower = next(r for r in data.recipes if r.id == AW + "refining/crude_oil_8")
    refined, tower_energy = {k: v / tower.ins[0][1] for k, v in tower.outs.items()}, tower.energy / tower.ins[0][1]
    outputs, engines = [], 0
    for p in range(3):
        flow = n.knobs["OIL_FLOW"][p]
        amount = {k: v * crude * flow for k, v in refined.items()}
        amount["fluid:aetherworks:petroleum_gas"] += gas * flow
        gross = sum(amount.get(f, 0) * e for f, e in data.engine.items()) * gen[p]
        # The tower only takes aether while it has crude, and it is far faster than one well.
        used = (n.pump_energy + crude * flow * tower_energy) * n.knob("ENERGY_USE", p)
        outputs.append(gross - used)
        engines = max(engines, sum(math.ceil(amount.get(f, 0) * e / data.engine_rate[f] - 1e-9) for f, e in data.engine.items()) if p == 1 else 0)
    oil_blocks = built["well"] + built["refinery"] + Counter({AW + "fuel_engine": int(engines)})
    source(f"Oil: 1 well, tower of 8, {int(engines)} engines", 2, oil_blocks, early, outputs, before=[4 * n.burner * g for g in gen])
    # A reactor at 77% on water and at 100% on Winterbreath, with the fuel counted against it.
    cell = costs[1].bill({AW + "fuel_cell": 1})
    burn = n.cells / n.cell_ticks
    source("Reactor, 100%, first load", 5, built["reactor"] + Counter({AW + "fuel_cell": 9}), costs, [n.reactor_power * x for x in n.knobs["REACTOR_OUTPUT"]], cell["points"] * burn, outputs)
    source("Everwell, one side", 5, {AW + "everwell": 1}, costs, [min(128_000, n.everwell * x) for x in n.knobs["EVERWELL_POWER"]], before=[n.reactor_power * x for x in n.knobs["REACTOR_OUTPUT"]])
    out.append(("Power sources", ["Source", "Tier", "Aether per tick, net, R / C / H", "Points", "Aether to build", "Pays back its aether, minutes", "Pays back digging too, minutes", "Minutes for the source before to make its aether"], rows))

    # What a workshop of each tier draws when everything runs at once.
    load = defaultdict(list)
    for r in data.recipes:
        if r.id.startswith(AW) and r.kind in n.machines and r.ticks:
            load[r.kind].append(r.energy / r.ticks)
    tier1 = sum(max(v) for k, v in load.items() if n.machines[k][1] == 1)
    tier2 = sum(max(v) for k, v in load.items() if n.machines[k][1] == 2 and k != "aether_forge")
    wash = max(r.energy / (r.ticks * 64) * 64 for r in data.recipes if r.kind == "ore_plant wash")
    chamber = max(float(x) for x in re.findall(r"\(\d+, \d+, ([\d_]+), [\d_]+, [\d_]+\)[,;]", java("chamber/Operation.java").replace("_", "")))
    forge = {t: max((r.energy / r.ticks for r in data.recipes if r.kind == "aether_forge" and top(r, n) <= t), default=0) for t in (2, 3, 4, 5)}
    lane = max(r.energy / r.ticks for r in data.recipes if r.kind == "ore_plant wash")
    rows = [
        ["1, start", f"{tier1:,.0f}", "one of each machine of tier 1", f"{n.burner:,.0f} for each burner", f"{tier1 / n.burner:.1f} burners"],
        ["2, industry", f"{tier1 + tier2 + forge[2]:,.0f}", "and of tier 2, with the forge", f"{outputs[1]:,.0f} for each well", f"{(tier1 + tier2 + forge[2]) / outputs[1]:.1f} wells"],
        ["2, with a full ore plant", f"{tier1 + tier2 + forge[2] + 3 * lane:,.0f}", "and 3 lanes that wash full stacks", f"{outputs[1]:,.0f} for each well", f"{(tier1 + tier2 + forge[2] + 3 * lane) / outputs[1]:.1f} wells"],
        ["3-4, network", f"{tier1 + tier2 + forge[4] + 3 * lane + chamber:,.0f}", "and a node chamber at work", f"{outputs[1]:,.0f} for each well", f"{(tier1 + tier2 + forge[4] + 3 * lane + chamber) / outputs[1]:.1f} wells"],
        ["5, ascendance", f"{2 * (tier1 + tier2 + forge[5] + 3 * lane) + chamber + 200:,.0f}", "and all but the chamber twice, and flight", f"{n.reactor_power:,.0f} for a reactor", f"{(2 * (tier1 + tier2 + forge[5] + 3 * lane) + chamber + 200) / n.reactor_power:.1f} reactors"],
    ]
    out.append(("Aether needed against aether made, per tick (Challenging)", ["Tier", "Needed", "What runs at once", "Made", "So it takes"], rows))

    # Fuels that are made: do they give more than they cost?
    rows = []
    for ins, back, energy, id in power_recipes(data, 1, False):
        thing, amount = ins[0][0][0], ins[0][1]
        b = costs[1].bill({thing: amount})
        if b is None or "(oil well)" in b["runs"]:
            continue  # The table of power sources has the oil.
        rows.append((-energy / 1000, [short(thing.replace("fluid:", "")) + (" bucket" if amount > 1 else ""), f"{-energy:,.0f}", f"{b['aether']:,.0f}", f"{b['points']:.2f}",
                                    f"{(-energy - b['aether']) / b['points']:,.0f}" if b["points"] > .01 else "-"]))
    rows = [r for _, r in sorted(rows, key=lambda x: -x[0])]
    out.append(("What fuels give and cost (Challenging, without bonuses)", ["Fuel", "Gives", "Aether to make", "Points", "Aether left per point"], rows))

    rows = []
    for ladder in full_ladders(costs[1].value):
        if len(ladder) > 1:
            rows.append([" < ".join(short(x) for x in ladder), " / ".join(f"{costs[1].value.get(x, float('nan')):,.1f}" for x in ladder)])
    out.append(("Ladders, in points with aether and time (Challenging)", ["From low to high", "Cost"], rows))
    return out


def top(r, n):
    """The highest tier among the materials in a recipe."""
    best = 0
    for o in list(r.outs) + [x for options, _ in r.ins for x in options[:1]]:
        for m, (tier, _) in n.materials.items():
            if re.match(rf"^(fluid:)?\w+:{m}(_\w+)?$", o):
                best = max(best, tier)
    return best


def full_ladders(value):
    found = [[AW + x for x in ladder] for ladder in LADDERS]
    for thing in sorted(value):
        if thing.startswith(AW + "improved_"):
            base = thing[len(AW + "improved_"):]
            found.append([x for x in (AW + base, thing, AW + "advanced_" + base) if x in value])
    return found


def show(title, head, rows, markdown):
    if markdown:
        lines = [f"## {title}", "", "| " + " | ".join(head) + " |", "|" + "---|" * len(head)] + ["| " + " | ".join(r) + " |" for r in rows] + [""]
    else:
        width = [max(len(str(r[i])) for r in [head] + rows) for i in range(len(head))]
        lines = ["", title, "  " + "  ".join(h.ljust(w) for h, w in zip(head, width))] + ["  " + "  ".join(str(c).ljust(w) for c, w in zip(r, width)) for r in rows]
    return "\n".join(line.rstrip() for line in lines)


def main():
    parser = argparse.ArgumentParser(description="Checks the balance of Aetherworks.")
    parser.add_argument("--csv", metavar="FILE")
    parser.add_argument("--markdown", metavar="FILE")
    parser.add_argument("--item", metavar="ID", action="append", default=[])
    parser.add_argument("--self-test", action="store_true")
    options = parser.parse_args()
    if not self_test():
        return 1
    if options.self_test:
        return 0

    n = Numbers()
    data = Data(n)
    own = [r for r in data.recipes if r.kind != "smeltery"]
    sources = sources_of(data)
    # Oil needs no digging, but a well needs time, which the costs hold.
    costs = [Costs(data, p, sources) for p in range(3)]
    early = [Costs(data, p, sources_of(data, ("tarnish", "end"))) for p in range(3)] + [Costs(data, p, sources_of(data, ("end",))) for p in range(3)]
    print(f"\nRead {len(data.recipes)} recipes, {sum(r.id.startswith(AW) for r in data.recipes)} of them ours; left out: " + (", ".join(f"{v} {k}" for k, v in data.skipped.items()) or "none"))
    if data.provisional:
        print("Taken from the design, because the game has none yet: " + ", ".join(data.provisional))

    if options.item:
        for id in options.item:
            id = id if ":" in id else AW + id
            if id not in costs[1].value and "fluid:" + id in costs[1].value:
                id = "fluid:" + id
            for p in range(3):
                b = costs[p].bill({id: BUCKET if id.startswith("fluid:") else 1})
                if b is None:
                    print(f"{short(id)} cannot be had")
                    break
                print(f"\n{short(id)}, {PRESETS[p]}: {b['points']:.2f} points, {b['aether']:,.0f} aether, {minutes(b['ticks']):.1f} machine minutes, {b['sludge']:,.0f} mB sludge, {b['corruption']:.1f} corruption")
                if p == 1:
                    print("  raw:     " + ", ".join(f"{short(k)} {v:.2f}" for k, v in sorted(b["raw"].items(), key=lambda kv: -kv[1])))
                    print("  recipes: " + ", ".join(f"{short(k)} x{v:.2f}" for k, v in sorted(b["runs"].items())))
        return 0

    wrong = []
    ours = [r for r in own if not r.id.startswith(MC)]
    wrong += ["Needs itself: " + w for w in check_needs_itself(own, sources) if not w.startswith("mc:")]
    other = Counter(java_uses(n.materials))
    other.update(OTHER_USES)
    other.update(k[18:] for k in data.engine if k[18:] in n.materials)
    unused, uses = check_uses(n.materials, [r for r in ours if r.kind != "bucket"], other)
    wrong += ["Without a use: " + w for w in unused]
    asked = {o for r in ours for opts, _ in r.ins for o in opts}
    wrong += [f"Without a use: the part {p} is in no recipe" for p in n.parts if AW + p not in asked]
    wrong += ["Higher tier for less: " + w for w in check_ladders(full_ladders(costs[1].value), costs[1].value)]
    wrong += ["Higher tier for less: " + w for w in check_tiers(n.materials, costs[1].value, n.veins)]
    for p in range(3):
        jobs = jobs_for(data, p)
        for w in check_loops(jobs, power_recipes(data, p, True), free_things(data), FREE_MATERIALS, n.materials, PAID_GROWTH):
            wrong.append(f"Loop on {PRESETS[p]}: {w}")

    try:
        made = tables(data, costs, early)
    except Broken as e:
        made = []
        wrong.append(f"No tables: {e}")
    for title, head, rows in made:
        print(show(title, head, rows, False))
    low = sorted((v, m) for m, v in uses.items() if v < 2)
    print("\nMaterials with a single use: " + (", ".join(m for _, m in low) or "none"))
    print("Accepted growth: " + "; ".join(f"{short(k)} ({v})" for k, v in PAID_GROWTH.items()))

    if options.csv:
        with open(options.csv, "w", encoding="utf-8", newline="\n") as f:
            f.write("item,preset,points,aether,machine_minutes,sludge_mb,corruption,raw\n")
            for p in range(3):
                for id in sorted(k for k in costs[p].value if AW in k):
                    b = costs[p].bill({id: BUCKET if id.startswith("fluid:") else 1})
                    raw = "; ".join(f"{short(k)} {v:.3g}" for k, v in sorted(b["raw"].items()) if v > 1e-6)
                    f.write(f"{id},{PRESETS[p]},{b['points']:.3f},{b['aether']:.0f},{minutes(b['ticks']):.2f},{b['sludge']:.0f},{b['corruption']:.2f},{raw}\n")
        print(f"Wrote {options.csv}")
    if options.markdown:
        with open(options.markdown, "w", encoding="utf-8", newline="\n") as f:
            f.write("# Balance of 1.0\n\nWritten by `python tools/balance.py --markdown docs/design/balance_10.md`; do not edit by hand. R / C / H are Relaxed, Challenging and Hardcore. "
                    "A point is one block of iron ore dug, or as much work; the tool takes 500 an hour. Each goal counts only what is new since the one before, without building space, exploring, "
                    "learning or waiting. Machine hours are for one machine of each job after another.\n\n")
            f.write("\n".join(show(t, h, r, True) for t, h, r in made))
        print(f"Wrote {options.markdown}")

    print(f"\n{len(wrong)} problems" if wrong else "\nNo problems found")
    for w in wrong:
        print("  " + w)
    return 1 if wrong else 0


if __name__ == "__main__":
    try:
        sys.stdout.reconfigure(encoding="utf-8")
        sys.exit(main())
    except Broken as e:
        print(f"Cannot check: {e}", file=sys.stderr)
        sys.exit(2)
