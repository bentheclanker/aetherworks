# Aetherworks

## 1.2.1

**Back up your world before you open it with this version, and copy the whole world folder.** Worlds from 1.0, 1.1 and 1.2.0 load as they were.

### Fixed
- A ritual could fail although everything was there, if an item on a pedestal suits two ingredients of the ritual

### Changed
- The rules of machines, upgrades, rituals and the plans of archives now come from the library Core Crafting, which is in the jar. Because of rounding, a job may take a tick or a little aether more or less than before

## 1.2.0

**Back up your world before you open it with this version, and copy the whole world folder.** Worlds from 1.0 and 1.1 load as they were, and machines that are already built keep everything in them. Such a world cannot go back to an older version without losing the new items.

### New
- Machines have levels. Right-click a machine with a Reinforced, Aetheric or Umbral Machine Kit to raise it, up to level 4. Each level gives one more upgrade slot (2 to 5), more room for aether and fluids, and makes the machine 20% faster at the same cost for each job. Everything in it stays, and a broken machine keeps its level. Large plants cannot be raised
- Speed, Efficiency, Siphon and Ward Upgrades come in versions II and III, each made from the one before in the Infuser. Version II needs a machine of level 2, and version III one of level 3. Plants take them too, except siphons

### Changed
- The Conduit Upgrade fits every machine, not only the Node Tap. Aether passes through the machine to others, and it takes its own share
- Efficiency Upgrades together save at most 59%, as much as four plain ones did before
- Jade no longer shows FE on machines, conduits and other blocks of Aetherworks. They run on aether, and still trade it with machines that use FE

## 1.1.2

**Back up your world before you open it with this version, and copy the whole world folder.** Worlds from 1.0 and 1.1 load as they were.

### Fixed
- Archives could "make" what you ordered out of the same thing from storage, for example an ingot out of nuggets out of an ingot. Now you always get as many more as you ordered, or the plan says what is missing
- Archives counted a tool that comes back as used up if the recipe also takes other tools, and wanted to make another one

## 1.1.1

**Back up your world before you open it with this version, and copy the whole world folder.** Worlds from 1.0 and 1.1.0 load as they were.

### Fixed
- Conduits could copy items, fluids or aether out of blocks of other mods that only give fixed portions. If the portions of both ends do not fit together, nothing is moved now

## 1.1.0

**Back up your world before you open it with this version, and copy the whole world folder.** Worlds from 1.0 load as they were, and machines that are already built keep working. The journal looks at what you have done so far and fills in the entries for it. Those give no rewards.

**Is there a Volatile, Tainted or Ravenous node at your home?** It now hinders you a little when you are near. Calm it with the Node Stabilising ritual, move it with a Node Jar, put a calm node of the same essence closer, or turn harmful node effects off in the world settings.

### New
- The research journal, part of the Aether Guide. Press J to open it. It leads from the first ores to the Everwell in 118 entries, with small rewards and a few small lasting bonuses. It takes the place of the FTB quest book, and no other mod is needed
- Studying: hold H while you use an Aether Lens to study nodes, creatures, blocks, or the item in your other hand
- Research: 32 recipes and 4 rituals can only be made after their entry in the journal. A padlock shows which entry is missing. Machines and archives that craft by themselves are never stopped, and a world setting turns the locks off
- Members of the same team share what they learn. Everyone gets each reward once
- Node effects: every node changes the area around it, depending on its strongest essence. Stable and Bright nodes help, for example with faster crops or water breathing. Fading ones help a little. Volatile, Tainted and Ravenous ones hinder you. Nodes of the same essence do not add up, and there are no effects near a boss
- Server setting "Connect to FE machines", on by default. Turn it off to keep aether apart from the FE of other mods. This also cuts off the generators, solar panels and batteries of Modular Arms, and the portal frames of Farwritten before 0.1.2. After changing it, open the world again

### Changed
- Aether now runs on Core Energy, a system of its own that is made to be shared with Farwritten. It comes with the mod, so there is nothing else to install. All amounts and speeds are the same as before, and your worlds keep their aether
- Machines, batteries and items of other mods that use FE still work with yours: 1 FE is worth 1 aether, both ways

## 1.0.1

### Fixed
- The hands of the Unfinished could be killed instead of going limp by effects of other mods that finish off creatures with little health, such as "Executing" of Apotheosis. New hands then took their place, and its plates did not open. Such effects could also end the fight too early, here and with the Wellmaw
- Outside the Crucible, the Unfinished healed again and again while a player in creative mode fought it. The same is fixed for the Wellmaw and the Hollow Engineer. They still leave such players alone, and heal 20 seconds after the last blow
- Players in creative mode now see the messages of the last fight too

## 1.0.0 "Ascendance"

**Back up your world before you open it with this version, and copy the whole world folder.** What memory crystals hold, and what is still owed to you from the last fight, is kept in files of that world, so single chunks or player files are not enough. Worlds from 0.1 to 0.3 load as they were. The new ores of the End only appear in land that nobody has visited yet. Minecraft may warn of experimental settings, because the mod adds dimensions.

