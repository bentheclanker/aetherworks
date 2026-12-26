"""Writes the JSON that connects Aetherworks to Modular Arms.

Run from anywhere: python tools/generate_modular_arms.py
Metals, forms, colours and melting points come from AetherMaterial.java, and the metal in
each pressed shape from MachineData.java. Traits are checked against libs/*.jar.

Output (all of it is replaced on every run):
  data/aetherworks/modulararms/materials           Tier 1 tool materials
  data/aetherworks/modulararms/packs/<name>        extra data packs, switched on by ModularArmsHooks
  data/aetherworks/recipe/modulararms              smeltery recipes
"""
import json
import re
import shutil
import zipfile
from pathlib import Path

import materials_java

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/aetherworks"
DATA = ROOT / "src/main/resources/data/aetherworks"
ARMS = DATA / "modulararms"
PACKS = ARMS / "packs"
RECIPES = DATA / "recipe/modulararms"
SMELTERY = "modulararms_smeltery"

INGOT = 144
# Millibuckets in one item of each form. Plates, gears, rods and wires are added from the Press recipes.
# Raw ore gives two ingots, the same as Modular Arms' own ores. The Crusher turns one raw ore into two crushed ore.
UNITS = {"INGOT": 144, "NUGGET": 16, "BLOCK": 1296, "ORE": 288, "RAW": 288, "CRUSHED": 144, "DUST": 144}
FOLDERS = {"INGOT": "ingots", "NUGGET": "nuggets", "BLOCK": "storage_blocks", "ORE": "ores", "RAW": "raw_materials",
           "CRUSHED": "crushed_ores", "DUST": "dusts", "PLATE": "plates", "GEAR": "gears", "ROD": "rods", "WIRE": "wires"}
TIMES = {"NUGGET": 24, "WIRE": 30, "ROD": 40, "ORE": 100, "RAW": 100, "GEAR": 100, "BLOCK": 380}

# Modular Arms' own temperatures for the vanilla metals.
VANILLA_TEMPERATURE = {"copper": 700, "gold": 600, "iron": 800}

# Parts in, then parts out. Metals of the Aether Forge must never be listed: only the forge makes them.
ALLOYS = {
    "bronze": ({"copper": 3, "tin": 1}, 4),
    "brass": ({"copper": 3, "zinc": 1}, 4),
    "invar": ({"iron": 2, "nickel": 1}, 3),
    "electrum": ({"gold": 1, "silver": 1}, 2),
}
FORGE_ONLY = {"steel", "voidsteel", "hushsteel", "murksteel", "dawnsteel", "ascendium"}
# How hot Liquid Aether burns. It must be able to melt everything.
HOTTEST = 1800

