package com.aetherworks.datagen;

import java.util.function.BiConsumer;

import static com.aetherworks.datagen.JournalData.entry;

/** Entries of the journal from the first ore to the stubborn metals. */
final class JournalTextsA {
    static void lang(BiConsumer<String, String> add) {
        firstSteps(add);
        nodes(add);
        forge(add);
        chemistry(add);
    }

    private static void firstSteps(BiConsumer<String, String> add) {
        entry(add, "ores", "Dig In",
                "Take a stone pickaxe and look for three ores. Copper lies between heights 0 and 96, tin between 8 and 84, and iron almost anywhere, most often in mountains.\n\n"
                        + "Veins are large, but further apart than you are used to. When you find one, take plenty of it, because you will soon need a lot of copper and iron.",
                "Raw ore can go straight into a furnace. But the machines ahead get two, three and in the end four times as much metal out of it, so do not smelt more than you need.");
        entry(add, "bronze", "Your First Alloy",
                "Put 3 raw copper and 1 raw tin together on a crafting grid. You get 2 bronze dust, and a furnace makes ingots of it.\n\n"
                        + "This wastes some of the metal. Make only what your first few machines need, because the Alloy Kiln will soon do it better.",
                "Copper is too soft for a machine, and tin is softer still. Together they are harder than either. Most of this journal is about such marriages.");
        entry(add, "frame", "The Heart of Every Machine",
                "Craft a Machine Frame from 4 bronze ingots, 4 iron ingots and a copper ingot in the middle. Every machine starts with one.\n\n"
                        + "You need four of them for your first four machines, so it is worth making a small stock of bronze now.",
                "Aether finds its way along the copper in the middle. The iron keeps the shape, and the bronze keeps the aether in.");
        entry(add, "burner", "Light the Fire",
                "Machines run on aether. An Aether Burner makes it from coal or any other furnace fuel, and passes it on to every machine that touches it.\n\n"
                        + "Build a Crusher and place it right beside the burner. It takes 3 flint and a piston, and the piston needs redstone, so dig deep with an iron pickaxe. "
                        + "It turns each raw ore into 2 crushed ores, and each of those smelts into an ingot.",
                "From now on, crush your ore before you smelt it. The Crusher also grinds ingots into dust. The burner stops while it is full, so it does not waste your fuel.");
        entry(add, "kiln", "A Proper Kiln",
                "The Alloy Kiln needs a furnace, a bronze ingot and 6 brick blocks, so find some clay first. Place it where it touches the burner too.\n\n"
                        + "It melts 3 copper and 1 tin into 4 bronze, and nothing is lost. Ingots and dusts both work, but raw ore does not.",
                "Stop mixing bronze by hand now. Give each kiln only what one alloy needs. If it holds the ingredients of two, it may make the wrong one.");
        entry(add, "press", "Under Pressure",
                "The Press shapes ingots, and a die tells it which shape to make. Craft a Plate Die around a stone pressure plate and a Wire Die around a string, each with 4 iron ingots. "
                        + "Put the die in the lowest slot.\n\nAn ingot gives 1 plate or 3 wires. Dies never wear out, so you need each of them only once.",
                "There are two more dies. The Rod Die has a stick in the middle, and you need it for your lens. The Gear Die has a bronze ingot in the middle.");
        entry(add, "conduits", "Joined Up",
                "Make an Aether Wrench from 3 iron ingots and a bronze ingot. Use it on a side of a machine to choose whether things may go in, out, both or neither, and sneak to change the far side.\n\n"
                        + "Not every machine can touch the burner, so Aether Conduits carry aether further. Press copper into 6 wires and bronze into 2 plates. With one redstone they make 8 conduits.",
                "Everything on the same line shares its aether, so add more burners when the machines get slow. Keep the wrench with you: it also sets pipes and starts rituals. "
                        + "Item Pipes, Fluid Pipes and belts are in the field notes.");
        entry(add, "alloys", "Three Good Alloys",
                "Make three new metals in the Alloy Kiln. Brass is 3 copper and 1 zinc, invar is 2 iron and 1 nickel, and electrum is 1 gold and 1 silver.\n\n"
                        + "Look for zinc between heights -16 and 64, nickel below 16, silver between -48 and 24, and gold below 20. All of them but zinc need an iron pickaxe.",
                "The machines ahead use all three, so bring home plenty: brass for what is delicate, invar for what gets hot, and electrum for wherever aether has to flow. "
                        + "By now your hands know the work, and you break blocks a little faster.");
        entry(add, "battery", "Saved for Later",
                "An Aether Battery holds %s aether, and keeps it even when you break it. It needs lead, which lies between heights -40 and 40.\n\n"
                        + "It takes aether in on every side but its front, and gives it out only there. So turn the front towards your machines.",
                "A battery also charges what you put inside, such as a staff or a sounder. An Aether Furnace is worth building too. It smelts in half the time without fuel, but gives no experience.");
    }

