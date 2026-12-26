package com.aetherworks.datagen;

import java.util.function.BiConsumer;

import static com.aetherworks.datagen.JournalData.entry;

/**
 * Texts of the journal, second half: the chapters from the Tarnish to the field notes. {@link JournalData} adds them.
 * What fills each %s is in JournalNumbersC, in the same order.
 */
final class JournalTextsC {
    static void lang(BiConsumer<String, String> add) {
        tarnish(add);
        chamber(add);
        farOres(add);
        reactor(add);
        unfinished(add);
        ascendant(add);
        everwell(add);
        fieldNotes(add);
    }

    // ---- 7. The Tarnish ----

    private static void tarnish(BiConsumer<String, String> add) {
        entry(add, "rift_theory", "A Thin Place",
                "Corruption comes from somewhere, and near a Tainted node the way there is thin. Find one and study it with your lens. Swamps, dark forests, the deep dark and the Nether have the most of them. "
                        + "Remember where it is or catch it in a Node Jar, because the rift will need it.",
                "Keep your first Hollow Core for the Rift Anchor. The Node Catalyst takes one too, so summon the Hollow Engineer again before you make that. It drops one core each time.");
        entry(add, "other_side", "Other Side",
                "Craft a Rift Anchor from a Hollow Core, an eye of ender and 4 voidsteel ingots. Put it on a Ritual Altar within %s blocks of a Tainted node. On the pedestals go 4 umbra shards, 2 voidsteel ingots, an ender pearl and crying obsidian, "
                        + "and the nodes nearby pay 500 aether. Leave 3 by 3 blocks of flat, free ground beside the pedestals. Pack food, armour and a pickaxe of diamond or voidsteel, start the ritual with the Aether Wrench, and stand in the rift until it takes you.",
                "The rift takes you back as well. It goes dormant when no Tainted node is left within %s blocks, so do not calm or move that node. Never sleep there, because beds explode. Later anchors need no Hollow Core: murkite plates and an Aether Core take its place.");
        entry(add, "murkite", "No Furnace Will Do",
                "Murkite lies almost everywhere in the Tarnish. Study the ore, or a piece of raw murkite in your other hand. No furnace can melt it, and crushing alone is not enough. "
                        + "Send the crushed ore through the Slurry Mixer, the Slurry Washer and the Crystalliser, and melt the dust in the Alloy Kiln.",
                "Take plenty home: murksteel, the Rift Compass and the Well Offering all need it. Keep the sludge from your washers too, because the next gas is made from it. With 2 murkite and an Umbra Mote, the Aether Forge also makes 4 voidsteel at once.");
        entry(add, "treasures", "Three Dark Treasures",
                "Three more ores are found only here. Dusksilver lies below height 100. Vexalite lies between 20 and 160, and grows in clusters in the Weeping Spires. Hollowite is rare and lies below height 40. "
                        + "Study all three, as ore or as what they drop. All of them need a pickaxe of diamond or better.",
                "Dusksilver melts in any furnace. Vexalite can also be grown at home, from amethyst in miasma. Every chest in the ruins holds a Homeward Bell: ring it for %s seconds, and it takes you back to your rift from anywhere in the Tarnish.");
        entry(add, "motes", "Eight Embers",
                "A mote is eight shards of one essence pressed into one. The Infuser makes it from 8 ember shards, an Aether Salt Dust and Liquid Aether. It also makes the salt, from Rock Salt Dust, which lies under oceans, deserts and badlands. "
                        + "Ember is strongest in the Nether, in badlands and in hot lands, so put a Node Tap on a node there.",
                "The other five motes are made in the same way, and all six will be needed. If you leave a tap running on one node of each essence, the shards gather while you do other things.");
        entry(add, "miasma", "Foul Air",
                "The Chemical Reactor makes miasma from soul sand, a little water and 1,000 mB of Aether Sludge, the waste of your Slurry Washers. One run gives 250 mB, so a full canister takes four. "
                        + "If you have turned all your sludge back into water, take the pipe off the Purifier for a while.",
                "Miasma corrupts the land when it gets out, so empty the tanks before you break a machine or a pipe that holds it.");
        entry(add, "murksteel", "Metal of the Mire",
                "The Aether Forge makes 2 murksteel from 2 murkite, 2 steel, an Ember Mote and 500 mB of miasma. The gas goes in through a Forge Port or the controller, just like Liquid Aether. Keep a full battery beside the forge, because this takes a lot of aether.",
                "A murksteel pickaxe digs everything, and the boots keep the sludge of the Drowned Works from hurting you. Any two pieces of voidsteel or murksteel armour hold off the rust storms.");
        entry(add, "last_well", "Which Way Down",
                "Craft a Rift Compass from a compass, 2 murkite ingots and a vexalite crystal. Use it in the Tarnish, and it points to the nearest Last Well within %s blocks. Then it needs %s seconds to settle. "
                        + "On the way, study two kinds of the creatures that live there. Look for a small house with a stair that leads down.",
                "Something sleeps in the middle of every Last Well, and it wakes only for a gift. You know now what it wants, so you can craft the Well Offering before you set out.");
        entry(add, "wellmaw", "Well Fed",
                "Craft a Well Offering from 2 hollowite crystals, 4 umbra shards and a block of murkite, which takes 9 ingots. Study the seal in the middle of the Last Well, then use the offering on it to wake the Wellmaw. "
                        + "Keep moving, and step out of any ring of light under your feet. When nothing hurts it, break all %s anchors by the walls. When it draws you in to bite, stand behind a pillar.",
                "Everyone who fought gets a share. If you were not there at the end, use the seal to get yours. Keep a wellbone for later. The well can be woken again after a while, and an Aether Staff is a great help against the anchors.");
    }