# For comparison, Modular Arms' iron is 250 / 3.0 / 1.3 / 50 / 6.0, diamond 900 / 4.0 / 1.1 / 200 / 8.0
# and netherite 1500 / 5.0 / 1.2 / 300 / 9.0.
# durability, attack, handle, extra durability, mining speed, harvest tier, enchantability, sort, trait
TOOLS = {
    "lead":      (280, 2.5, 0.7, 120, 4.0, "stone", 6, 52, "modulararms:heavy"),
    "bronze":    (320, 3.0, 1.15, 90, 6.0, "iron", 12, 55, {"id": "modulararms:dense", "params": {"chance": 0.15}}),
    "nickel":    (290, 3.0, 1.1, 60, 6.0, "iron", 11, 61, "modulararms:magnetic"),
    "brass":     (220, 2.5, 1.2, 80, 7.0, "iron", 14, 62, "modulararms:aquadynamic"),
    "silver":    (170, 2.5, 0.95, 40, 7.0, "iron", 20, 65, "modulararms:holy"),
    "invar":     (450, 3.5, 1.2, 110, 6.5, "iron", 9, 68, "modulararms:superheat"),
    "electrum":  (150, 2.5, 0.9, 40, 11.0, "iron", 24, 72, "modulararms:insightful"),
    "aetherium": (700, 3.5, 1.15, 180, 8.5, "diamond", 20, 105, "aetherworks:aetheric"),
    "steel":     (950, 4.0, 1.25, 200, 7.5, "diamond", 10, 108, "modulararms:dense"),
    "voidsteel": (1600, 5.0, 1.15, 280, 8.5, "netherite", 15, 125, "aetherworks:voidbound"),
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
}
# Module stats that should differ from the formula Modular Arms uses when they are missing.
STATS = {
    "lead": {"armor": 14, "energy_capacity": 90000},
    "silver": {"energy_output": 180, "energy_input": 180},
    "electrum": {"energy_output": 220, "energy_input": 220},
    "aetherium": {"energy_capacity": 200000, "energy_output": 240, "energy_input": 240},
}
# pack name: module, its trait group, trait for each metal
TRAITS = {
    "armour": ("modulararms_armour", "armor", {
        "lead": "unyielding", "bronze": "reinforced", "nickel": "stalwart", "brass": "tidebound", "silver": "skeletal",
        "invar": "flameproof", "electrum": "studious", "aetherium": "aetherworks:aetheric", "steel": "resilient", "voidsteel": "unyielding",
        "titanium": "tidebound", "tungsten": "unyielding", "stainless_steel": "reinforced", "hushsteel": "resilient", "starbrass": "aetherworks:aetheric", "emberbronze": "flameproof",
        "cobalt": "stalwart", "murkite": "unyielding", "dusksilver": "studious", "murksteel": "resilient", "hallowbrass": "aetherworks:aetheric",
        "iridium": "unyielding", "superalloy": "flameproof", "dawnsteel": "resilient", "empyrium": "aetherworks:aetheric", "ascendium": "unyielding"}),
    "power": ("modulararms_power", "energy", {
        "lead": "dense", "bronze": "stable", "nickel": "inductive", "brass": "sparking", "silver": "conductive",
        "invar": "stable", "electrum": "efficient", "aetherium": "crystalline", "steel": "stable", "voidsteel": "superconductor",
        "titanium": "stable", "tungsten": "dense", "stainless_steel": "stable", "hushsteel": "inductive", "starbrass": "crystalline", "emberbronze": "sparking",
        "cobalt": "inductive", "murkite": "dense", "dusksilver": "conductive", "murksteel": "superconductor", "hallowbrass": "crystalline",
        "iridium": "dense", "superalloy": "stable", "dawnsteel": "conductive", "empyrium": "crystalline", "ascendium": "superconductor"}),
    "arcana": ("modulararms_arcana", "arcane", {
        "lead": "grounded", "bronze": "steadfast", "nickel": "grounded", "brass": "crackling", "silver": "radiant",
        "invar": "pyromantic", "electrum": "arcane_conductive", "aetherium": "arcane_brilliant", "steel": "steadfast", "voidsteel": "void_touched",
        "titanium": "grounded", "tungsten": "steadfast", "stainless_steel": "grounded", "hushsteel": "void_touched", "starbrass": "arcane_brilliant", "emberbronze": "pyromantic",
        "cobalt": "crackling", "murkite": "grounded", "dusksilver": "arcane_conductive", "murksteel": "void_touched", "hallowbrass": "radiant",
        "iridium": "steadfast", "superalloy": "pyromantic", "dawnsteel": "radiant", "empyrium": "arcane_brilliant", "ascendium": "void_touched"}),
    "trinkets": ("modulararms_trinkets", "trinket", {
        "lead": "steadfast", "bronze": "sturdy", "nickel": "ironclad", "brass": "tidal", "silver": "natural",
        "invar": "heatproof", "electrum": "conductive", "aetherium": "brilliant", "steel": "ironclad", "voidsteel": "infernal",
        "titanium": "tidal", "tungsten": "steadfast", "stainless_steel": "ironclad", "hushsteel": "sturdy", "starbrass": "brilliant", "emberbronze": "heatproof",
        "cobalt": "ironclad", "murkite": "sturdy", "dusksilver": "conductive", "murksteel": "infernal", "hallowbrass": "brilliant",
        "iridium": "ironclad", "superalloy": "heatproof", "dawnsteel": "natural", "empyrium": "brilliant", "ascendium": "infernal"}),
}


