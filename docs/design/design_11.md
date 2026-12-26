# Aetherworks 1.1: complete design (corrected)

Mod: `E:/Minecraft Mods/Aetherworks`, package `com.aetherworks`, NeoForge 1.21.1 (21.1.267), Java 21, from version 1.0.1 to 1.1.0.

**Checked.** I read the code points used below in the Aetherworks source and in the NeoForge 21.1.267 source. I ran the journal in section B through a script over the real recipe JSON, with locks on:
- All 118 entries (78 main, 40 side) can be reached. The 78 main entries can also be reached without any side entry.
- All 78 main entries are needed for the Everwell. No main entry has a side entry as parent.
- 36 locks. No unlocked recipe makes a locked item.
- Node Stabilising and Land Cleansing can both be done with only the entries up to `altar` finished.

**Limits of the script.** Nodes, wells, bosses, reactor, chamber and the Tarnish count as "open once their parts can be made". Studying counts as possible once the player has a lens (and is in the Tarnish, for things found there). "At least n of" goals are not counted one by one. Ore plant by-products are left out. The Java test in F3 must repeat all of this.

**Not checked.** Nothing was compiled or run. Performance figures are estimates.

**Own choices, easy to change:** the numbers in A, nearest node wins, no node effects near bosses, no new journal item, the keys H and J, the Crafter rule in C3.

**One question for the user before package 8:** the FTB book had 21 quests for Modular Arms and Farwritten. This design does not replace them (see E7).

---

# A. NODE EFFECTS

## A1. Table
Vanilla effects are given ambient, without particles or icon. All percentages are attribute modifiers (`ADD_MULTIPLIED_BASE`) unless noted.

| Essence | HELP (Stable, Bright) | WEAK (Fading) | HARM (Volatile, Tainted, Ravenous) |
|---|---|---|---|
| Ember | Fire Resistance | Burning time -50% | Burning time +100%, fire damage taken +25% |
| Tide | Water Breathing, swim speed +20% | Oxygen bonus +1 | Air runs out twice as fast, swim speed -20% |
| Terra | Crops in range get +50% growth ticks | +15% growth ticks | Block breaking speed -20%. Crops are not touched |
| Gale | Speed +15%, safe fall +3 blocks | Speed +5% | Speed -15% |
| Lumen | Healing +25%; no natural monster spawns under open sky in range | Healing +10%; half of those spawns stopped | Healing -30% |
| Umbra | Creatures notice you from 40% less far (x0.6) | x0.85 | Creatures notice and hunt you from 50% farther (x1.5) |

- **Harm never deals damage by itself** and never speeds up damage that is already running, except fire damage at +25%. It never moves, blinds or starves a player, so an idle player in a base cannot die from it. The old dangers (discharge, bite, pull, corruption) stay as they are.
- `NodeType.troubled` must not be used here, because it is true for FADING. Use `AuraLevel.of(type)`.

## A2. Range, cost, interval
- Range in blocks = `clamp(8 + capacity / 400, 8, 16)`. Bright adds 4, still at most 16. Examples: 400 gives 9, 800 gives 10, 1600 gives 12, 3200 or more gives 16.
- It is a sphere, measured with `distSqr` between block positions. Walls do not matter, so no raycasts.
- **Cost: none.** Effects never drain, never call `setContents` and never sync. Empty and degraded nodes work the same.
- Interval: once a second per player. Crops: once a second per Terra node, inside its own `tickSecond`.
- **Same essence:** the nearest node in range decides, ties by `BlockPos.asLong()`. A calm node placed closer therefore cancels a bad one.
- Different essences work side by side.

## A3. Who is touched
- Players in survival or adventure only. Creative, spectator, dead players and `FakePlayer` get nothing.
- Crops: blocks in `BlockTags.CROPS` with `isRandomlyTicking()`.
- Monsters only indirectly: Umbra changes how far they notice and follow players, Lumen stops spawns.
- Animals, villagers, pets, blocks and **machines are untouched**. A free machine bonus would devalue essence shards and upgrades, and the guide and JEI figures would be wrong.
- **Bosses:** a player within 48 blocks of a living entity in `Tags.EntityTypes.BOSSES` has no node effect, good or bad. This keeps the Hollow Engineer fight as it is, because he is always summoned beside a node. Track bosses with `EntityJoinLevelEvent` and `EntityLeaveLevelEvent` in a set per level, not with entity searches. Umbra also skips when the looking entity is a boss.

## A4. How each effect is done
**Sides.** All effect code runs on the server. Every event handler returns at once if `entity.level().isClientSide`. `LivingBreatheEvent` is also posted for the client's own player, who has the same UUID, so server state must never be read there. The server state is a `HashMap` by UUID, touched only by the server thread. The client reads only `ClientAuras`, filled by `AuraPayload`.

- **Attributes:** transient modifiers, ids `aetherworks:node_effect/<essence>`. Compare with the `AttributeInstance` itself (`getModifier(id)`), never with a cached state. Remove them on leaving range, logout, death, dimension change and setting change.
- **New player object:** `PlayerList.respawn` (death and return from the End) makes a new `ServerPlayer` without transient modifiers. In `PlayerRespawnEvent` clear the cached state, then apply node effects and lasting bonuses again. Do the same in `PlayerLoggedInEvent` and `PlayerChangedDimensionEvent`, as `CorruptionEffects.refresh` does.
- **Fire Resistance and Water Breathing:** 100 ticks, renewed each second, so they last up to 5 s after leaving. Add them only if the player has no such effect, or has one that is ambient with no icon. Otherwise `MobEffectInstance.update` would hide the icon of the player's own potion.
- **Fire damage:** `LivingIncomingDamageEvent` with `DamageTypeTags.IS_FIRE`. **Healing:** `LivingHealEvent`.
- **Air (Tide, HARM):** in `LivingBreatheEvent`, only if `!canBreathe()`, `getConsumeAirAmount() > 0` and `getAirSupply() > 0`, call `setConsumeAirAmount(amount * factor)`, with factor 2 at the normal setting and random rounding for fractions. At zero air or below leave it alone. Otherwise drowning damage would come every 10 ticks instead of 20. Ticks saved by Respiration consume 0 and stay 0.
- **Notice (Umbra):**
  - All levels: `LivingVisibilityEvent.modifyVisibility(factor)`.
  - HARM needs a second part. A monster drops its target when it is beyond its own `FOLLOW_RANGE` (`TargetGoal.canContinueToUse`), so visibility alone does nothing.
  - Listen to `LivingChangeTargetEvent` (lowest priority, type `MOB_TARGET`, server). If the new target is a player with Umbra HARM and the mob is no boss, give the mob a transient `FOLLOW_RANGE` modifier `aetherworks:umbra_hunt` with the same factor. In every other case remove that modifier.
  - `canContinueToUse` calls `setTarget` again at each check, so the modifier follows the player's state by itself. No entity search is needed.
  - Creatures with a brain (piglins, for example) only get the first part; accepted.