    // ---- 8. Node Engineering ----

    private static void chamber(BiConsumer<String, String> add) {
        entry(add, "hallowbrass", "Hallowed Brass",
                "Melt 4 starbrass and a Lumen Mote in the Alloy Kiln to get 4 hallowbrass, and press it into plates. Starbrass is 3 brass and 1 aetherium. Lumen is strongest in plains, deserts, snow and flower fields.",
                "The Node Engineering Chamber takes about 75 hallowbrass plates in all, and so about 19 Lumen Motes. Leave a tap on a lumen node from now on.");
        entry(add, "rare_earth", "Rare Earth",
                "Monazite lies under forests and plains, below height 0. Study it, then mine it and put the dust that it drops in the Leaching Vat with hydrochloric acid. The Chemical Reactor makes that acid from Rock Salt Dust, water and sulphuric acid. Sulphuric acid itself does not work here. With Silk Touch you get the block itself, and the Crusher makes 3 dust of it.",
                "Neodymium goes into lenses and strong magnets. The thorium that comes with it looks useless now, but keep every nugget: the Aether Reactor needs it for its walls and for its fuel.");
        entry(add, "optics", "A Clear View",
                "A Focus Lens takes a nodeglass crystal, a vexalite crystal, 2 neodymium nuggets, 2 hallowbrass plates and a gallium nitride crystal. Gallium comes from crushed aluminium ore in the Leaching Vat, and the Chemical Reactor joins it with nitrogen and hydrogen. "
                        + "For nodeglass, put a zephyrite crystal in the lowest slot of an Air Separator to catch argon. The Chemical Reactor makes radiance from argon, Liquid Aether and a Lumen Mote, and nodeglass from radiance, argon, 4 dawnglass and a hollowite crystal. "
                        + "Also study nodes of three different types.",
                "You need three lenses in all: one for the chamber itself and one for each of its two Chamber Focuses. One run of nodeglass gives four crystals, and the windows take five more.");
        entry(add, "chamber", "The Chamber",
                "The Node Engineering Chamber is 5 blocks long, wide and high. It takes %s Chamber Casings, up to %s of which may be Chamber Ports, and %s Chamber Windows. One Chamber Focus goes in the middle of the floor and one in the middle of the roof, and the inside stays empty. "
                        + "The chamber block itself goes in the middle of the front, in layer 2. The focuses take graphite rods, and the Chemical Reactor makes graphite from coal, water and nitrogen. Windows are Aetherglass (8 glass and a tideglass crystal) around nodeglass.",
                "Sneak and use the controller with empty hands or a wrench to see which blocks are missing. That works for every big machine. All the casings together take 30 murksteel plates, 30 tungsten and 15 Machine Frames.");
        entry(add, "safe_hands", "Safe Hands",
                "Merge two nodes without a mishap. Put a filled Node Jar in each of the two slots. Merging takes an aetherium plate for each %s capacity of the second node, Liquid Aether, and stillwater, which the Chemical Reactor makes from water, a Tide Mote and 2 tideglass crystals. Aether and fluids go in through the Chamber Ports. "
                        + "The new node has the larger capacity and %s percent of the smaller. The screen shows the risk before you start, and small, healthy nodes are the safest.",
                "The new node keeps the type of the first one, so put the better node there. A mishap never loses a node. It can leave it degraded or troubled, and the chamber can mend and reshape it. A lumen shard in the essence slot makes mishaps rarer.");
    }