def read_materials():
    """What this script needs of each material: colour, tier, melting point and forms. Different ore blocks share one tag, so they count once."""
    ore_blocks = {name for name, form in materials_java.forms().items() if form["folder"] == "ores"}
    out = {}
    for m in materials_java.materials():
        forms = []
        for form in m["forms"]:
            form = "ORE" if form in ore_blocks else form
            # The hot metals need their chemistry, so their ore and dust must not melt.
            if form not in forms and (m["furnace_smelts"] or form not in ("ORE", "RAW", "CRUSHED", "DUST")):
                forms.append(form)
        out[m["id"]] = dict(m, color="#%06X" % m["color"], forms=forms)
    return out


def read_press_units():
    """What the Press uses to make each shape. Melting must give back the same, or metal could be created."""
    text = (JAVA / "datagen/MachineData.java").read_text(encoding="utf-8")
    presses = re.findall(r"press\(out, m, (\w+), [\w.]+, (\d+), (\d+)\);", text)
    assert {form for form, _, _ in presses} == {"PLATE", "GEAR", "ROD", "WIRE"}, presses
    for form, ingots, count in presses:
        assert INGOT * int(ingots) % int(count) == 0, form
        UNITS[form] = INGOT * int(ingots) // int(count)


def known_traits():
    """Every trait named in the language files of the Modular Arms jars, plus our own."""
    found = {"aetherworks:aetheric", "aetherworks:voidbound"}
    for jar in (ROOT / "libs").glob("modulararms*.jar"):
        with zipfile.ZipFile(str(jar)) as z:
            for name in z.namelist():
                if name.endswith("lang/en_us.json"):
                    keys = json.loads(z.read(name).decode("utf-8"))
                    found.update("%s:%s" % m.groups() for m in (re.match(r"trait\.(\w+)\.(\w+)$", k) for k in keys) if m)
    return found


def write(path, data, module=None):
    """Writes one file. With a module, it only loads while that module and the connection are enabled."""
    if module:
        condition = {"type": "aetherworks:modular_arms"}
        if module != "modulararms":
            condition["module"] = module
        data = dict([("neoforge:conditions", [condition])] + list(data.items()))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def item_of(name, form, exact):
    """Any mod's metal will do, except for those that must be made our way. Several ore blocks share a tag, and an ore is not made at all."""
    if exact and form != "ORE":
        return {"item": "aetherworks:" + materials_java.forms()[form]["pattern"] % name}
    return {"tag": "c:%s/%s" % (FOLDERS[form], name)}


def tool_material(name, material, part_builder):
    durability, attack, handle, extra, speed, harvest, enchantability, sort, trait = TOOLS[name]
    return {
        "color": material["color"], "durability": durability, "attack": attack, "handle_modifier": handle, "extra_durability": extra,
        "mining_speed": speed, "harvest_tier": harvest, "ingredient": item_of(name, "INGOT", material["exact"]), "trait": trait,
        "icon": "aetherworks:%s_ingot" % name, "sort": sort, "part_builder": part_builder,
        "stats": dict({"enchantability": enchantability}, **STATS.get(name, {})),
    }


