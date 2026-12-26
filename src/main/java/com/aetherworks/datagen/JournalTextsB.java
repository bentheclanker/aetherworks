package com.aetherworks.datagen;

import java.util.function.BiConsumer;

import static com.aetherworks.datagen.JournalData.entry;

/** Entries of the journal about oil, large structures and the archive. */
final class JournalTextsB {
    static void lang(BiConsumer<String, String> add) {
        oil(add);
        archive(add);
    }

    private static void oil(BiConsumer<String, String> add) {
        entry(add, "motor", "Get Moving",
                "Everything that turns needs an Aether Motor. It takes a starbrass gear, a steel rod, a Rubber Sheet, 2 iron plates and 4 copper wires.\n\n"
                        + "Starbrass is 3 brass and 1 aetherium from the Alloy Kiln. Each Pumpjack needs two motors, and other machines need more.",
                "Once you have neodymium, a recipe with a Strong Magnet makes four motors at once.");
        entry(add, "prospecting", "Deep Listening",
                "The Ley Sounder hears the oil deep below the ground. Its leygold wires are 2 electrum and 1 aetherium from the Alloy Kiln, and 2 quartz and 1 coal make silicon there. "
                        + "The Chemical Reactor turns 2 silicon, an aetherium dust, nitrogen and Liquid Aether into 2 Resonant Silicon Crystals.\n\n"
                        + "Charge it in an Aether Battery, then hold it in use for a map of the fields around you. Deserts, badlands, swamps and oceans have the most.\n\n"
                        + "Make a Drill Head as well. It needs a titanium rod, 2 tungsten, 2 stainless steel plates and a manganese ingot. That takes 9 nuggets, so leach 12 crushed zinc ore.",
                "In newly made land, dark tar sand marks the middle of a field, and a Centrifuge gets a little oil out of it. Keep the indium that the zinc leaves, because the Archive needs it. "
                        + "You know now where to drill and what with, so the recipe of the Pumpjack is open.");
        entry(add, "crude_oil", "Black Gold",
                "The Pumpjack takes one Pumpjack block, %s Plant Casings and a Plant Port, which is one more casing with an Aether Conduit, an Item Pipe and a Fluid Pipe. "
                        + "Set the Pumpjack down in any chunk of a field, facing you. Two casings and then the port go in a line behind it, and the last casing on top of the first one. Keep the space above free. The guide has a picture.\n\n"
                        + "Everything goes in through the port. First it drills, and takes one Well Pipe for every %s metres. Fields are 40 to 90 metres deep, so bring 9 pipes.\n\n"
                        + "A bucket does not work on the Pumpjack. Let a Fluid Pipe extract the oil from the port into a Portable Tank, and fill your bucket there. "
                        + "Then hold the bucket in one hand and the lens in the other, and hold %s to study it.",
                "Brine and petroleum gas come up as well. Give the brine somewhere to go, because the Pumpjack stops when its oil or brine tank is full. "
                        + "If blight oil comes up, the land is badly corrupted, so cleanse it.\n\nThe oil has layers, and through the lens you can see them. Heat should pull them apart.");
        entry(add, "refinery", "Boiling Point",
                "The Refinery splits crude oil into naphtha, petroleum gas and thick residue. It is a tower of 3 by 3 blocks with an Ember Coil in the middle of the bottom layer and at least %s Fraction Trays above it, one on top of the other. "
                        + "The Refinery block goes in the middle of the front of the bottom layer.\n\n"
                        + "The smallest tower takes %s Plant Casings, and every further tray %s more. Some of them have to be Plant Ports. A Flare Stack can replace the casing in the middle of the top.\n\n"
                        + "The coils need two alloys. Nichrome is 4 nickel and 1 chromium, and emberbronze is 3 bronze and a Pyrelith Crystal from the Nether. "
                        + "The tower stops when any product has no room left, so store or use them all.",
                "A fourth tray adds diesel and a fifth adds lubricant, and a tower can have up to %s. A Flare Stack burns the gas that has no room, but that corrupts the land. "
                        + "The walls around the trays can be Aetherglass.");
        entry(add, "plastic", "Noble Plastic",
                "Make a Catalyst Bed from 2 Pyrelith Crystals, 2 titanium plates, 2 stainless steel plates and a Fluorite Crystal, which lies under forests and taiga. "
                        + "In the lowest slot of a Chemical Reactor, it turns naphtha or petroleum gas into ethylene, and is never used up.\n\n"
                        + "A second reactor makes 2 Polyethylene Sheets from ethylene, a little oxygen and an aluminium nugget.",
                "All plastics and circuits start here. The craft gives two beds, so there is one for a second reactor. With sulphur in place of the aluminium, the same ethylene makes rubber.");
        entry(add, "circuits", "Etched",
                "The Chemical Reactor makes 2 Circuit Boards from 2 Polyethylene Sheets, a copper plate, a little water and chlorine. Add 2 silicon plates and 3 copper wires to a board for an Etched Circuit.\n\n"
                        + "Never let the kiln that makes your silicon run out of quartz, or it turns the coal into coke.",
                "You need these circuits for big machines and for the Archive, so make a good number. Several roads start here. They lead to giant tanks, to a plant that works up whole stacks of ore, and to the Archive itself.");
        entry(add, "resonance", "In Tune",
                "A Resonant Circuit carries aether as well as signals. It needs an Etched Circuit, 2 Resonant Silicon Crystals, 2 leygold wires, a Dawnglass Crystal and 2 Gloam Resin Sheets.\n\n"
                        + "The Infuser makes dawnglass from fluorite, glass and a Lumen Shard, which comes from a Node Tap in plains, deserts or snow. "
                        + "The Chemical Reactor makes the resin from ethylene and Aether Sludge, which a Slurry Washer leaves behind.",
                "Finally there is a use for the sludge. You need this circuit for giant batteries, for work on nodes and later for the reactor.");
        entry(add, "engine", "Internal Combustion",
                "The Fuel Engine makes far more aether than an Aether Burner. It takes 4 steel plates, an Aether Motor, 2 emberbronze rods, a Machine Frame and a Rubber Gasket.\n\n"
                        + "It burns petroleum gas, naphtha or diesel, and diesel gives the most from each bucket. This is a good use for whatever your Refinery has too much of.",
                "For even more power at once, let a Chemical Reactor make phlogiston from a Pyrelith Crystal and hydrogen. The engine stops burning while it is full, so no fuel is lost.");
        entry(add, "bulk_plan", "Thinking in Stacks",
                "Whoever wants to work up ore by the stack has to know it well. Study 8 different ores of this mod: look at the ore and hold %s, or hold what it drops in one hand and the lens in the other.\n\n"
                        + "These count: tin, lead, zinc, silver, nickel, aluminium, aetherium, sulphur, rock salt, fluorite, monazite, titanium, tungsten, pyrelith, tideglass and zephyrite. "
                        + "You have probably studied some of them already.",
                "They look nothing alike, but a drum does not care. Crushing, washing and leaching are the same for all of them, and one plant can do it.");
        entry(add, "ore_plant", "Bulk Order",
                "The Ore Plant works up whole stacks of ore for half the aether of single machines. It is 5 by 5 blocks, 4 high, and takes %s Plant Casings, up to %s of them as Plant Ports. "
                        + "The Ore Plant block goes in the middle of the front, in layer 2, with an Ore Drum right behind it. The guide has the picture, layer by layer.\n\n"
                        + "It does not run without lubricant, so your Refinery needs at least five Fraction Trays.",
                "Fill it with full stacks, because 64 ores take no longer than one. More Ore Drums beside the first give it more lanes. A Slurry Drum behind an Ore Drum washes the ore, and a Leaching Rack behind both uses acid.");
        entry(add, "vault_plan", "Think Big",
                "Giant tanks and batteries are hollow boxes of Vault Casing. Eight casings take 4 steel plates, 4 duralumin plates and a Polyethylene Sheet. "
                        + "Duralumin is 6 aluminium, 1 copper and 1 magnesium ingot from the Alloy Kiln.\n\n"
                        + "Make a Portable Tank too, from 4 tin plates and 4 blocks of glass. A new, empty one goes into the Tank Controller.",
                "A small tank and a wall to put around it: more is not needed to see how the big one works.");
        entry(add, "giant_tank", "A Very Big Bucket",
                "Build a hollow box with sides of at least 3 blocks. The smallest takes %s Vault Casings, a Tank Controller and a Vault Valve for the pipes. Controller and valve go in a wall, but never on an edge.\n\n"
                        + "It holds one fluid, %s mB for every empty block inside, so a box that is a little larger holds far more. "
                        + "Sneak and use the controller with empty hands to see what is wrong.",
                "The walls can also be Aetherglass, but not the edges. If a wall breaks, nothing is lost: the box is only sealed until you mend it. "
                        + "A pipe must be set to extract to take something out of the valve.");
        entry(add, "cells", "Cell by Cell",
                "A Charge Cell holds %s aether inside a giant battery. It takes 4 Storage Cells, 4 aluminium plates and a Dawnglass Crystal.\n\n"
                        + "The Storage Cells need manganese, lead, leygold, Aether Salt, Membranes and plates of hushsteel. Hushsteel comes from the Aether Forge, out of 2 steel, 1 tungsten, an Umbra Shard and Liquid Aether. "
                        + "The Infuser makes Aether Salt from rock salt dust, and Membranes are plastic, Aether Salt and tideglass.",
                "Tap a full cell with a fingernail and it does not make a sound. That is the hushsteel. The aether inside has nothing to push against, and stays where it is.");
        entry(add, "giant_battery", "Fully Charged",
                "Build the same hollow box as for a giant tank. The smallest takes %s Vault Casings, with a Battery Controller and a Battery Terminal in the walls. Put your Charge Cells inside, wherever you like. The controller takes a new, empty Aether Battery.\n\n"
                        + "Aether goes in and out through the terminal. A wrench can set it to Out, and then it also feeds the block in front of it.",
                "A Dense Charge Cell holds %s aether in the same space. If you break the controller, its item keeps everything, so you can move house with a full battery.");
    }