    // ---- 9. Beyond the Dragon ----

    private static void farOres(BiConsumer<String, String> add) {
        entry(add, "far_ores", "Beyond the Dragon",
                "Beat the Ender Dragon and go on to the outer islands of the End. Iridium and nullite lie there between heights 10 and 60, and empyrium only under the highlands. Study all three, as ore or as what they drop. "
                        + "They need a diamond pickaxe or better, and they are only found in land that nobody visited before the mod was there. If the first islands are empty, go further.",
                "Bring a few stacks of end stone home as well. It holds helium, which you will need for the cold.");
        entry(add, "sinter", "Too Hot for a Furnace",
                "No furnace melts iridium or empyrium. Crush them, send the crushed ore through the Slurry Mixer, the Slurry Washer and the Crystalliser, and melt the dust in the Alloy Kiln. Crushed ore does not go straight into the kiln.",
                "Do not wash all your iridium in water. The right acid gets a second metal out of it. Empyrium has an acid of its own as well, called alkahest.");
        entry(add, "osmium", "What Iridium Hides",
                "The Chemical Reactor makes nitric acid from 1,000 mB of water, 1,000 mB of nitrogen and a platinum nugget, which is used up. Platinum comes from crushed nickel ore in the Leaching Vat. "
                        + "Now put crushed iridium ore in the vat with nitric acid. Every 4 of them leave 4 osmium nuggets, and the slurry still becomes iridium dust.",
                "Nine nuggets make an ingot, and an osmium ingot goes into every 4 mirrorsteel. So treat all your iridium like this from now on.");
        entry(add, "dawnsteel", "It Holds the Heat",
                "The Aether Forge makes 6 dawnsteel from 4 stainless steel, a hallowbrass ingot, a zirconium ingot and 500 mB of Liquid Aether. Zirconium comes from crushed titanium ore in the Leaching Vat, with sulphuric acid.",
                "The shell of the reactor alone takes about 120 dawnsteel plates. Let the forge run while you do other things, and keep some zirconium for the Control Rods and the fuel.");
        entry(add, "superalloy", "Hard Enough",
                "Melt 6 nichrome, a niobium ingot and a thorium ingot in the Alloy Kiln to get 8 superalloy. Nichrome is 4 nickel and 1 chromium. Niobium comes from crushed tungsten ore in the Leaching Vat, with sulphuric acid. Thorium is what monazite left you besides the neodymium.",
                "This metal stays hard inside a running reactor. The casings take about 60 plates of it, and the coils and the vent a dozen more.");
        entry(add, "eclipse", "Total Eclipse",
                "Put a nullite crystal, 1,000 mB of miasma and 1,000 mB of phlogiston into the Chemical Reactor to get blackfire. Phlogiston is hydrogen and a pyrelith crystal, from the same machine. One nullite gives only 250 mB, so a canister takes four. "
                        + "Then 250 mB of blackfire turn 2 nullite and 2 dawnglass crystals into 2 eclipsite crystals.",
                "Blackfire corrupts the land badly, so never break a machine that still holds some. You need about 20 eclipsite in all: 13 for the reactor windows, 4 for the Control Rods and 2 for a ritual. Spent fuel from the reactor will make far more blackfire than nullite does.");
        entry(add, "winterbreath", "Winterbreath",
                "The Chemical Reactor gets 200 mB of helium out of 4 end stone and a little water. It makes stillwater from water, a Tide Mote and 2 tideglass crystals. Mix 500 mB of each, and you have 1,000 mB of winterbreath, the coldest of all liquids.",
                "Start a good supply now. Winterbreath goes into the coils, and it cools a reactor far better than water. The end stone comes back as sand.");
        entry(add, "coil", "Without Loss",
                "Give the Infuser 8 niobium-tin wires, 2 polyimide sheets, a mirrorsteel plate and 500 mB of winterbreath to get 2 superconducting coils. Niobium-tin is 3 niobium and 1 tin in the Alloy Kiln. The Chemical Reactor makes polyimide from polyethylene, ethylene and nitric acid. "
                        + "Mirrorsteel is 3 chimesilver and an osmium ingot, and chimesilver is 3 dusksilver, a bismuth ingot and a Gale Mote, both from the kiln. Bismuth comes from crushed lead ore in the Leaching Vat.",
                "The reactor takes four of these coils. Make one more for the Everwell, and two if you want to fly.");
    }