def write_materials(materials):
    traits = known_traits()

    def check(trait):
        trait_id = trait["id"] if isinstance(trait, dict) else trait
        assert trait_id in traits, "unknown trait " + trait_id

    for name in TOOLS:
        check(TOOLS[name][-1])
        if materials[name]["tier"] == 1:
            write(ARMS / "materials" / (name + ".json"), tool_material(name, materials[name], True), "modulararms")
        else:
            for pack, part_builder in (("cast_only", False), ("part_builder", True)):
                write(PACKS / pack / "data/aetherworks/modulararms/materials" / (name + ".json"),
                      tool_material(name, materials[name], part_builder), "modulararms")

    for pack, (module, group, chosen) in TRAITS.items():
        assert set(chosen) == set(TOOLS), pack
        for name, trait in chosen.items():
            trait = trait if ":" in trait else module + ":" + trait
            check(trait)
            # The pack name is part of the path: files with the same path in two packs would hide each other.
            write(PACKS / pack / "data/aetherworks/modulararms/material_traits" / pack / (name + ".json"),
                  {"material": "aetherworks:" + name, "traits": {group: trait}})

    for pack in ["cast_only", "part_builder"] + list(TRAITS):
        write(PACKS / pack / "pack.mcmeta", {"pack": {"description": {"translate": "pack.aetherworks.modulararms." + pack}, "pack_format": 48}})


def write_smeltery(materials):
    def recipe(path, kind, body):
        write(RECIPES / (path + ".json"), dict([("type", SMELTERY + ":" + kind)] + list(body.items())), SMELTERY)

    def fluid(name):
        return (SMELTERY if materials[name]["vanilla"] else "aetherworks") + ":molten_" + name

    for name, m in materials.items():
        if not m["vanilla"] and not m["molten"]:
            continue
        temperature = VANILLA_TEMPERATURE[name] if m["vanilla"] else min(m["melting"], HOTTEST)
        for form in m["forms"]:
            recipe("melting/%s_%s" % (name, form.lower()), "melting", {
                "ingredient": item_of(name, form, m["exact"]), "result": {"id": fluid(name), "amount": UNITS[form]},
                "temperature": temperature, "time": TIMES.get(form, 60)})
        # Modular Arms only has ingot and nugget casts, so other shapes still need the Press.
        for form, cooling in (("INGOT", 40), ("NUGGET", 15)):
            if form in m["forms"]:
                recipe("casting/table/%s_%s" % (name, form.lower()), "casting_table", {
                    "cast": form.lower(), "fluid": {"fluid": fluid(name)}, "amount": UNITS[form],
                    "result": {"id": "aetherworks:%s_%s" % (name, form.lower())}, "cooling": cooling})
        if "BLOCK" in m["forms"]:
            recipe("casting/basin/%s_block" % name, "casting_basin", {
                "fluid": {"fluid": fluid(name)}, "amount": UNITS["BLOCK"], "result": {"id": "aetherworks:%s_block" % name}, "cooling": 120})
        if name in TOOLS:
            recipe("material_fluid/" + name, "material_fluid", {
                "material": "aetherworks:" + name, "fluid": {"fluid": fluid(name)}, "temperature": temperature})

    for name, (inputs, output) in ALLOYS.items():
        assert name not in FORGE_ONLY and sum(inputs.values()) == output, name
        recipe("alloy/" + name, "alloy", {
            "inputs": [{"id": fluid(i), "amount": n} for i, n in inputs.items()], "result": {"id": fluid(name), "amount": output}})

    # Lava is 10 mB for 100 ticks at 1300 degrees.
    recipe("fuel/liquid_aether", "fuel", {"fluid": {"fluid": "aetherworks:liquid_aether"}, "amount": 10, "duration": 200, "temperature": HOTTEST})


def main():
    materials = read_materials()
    read_press_units()
    for folder in (ARMS, RECIPES):
        shutil.rmtree(str(folder), ignore_errors=True)
    write_materials(materials)
    write_smeltery(materials)
    print("wrote %d files" % sum(1 for folder in (ARMS, RECIPES) for f in folder.rglob("*") if f.is_file()))


if __name__ == "__main__":
    main()