- **Lumen spawns:** `MobSpawnEvent.PositionCheck`, only `MobSpawnType.NATURAL`, category MONSTER and `level.canSeeSky(pos)`. Roofed mob farms and spawners are therefore safe.
- **Crops:** do not use `CropGrowEvent`. A forced GROW gives far more on poor soil, and it would overrule corruption.
  - Pick random positions in the box (range sideways, 4 up and down) and call `state.randomTick(level, pos, random)` on crops.
  - Picks per second = `volume * randomTickSpeed / 4096 * 20 * bonus`, with bonus 0.5 or 0.15. That is about 29 at range 10 and 72 at range 16.
  - Growth is then the same share everywhere, and the corruption penalty still applies through its own event.
  - `randomTickSpeed` 0 gives no picks, so existing game tests do not change.
  - Only positions in loaded, block-ticking chunks. Skip the node if no player is within 128 blocks. When a crop is found, check that this node is the nearest Terra node there.

## A5. How players see it
- **Screen:** one 6x6 essence gem (`GuiParts.gem`) per active effect at the left edge, half height. Bright for help, dim for weak, red outline for harm. The name and effect show beside it for 4 seconds after a change.
- **Message:** the first contact with a harmful effect gives one action bar line that names node type, essence and effect. At most once a minute per essence.
- **Lens panel:** one more line, for example "Nearby: crops grow faster (12 blocks)". While a node is looked at, a ring of coloured particles shows its range (client only). In a small window the line wraps earlier, so the panel stays beside the crosshair. The text beside the gems does the same.
- **Guide:** new section in the Nodes chapter with all 18 cells, numbers from code.

## A6. Settings
- Server switch `nodeEffects` (true).
- Server switch `harmfulNodeEffects` (true). Off: troubled nodes do nothing new.
- Knob `NODE_HARM("nodes", 0.5, 1.0, 1.5, "How strongly troubled nodes hinder players nearby.")`. It scales all harm percentages. Caps: speed and swim -40%, digging -50%, healing -80%, notice x2.5.
- Client switch `nodeEffectIcons` (true).

## A7. Speed budget (estimates)
- Players: one pass over loaded nodes each, keeping the nearest per essence. 100 players with 500 loaded nodes are 50,000 comparisons a second. Target below 0.5 ms per second.
- Never use `NodeIndex.within` for this, because it sorts. Add `NodeIndex.forEach`.
- The target event returns early unless the target is a player with Umbra HARM or the mob carries the modifier.

## A8. Fairness
- Harm starts only after 3 seconds in range and ends at the next check. Help starts at once.
- No farm is slowed, no block changed, no machine affected.
- **The cures come early.** The Ritual Altar and its pedestals are never locked, and neither are the Node Stabilising and Land Cleansing rituals. They need the first essence shards, so the Node Tap (one entry after the first Aether Core) is the only lock before them. The Node Jar opens right after the tap.
- Existing worlds with a troubled node at home get a mild, visible handicap. The cure is a jar move, a closer calm node, the ritual or the switch. Say so in the release notes.

---

# B. JOURNAL

## B1. Rules
- Everything rests on **facts**: short permanent strings such as `item:aetherworks:steel_ingot`. An entry completes when all its parents are complete and all its goals are met by facts. Facts count from the moment they happen, even if the entry comes much later.
- Finished entries stay finished.
- Goal kinds:
  - plain name: the item was once in the inventory or was crafted (count 1, never used up)
  - `study:` the item was studied with the lens
  - `scan:` something in the world was studied with the lens
  - `adv:` an advancement (`progress/...`); `adv:dim/crucible` means entering that dimension
  - `ritual:` the altar and pedestals were laid out right for this ritual and somebody used the wrench, even if something else was still missing
  - `event:` reported by code
  - `a|b` means either; `n of (...)` means at least n of the list
- `scan:ore/<name>` also comes from studying what the ore drops, held in the other hand. So an ore mined before the lens existed is no problem.
- **Locks follow studying, not collecting.** 20 of the 78 main entries ask for a study. 24 of the 36 locks open through an entry that has one of its own, and Node Tap follows directly on a studied node and ore. The part a player has just crafted for the locked recipe is never the thing to study.
- Goals ask for one piece. Texts give the full numbers (32 forge casings, 117 reactor casings and so on), taken from the pattern in code where there is one.
- The first 9 entries need no lens, because the lens is made only after brass and electrum.
- No main entry depends on anything a setting can switch off.

## B2. Entries
Format: `id` Title < parents : goals -> reward. **U** = unlocks, **P** = lasting bonus, (s) = side entry. Names without a namespace are `aetherworks:`, `mc:` is minecraft. Rewards are vanilla items, except `aether_conduit`.

Lists used below:
- *essences*: `scan:essence/` ember, tide, terra, gale, lumen, umbra (the strongest essence of a node)
- *types*: `scan:type/` stable, bright, fading, volatile, tainted, ravenous
- *tarnish creatures*: `scan:entity/` hushling, lampback, rustling, slagwalker, weeper
- *ores*: `scan:ore/` tin, lead, zinc, silver, nickel, aluminum, aetherium, sulfur, salt, fluorite, monazite, titanium, tungsten, pyrelith, tideglass, zephyrite

**1. first_steps**
- `ores` Dig In < none : mc:raw_copper, raw_tin, mc:raw_iron -> 16 torches
- `bronze` Your First Alloy < ores : bronze_ingot -> 6 raw copper
- `frame` The Heart of Every Machine < bronze : machine_frame -> 4 iron ingots
- `burner` Light the Fire < frame : aether_burner, crusher -> 8 coal
- `kiln` A Proper Kiln < burner : alloy_kiln -> 6 raw copper
- `press` Under Pressure < kiln : press, plate_die, wire_die -> 4 iron ingots
- `conduits` Joined Up < press : aether_wrench, aether_conduit -> 4 redstone
- `alloys` Three Good Alloys < conduits : brass_ingot, invar_ingot, electrum_ingot -> 16 coal. **P** DEFT_HANDS
- `battery` (s) Saved for Later < alloys : battery -> 4 redstone

**2. nodes**
- `lens` Second Sight < alloys : rod_die, aether_lens -> 16 torches
- `first_node` Something Hums < lens : scan:node -> 10 xp
- `aetherium` Deep Glow < lens : scan:ore/aetherium -> 4 amethyst shards
- `core` Beating Heart < aetherium, first_node : aether_core -> 4 amethyst shards. **U** node_tap
- `tap` On Tap < core : node_tap, liquid_aether_bucket -> 4 aether conduits. **U** infuser, node_jar
- `infuser` Soaked < tap : infuser, umbra_shard -> 4 amethyst shards
- `altar` Set the Stage < infuser : ritual_altar, ritual_pedestal -> 4 amethyst shards. The text names Node Stabilising and Land Cleansing as the first useful rituals.
- `slurry` The Long Way Round < infuser : gear_die, slurry_mixer, slurry_washer, crystalliser -> 8 raw iron
- `jar` (s) Node to Go < tap : node_jar -> 10 xp
- `upgrade` (s) Fine Tuning < infuser : speed_upgrade|efficiency_upgrade|conduit_upgrade -> 4 lapis