    // ---- 10. The Aether Reactor ----

    private static void reactor(BiConsumer<String, String> add) {
        entry(add, "walls", "Strong Walls",
                "The Aether Reactor is a cube, 7 blocks long, wide and high. The floor, the roof and the four upright edges take %s Reactor Casings, up to %s of which may be Reactor Ports. The rest of the walls take %s Reactor Windows, made of 8 Aetherglass and an eclipsite crystal. "
                        + "Casings may stand in for windows. Make one of each kind now, and the rest bit by bit.",
                "Choose the place well. Two later altars must stand within %s blocks of the reactor, and nobody should live right beside it. Two or three ports are enough to begin: one for coolant, one for aether and one for plasma.");
        entry(add, "reactor_plan", "Control",
                "Control Rods decide how hard a reactor works. Two of them take 2 boron dust, 2 eclipsite crystals, an iridium ingot, 2 dawnsteel rods and 2 zirconium plates. The Chemical Reactor gets boron out of calcite with water and sulphuric acid. "
                        + "A Display Panel shows what goes on inside. It takes 2 duralumin plates, 2 indium nuggets, a gallium nitride crystal, an etched circuit, solder wire and silver wire. Duralumin is 6 aluminium, a copper and a magnesium ingot from the Alloy Kiln.",
                "You need three Control Rods: one for the core and two for the controller. Craft twice, and one is left over.");
        entry(add, "reactor", "In Charge",
                "In the middle of the cube stands a pillar: two Reactor Coils, the Reactor Core, then two more coils, so %s coils in all. The Reactor Vent goes on top, in the middle of the roof. The block called Aether Reactor goes in the middle of the front, in layer 3 from the bottom, facing outwards. "
                        + "Leave the rest of the inside empty. Among other things, the controller takes 2 logic cores and 2 Control Rods, and the core takes a Control Rod and 4 mirrorsteel plates.",
                "If the reactor does not start, sneak and use the controller with empty hands to see what is wrong. Its window does not tell you which blocks are missing. The guide shows every layer.");
        entry(add, "heavy_fuel", "Heavy Fuel",
                "Put a platinum plate into the lowest slot of an Electrolyser and give it plenty of water: 4,000 mB make 100 mB of deuterium. The Aether Forge turns 500 mB of that, 4 aetherium and a thorium ingot into 4 heavy aetherium. "
                        + "A Fuel Cell takes 4 heavy aetherium rods, a zirconium plate and a silicon carbide crystal, which is silicon and graphite from the Alloy Kiln.",
                "The reactor has room for %s cells, but two or three are enough to begin. They stay cool more easily. A used cell leaves spent aetherium, and that makes blackfire.");
        entry(add, "burn", "Controlled Burn",
                "Pipe water and winterbreath in through the ports until both coolant tanks are full. Put in two or three Fuel Cells and leave the automatic shutdown on. Set the rods to %s percent, watch the heat, and raise them slowly. "
                        + "Stay nearby until the reactor has worked at 100 percent for %s seconds without a break.",
                "A few cells stay cool with water alone, but with all of them you normally need winterbreath. If the siren sounds, shut the reactor down at once. The rods need a few seconds, so do not wait until the end.");
        entry(add, "ascendium", "Ascendant",
                "With its rods at %s percent or more, the reactor also makes Aether Plasma. A bucket does not work on the reactor itself. Set a Fluid Pipe at a Reactor Port to extract, lead it into a Portable Tank and fill a bucket there. Hold the canister in your other hand and study it. "
                        + "Then give the Aether Forge 2 voidsteel, an empyrium ingot, an iridium ingot and 1,000 mB of plasma to get 4 ascendium.",
                "It took a small star to make this metal. Everything that is still ahead needs it, so keep the reactor and the forge busy. A full plasma tank does no harm.");
        entry(add, "ring", "Come to Me",
                "Craft the Aether Ring from an Aether Core, 2 ascendium ingots and 2 strong magnets. The Alloy Kiln makes the magnets from neodymium, 3 iron and cobalt, which the Leaching Vat finds in crushed nickel ore. The ring pulls items to you from up to %s blocks away while it is in your hotbar or off hand.",
                "It needs no aether. Use it to switch it on and off, or sneak to pause it for a moment.");
        entry(add, "quench", "Just in Case",
                "Craft a Quench Charge from 2 boron dust, a bucket of winterbreath and TNT, and keep it in a chest near the reactor. Use it on any block of a reactor that has %s heat or more, and it takes away %s heat at once.",
                "All Fuel Cells become spent, so it is only for emergencies. It still works with a hole in the wall, when a shutdown can no longer stop the countdown.");
    }