    private static void nodes(BiConsumer<String, String> add) {
        entry(add, "lens", "Second Sight",
                "Aether gathers in nodes, which float above ground and in caves and are hard to see. An Aether Lens shows them. It takes 3 brass plates, 2 electrum wires, a block of glass and an iron rod. "
                        + "The Press makes the rod with a Rod Die, which is 4 iron ingots around a stick.\n\n"
                        + "Hold the lens, or sneak and use it to wear it. Use it to point to the nearest natural node within %s blocks. If there is none, walk on and try again.",
                "The lens does more than show nodes. With it you can study things, and this journal opens many recipes only to those who have looked closely.");
        entry(add, "first_node", "Something Hums",
                "Find a node with your lens. Then look at it with the lens in your hand or on your head and hold %s until the ring under your crosshair is full. That is how you study things.\n\n"
                        + "Keep some distance while you do it. Some nodes are troubled: a volatile one strikes at everything in sight, and a ravenous one pulls you in and bites.",
                "Every node is of one type and holds a mix of six essences, and both decide what it does to those nearby. A calm Terra node lets crops grow faster, for example, and a troubled one makes digging harder. "
                        + "The guide lists all the effects.");
        entry(add, "aetherium", "Deep Glow",
                "Go deep down with an iron pickaxe and look for aetherium ore between heights -60 and -16. It is rare, so take torches and food.\n\n"
                        + "Study the ore with your lens: look at it and hold %s. If you have mined it already, that does not matter. Hold the lens in one hand and the raw aetherium in the other, and study that.",
                "Aetherium is aether that has lain still for so long that it turned to metal. Crush it before you smelt it, to get twice as much. All the better machines need it. "
                        + "Diamond tools and armour normally take a plate of it too.");
        entry(add, "core", "Beating Heart",
                "Put an aetherium ingot in the middle of a crafting grid, 4 amethyst shards on its sides and 4 electrum wires in the corners. That makes an Aether Core.\n\n"
                        + "Amethyst grows in geodes underground. Nearly every machine from here on needs a core, so keep looking for both. This entry opens the recipe of the Node Tap.",
                "Hold it to your ear and you can hear it beat. Nobody has found out why it keeps the same time as the nearest node.");
        entry(add, "tap", "On Tap",
                "Place a Node Tap within %s blocks of a node, and it draws aether without any fuel. It needs silver wire, brass plates and lead plates, and lead lies between heights -40 and 40. "
                        + "Lay conduits from the tap to your machines.\n\nWhile it works, the tap also fills its tank with Liquid Aether. When there is enough for a bucket, use an empty one on the tap. "
                        + "Do not give the tap a redstone signal, or it takes everything. That corrupts the land and can weaken the node for good.",
                "The tap normally leaves a tenth of the aether alone, and the node slowly refills. Now and then it finds an essence shard, always of the strongest essence of its node. "
                        + "Keep these shards, because you will need all six kinds. One in the lowest slot of the tab beside a machine makes it work better for a while.");
        entry(add, "infuser", "Soaked",
                "The Infuser soaks things in Liquid Aether to change them. Use your bucket on it to fill it, and connect it to your conduits.\n\n"
                        + "Put in an ender pearl and an amethyst shard to make an Umbra Shard. You will need it for a new metal.",
                "Make your Aether Cores in here from now on. The same ingot, amethyst and wire then give two cores and not one. "
                        + "The Infuser also makes upgrades, and crystals that you would otherwise have to travel for.");
        entry(add, "altar", "Set the Stage",
                "Craft a Ritual Altar and some Ritual Pedestals from polished deepslate, brass plates and amethyst. The altar also takes an Aether Core. Place the pedestals within %s blocks of it, no more than one higher or lower. "
                        + "Nodes within %s blocks pay for the ritual. Up to %s pedestals are used, and in the end you will want them all.\n\n"
                        + "Put the main item on the altar and one offering on each pedestal, use an Aether Wrench on the altar, and touch nothing until it ends. A disturbed ritual fails. The offerings it has already used are lost, and the land is corrupted.\n\n"
                        + "Two rituals are useful at once. Node Stabilising makes a troubled node calm, and Land Cleansing clears corruption. The guide shows what each of them needs.",
                "Machines force aether, but rituals ask. A cheap one to practise with is Pearl Weaving: obsidian on the altar, with an Umbra Shard, a Gale Shard and 2 amethyst shards around it, gives 4 ender pearls. "
                        + "A few rituals stay closed until this journal has the right entry.");
        entry(add, "slurry", "The Long Way Round",
                "Three machines normally get 3 dust out of each raw ore where the Crusher gets 2. Some later metals cannot be had without them. Make a Gear Die first, from 4 iron ingots around a bronze ingot.\n\n"
                        + "Crush the ore, mix it with water in the Slurry Mixer, clean it with more water in the Slurry Washer, and grow dust from it in the Crystalliser. Join them with Fluid Pipes. "
                        + "Machines do not push fluids out, so use a wrench on the pipe and set the side that touches the machine to extract.\n\n"
                        + "The washer also leaves Aether Sludge, and stops when that tank is full. Pipe it into a Purifier.",
                "Never spill the sludge, and empty the tanks before you break a machine, because it corrupts the land. The Purifier turns it back into water, which can go straight to the mixer, and sometimes finds a little aetherium dust.");
        entry(add, "jar", "Node to Go",
                "Is your node far from home? A Node Jar takes 2 aetherium plates, 2 aetherium wires, 3 blocks of glass and an Aether Core. Use it on a node to pick the node up, and use it again to place it. "
                        + "Each move costs the node a little of its capacity.\n\n"
                        + "Put several nodes within %s blocks of each other. Ley lines then join them, and each line makes a node refill faster.",
                "A node has at most %s ley lines. Think before you set one down beside your bed: a troubled node troubles you as well. The nearest node of an essence decides, so a calm one placed closer helps against a bad one.");
        entry(add, "upgrade", "Fine Tuning",
                "Make an upgrade in the Infuser with Liquid Aether, and put it in the tab beside a machine. Any one of these three is enough.\n\n"
                        + "A Speed Upgrade takes a brass gear, 4 redstone and a Gale Shard. An Efficiency Upgrade takes an invar gear, 4 lapis lazuli and a Terra Shard. "
                        + "A Conduit Upgrade takes an electrum plate, 4 Aether Conduits and a Lumen Shard.",
                "The shards come from a Node Tap, but each node gives only its strongest kind. Gale is common in mountains, terra in forests, and lumen in plains, deserts and snow. "
                        + "The Conduit Upgrade fits only a Node Tap, and lets aether pass through it as through a conduit.");
    }