**3. forge**
- `forge_plan` A Bigger Fire < infuser : forge_casing, 2 of (*essences*) -> 8 bricks. **U** aether_forge
- `steel` Forged < forge_plan : aether_forge, forge_vent, steel_ingot -> 16 coal
- `voidsteel` Darker Metal < steel : voidsteel_ingot -> 4 amethyst shards
- `six_shards` All Six < voidsteel, altar : ember_shard, tide_shard, terra_shard, gale_shard, lumen_shard, umbra_shard, 4 of (*essences*) -> 30 xp. **U** ritual hollow_summoning
- `hollow_engineer` Hollow Victory < six_shards : adv:hollow_engineer|hollow_core -> 100 xp. The notes say: keep the first Hollow Core for the rift.
- `voidsteel_armour` (s) Dressed for the Void < voidsteel : adv:voidsteel_armour -> 50 xp
- `staff` (s) Point and Click < steel : aether_staff -> 20 xp
- `catalyst` (s) Better Than Nature < rift_theory : node_catalyst -> 30 xp

**4. chemistry**
- `rubber` Seal It < steel : scan:ore/sulfur, rubber_gasket -> 4 slime balls. **U** chemical_reactor
- `reactions` Mixed Results < rubber : chemical_reactor -> 4 redstone
- `gases` Out of Thin Air < reactions : gear_die, electrolyser, air_separator -> 4 copper ingots
- `acid` Acid Test < gases : sulfuric_acid_bucket -> 20 xp
- `leaching` Nothing Wasted < acid, slurry : leaching_vat, chromium_nugget -> 8 raw iron
- `stainless` Spotless < leaching : stainless_steel_ingot -> 16 coal
- `salt_water` Salt Water < gases : scan:ore/salt, magnesium_nugget, caustic_soda_dust -> 20 xp
- `titanium` Light and Strong < salt_water, stainless : scan:ore/titanium, titanium_ingot -> 30 xp
- `tungsten` Heavy and Stubborn < titanium : scan:ore/tungsten, tungsten_ingot -> 20 xp

**5. oil**
- `motor` Get Moving < tungsten : aether_motor -> 6 copper ingots
- `prospecting` Deep Listening < motor : ley_sounder, drill_head -> 30 xp. **U** pumpjack
- `crude_oil` Black Gold < prospecting : pumpjack, plant_casing, plant_port, well_pipe, fluid_pipe, study:crude_oil_bucket -> 40 xp. **U** refinery. The text says that a bucket does not work on the pumpjack: pipe the oil into a Portable Tank.
- `refinery` Boiling Point < crude_oil : refinery, ember_coil, fraction_tray -> 30 xp
- `plastic` Noble Plastic < refinery : catalyst_bed, polyethylene_sheet -> 30 xp
- `circuits` Etched < plastic : etched_circuit -> 4 quartz
- `resonance` In Tune < circuits : resonant_circuit -> 20 xp
- `engine` (s) Internal Combustion < refinery : fuel_engine -> 8 cooked beef
- `bulk_plan` (s) Thinking in Stacks < circuits : 8 of (*ores*) -> 20 xp. **U** ore_plant
- `ore_plant` (s) Bulk Order < bulk_plan : ore_plant, ore_drum -> 30 xp. The text says that it needs lubricant, so five Fraction Trays.
- `vault_plan` (s) Think Big < circuits : vault_casing, portable_tank -> 20 xp. **U** tank_controller
- `giant_tank` (s) A Very Big Bucket < vault_plan : tank_controller, vault_valve -> 30 xp
- `cells` (s) Cell by Cell < resonance, vault_plan : charge_cell -> 20 xp. **U** battery_controller
- `giant_battery` (s) Fully Charged < cells : battery_controller, battery_terminal -> 30 xp

**6. archive**
- `better_plastics` Hold It Together < circuits : solder_ingot, polyvinyl_sheet, epoxy_bucket -> 20 xp
- `logic` Now Think < better_plastics : logic_core -> 30 xp. **U** archive_heart
- `archive` (s) Total Recall < logic : archive_heart, archive_shelf, memory_crystal_4k -> 50 xp. **P** LONG_ARM
- `desk` (s) At Your Service < archive : archive_desk -> 30 xp
- `doors` (s) In and Out < desk : archive_intake, archive_dispatcher -> 8 redstone
- `memory` (s) It Remembers < desk, treasures, motes : mnemosite_crystal, scan:block/dead_conduit -> 20 xp. **U** crafting_archive_desk, archive_assembler, archive_foreman
- `busy_hands` (s) Busy Hands < memory : blueprint, crafting_archive_desk, archive_assembler -> 8 paper. **U** pocket_archive
- `delegation` (s) Delegation < busy_hands : adv:delegation -> 60 xp. **U** planning_core
- `pocket` (s) Deep Pockets < busy_hands : pocket_archive -> 20 xp

**7. tarnish**
- `rift_theory` A Thin Place < hollow_engineer : scan:type/tainted -> 30 xp. **U** rift_anchor, rift_anchor_from_murkite, node_catalyst, ritual open_rift. The rift needs a Tainted node anyway. The text says again: the first core is for the anchor.
- `other_side` Other Side < rift_theory : rift_anchor|adv:other_side, adv:other_side -> 60 xp
- `murkite` No Furnace Will Do < other_side, slurry : scan:ore/murkite, murkite_ingot -> 16 coal
- `treasures` Three Dark Treasures < murkite : scan:ore/dusksilver, scan:ore/vexalite, scan:ore/hollowite -> 40 xp
- `motes` Eight Embers < murkite : aether_salt_dust, ember_mote -> 20 xp
- `miasma` Foul Air < murkite, reactions : miasma_bucket -> 20 xp
- `murksteel` Metal of the Mire < motes, miasma : murksteel_ingot -> 40 xp. **P** SURE_FOOT
- `last_well` Which Way Down < treasures, murksteel : rift_compass, 2 of (*tarnish creatures*) -> 16 arrows. **U** well_offering. A player can therefore craft the offering before the journey.
- `wellmaw` Well Fed < last_well : well_offering|adv:wellmaw|wellbone, scan:block/well_seal, adv:wellmaw|wellbone -> 100 xp. The seal stays after the fight, so it can also be studied later.

**8. chamber**
- `hallowbrass` Hallowed Brass < treasures, motes, resonance : hallowbrass_plate -> 20 xp
- `rare_earth` Rare Earth < hallowbrass : scan:ore/monazite, neodymium_nugget -> 20 xp
- `optics` A Clear View < rare_earth, murksteel : focus_lens, 3 of (*types*) -> 30 xp. **U** node_chamber
- `chamber` The Chamber < optics : node_chamber, chamber_focus, chamber_casing, chamber_window -> 60 xp
- `safe_hands` Safe Hands < chamber : stillwater_bucket, adv:safe_hands -> 50 xp. **P** GENTLE_HANDS