**A reactor that melts down destroys the blocks around it.** Two switches in the world settings turn off the damage to blocks, or meltdowns altogether.

### New
- The Aether Reactor: more aether than anything before it, from fuel cells, in a structure 7 blocks long, wide and high. It must be cooled, and it warns you before it melts down
- The last boss, the Unfinished, in the Crucible, a place of its own. A ritual beside a running reactor leads there, alone or with friends. If you die there, you get your items back, unless that is switched off
- Ascendant gear, made with what the boss leaves: armour with powers of its own that lets you fly as a full set, a staff and a multitool. The Aether Ring, which pulls items to you, can be made before the boss
- The Everwell, the final goal: aether for ever, without fuel or a node
- 35 materials, more than half of them magical, among them iridium, empyrium and nullite from the outer islands of the End
- Chronal Upgrade: makes machines and plants much faster
- Panacea: a bucket of it cleanses the land around you
- Late recipes for elytra and enchanted golden apples
- With Modular Arms: five more metals for tool parts
- New guide chapters, advancements, JEI pages and settings for the reactor, the last boss, the ascendant gear and the Everwell

### Changed
- An essence shard in an Aether Battery lasts a third as long as before
- The Aether Forge makes 2 murksteel ingots from a batch instead of 4. **Blueprints for murksteel from 0.3 no longer work and must be written again**
- A ritual that fails because the nodes run dry gives back all offerings, filled buckets too. If you disturb a ritual, what it has already used is still lost
- Some work gives one more by-product: acid gets zirconium out of titanium and niobium out of tungsten, monazite also gives thorium, and brine also gives lithium. Lines from 0.3 need room for them, or their machines stop when they are full
- Some older parts have another, better recipe with the new materials
- A very fast Refinery now reaches its full speed

## 0.3.1

### Changed
- A Node Tap now only makes shards of the strongest essence of its node. Before, each shard was picked by chance from the whole mix. The Node Engineering Chamber can change which essence is the strongest

## 0.3.0 "The Network"

**Back up your world before you open it with a new version, and copy the whole world folder.** What a memory crystal holds is kept in a file of that world, not in the crystal itself, so single chunks or player files are not enough. Worlds from 0.1 and 0.2 load as they were. The Tarnish needs no new world: a ritual opens the way to it. Minecraft may warn of experimental settings, because the mod adds a dimension.

### New
- The Archive: keeps items and fluids on memory and fluid crystals and shows them in one list. It runs over ordinary Aether Conduits, with a Heart, Shelves, Intake, Dispatcher, Annex, two desks and the wireless Pocket Archive
- Autocrafting: write Blueprints, and the Assembler and the Foreman make what you order, over several machines if need be. Jobs survive a restart, and cancelling gives back what was not used
- The Tarnish: a corrupted dimension with four lands, storms, ruins, new blocks and four ores found nowhere else. Defeat the Hollow Engineer to open the first rift
- Five creatures of the Tarnish, and a second boss: the Wellmaw, in the Last Wells
- Node Engineering Chamber: merge, grow, reshape and mend nodes, at a risk
- 35 materials, half of them magical, among them motes, electronics and rare metals from monazite
- Murksteel tools and armour, a little better than netherite
- With Modular Arms: five more metals for tool parts
- With Farwritten: opening a rift also gives a waybook to the Tarnish
- New guide chapters, advancements, JEI pages and settings for archives, the chamber and the Tarnish

### Changed
- Degraded nodes, also those in old worlds, now refill at 75% of their speed until a Node Catalyst or the Node Engineering Chamber mends them
- Monazite, the new ore of forests and plains, only appears in land that nobody has visited yet
- Some older parts have a second, better recipe with the new materials
- Pipes and conduits wait at a double chest while half of it is not loaded

## 0.2.0 "Industry"

**Back up your world before you open it with a new version.** Worlds from 0.1 load as they were. New ores and tar sand only appear in land that nobody has visited yet.

### New
- 35 materials, half of them magical, with ten new ore veins, each in its own kind of land
- Aether Furnace: smelts everything a furnace can, with aether and in half the time
- Chemistry: Leaching Vat, Centrifuge, Chemical Reactor, Electrolyser and Air Separator. Acids give four dust from each raw ore
- Oil: find fields with the Ley Sounder, drill with the Pumpjack, split the oil in a Refinery of 3 to 12 trays, and burn the fuels in a Fuel Engine
- Ore Plant: works up whole stacks of ore in three lanes for half the aether
- Giant tanks and batteries of any size from 3 blocks up, with windows
- Conveyor belts in two speeds, with slopes, corners, loaders, splitters and sorters
- Ward Upgrade: machines cause less corruption
- With Modular Arms: six more metals for tool parts
- New guide chapters, advancements, JEI pages and settings

### Changed
- Commands that overwrite or move machines no longer drop their contents, as with chests
- Pipes and conduits can be joined through the frames of Farwritten