    private static void archive(BiConsumer<String, String> add) {
        entry(add, "better_plastics", "Hold It Together",
                "The Archive is held together with solder. The Alloy Kiln makes 6 ingots from 4 tin, 1 bismuth and 1 indium, and the Leaching Vat finds both rare metals. "
                        + "Zinc ore gives only 1 indium nugget from every 4 crushed, so one ingot takes 36 crushed zinc ore. Start that first. Lead ore gives 4 bismuth nuggets from every 4 crushed.\n\n"
                        + "Make two more plastics from ethylene and chlorine in the Chemical Reactor. With copper dust you get 3 Polyvinyl Sheets, and with caustic soda dust you get epoxy.",
                "Use a separate reactor for each plastic, or at least keep the dusts apart with filters. Polyvinyl goes into many parts of the Archive, and also makes conduits. Epoxy seals the circuit boards in its brain.");
        entry(add, "logic", "Now Think",
                "The Logic Core is the brain of an Archive. The Infuser makes 2 Sealed Boards from a Circuit Board, 2 glass panes and epoxy. The Chemical Reactor makes 2 Gallium Nitride Crystals from a gallium ingot, nitrogen and hydrogen.\n\n"
                        + "The Leaching Vat finds tantalum in tin ore, gallium in aluminium ore and platinum in nickel ore. Leach plenty, because one platinum ingot takes 36 crushed nickel ore.",
                "It does not think yet, but it has begun to wait. Give it a Heart, and it will remember where everything is. The next step takes another tantalum ingot.");
        entry(add, "archive", "Total Recall",
                "Every archive needs exactly one Archive Heart. It takes a Logic Core, an Aether Core, a tantalum ingot, 4 stainless steel plates and 2 electrum wires. Bring aether to it with conduits. "
                        + "All other devices only have to touch each other or be joined by conduits.\n\n"
                        + "Place an Archive Shelf against it. It has room for %s crystals and stores nothing without one. A 4k Memory Crystal holds %s items of up to %s kinds.",
                "Do not add a second Heart to the same network, or both stop. A crystal keeps its contents when you take it out. Only empty crystals that were never used can be crafted into bigger ones, so put a few new ones aside.\n\n"
                        + "Now that everything has its place, your arm finds things a little further away.");
        entry(add, "desk", "At Your Service",
                "The Archive Desk shows everything you own in one list. Join it to the Heart like the shelf. It takes a Machine Frame, 4 steel plates, a solder wire and a Display Panel, "
                        + "and the panel needs indium, gallium nitride, an Etched Circuit and duralumin plates. Duralumin is 6 aluminium, 1 copper and 1 magnesium ingot from the Alloy Kiln.\n\n"
                        + "Click to take a stack, and shift-click things in your inventory to store them.",
                "In the search, @ finds a mod, # a tag and $ the text below a name. An archive can store fluids too, with Fluid Crystals in the same shelf. "
                        + "This journal only notices what you have held once, so take a thing out if an entry misses it.");
        entry(add, "doors", "In and Out",
                "The Archive Intake takes things out of the block in front of it and stores them. The Archive Dispatcher sends out what you choose, always or up to an amount.\n\n"
                        + "Each takes an Etched Circuit, a solder wire, a brass gear and a Polyvinyl Sheet, with a hopper for the Intake and a dropper for the Dispatcher. "
                        + "For an amount, the Dispatcher must touch the block itself, because it cannot count behind a conduit.",
                "Together they can feed your machines and collect the results. An Archive Annex on a chest, tank or giant tank makes its contents part of the storage.");
        entry(add, "memory", "It Remembers",
                "Your archive could learn to craft, if it had something that remembers. Put 4 Vexalite Crystals, 2 Resonant Silicon Crystals and an Umbra Mote in the Infuser with a bucket of Liquid Aether for 4 Mnemosite Crystals.\n\n"
                        + "Then see how others did it. Dead Conduits lie about in the Rust Flats and the Drowned Works of the Tarnish. Look at one with your lens and hold %s.",
                "The conduits are dead, but the pattern in them is not. Somebody had an archive here, and it took orders. Now you know how to write some.\n\n"
                        + "Mnemosite also leads to bigger storage: one crystal, a cobalt ingot and 3 empty, unused 4k Memory Crystals make a 32k Memory Crystal.");
        entry(add, "busy_hands", "Busy Hands",
                "A blueprint holds one recipe. The Infuser makes 4 Aetherweave Fibres from 4 Polyethylene Sheets and a Terra Mote. A fibre, a Mnemosite Crystal, 4 paper and a solder wire make 8 blueprints.\n\n"
                        + "The Crafting Archive Desk writes them. Your old Archive Desk goes into its recipe, with a crafting table, a solder wire and 2 dusksilver wires. Switch to the blue sheet, lay out a recipe, put in a blank blueprint and press the pen.\n\n"
                        + "The Archive Assembler crafts from them. Join it to your archive and put up to %s written blueprints inside.",
                "Give it the steps in between as well. With blueprints for planks and for chests, it can make a chest from logs. Speed Upgrades make it faster, and each one halves the time. "
                        + "If you write a wrong blueprint, sneak and use it to clear it.");
        entry(add, "delegation", "Delegation",
                "Things that the archive can craft are marked in the list at a desk. Middle-click one, choose how many you want and press Make. You see what it takes and what is missing, and nothing is used until you press Start.\n\n"
                        + "Stay in the world until the order is finished.",
                "You can also keep an amount in stock, and the archive then makes more whenever there is less. An Archive Foreman does the same work with machines. They must be empty and powered, with the die in place.\n\n"
                        + "An archive works on one job at a time. Each Planning Core that you join to it allows one more, up to %s in all.");
        entry(add, "pocket", "Deep Pockets",
                "The Pocket Archive is a desk that you carry with you. It needs a new Archive Desk, an empty Aether Battery, cobalt, tantalum and 2 chimesilver wires. "
                        + "Chimesilver is 3 dusksilver, 1 bismuth and a Gale Mote in the Alloy Kiln.\n\n"
                        + "Use it on your Heart to connect it, and charge it in an Aether Battery. It works within %s blocks of the Heart.",
                "With a Broadcast Upgrade it works at any distance and in any dimension, as long as the Heart is loaded. You can choose a key for it in the controls.");
    }

    private JournalTextsB() {}
}