**9. far_ores**
- `far_ores` Beyond the Dragon < wellmaw : scan:ore/iridium, scan:ore/empyrium, scan:ore/nullite -> 50 xp
- `sinter` Too Hot for a Furnace < far_ores : iridium_ingot, empyrium_ingot -> 20 xp
- `osmium` What Iridium Hides < sinter, tungsten : nitric_acid_bucket, osmium_nugget -> 20 xp
- `dawnsteel` It Holds the Heat < osmium, hallowbrass : dawnsteel_ingot -> 30 xp
- `superalloy` Hard Enough < osmium, rare_earth : superalloy_ingot -> 30 xp
- `eclipse` Total Eclipse < far_ores, gases : blackfire_bucket, eclipsite_crystal -> 30 xp
- `winterbreath` Winterbreath < far_ores, gases : stillwater_bucket, winterbreath_bucket -> 30 xp
- `coil` Without Loss < winterbreath, osmium, plastic : mirrorsteel_ingot, superconducting_coil -> 40 xp

**10. reactor**
- `walls` Strong Walls < dawnsteel, superalloy, eclipse : reactor_casing, reactor_window, reactor_port -> 30 xp
- `reactor_plan` Control < walls, coil, logic : control_rod, display_panel -> 40 xp. **U** reactor_core, aether_reactor
- `reactor` In Charge < reactor_plan : aether_reactor, reactor_core, reactor_coil, reactor_vent -> 40 xp
- `heavy_fuel` Heavy Fuel < reactor : heavy_aetherium_ingot, fuel_cell -> 40 xp
- `burn` Controlled Burn < heavy_fuel : adv:controlled_burn -> 100 xp. The advancement goes to everyone near a reactor that runs steadily, once a second, so also to those who come later
- `ascendium` Ascendant < burn : study:aether_plasma_bucket, ascendium_ingot -> 50 xp. **U** aether_ring
- `ring` (s) Come to Me < ascendium : aether_ring -> 30 xp
- `quench` (s) Just in Case < heavy_fuel : quench_charge -> 20 xp

**11. unfinished**
- `quintessence` The Fifth Element < ascendium : quintessence_mote -> 40 xp
- `crucible_plan` A Door in the Fire < quintessence, wellmaw, eclipse : scan:entity/hollow_engineer|study:hollow_core, scan:entity/wellmaw|study:wellbone -> 30 xp. **U** crucible_key, ritual ascend. The text says that the key needs a Hollow Core of its own.
- `crucible_offerings` Eight Offerings < crucible_plan : crucible_key, ascendium_plate, murksteel_plate, ritual:ascend|adv:dim/crucible -> 16 cooked beef. The text gives the full list (4 ascendium plates, 2 eclipsite crystals, 2 murksteel plates, key on the altar) and the reactor rule: within 48 blocks, at 100 percent for 30 seconds, holding 2,000,000 aether. Take 48 and 2,000,000 from `AscendRitual`, the time from `ReactorAccess.STEADY_TICKS`.
- `crucible` Into the Crucible < crucible_offerings : adv:dim/crucible -> 40 xp
- `unfinished` Finished < crucible : adv:unfinished|unfinished_plate -> 100 xp

**12. ascendant**
- `horalite` Stopped Clocks < ascendium : coronium_bucket, horalite_crystal -> 40 xp. **U** ascendant_core
- `ascendant_core` The Core of It < horalite : stillgold_wire, ascendant_core -> 50 xp
- `ascendant_plan` (s) The Last Pattern < unfinished, ascendant_core : scan:entity/unfinished|study:unfinished_plate -> 50 xp. **U** ascendant_crown, ascendant_plate, ascendant_greaves, ascendant_boots, ascendant_tool, ascendant_staff
- `four_pieces` (s) Four Pieces < ascendant_plan : starweave_fiber, soarstone_crystal, ascendant_crown, ascendant_plate, ascendant_greaves, ascendant_boots -> 100 xp
- `flight` (s) Off the Ground < four_pieces : adv:off_the_ground -> 100 xp
- `one_for_all` (s) One for All < ascendant_plan : ascendant_tool|ascendant_staff -> 40 xp

**13. everwell**
- `axiomite` Self-Evident < unfinished, horalite : axiomite_crystal -> 60 xp
- `great_node` A Very Great Node < safe_hands, axiomite : node_jar, scan:great_node|ritual:everwell|everwell (the node is Bright, capacity 12,000 or more, placed or in a jar in the other hand; the ritual uses it up, so having seen the ritual or holding the Everwell counts too) -> 60 xp. **U** ritual everwell
- `everwell_offerings` All Set < great_node, ascendant_core : ritual:everwell|everwell -> 60 xp. The text gives the full list (axiomite on the altar; the great node in its jar, 2 ascendant cores, 2 coronium buckets, superconducting coil, stillgold wire, horalite crystal) and the reactor rule from `EverwellContent`.
- `everwell` Nothing Left to Prove < everwell_offerings : adv:nothing_left_to_prove|everwell -> 100 xp
- `everfull` (s) Always Full < everwell : event:everfull -> 50 xp

**14. field_notes** (all side)
- `six_lights` Six Lights < first_node : all six *essences* -> 50 xp. **P** FAR_SIGHT
- `calm_nodes` Calm Waters < first_node : scan:type/stable, scan:type/bright, scan:type/fading -> 20 xp. **P** QUICK_STUDY
- `troubled_nodes` Bad Company < first_node : 2 of (scan:type/volatile, scan:type/tainted, scan:type/ravenous) -> 30 xp. **P** THICK_SKIN. Only two, because a setting can keep Ravenous nodes away.
- `calmed` Calm Down < altar : event:stabilised -> 20 xp
- `crystals` Growing Crystals < infuser : pyrelith_crystal|tideglass_crystal|zephyrite_crystal -> 4 amethyst shards
- `six_motes` Six in Hand < motes : ember_mote, tide_mote, terra_mote, gale_mote, lumen_mote, umbra_mote -> 50 xp
- `gauge` Something in the Air < lens : corruption_gauge, cleansing_salt -> 4 bone meal
- `side_effects` Side Effects < gauge : scan:entity/aether_thrall, scan:entity/shardling -> 30 xp. They also live in the Tarnish when `mutatedMobs` is off.
- `cleansed` Spring Cleaning < gauge, altar : event:cleansed -> 20 xp. **P** CLEAN_LUNGS. With corruption off it cannot be done; the text says so.
- `tarnish_life` Life Without Light < other_side : all five *tarnish creatures* -> 60 xp. **P** SOFT_STEP
- `old_works` Who Built This? < other_side : scan:block/rust_plate, scan:block/dead_conduit, scan:block/hushwood_log -> 30 xp
- `pipes` Moving Things < conduits : item_pipe, pipe_filter, fluid_pipe -> 8 iron nuggets
- `belts` Moving Along < conduits : gear_die, conveyor_belt, belt_loader -> 1 leather

## B3. Lasting bonuses
Each player has them while the entry is finished in their own book. None adds damage or health.

| Bonus | Effect |
|---|---|
| DEFT_HANDS | Block breaking +5% |
| LONG_ARM | Block reach +0.5 |
| SURE_FOOT | Safe fall +1 block |
| GENTLE_HANDS | Jar moves cost 3% capacity instead of 5% (before the degradation setting) |
| FAR_SIGHT | Lens finds nodes at 96 blocks instead of 64 (loaded nodes only) |
| QUICK_STUDY | Studying takes 0.5 s instead of 1 s |
| THICK_SKIN | Harmful node effects 25% weaker |
| CLEAN_LUNGS | Corruption damage -10% |
| SOFT_STEP | Creatures notice you from 10% less far, except bosses |

