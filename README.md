# Aetherworks

A magic and technology mod for Minecraft 1.21.1 with NeoForge 21.1.267 or newer: aether from nodes in the land, about 120 materials, ore processing, oil and chemistry, storage with autocrafting, a corrupted dimension, a reactor and a last boss.

The mod works alone. It links up with Farwritten, Modular Arms, JEI and Curios when they are installed. The Aether Guide in the game explains everything, and the changes of every version are in [CHANGELOG.md](CHANGELOG.md).

**Always copy the whole world folder before you open a world with a new version.**

## Install

Put the jar of the latest release into the folder `mods`.

## Quest book (optional)

`quests` holds a tutorial for FTB Quests, from the first ore to the Everwell. The finished zips are with the release. To build them yourself:

```
cd quests
python build.py
```

## Build

Java 21 is needed.

| Command | What it does |
|---|---|
| `./gradlew build` | Builds the jar into `build/libs` |
| `./gradlew runData` | Writes recipes, models, texts and other data again |
| `bash tools/gametest.sh none` | Runs the game tests. `core` and `all` need the Modular Arms jars in `libs` |
| `python tools/balance.py` | Checks yields, energy and recipe loops |