    // ---- 11. The Unfinished ----

    private static void unfinished(BiConsumer<String, String> add) {
        entry(add, "quintessence", "The Fifth Element",
                "Put a nullite crystal on a Ritual Altar and one mote of each of the six essences on pedestals around it. The nodes nearby pay 700 aether, and the ritual binds the six into a Quintessence Mote. "
                        + "Each mote takes 8 shards and an Aether Salt Dust in the Infuser.",
                "You will need a second one for the Everwell, so go on collecting shards of all six kinds.");
        entry(add, "crucible_plan", "A Door in the Fire",
                "Somewhere outside the world waits what the Hollow Engineer was told to build. To find the way, study what it and the Wellmaw left behind. Hold a Hollow Core in your other hand and study it, then do the same with a wellbone. The living creatures count too, if you dare. "
                        + "The Crucible Key needs a Hollow Core of its own, so summon the Hollow Engineer again if you have used yours.",
                "The Engineer was ordered to build a god, and the work was never completed. The key takes a Quintessence Mote, a Hollow Core, a wellbone, a canister of blackfire and 2 mirrorsteel plates. It opens the way to one fight.");
        entry(add, "crucible_offerings", "Eight Offerings",
                "Craft the Crucible Key. Build a Ritual Altar with eight pedestals within %s blocks of your reactor and put the key on it. On the pedestals go 4 ascendium plates, 2 eclipsite crystals and 2 murksteel plates. "
                        + "The reactor must have run at 100 percent for the last %s seconds and must hold %s aether, which the ritual takes. The nodes near the altar pay 700 more. Use the Aether Wrench on the altar once everything is laid out.",
                "Before you go, pack good armour, food, a weapon that shoots and a shard of every essence. Do not rely on a shield: it stops one blow and then fails for a while.");
        entry(add, "crucible", "Into the Crucible",
                "Start the ritual with the Aether Wrench. Everyone within %s blocks of the altar is asked and has %s seconds to say yes. Stay close until the way opens. It does not work on Peaceful, and the key comes back to the altar if nobody goes.",
                "Nothing can be built or broken here. The gate at the edge leads home, but whoever gives up gets no share. What happens to your things if you die depends on a setting, and the guide tells you the rule of your world.");
        entry(add, "unfinished", "Finished",
                "At first it is shut. Beat both godhands until they hang limp, then strike while its plates are open. Below %s percent health its rings show the colour of an essence. Hold a shard of the opposite one: ember and tide, terra and gale, lumen and umbra. The same one heals it. "
                        + "When it overheats, hold each of the four valves at the edge until it opens. When the floor breaks at the end, keep to the middle or the edge.",
                "Now the work is finished after all, though not as it was planned. Every share holds 6 unfinished plates and a godspark. That is just enough plates for the armour, the multitool and the staff. Keep the godspark for the Everwell. With a new key you can fight it again.");
    }