    private static void forge(BiConsumer<String, String> add) {
        entry(add, "forge_plan", "A Bigger Fire",
                "The Aether Forge is not one block, but a small building of %s Forge Casings. You get 4 at a time. For all of them you need %s invar ingots, %s bronze plates, %s deepslate bricks and %s brick blocks. One casing is enough for this entry.\n\n"
                        + "It takes more than one kind of fire. Look at two nodes with different strongest essences and hold %s to study each. Another landscape often has another essence: "
                        + "ember is common in the Nether, tide near water, terra in forests, gale in mountains, lumen in plains, and umbra deep underground.",
                "One essence alone only burns. A second has to hold it in place. With that you can draw the plan of the forge, and its recipe is open.");
        entry(add, "steel", "Forged",
                "Craft the Aether Forge itself from a Machine Frame, a blast furnace, 3 Aether Cores and 4 aetherium plates, and a Forge Vent from 4 invar plates, 4 iron bars and an aetherium ingot.\n\n"
                        + "Build 3 by 3 blocks, 4 high, from %s Forge Casings. The Aether Forge goes in the middle of the front in the second layer, facing out, and the vent in the middle of the top. The two blocks below the vent stay empty. "
                        + "Up to %s casings can be Forge Ports, where pipes and conduits connect. Sneak and use the Aether Forge with empty hands to see what is missing.\n\n"
                        + "Then put in 2 iron ingots and 2 coal to make 2 steel ingots.",
                "Steel is slow and takes a lot of aether, normally as much as four Aether Burners make in the same time. A full Aether Battery helps, with its front towards the forge, a port or a conduit that leads there. "
                        + "Leave the forge running while you do other things, because you will need plenty of steel.");
        entry(add, "voidsteel", "Darker Metal",
                "Put 2 steel ingots, 1 aetherium ingot and 1 Umbra Shard in the forge, and pour in Liquid Aether with a bucket. One bucket lasts for two goes, and each makes 2 voidsteel ingots.\n\n"
                        + "You need two of them to call what waits at the end of this chapter, and more for good armour.",
                "The metal looks black because it gives no light back. Voidsteel is a little better than diamond, and its blades cut deeper into creatures that corruption has changed.");
        entry(add, "six_shards", "All Six",
                "Collect a shard of each essence. A Node Tap only gives the strongest one of its node, so look for different nodes and tap them. "
                        + "Tide is common near water, terra in forests, gale in mountains, lumen in plains and snow, and ember in hot lands and the Nether. You can make umbra in the Infuser.\n\n"
                        + "Study nodes of four different essences as well. Do not use up all your shards, because the next ritual takes one of each.",
                "Laid out in a ring, the six shards begin to move. They turn to face something that is not there yet. The altar can now call it.");
        entry(add, "hollow_engineer", "Hollow Victory",
                "Build your altar in the open and far from your base. Put an Aether Core on it, and the six shards and 2 voidsteel ingots on eight pedestals. The nodes nearby must have 700 aether to spare. "
                        + "The ritual calls the Hollow Engineer, but not in Peaceful difficulty.\n\n"
                        + "It stands still before each attack, so watch and move. When it hides behind a shield, kill its thralls to break it. If everyone runs far away, it heals and starts again.",
                "Keep your first Hollow Core for the Rift Anchor, because it opens the way to the next world. Other things want one as well, but you can call the Hollow Engineer again, and it drops one each time.\n\n"
                        + "There was nobody inside. It was still following orders, and they came from somewhere else.");
        entry(add, "voidsteel_armour", "Dressed for the Void",
                "Make all four pieces of voidsteel armour from plates and ingots. They take 24 voidsteel in all, and protect a little better than diamond.\n\n"
                        + "The Hollow Engineer hits hard, so make them before you call it.",
                "The full set blocks %s percent of the harm that corruption does to you. That will be worth a lot where the air is bad.");
        entry(add, "staff", "Point and Click",
                "The Aether Staff fires bolts that do %s damage. Make it from an Aether Core, 2 aetherium plates and 2 steel rods, then put it in an Aether Battery to charge it. A full staff has enough for %s shots.",
                "Keep it, even when you find something stronger. Much later it becomes part of another staff.");
        entry(add, "catalyst", "Better Than Nature",
                "A Hollow Core makes 2 Node Catalysts, together with 4 voidsteel plates, 2 Aether Cores and 2 aetherium ingots. But save your first core for the Rift Anchor, and call the Hollow Engineer again to get another.\n\n"
                        + "Use a catalyst on a node to improve it for good. A troubled node becomes stable, and a stable one becomes bright. It also mends and fills the node, and adds a quarter to its capacity, up to %s.",
                "Use them on your best node first. A bright node refills twice as fast as a stable one, and what it does for those nearby reaches further.");
    }