The attribute bonuses follow the rules of A4: compare with the `AttributeInstance`, apply again on login and respawn.

## B4. Locked recipes: 36 ids
- **Crafting (32):** node_tap, node_jar, infuser, aether_forge, node_catalyst, chemical_reactor, pumpjack, refinery, ore_plant, tank_controller, battery_controller, archive_heart, crafting_archive_desk, archive_assembler, archive_foreman, planning_core, pocket_archive, rift_anchor, rift_anchor_from_murkite, well_offering, node_chamber, reactor_core, aether_reactor, aether_ring, crucible_key, ascendant_core, ascendant_crown, ascendant_plate, ascendant_greaves, ascendant_boots, ascendant_tool, ascendant_staff.
- **Rituals (4):** hollow_summoning, open_rift, ascend, everwell.
- **Free on purpose:** ritual_altar, ritual_pedestal, lens, guide, wrench, aether_core (several ways to make it), all casings and parts, reactor_core_repair, everfull, node_stabilising, land_cleansing, all other rituals, quintessence (also needed for panacea), chamber operations, all machine recipes.

---

# C. STUDYING AND LOCKS

## C1. Studying
**The present use stays exactly as it is:** use points to the nearest node, sneak and use wears the lens.
- Studying has its own key: **hold H** ("Study", rebindable; not R, which opens the spell wheel of Iron's Spells) for 1 second while a lens is active, meaning in either hand, on the head or through the ascendant crown (`AetherLensItem.isActive`). One way works for all cases and never opens a machine window by accident.
- What is studied, first match wins, unknown things before known ones:
  1. the node looked at (24 blocks, existing `NodeClient.target`)
  2. the creature looked at (16 blocks)
  3. the block looked at (16 blocks)
  4. the item in the other hand; a filled node jar counts as its node
- Prompt under the crosshair: "Hold H to study". Then a filling ring. Known things show a tick. Things the journal does not know show nothing.
- The client sends `StudyPayload(target)` when the ring is full. The server checks: alive, not spectator, lens active, target exists, distance (24 or 16, plus 1), one line-of-sight clip (none for the hand), at least 8 ticks since the last study. Failures are ignored silently.
- Facts:
  - node: `scan:node`, `scan:type/<type>`, `scan:essence/<strongest>` and, if it fits, `scan:great_node`
  - ore block: `scan:ore/<name>` through the block tags `c:ores/<name>`
  - other block `scan:block/<path>`, creature `scan:entity/<path>`
  - item: `study:<item id>`. If it is an ore block, or the ore drop of an `AetherMaterial` with an ore (`hasOreBlock()`, `oreDrop()`), also `scan:ore/<name>`
- Only facts that some entry asks for are stored.

## C2. Held items and events
A check every 2 seconds alone would miss things that are crafted and used at once. So facts come from events, and the check is only a safety net:
- **Inventory changes:** an own `ContainerListener`, the same hook that drives `minecraft:inventory_changed`. Add it with `addSlotListener` to `player.inventoryMenu` at login and in `PlayerRespawnEvent`, and to `event.getContainer()` in `PlayerContainerEvent.Open`. It looks only at slots whose container is the player's inventory.
- **Crafting:** `PlayerEvent.ItemCraftedEvent`, for results that go straight into the next recipe.
- **Safety net:** every 40 ticks per player, staggered by UUID: inventory, armour, off hand and carried stack, one map lookup per slot. For windows without inventory slots.
- Things that never pass through an inventory (Archive, chests) do not count until taken out once. The hint text says so.
- `AdvancementEvent.AdvancementEarnEvent` and `PlayerChangedDimensionEvent` for `adv:`. All wanted advancements are also checked at each login.
- `event:stabilised` and `event:cleansed`: `RitualEffects` calls `Research.noteNear(level, altar, 16, fact)`. `ritual:<path>`: `AltarBlockEntity.start(player)` does the same after the lock check and **before** the obstacle check, so everyone at the altar gets it. `event:everfull`: the inventory check sees `Charge.isEverfull`.

## C3. Enforcing the locks

| Way of making | Rule |
|---|---|
| Crafting table, 2x2 grid, other grids that ask `setRecipeUsed(Level, ServerPlayer, RecipeHolder)` | Mixin adds that method to `ResultContainer`: locked gives `false` and an empty result, otherwise the interface default runs. The id is checked first. Nothing is consumed. |
| Crafting Archive Desk | Already calls the same method in `refresh()`, so it is covered. `write(BlueprintData)` refuses to write a locked recipe and says why. |
| Assembler, Foreman, Dispatcher, stock keeping, blueprints already written | Never checked. Old factories keep running. A blueprint given by a friend works; accepted. |
| Vanilla Crafter | Mixin on the **return value** of `CrafterBlock.getPotentialResults`: a locked recipe works once **anyone** in this world has researched it. The Crafter's window uses the same method, so its preview agrees. Do not filter inside `matches`, because `RecipeCache` would keep the wrong answer. Until then the Crafter just clicks and keeps its items. |
| Rituals | `AltarBlockEntity.start(@Nullable ServerPlayer)`, checked right after `findRitual`. Nothing is used up. Running rituals are never checked again. `start()` without a player stays for tests and means no lock and no fact. |
| Machines, multiblocks, chamber, smelting | No lock at all. |
| Autocrafters of other mods | Cannot be locked cleanly; accepted. |

- Creative players: allowed. `FakePlayer`: same rule as the Crafter.
- `researchLocks` off: everything is allowed, the journal still guides.
- After an unlock, open windows must be recomputed. For `CraftingMenu` and `InventoryMenu` call `slotsChanged`. For `CraftingDeskMenu` add `recheck()`, which resets `seen`; otherwise the result stays empty until the grid changes.

## C4. How players see a lock
1. **Crafting window:** a small padlock on the empty result slot, tooltip "Research 'Beating Heart' first (J)".
   - **The server owns this state.** With the recipe book, JEI transfer and the Crafting Archive Desk, the grid slots reach the client after the refusal, so a client that clears on grid changes would lose the notice at once.
   - `ResearchLocks.refuse` stores `(containerId, recipe, entry)` for the player. In `PlayerTickEvent.Post` the server checks it: same window, recipe still locked, and the recipe still matches the grid (the first slot whose container is a `CraftingContainer`). If not, it is dropped.
   - `LockNoticePayload(containerId, entry)` is sent there, only when the state changes. An empty entry means "no lock".
   - The client clears only on that packet or when the window closes.
   - If the window has no such grid (other mods), show one action bar line instead.
2. **Item tooltip** (also in JEI): "Making this needs research: Beating Heart", through `ItemTooltipEvent`, only while locked.
3. **Guide:** padlock on the crafting picture. **JEI ritual page:** one line.
4. **Altar:** action bar message with the entry name.
5. Recipes are never hidden or removed.

---

# D. TEAMS, SAVING, OLD WORLDS

## D1. Sharing
**Every player owns a complete book; there is no team book.** That makes every team case simple:
- **Gaining a fact:** it is written into the books of all current members of the player's scoreboard team, online or offline.
- **Uniting:** all members' books are united and written to each member. This happens at every login of a member, and when the server sees another team name for an online player. It compares once a second, because there is no event for it. Uniting twice changes nothing, so extra runs are harmless.
- **Switch `sharedResearch`** (true). While it is off nothing is copied and the stored team name is empty. Switching it on again therefore counts as joining, and the books are united.
- **Leaving, renaming or deleting a team:** nothing is lost, each player keeps their copy.
- **Names:** teams list names, not UUIDs, so each book stores the last player name. When a player logs in, that name is cleared from every other book. Looking up a name takes the online player first, then the one book that still holds it. So a rename can never send research to a stranger.
- A member who has never joined this server gets everything at the first login.
- At a login the other members are united first, and then the one who comes. So what they finish together is new for them, whoever logs in first.
- Team lookup: `server.getScoreboard().getPlayersTeam(player.getScoreboardName())`.
- Accepted: whoever joins a team for a moment keeps its research. Only operators can use `/team`.

## D2. Rewards
- Claimed by button in the journal, one by one or all at once.
- `claimed` is stored per player UUID and entry and is never reset by team changes. Each player can claim each entry once, including entries that teammates finished in 1.1.
- **Credited entries** (D3) give no reward to anyone. When books are united and a member gets an entry that is credited in the other book and was not finished in their own, it becomes credited and claimed for them too. The same goes for entries that only the books together finish, if the member who comes brings old facts at the first login. A new player without any brings nothing old.
- Full inventory: the item drops at the feet.
- The rule from `quests/build.py` becomes a test: no forbidden item, at most 100 xp, at most 16 of an item, never something a later entry asks for.

## D3. Old worlds
Once per player, at the first login with 1.1 (`credited` flag), in this order:
1. Read wanted advancements into facts.
2. Read vanilla statistics `ITEM_CRAFTED`, `ITEM_USED` and `ITEM_PICKED_UP` for every goal item, plus inventory and ender chest. This also finds things now in chests or placed as machines. For this one time, mined ores (`BLOCK_MINED`, and ore drops found above) count as `scan:ore`, and killed creatures (`ENTITY_KILLED`) as `scan:entity`.
3. **Proof:** an entry is credited if
   - the player has crafted, used or now holds the result of one of its unlocks (`ITEM_PICKED_UP` does not count here), or
   - has one of its proof advancements (list below).
4. **Ancestors** of a credited entry are credited too, so nobody gets stuck behind a study. Exception: **milestones** are `hollow_engineer`, `other_side`, `wellmaw`, `safe_hands`, `burn`, `unfinished`, `everwell`. A milestone is credited only by its own proof advancement or if facts meet its own goals. An ancestor that lies behind an unproven milestone is not credited either. So an old autocrafting setup never claims that the player has beaten a boss.
5. Run the normal completion pass once.
6. Mark **every** entry that is now finished as credited and claimed. This includes entries that finished only through statistics.
7. Then unite with the team (D1). One chat line: "Your journal already knows N things.", with the number of credited entries.
8. Entries that an operator **granted before the first login** are left out of steps 3 to 6 and added afterwards. They keep their reward, unless the player had really done them. What old facts finish on top of a grant is credited.

**Loot is never a proof.** An advancement may be a proof only if at least one item that it requires is in no loot table of a chest or creature, or if it is about a kill, a dimension or an action. One chest in a Tarnish ruin can hold blueprints and stainless steel.

Proof advancements:
- **Same name as the entry:** bronze, kiln, press, alloys, battery, lens, aetherium, core, tap, infuser, altar, slurry, jar, upgrade, hollow_engineer, voidsteel_armour, staff, catalyst, acid, titanium, refinery, plastic, ore_plant, giant_tank, giant_battery, delegation, other_side, wellmaw, safe_hands, ascendium, unfinished, six_motes, gauge.
- **Different name:** frame=machine_frame, burner=burner or crusher, conduits=conduit, steel=forge, reactions=reactor_chem, leaching=byproduct, archive=total_recall, desk=archive_desk, busy_hands=crafting_archive_desk, pocket=pocket_archive, burn=controlled_burn, flight=off_the_ground, everwell=nothing_left_to_prove, side_effects=mutant, belts=belt.
- **Not used as proof:**
  - loot: `steel`, `voidsteel`, `stainless`, `written_down`, `all_shards`
  - can be had long before the steps in front of them: `sounder`, `oil`, `engine`, `rare_earth`
  - `far_ores`: not reliable enough, the goals ask for all three ores

  Their items still count as plain facts.
- Small over-credit is accepted. For example, whoever made plastic from tar sand also gets the pumpjack.

Machines already built are never checked.

## D4. Data format
`SavedData` "aetherworks_research" in the overworld, same style as `RiftData`:
```
{Version:1, Players:[{Id:UUID, Name:"", Team:"", Credited:1b, Facts:["..."], Done:["..."], Claimed:["..."], Old:["..."]}]}
```
- `Credited` is the flag "old progress was read". `Old` lists the credited entries.
- Strings, not numbers. Unknown strings are kept, so going back and forth between versions loses nothing.
- `Journal.RENAMED` (old id -> new id) is applied on load. A higher `Version` than known is read as far as possible and logged.
- A broken player record is skipped and logged, not fatal.
- `Done` is saved as well as `Facts`, so later changes to goals never take away finished entries.

---

# E. SCREEN, GUIDE, SETTINGS, COMMANDS

## E1. No new item
The journal is part of the Aether Guide everyone already has. It opens with **J** (rebindable), by sneak-using the guide, or by the bookmark in the guide.

## E2. Screen
Same book look and size as the guide (at most 304x232, plain `Screen`, does not pause).
- **Top:** one row of 14 chapter icons, with a dot when a reward waits.
- **Left, about 105 px:** entries of the chapter in order, scrollable. Marks: tick (done), star (open), padlock (parents missing), gift (reward waiting). Side entries are indented and paler.
- **Right:** the page of the entry: title, how-to text, goals with ticks and "2 of 3", reward with button, "Unlocks" with item icons, the bonus, and after completion the **notes** (lore and useful facts). Unlocked recipes are drawn as in the guide. "More in the guide" opens the matching chapter. A goal "n of a list" shows a counter and small icons of what was found.
- **Bottom:** "Next step", which jumps to the first open main entry, and "Claim all".
- Below 260 px width the list and page are shown one at a time.
- A toast when an entry is finished (client switch `journalToasts`), then "Unlocked" with the unlocked items. A ritual that makes nothing is shown by the Ritual Altar. Without locks there is no second part. A list, not a drawn tree: simpler and readable at every size.

## E3. Reuse of the guide
- Move `Block`, `Painter`, the `add...` methods and the slot, fluid, arrow and crafting helpers out of `GuideScreen` into `client/book/BookPages`. Both screens use it. `PageFlow` and `GuideBook.Element` stay.
- Add `GuideScreen.openAt(chapterId)`.
- Guide texts: start chapter points to the journal; Nodes chapter gets the effects section; a short "Research" part explains studying, locks and teams. No new chapter tab.

## E4. Text
Keys: `journal.aetherworks.<id>.title`, `.text` (what to do, always visible), `.notes` (after completion), `journal.aetherworks.chapter.<id>`, `perk.aetherworks.<id>`, `node_effect.aetherworks.<essence>.<help|weak|harm>`. Numbers come as arguments from code.

The quest texts are a good source but must be edited: no "this quest", no tick boxes, no `**`. The "Corrections" and "Content" columns in `quests/PLAN.md` list the mistakes that players make at each step; every one on the main path must be in a text. Every text of a multiblock gives the number of each block.

## E5. Settings (all)
Server: `nodeEffects`, `harmfulNodeEffects`, `researchLocks`, `sharedResearch`, Knob `NODE_HARM`. Client: `nodeEffectIcons`, `journalToasts`. Texts in `MachineData.configLang`.

## E6. Commands (operators)
`/aetherworks research list <player>`, `grant <players> <entry|all>` (grants the parents too), `reset <players>` (empties the book, keeps the `Credited` flag). A reset includes everyone in the player's current team, online or not, because members always know the same and would give it back with all rewards. To be reset alone, a player must leave the team first. No "revoke", because an entry would complete again from its facts.

## E7. What the journal does not replace
- **Modular Arms (11 quests) and Farwritten (10 quests).** Aetherworks must not need another mod, and those mods have books of their own: the Manual and the Scribe's Companion. In 1.1 those books take over. Say so in the release notes, and **ask the user** before the FTB mods are removed. If they want more, the clean way is optional side chapters that appear only when the mod is loaded, with no locks and nothing on the main path.
- Optional Aetherworks quests without an entry (ward upgrade, panacea, redstone conduits, sorter, chronal upgrade, fluid crystals and similar) stay covered by the guide.

---

# F. BUILDING IT

## F1. Shared interfaces, written first (package 0)
```java
package com.aetherworks.node.aura;
public enum AuraLevel { NONE, HELP, WEAK, HARM; public static AuraLevel of(NodeType type); }
/** Two bits for each essence. */
public record AuraState(int packed) {
    public static final AuraState EMPTY = new AuraState(0);
    public AuraLevel level(Essence essence);
    public AuraState with(Essence essence, AuraLevel level);
}
/** Server thread only. */
public final class NodeAuras {
    public static double range(NodeContents contents);
    @Nullable public static NodeBlockEntity source(ServerLevel level, BlockPos pos, Essence essence);
    public static AuraState around(ServerLevel level, BlockPos pos);
    public static AuraState of(ServerPlayer player);                 // what was last applied
    public static void apply(ServerLevel level, ServerPlayer player, long second);
    public static void refresh(ServerPlayer player);                 // new body, login or dimension
    public static int growCrops(ServerLevel level, NodeBlockEntity node, RandomSource random, int picks);
    public static int picks(ServerLevel level, NodeBlockEntity node);
}
/** Client value, filled by AuraPayload. No client classes. */
public final class ClientAuras { public static AuraState state = AuraState.EMPTY; }

package com.aetherworks.research;
public sealed interface Goal {
    record Fact(String fact, ItemStack icon, Component text) implements Goal {}
    /** At least that many of them. "a or b" is 1 of 2. */
    record Some(int needed, List<Fact> facts, Component text) implements Goal {}
    boolean met(Set<String> facts);
}
public record Reward(ItemStack item, int experience) {}
public record Entry(String id, Chapter chapter, boolean side, boolean milestone, ItemStack icon, List<String> parents,
                    List<Goal> goals, Reward reward, List<ResourceLocation> unlocks, @Nullable Perk perk, List<String> proofs) {}
public final class Journal {
    public static List<Entry> entries();
    @Nullable public static Entry get(String id);
    @Nullable public static Entry lockOf(ResourceLocation recipe);
    public static boolean wants(String fact);
    public static Set<String> withParents(String id);
    public static final Map<String, String> RENAMED;
}
/** Immutable view, the same on server and client. */
public record Book(Set<String> facts, Set<String> done, Set<String> claimed) { public static final Book EMPTY; }
/** Server thread only. */
public final class Research {
    public static Book book(ServerPlayer player);
    public static void note(ServerPlayer player, Collection<String> facts);
    public static void noteNear(ServerLevel level, BlockPos pos, double range, String fact);
    public static void grant(MinecraftServer server, UUID player, String entry);
    public static boolean claim(ServerPlayer player, String entry);
    public static boolean hasPerk(ServerPlayer player, Perk perk);
}
public final class ResearchLocks {
    /** The entry still missing, or null if the player may make it. */
    @Nullable public static Entry missing(ServerPlayer player, ResourceLocation recipe);
    public static boolean anyoneKnows(MinecraftServer server, ResourceLocation recipe);
    public static void refuse(ServerPlayer player, RecipeHolder<?> recipe, Entry missing);
}
/** Client value. No client classes; cleared on LoggingOut. */
public final class ClientResearch {
    public static Book book = Book.EMPTY;
    public static boolean hasPerk(Perk perk);
}
```
Payloads (registrar "1", pattern of `CorruptionPayload`):
- To client: `AuraPayload(int)`, `ResearchPayload(Book)` (whole book, at most once a second when changed, and at login), `LockNoticePayload(int containerId, String entry)`, where an empty entry clears.
- To server: `StudyPayload(Target)`, `ClaimPayload(String)`, where empty means all.

## F2. Work packages (each touches its own files)

| Package | New | Changed |
|---|---|---|
| **0 Base** (first, alone) | interfaces above as stubs, `research/ResearchContent`, `node/aura/AuraContent`, payload records, `aetherworks.mixins.json`, `ids_1_0.txt` from the released 1.0.1 jar | `Aetherworks`, `AetherConfig`, `Knob`, `MachineData` (config texts), `neoforge.mods.toml` (mixins block, in `src/main/templates`), `DataGen.FEATURES`, version 1.1.0 |
| **1 Node effects** | `node/aura/NodeAuras`, `AuraEffects` (events), `BossIndex`, `datagen/AuraData` | `NodeIndex` (`forEach`), `NodeBlockEntity.tickSecond` (one call) |
| **2 Node effects, client** | `client/AuraOverlay` | `LensOverlay`, `NodeClient` (layer, ring) |
| **3 Research core** | `Journal`, `Research`, `ResearchData`, `ResearchTicker` (item events, safety net, teams, login), `Crediting`, `Perks`, `ResearchCommand` | `NodeJarItem`, `AetherLensItem` (range only), `CorruptionEffects.hurt`, `RitualEffects` (two events) |
| **4 Studying** | `research/Study` (server), `client/StudyClient` (keys, ring, prompt) | none |
| **5 Locks** | `ResearchLocks` (with the notice state), `mixin/ResultContainerMixin`, `mixin/CrafterBlockMixin`, `client/LockClient` (slot mark, tooltip) | `AltarBlock`, `AltarBlockEntity` (lock and `ritual:` fact), `CraftingDeskMenu`, `client/jei/RitualCategory` |
| **6 Screen** | `client/book/BookPages`, `client/JournalScreen`, `client/JournalToast` | `GuideScreen`, `GuideItem`, `GuideClient` |
| **7 Texts** | `datagen/JournalData` with `JournalTextsA`, `B`, `C` (can be split among three writers) | `GuideBook`, `GuideData` |
| **8 Finish** | none | README (quest section out, journal in), changelog, deletion of `quests/` **only after all tests pass and E7 is answered** (it stays in the git history), new jar into `Farwritten/libs` for the joint test |

Order: 0, then 1 to 7 side by side (5 needs only the signatures of 3), then 8. The FTB mods in the game instance are a separate last step outside this repository.

Mixin note: these are the mod's first mixins. Put them in the common `mixins` list, `defaultRequire` 1, and test on a dedicated server. `ResultContainerMixin` implements `RecipeCraftingHolder` and calls `RecipeCraftingHolder.super.setRecipeUsed(level, player, recipe)` when allowed. If that does not apply cleanly, the fallback is a hook on the same call inside `CraftingMenu.slotChangedCraftingGrid` plus a direct check in `CraftingDeskMenu.refresh`.

## F3. Tests

**AuraTests** (own batch per test, clear nodes at the end, real players through `WellmawTests.player`)
1. Level for each of the six types; FADING is weak. Range for 400, 800, 1600, 3200, 12800 and Bright.
2. Nearest node of the same essence decides, both ways; two equal nodes do not add up.
3. Each cell of the table, by calling `apply` directly; everything is gone after leaving, logout and switching off.
4. Harm waits 3 seconds, never lowers health over 200 calls, and skips creative players and spectators.
5. A player's own long Fire Resistance potion keeps its time and icon.
6. Crops: about +50% growth with fixed random numbers; none with `randomTickSpeed` 0; corruption still slows; a Tainted Terra node changes nothing.
7. Lumen stops a natural monster under open sky, not under a roof and not from a spawner.
8. No effect within 48 blocks of a boss. Aether in the node is unchanged after 100 checks.
9. **Umbra harm with a real monster:** at 1.25 times its follow range it takes the player as target and still has it 40 ticks later. Without the effect it does not. The modifier is gone once it has no target.
10. **Tide harm:** air falls twice as fast, but the drowning damage rate at zero air is the vanilla one.
11. **New body:** after `PlayerList.respawn(player, true, ...)` node effects and lasting bonuses are there again.

**ResearchTests** (own player helper with a **unique name** for each player; the existing helpers use one fixed name for all)

12. **No deadlock:** extend `Progress` so that a locked recipe counts only when its entry is reachable. All 118 entries must be reached. Repeat for main entries with corruption, mutated mobs, ravenous nodes and reactor meltdown off.
13. Both calming rituals can be done with only the entries up to `altar` finished.
14. Every id exists: recipes, items, blocks, entities, ore tags, proof advancements, parents. No loops. Main never depends on side.
15. No unlocked recipe makes a locked item. Between 25 and 40 locks.
16. **Nothing essential is left out:** every block that a needed multiblock must have (from its pattern) and every die on the main path is a goal of the entry that first needs it, or of an ancestor.
17. **No loot as proof:** no unlock result is in a loot table, and each proof advancement follows the rule in D3.
18. Rewards follow the rule in D2. Every text exists and has the right number of arguments.
19. Facts before their entry count later. Finished entries stay finished. "n of" goals count each thing once.
20. **Craft and place a machine within 5 ticks:** the entry completes. A result that goes straight into the next recipe counts too.
21. Team: join, leave, change, rename, delete, offline member, sharing off and on again (books unite), two books with the same last name. A reward is given once per player, also after team changes. An offline member and a brand-new third player who logs in first: all three get the reward. A reset empties the whole team and lasts after a new login.
22. Save and load, unknown strings kept, broken record skipped, renamed id applied.
23. Old world: advancement only, statistics only, item in the ender chest; parents credited; **no reward to claim, also for entries finished only by statistics and for a teammate with less progress**; runs once. Old facts that finish an entry only together with a teammate give no reward. A grant before the first login keeps its reward. A looted blueprint credits nothing. The `delegation` advancement does not credit the Hollow Engineer, `other_side` or anything behind them.

**StudyTests**

24. Node, creature, block, item in the other hand, node in a jar, ore drop in the hand. Refused: too far, behind a wall, no lens, dead, too soon. The present lens use is unchanged.

**LockTests**

25. Crafting table, 2x2 grid and Crafting Archive Desk refuse and allow, also `ascendant_staff`; ingredients stay. After an unlock with the window open the result appears.
26. **Notice:** it is still there after a recipe book placement and after `fillGrid`; it is cleared when the grid no longer matches, after the unlock and when the window closes.
27. Crafter: refuses, then works after anyone's unlock (guards against the recipe cache).
28. Blueprint writing refused; an old blueprint is still assembled; stock keeping without an owner still works.
29. Ritual refused with nothing used up; a running ritual is not interrupted; `start()` without a player works. `ritual:ascend` is noted even when the reactor is missing.
30. Locks off, creative player, both `rift_anchor` recipes.

**ReactorTests, EverwellTests**

31. A player who comes near a reactor that already runs steadily gets the Controlled Burn within a second or so.
32. A witness of the Everwell ritual, or whoever holds an Everwell, finishes `great_node` without having studied one.

**Existing tests to watch:** `GuideTests` (keep the advancement path unchanged), `MachineTests` id lists, `NodeTests`, `EssenceTests`, `TarnishTests` (real players near a Tainted Ember node; harmless, because Ember harm needs fire). Tests in which a survival player crafts a locked recipe (`DeskTests`, `CraftTests`) must grant the research first. Run `none`, `core` and `all`, then start a dedicated server once, and look at the guide and journal by eye at small and large window sizes, since no test draws screens.

**Biggest risks:** the first mixins; the `GuideScreen` split, which has no drawing test; writing about 350 journal texts (118 entries with title, text and notes); the keys H and J clashing with other mods in the instance (rebindable; neither is used in the instance's `options.txt`).

---

# G. CRITICISMS

All 18 were checked. Every one is right in its core. The altar lock and the reward flood were each reported twice.

**Rejected in part:**
- **"Hang `well_offering` on `murksteel`"**: the offering now opens at `last_well`, when the compass is made and two creatures were studied. That also avoids the second journey and gives creatures a place on the main path.
- **"Unlock `node_catalyst` at `other_side`"**: it opens together with the Rift Anchor at `rift_theory`. The anchor is then available as soon as the catalyst is, and an old catalyst cannot credit a visit to the Tarnish.
- **"No unlocking study of something the player must own anyway"**: kept for the remains of the three bosses (Hollow Core, Wellbone, Unfinished Plate). They stand for studying the creature, which also counts while it is alive.
- **"A scan for every key lock"**: 12 of 36 locks have no study in their own entry, for example `logic` and `reactor_plan`. They come after long stretches that have several, and an artificial scan there would only be a formality.
- **"Record facts from block placement and item pickup too"**: not needed. A placed or picked up item was in an inventory slot, and the slot listener sees that within one tick.
- **"Quest book amounts as goals"**: goals stay at one piece, because facts are plain strings. The amounts are in the texts, and the two hardest preparations are checked by the real layout on the altar (`ritual:`).
- **"Add chapters for Modular Arms and Farwritten"**: not in 1.1 without the user's word. See E7.