    // ---- 12. Ascendant gear ----

    private static void ascendant(BiConsumer<String, String> add) {
        entry(add, "horalite", "Stopped Clocks",
                "Mix 500 mB of Aether Plasma with 500 mB of helium in the Chemical Reactor to get 250 mB of coronium, so a full canister takes four rounds. Then give the Infuser a clock, 4 amethyst shards, a Lumen Mote and 250 mB of coronium to get 2 horalite crystals.",
                "The clock in the crystal has stopped, and it will never be late again. You need more of both later: the Everwell alone takes two canisters of coronium.");
        entry(add, "ascendant_core", "The Core of It",
                "The Aether Forge makes stillgold from 2 leygold, an empyrium ingot, a nullite crystal and 250 mB of winterbreath. Press it into wire. The Ascendant Core takes 2 of these wires, an Aether Core, a horalite crystal, a heavy aetherium ingot, 2 ascendium plates and 2 tungsten carbide plates. "
                        + "Tungsten carbide is 2 tungsten and a graphite dust from the Alloy Kiln.",
                "The Everwell takes two Ascendant Cores, and every piece of ascendant gear takes one of its own.");
        entry(add, "ascendant_plan", "The Last Pattern",
                "The plates of the Unfinished were never put to use. Hold an Unfinished Plate in your other hand and study it, or study the Unfinished itself while you fight it.",
                "The plates were made for a god, but they fit you as well. A share holds six of them, one for each piece: four for the armour, one for the multitool and one for the staff.");
        entry(add, "four_pieces", "Four Pieces",
                "Each piece of armour takes an Ascendant Core, 4 ascendium plates and an Unfinished Plate. The crown also needs a horalite crystal, the greaves 2 starweave, the boots 2 soarstone, and the chestplate 2 starweave and a Flight Core. "
                        + "The Infuser makes aetherweave from polyethylene and a Terra Mote, starweave from aetherweave, polyimide and empyrium, and soarstone from 4 zephyrite, a nullite crystal, a Gale Mote and radiance. In all you need 6 starweave and 4 soarstone.",
                "The armour never breaks, but its powers run on aether. Charge every piece in an Aether Battery. An empty piece still protects you.");
        entry(add, "flight", "Off the Ground",
                "Put on all four pieces while they are charged, press jump twice, and fly as in creative mode. The Flight Core in the chestplate is made of superconducting coils, superalloy plates, osmium, soarstone and starweave.",
                "Corruption cannot hurt you either while all four hold aether. If a piece runs empty in the air, you float down slowly and land unhurt. The key for Ascendant Powers switches single powers on and off.");
        entry(add, "one_for_all", "One for All",
                "Craft the Ascendant Multitool from an Ascendant Core, 3 ascendium ingots, 2 ascendium rods and an Unfinished Plate. Or craft the Ascendant Staff from your Aether Staff, an Ascendant Core, a horalite crystal, 2 ascendium rods and an Unfinished Plate. One of them is enough here.",
                "The multitool digs 3 by 3 blocks and leaves machines and chests alone. Sneak to take single blocks. The staff keeps the aether of the old one, shoots bolts or a beam, and jumps ahead when you sneak and use it.");
    }

    // ---- 13. The Everwell ----