    private static void chemistry(BiConsumer<String, String> add) {
        entry(add, "rubber", "Seal It",
                "The machines of this chapter hold gas and acid, so they have to be tight. You need sulphur, which lies in the Nether, and under deserts and badlands. "
                        + "Study the ore, or hold its dust in one hand and the lens in the other, and hold %s.\n\n"
                        + "Put 1 sulphur dust and 4 slime balls in the Alloy Kiln for 2 Rubber Sheets. Four sheets around an iron nugget make 4 Rubber Gaskets.",
                "No slimes near you? The Infuser makes 4 slime balls from 4 clay balls and a Terra Shard. Once you have oil, there is rubber without any slime.");
        entry(add, "reactions", "Mixed Results",
                "The Chemical Reactor lets items and fluids react with each other. Build it from a Machine Frame, an Aether Core, a cauldron, 2 Rubber Gaskets and 4 lead plates.\n\n"
                        + "Its lowest input slot is only for a Catalyst Bed, which comes much later, so leave it empty for now.",
                "Build one reactor for each job if you can, and keep other things out with filters. A reactor that holds the ingredients of two recipes may pick the wrong one.");
        entry(add, "gases", "Out of Thin Air",
                "The Electrolyser splits water into hydrogen and oxygen. Put an iron rod in its lowest slot, where it never wears out. It needs a Tideglass Crystal, which you find under oceans, rivers and swamps.\n\n"
                        + "The Air Separator makes nitrogen and a little oxygen out of nothing but aether. It needs bronze gears, a Zephyrite Crystal from high in the mountains, "
                        + "and aluminium, which lies under jungles, savannas, badlands and swamps.\n\n"
                        + "A full tank stops a machine, even if you do not want what is in it. Pipe spare gas into a Fluid Drain, where it does no harm.",
                "You need not travel for the crystals. The Infuser makes 2 of them from 4 amethyst shards and an essence shard: tideglass from tide, zephyrite from gale. "
                        + "Gases are fluids like any other, but nobody has ever poured one out of a bucket.");
        entry(add, "acid", "Acid Test",
                "Give a Chemical Reactor sulphur dust, water and oxygen from your Electrolyser. It makes Sulphuric Acid, which gets more metal out of almost every ore. Use an empty bucket on the reactor to take some out.\n\n"
                        + "Never pour it on the ground, and empty the tanks before you break a machine, because spilt acid corrupts the land.",
                "It eats almost everything except lead, and that is why your reactor and your vat are lined with it.");
        entry(add, "leaching", "Nothing Wasted",
                "The Leaching Vat dissolves crushed ore in Sulphuric Acid. It takes an aluminium plate, 4 lead plates, 2 Rubber Gaskets, a Machine Frame and an Aether Core. "
                        + "Pipe the slurry into a Crystalliser. You normally get 4 dust from each raw ore, and no sludge.\n\n"
                        + "The vat also finds other metals. Every 4 crushed iron ore give 4 chromium nuggets, which you need next.",
                "Other ores hide more. Zinc gives manganese and a little indium, nickel gives cobalt and the scarce platinum, lead gives bismuth, tin gives tantalum and aluminium gives gallium. "
                        + "You will want all of them, so keep these ores for the vat, and nickel most of all.");
        entry(add, "stainless", "Spotless",
                "Put 6 steel, 1 chromium ingot and 1 nickel ingot in the Alloy Kiln for 8 stainless steel. A chromium ingot takes 9 nuggets, so leach 12 crushed iron ore first.\n\n"
                        + "Always put the steel in first. A kiln that has run out of steel can turn the nickel and chromium into nichrome.",
                "It does not rust, and it does not mind acid, salt or oil. Almost everything that handles oil is made of it, so make a good stock.");
        entry(add, "salt_water", "Salt Water",
                "Find rock salt under oceans, deserts or badlands, and study it: hold %s while you look at the ore, or with its dust in your other hand.\n\n"
                        + "Give the Electrolyser 4 rock salt dust and water, with a copper plate in its lowest slot. Out come caustic soda, magnesium nuggets, hydrogen and chlorine.",
                "Titanium needs the magnesium and the chlorine, and plastics need the soda. Chlorine poisons whoever is near when it gets out, so empty the tanks before you move the machine.");
        entry(add, "titanium", "Light and Strong",
                "Titanium lies under oceans, beaches and rivers, between heights 0 and 60. Study it with %s. In an older world, look in land that nobody has visited before.\n\n"
                        + "No furnace can melt it. Crush the ore, then let the Chemical Reactor turn it into dust with chlorine and a little hydrogen. The Alloy Kiln makes 3 ingots from 3 dust and 1 magnesium nugget.",
                "As strong as steel and hardly heavier than glass. You need it for drills, and for the Catalyst Bed that makes plastic.");
        entry(add, "tungsten", "Heavy and Stubborn",
                "Tungsten lies under mountains and hills, below height 32. Study it with %s, then crush it and send it through the Leaching Vat and the Crystalliser to get dust.\n\n"
                        + "No furnace can melt the dust. Give the Chemical Reactor 2 dust and 500 mB of hydrogen, and it makes 2 ingots.",
                "The most stubborn metal of them all, and so the right one for the tip of a drill. Every Drill Head takes 2 ingots, so make a few more than you need now.");
    }

    private JournalTextsA() {}
}