    private static void everwell(BiConsumer<String, String> add) {
        entry(add, "axiomite", "Self-Evident",
                "The Aether Forge makes an axiomite crystal from a Quintessence Mote, a godspark, 4 nullite crystals and 1,000 mB of coronium. The godspark lies in the chest that the Unfinished leaves you.",
                "Do not spend this crystal on your gear, even though you could. It is the heart of the Everwell, and there is only one godspark in every share.");
        entry(add, "great_node", "A Very Great Node",
                "The Everwell needs a Bright node with a capacity of at least %s, and only the Node Engineering Chamber can make one. Keep adding nodes to your largest one: each time it gains %s percent of the smaller. Grow adds %s more for a vexalite crystal and a Terra Mote. "
                        + "At the end, Reshape makes it Bright for 2 Lumen Motes and %s mB of radiance, which you pipe into the chamber. Leave it in its Node Jar, hold the jar in your other hand and study it.",
                "Do not let this node out. Each time you catch it again it loses a little of its capacity, and then it may be too small. A few hundred to spare do no harm.");
        entry(add, "everwell_offerings", "All Set",
                "Put the axiomite crystal on an altar with eight pedestals, within %s blocks of your reactor. On the pedestals go the jar with your great node, 2 Ascendant Cores, 2 canisters of coronium, a superconducting coil, a stillgold wire and a horalite crystal. "
                        + "The reactor must have run at 100 percent for the last %s seconds, and the nodes around the altar must hold 700 aether. Then use the Aether Wrench on the altar.",
                "The ritual uses up the node and its jar, but the empty canisters stay on their pedestals. Only the start needs the reactor.");
        entry(add, "everwell", "Nothing Left to Prove",
                "Start the ritual with the Aether Wrench and touch nothing until it ends. Then take your Everwell from the altar and place it where you like. Each of its six sides gives aether to what stands beside it, for ever, without fuel and without corruption. It makes Liquid Aether too.",
                "It began with a burner and a handful of coal. Now every machine you own can run at once, and nothing has to be fed. Sneak and use the wrench on the Everwell if you want to move it. What you build with it is up to you. Well done, and thank you for playing.");
        entry(add, "everfull", "Always Full",
                "Make another axiomite crystal, for which you need another godspark and another Quintessence Mote. Put it on a crafting grid with a piece of ascendant armour, the Ascendant Staff or the Ascendant Multitool, and carry the result with you.",
                "This piece never needs charging again. It keeps its name and its enchantments, but no aether can be drawn out of it.");
    }

    // ---- 14. Field notes ----

    private static void fieldNotes(BiConsumer<String, String> add) {
        entry(add, "six_lights", "Six Lights",
                "Every node holds a mix of six essences, and its strongest one counts. Study a node of each. Ember is strongest in the Nether and in hot lands, tide in and near water, terra in forests, gale in mountains, lumen in plains, deserts and snow, and umbra in dark forests and deep underground.",
                "A Node Tap only finds shards of the strongest essence, so it is worth writing down where each of these nodes is. A calm node also helps whoever lives near it, and each essence does so in its own way.");
        entry(add, "calm_nodes", "Calm Waters",
                "Study a Stable, a Bright and a Fading node. Stable ones are the most common. Bright ones are often found in flower fields and lush caves, and in the End.",
                "A Bright node refills twice as fast as a Stable one. A Fading node hardly refills at all, but it is only tired: Node Stabilising makes it Stable again.");
        entry(add, "troubled_nodes", "Bad Company",
                "Volatile, Tainted and Ravenous nodes are dangerous, and they hinder whoever stays near them. Study two of the three kinds. The Nether has the most of them. Your lens works from a distance, so there is no need to go close.",
                "A Volatile node discharges now and then, a Tainted one corrupts its land, and a Ravenous one pulls you in and bites. Ravenous nodes never lie near the spawn of the world, and a setting can keep them away altogether. A calm node of the same essence closer to your home cancels the bad effect.");
        entry(add, "calmed", "Calm Down",
                "The ritual Node Stabilising makes the nearest troubled node within %s blocks of the altar Stable. Put an Aether Core on the altar. On the pedestals go a lumen shard, a terra shard, 2 electrum ingots and 2 silver ingots. "
                        + "The nodes nearby must have 300 aether to spare, so a second node close by helps. Start it with the Aether Wrench and touch nothing until it ends.",
                "The node will not turn back by itself. It can still get worse again if a tap with a redstone signal takes its last aether.");
        entry(add, "crystals", "Growing Crystals",
                "You need not travel for every crystal. The Infuser turns 4 amethyst shards, an essence shard and a little Liquid Aether into 2 crystals. An ember shard gives pyrelith, a tide shard gives tideglass and a gale shard gives zephyrite. Any one of them is enough here.",
                "In the wild, pyrelith lies in the Nether, tideglass under oceans, rivers and swamps, and zephyrite high in the mountains.");
        entry(add, "six_motes", "Six in Hand",
                "Make a mote of each of the six essences. Each takes 8 shards of its essence, an Aether Salt Dust and 250 mB of Liquid Aether in the Infuser.",
                "Ember goes into murksteel, tide into stillwater, terra into aetherweave, gale into chimesilver, lumen into hallowbrass and umbra into mnemosite. One ritual binds all six together.");
        entry(add, "gauge", "Something in the Air",
                "Spilt sludge, some machines, drained nodes and failed rituals corrupt the land. Craft a Corruption Gauge and use it to see how bad it is, from 0 to %s. Then craft Cleansing Salt from silver dust, 2 bone meal and an amethyst shard. Used on the ground, each takes %s corruption from that chunk. "
                        + "If corruption is switched off in your world, the gauge tells you so.",
                "From %s on you see a purple haze, from %s crops grow slowly, from %s creatures change, and from %s the air itself hurts you. A Purifier turns sludge back into water and cleans the land around it. With Aether Salt Dust in place of the amethyst you get twice as much Cleansing Salt.");
        entry(add, "side_effects", "Side Effects",
                "Where corruption reaches %s, Aether Thralls and Shardlings take the place of ordinary monsters. Study one of each. If a setting keeps them out of your world, look for them in the Tarnish, where they always live.",
                "Both can drop essence shards and aetherium nuggets, so a dark corner has its uses. The Hollow Engineer also calls thralls to its side.");
        entry(add, "cleansed", "Spring Cleaning",
                "The ritual Land Cleansing clears a square of 5 by 5 chunks around the altar. Put a block of amethyst on the altar. On the pedestals go a tide shard, a gale shard, 2 silver dust and 2 bone meal, and the nodes nearby pay 350 aether. "
                        + "It only works where there is something to clean. If corruption is switched off in your world, this entry cannot be finished, and nothing else needs it.",
                "Cleaning once is easy, but it is better to find the leak. Look at your washers, your forge and any machine that you broke with something still in its tanks.");
        entry(add, "tarnish_life", "Life Without Light",
                "Study all five creatures of the Tarnish. Rustlings and Slagwalkers live in the Rust Flats and the Drowned Works, Weepers float over the Weeping Spires, and Hushlings and Lampbacks live in the Quiet Wood. Your lens works from a few steps away, so there is no need to go close.",
                "Hushlings look like stumps and hear you run. A Slagwalker is open at the back, and only there. Lampbacks are gentle: they follow hushwood leaves, and each cleans its land a little.");
        entry(add, "old_works", "Who Built This?",
                "Somebody was here before you. Study a Rust Plate and a Dead Conduit in the Rust Flats, and a Hushwood Log in the Quiet Wood. Study the conduit before you break it, because it falls apart into iron nuggets.",
                "The conduits look much like yours, but they carry nothing any more. Whoever laid them had burners, foundries and wells, and did not stop in time.");
        entry(add, "pipes", "Moving Things",
                "Craft Item Pipes from 2 bronze plates, a tin plate and glass, and Fluid Pipes with a copper plate in place of the tin. Chests and machines do not push anything out, so use the Aether Wrench on the side of the pipe that touches them and set it to extract. "
                        + "Craft a Pipe Filter from paper, string and iron nuggets, and only what you choose passes that side.",
                "Pipes and conduits of different kinds can share one block. Hold a filter, take a sample in your other hand and use it on a side of the pipe. Sides with a higher priority are filled first.");
        entry(add, "belts", "Moving Along",
                "Conveyor Belts need no aether. Craft them from leather, iron, redstone and a bronze gear, for which the Press needs a Gear Die: 4 iron ingots and a bronze ingot. Belts run the way you look when you place them. "
                        + "A Belt Loader takes items out of the chest behind it and puts them on the belt in front.",
                "Use a belt on the last one to add the next, and let it meet a belt one block higher to make a slope. At its end, a belt fills a chest or a machine by itself.");
    }

    private JournalTextsC() {}
}
