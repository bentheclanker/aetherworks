package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.config.Preset;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.node.Essence;
import com.aetherworks.plant.DrumBlock;
import com.aetherworks.plant.Lane;
import com.aetherworks.plant.Lane.Status;
import com.aetherworks.plant.OrePlantBlockEntity;
import com.aetherworks.plant.OrePlantMenu;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.plant.PlantRecipe;
import com.aetherworks.plant.Stage;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.PortBlockEntity;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;

/** The ore plant. In a batch of their own, because structures are checked two in a tick and other tests count on their turn. Most tests call its work themselves, many times in one tick, so that nothing around it can get in between. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class PlantTests {
    /** The controller. The floor of the plant is one below. */
    private static final BlockPos POS = new BlockPos(8, 3, 8);

    // ---- Helpers ----

    /** Builds a plant with that many parts in each lane, from left to right as seen from the front. */
    private static OrePlantBlockEntity plant(GameTestHelper helper, BlockPos pos, Direction facing, int... parts) {
        OrePlantBlockEntity plant = build(helper, pos, facing, parts);
        // Otherwise it would have to wait behind the structures of all other tests.
        plant.check();
        helper.assertTrue(plant.formed(), "did not form, missing " + plant.missing());
        return plant;
    }

    /** As plant, but it has to notice by itself that it is whole. */
    private static OrePlantBlockEntity build(GameTestHelper helper, BlockPos pos, Direction facing, int... parts) {
        for (char wall : new char[]{'C', 'W', 'G'}) for (BlockPos at : OrePlantBlockEntity.PATTERN.positions(pos, facing, 0, wall)) helper.setBlock(at, StructureContent.PLANT_CASING.get());
        for (BlockPos at : OrePlantBlockEntity.PATTERN.positions(pos, facing, 0, '.')) helper.setBlock(at, Blocks.AIR);
        for (int lane = 0; lane < 3; lane++) for (int part = 0; part < 3; part++) helper.setBlock(part(pos, facing, lane, part), part < parts[lane] ? block(part) : Blocks.AIR);
        helper.setBlock(pos, PlantContent.ORE_PLANT.get().defaultBlockState().setValue(PlantControllerBlock.FACING, facing));
        return helper.getBlockEntity(pos);
    }

    private static Block block(int part) {
        return part == 0 ? PlantContent.ORE_DRUM.get() : part == 1 ? PlantContent.SLURRY_DRUM.get() : PlantContent.LEACHING_RACK.get();
    }

    private static BlockPos part(BlockPos pos, Direction facing, int lane, int part) {
        return pos.relative(facing.getOpposite(), 1 + part).relative(facing.getCounterClockWise(), lane - 1);
    }

    private static ModFluids.Entry acid() {
        return ModFluids.of(AetherMaterial.SULFURIC_ACID);
    }

    private static ItemStack raw(AetherMaterial m, int count) {
        return new ItemStack(MaterialItems.item(m, Form.RAW), count);
    }

    private static Item item(AetherMaterial m, Form form) {
        return MaterialItems.item(m, form);
    }

    /** Fills every tank that is used up, and the aether. Empties the sludge. */
    private static void supply(OrePlantBlockEntity plant) {
        plant.energy.set(OrePlantBlockEntity.ENERGY);
        plant.water.setFluid(new FluidStack(Fluids.WATER, OrePlantBlockEntity.WATER));
        plant.lubricant.setFluid(OilFluids.LUBRICANT.stack(OrePlantBlockEntity.LUBRICANT));
        plant.acids.get(0).setFluid(acid().stack(OrePlantBlockEntity.ACID));
        plant.acids.get(1).setFluid(ModFluids.of(AetherMaterial.AQUA_AETHERIS).stack(OrePlantBlockEntity.ACID));
        plant.sludge.setFluid(FluidStack.EMPTY);
    }

    /** Leaves nothing behind that would spill or drop when the arena is cleared. */
    private static void empty(OrePlantBlockEntity plant) {
        plant.tanks().forEach(tank -> tank.setFluid(FluidStack.EMPTY));
        for (int i = 0; i < plant.items.getSlots(); i++) plant.items.setStackInSlot(i, ItemStack.EMPTY);
    }

    private static int results(OrePlantBlockEntity plant, Item item) {
        int count = 0;
        for (int i = OrePlantBlockEntity.LANES; i < OrePlantBlockEntity.OWN_SLOTS; i++) if (plant.items.getStackInSlot(i).is(item)) count += plant.items.getStackInSlot(i).getCount();
        return count;
    }

    private static int allResults(OrePlantBlockEntity plant) {
        int count = 0;
        for (int i = OrePlantBlockEntity.LANES; i < OrePlantBlockEntity.OWN_SLOTS; i++) count += plant.items.getStackInSlot(i).getCount();
        return count;
    }

    private static int dropped(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static PlantRecipe recipe(GameTestHelper helper, AetherMaterial m, Stage stage) {
        return (PlantRecipe) helper.getLevel().getRecipeManager().byKey(Aetherworks.id("ore_plant/" + m.id + "_" + stage.id)).orElseThrow().value();
    }

    private static MachineRecipe job(GameTestHelper helper, MachineType type, String name) {
        return (MachineRecipe) helper.getLevel().getRecipeManager().byKey(Aetherworks.id(type.id + "/" + name)).orElseThrow().value();
    }

    /** Works until the lanes are idle. Water, acid and aether are kept up; what is used is not counted. */
    private static void finish(GameTestHelper helper, OrePlantBlockEntity plant) {
        for (int i = 0; i < 5000; i++) {
            supply(plant);
            if (!plant.work(helper.getLevel())) return;
        }
        helper.fail("never finishes");
    }

    // ---- Shape ----

    @GameTest(batch = "plants", template = "arena_large", timeoutTicks = 200)
    public static void orePlantsFormInAllDirections(GameTestHelper helper) {
        var sequence = helper.startSequence();
        for (Direction facing : Direction.Plane.HORIZONTAL) sequence.thenExecute(() -> build(helper, POS, facing, 1, 2, 3)).thenExecuteAfter(10, () -> {
            OrePlantBlockEntity plant = helper.getBlockEntity(POS);
            helper.assertTrue(plant.formed(), "does not form facing " + facing + ", missing " + plant.missing());
            for (int lane = 0; lane < 3; lane++) {
                helper.assertValueEqual(plant.lane(lane).parts(), lane + 1, "parts of lane " + lane + " facing " + facing);
                helper.assertBlockProperty(part(POS, facing, lane, 0), DrumBlock.AXIS, facing.getAxis());
            }
            helper.assertFalse(plant.hasWindows(), "sees windows in casing");
            helper.setBlock(OrePlantBlockEntity.PATTERN.positions(POS, facing, 0, 'G').get(12), StructureContent.AETHERGLASS.get());
        }).thenExecuteAfter(10, () -> {
            OrePlantBlockEntity plant = helper.getBlockEntity(POS);
            helper.assertTrue(plant.formed() && plant.hasWindows(), "a glass roof does not fit");
            for (BlockPos at : BlockPos.betweenClosed(POS.offset(-4, -1, -4), POS.offset(4, 2, 4))) helper.setBlock(at.immutable(), Blocks.AIR);
            helper.killAllEntities();
        });
        sequence.thenSucceed();
    }

    @GameTest(batch = "plants", template = "arena_large", timeoutTicks = 200)
    public static void orePlantsKnowWhatIsMissing(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        OrePlantBlockEntity plant = build(helper, POS, facing, 0, 0, 0);
        List<BlockPos> walls = OrePlantBlockEntity.PATTERN.positions(POS, facing, 0, 'W');
        helper.startSequence().thenExecuteAfter(10, () -> {
            helper.assertTrue(!plant.formed() && plant.missing().size() == 1 && plant.missing().containsKey(helper.absolutePos(part(POS, facing, 1, 0))), "without a drum: " + plant.missing());
            helper.setBlock(part(POS, facing, 1, 0), block(0));
        }).thenExecuteAfter(10, () -> {
            helper.assertTrue(plant.formed() && plant.lane(0).parts() == 0 && plant.lane(1).parts() == 1, "one drum is not enough: " + plant.missing());
            // Parts behind a gap do not count.
            helper.setBlock(part(POS, facing, 1, 2), block(2));
            helper.setBlock(part(POS, facing, 0, 1), block(1));
        }).thenExecuteAfter(10, () -> {
            helper.assertTrue(plant.formed() && plant.lane(0).parts() == 0 && plant.lane(1).parts() == 1, "counts parts behind a gap");
            helper.assertFalse(plant.items.isItemValid(0, raw(AetherMaterial.IRON, 1)), "a lane without an Ore Drum takes ore");
            helper.assertTrue(plant.items.isItemValid(1, raw(AetherMaterial.IRON, 1)), "a lane with an Ore Drum takes no ore");
            helper.setBlock(part(POS, facing, 0, 1), Blocks.STONE);
        }).thenExecuteAfter(110, () -> {
            helper.assertFalse(plant.formed(), "stone in a lane went unnoticed");
            helper.setBlock(part(POS, facing, 0, 1), Blocks.AIR);
            for (int i = 0; i < 8; i++) helper.setBlock(walls.get(i), StructureContent.PLANT_PORT.get());
        }).thenExecuteAfter(10, () -> {
            helper.assertTrue(plant.formed(), "does not take eight ports: " + plant.missing());
            helper.setBlock(walls.get(8), StructureContent.PLANT_PORT.get());
        }).thenExecuteAfter(10, () -> {
            helper.assertFalse(plant.formed(), "takes nine ports");
            empty(plant);
        }).thenSucceed();
    }

    /** What the guide draws is what the game asks for. */
    @GameTest(batch = "plants", template = "arena")
    public static void orePlantIsDrawnInTheGuide(GameTestHelper helper) {
        var chapter = GuideBook.chapters(helper.getLevel().getRecipeManager()).stream().filter(c -> c.id().equals("plants")).findFirst().orElseThrow();
        var layers = chapter.elements().stream().filter(e -> e instanceof GuideBook.Layers).map(e -> (GuideBook.Layers) e).findFirst().orElseThrow();
        helper.assertTrue(layers.layers().size() == 4 && layers.width() == 5 && layers.depth() == 5, "drawn as " + layers.layers().size() + " layers of " + layers.width() + " x " + layers.depth());
        helper.assertValueEqual(chapter.elements().stream().filter(e -> e instanceof GuideBook.Entry).count(), 3L, "stages explained");
        helper.succeed();
    }

    // ---- Yields ----

    /** For every ore, the figures must follow from the recipes of the single machines, for half of their aether and corruption. */
    @GameTest(batch = "plants", template = "arena")
    public static void orePlantsMatchTheSingleMachines(GameTestHelper helper) {
        Set<String> wrong = new TreeSet<>();
        AetherMaterial.ores().forEach(m -> {
            MachineRecipe crusher = job(helper, MachineType.CRUSHER, "raw_" + m.id), mixer = job(helper, MachineType.SLURRY_MIXER, m.id), washer = job(helper, MachineType.SLURRY_WASHER, m.id),
                    vat = job(helper, MachineType.LEACHING_VAT, m.id), crystals = job(helper, MachineType.CRYSTALLISER, m.id);
            // For one ore, how often each machine has to run.
            double crushed = crusher.outputs().getFirst().getCount(), mix = crushed / mixer.inputs().getFirst().count(), dirty = mix * mixer.fluidOutputs().getFirst().getAmount(),
                    wash = dirty / washer.fluidInputs().getFirst().amount(), clean = wash * washer.fluidOutputs().getFirst().getAmount(), grow = clean / crystals.fluidInputs().getFirst().amount();
            PlantRecipe one = recipe(helper, m, Stage.CRUSH), two = recipe(helper, m, Stage.WASH), three = recipe(helper, m, Stage.LEACH);
            same(wrong, m + " crushed", one.result(), item(m, Form.CRUSHED), crushed);
            same(wrong, m + " aether to crush", one.energy(), work(crusher) / 2);
            same(wrong, m + " dust from washing", two.result(), item(m, Form.DUST), grow * crystals.outputs().getFirst().getCount());
            same(wrong, m + " water", two.water(), mix * mixer.fluidInputs().getFirst().amount() + wash * washer.fluidInputs().get(1).amount());
            same(wrong, m + " sludge", two.sludge(), wash * washer.fluidOutputs().get(1).getAmount());
            same(wrong, m + " aether to wash", two.energy(), (work(crusher) + mix * work(mixer) + wash * work(washer) + grow * work(crystals)) / 2);
            same(wrong, m + " corruption of washing", two.corruption(), wash * washer.corruption() / 2);

            double leach = crushed / vat.inputs().getFirst().count(), grown = leach * vat.fluidOutputs().getFirst().getAmount() / crystals.fluidInputs().getFirst().amount();
            same(wrong, m + " dust from leaching", three.result(), item(m, Form.DUST), grown * crystals.outputs().getFirst().getCount());
            same(wrong, m + " acid", three.acid().getAmount(), leach * vat.fluidInputs().getFirst().amount());
            if (!vat.fluidInputs().getFirst().ingredient().test(three.acid())) wrong.add(m + " takes another acid");
            same(wrong, m + " aether to leach", three.energy(), (work(crusher) + leach * work(vat) + grown * work(crystals)) / 2);
            same(wrong, m + " corruption of leaching", three.corruption(), leach * vat.corruption() / 2);
            same(wrong, m + " kinds of byproduct", three.byproducts().size(), vat.outputs().size());
            for (int i = 0; i < Math.min(three.byproducts().size(), vat.outputs().size()); i++)
                same(wrong, m + " byproduct", three.byproducts().get(i), vat.outputs().get(i).getItem(), 2 * leach * vat.outputs().get(i).getCount());
            for (PlantRecipe r : List.of(one, two, three)) for (Form form : new Form[]{Form.RAW, Form.ORE, Form.DEEPSLATE_ORE})
                if (m.has(form) && !r.ingredient().test(new ItemStack(item(m, form)))) wrong.add(m + " " + form + " does not go in");
        });
        helper.assertTrue(wrong.isEmpty(), "differs from the single machines: " + wrong);
        helper.succeed();
    }

    private static double work(MachineRecipe r) {
        return (double) r.time() * r.energy();
    }

    private static void same(Set<String> wrong, String what, double found, double expected) {
        if (Math.abs(found - expected) > 1e-4) wrong.add(what + ": " + found + ", not " + expected);
    }

    private static void same(Set<String> wrong, String what, ItemStack found, Item item, double count) {
        if (!found.is(item)) wrong.add(what + " gives " + found);
        same(wrong, what, found.getCount(), count);
    }

    /** Every stage with a full stack of iron: what goes in and out, at the end and in the middle. */
    @GameTest(batch = "plants", template = "arena_large", timeoutTicks = 200)
    public static void wholeStacksAreExact(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OrePlantBlockEntity plant = plant(helper, POS, Direction.NORTH, 1, 3, 2);
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertTrue(plant.formed(), "did not form: " + plant.missing());
            // Lane, ticks, water, acid, lubricant, sludge, aether, dust.
            int[][] table = {{0, 200, 0, 0, 64, 0, 76_800, 0}, {2, 600, 76_800, 0, 128, 9_600, 921_600, 192}, {1, 800, 0, 12_800, 128, 0, 896_000, 256}};
            for (int[] row : table) {
                supply(plant);
                Corruption.set(level, plant.getBlockPos(), 0);
                plant.items.setStackInSlot(row[0], raw(AetherMaterial.IRON, 64));
                Lane lane = plant.lane(row[0]);
                for (int t = 1; t <= row[1]; t++) {
                    helper.assertTrue(plant.work(level), "stops at " + t + ": " + lane.status());
                    if (t != 1 && t != 137 && t != row[1]) continue;
                    helper.assertValueEqual(OrePlantBlockEntity.WATER - plant.water.getFluidAmount(), part(row[2], t, row[1]), "water after " + t);
                    helper.assertValueEqual(OrePlantBlockEntity.ACID - plant.acids.get(0).getFluidAmount(), part(row[3], t, row[1]), "acid after " + t);
                    helper.assertValueEqual(OrePlantBlockEntity.LUBRICANT - plant.lubricant.getFluidAmount(), part(row[4], t, row[1]), "lubricant after " + t);
                    helper.assertValueEqual(plant.sludge.getFluidAmount(), part(row[5], t, row[1]), "sludge after " + t);
                    helper.assertValueEqual(OrePlantBlockEntity.ENERGY - plant.energy.stored(), part(row[6], t, row[1]), "aether after " + t);
                    if (t == row[1]) break;
                    helper.assertTrue(lane.held().getCount() == 64 && allResults(plant) == 0 && plant.items.getStackInSlot(row[0]).isEmpty(), "results or ore in the middle of a batch");
                }
                helper.assertFalse(lane.running() || plant.work(level), "goes on after the last tick");
                helper.assertValueEqual(plant.acids.get(1).getFluidAmount(), OrePlantBlockEntity.ACID, "the other acid");
                helper.assertValueEqual(results(plant, item(AetherMaterial.IRON, Form.DUST)), row[7], "dust");
                helper.assertValueEqual(results(plant, item(AetherMaterial.IRON, Form.CRUSHED)), row[0] == 0 ? 128 : 0, "crushed ore");
                helper.assertValueEqual(results(plant, item(AetherMaterial.CHROMIUM, Form.NUGGET)), row[0] == 1 ? 128 : 0, "chromium");
                helper.assertTrue(plant.comparatorLevel() > 1, "comparator");
                empty(plant);
            }
        }).thenSucceed();
    }

    private static int part(int total, int tick, int time) {
        return (int) ((long) total * tick / time);
    }

    /** Small and odd batches are rounded down, take as long as large ones, and ore blocks count like raw ore. */
    @GameTest(batch = "plants", template = "arena_large")
    public static void oddBatchesAreRoundedDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OrePlantBlockEntity plant = plant(helper, POS, Direction.EAST, 0, 3, 0);
        helper.startSequence().thenExecuteAfter(3, () -> {
            for (int count : new int[]{1, 3, 7}) {
                supply(plant);
                plant.items.setStackInSlot(1, new ItemStack(Items.DEEPSLATE_COPPER_ORE, count));
                int ticks = 0;
                while (plant.work(level)) ticks++;
                helper.assertValueEqual(ticks, 800, "ticks for " + count);
                helper.assertValueEqual(results(plant, item(AetherMaterial.COPPER, Form.DUST)), 4 * count, "dust from " + count);
                helper.assertValueEqual(results(plant, Items.GOLD_NUGGET), count / 2, "gold from " + count);
                helper.assertValueEqual(OrePlantBlockEntity.ENERGY - plant.energy.stored(), 14_000 * count, "aether for " + count);
                empty(plant);
            }
            // The world's settings apply to the whole batch at once.
            Preset before = AetherConfig.PRESET.get();
            try {
                AetherConfig.PRESET.set(Preset.RELAXED);
                plant.chooseStage(Stage.WASH);
                plant.items.setStackInSlot(1, raw(AetherMaterial.TIN, 5));
                finish(helper, plant);
                helper.assertValueEqual(results(plant, item(AetherMaterial.TIN, Form.DUST)), (int) (15 * Knob.SLURRY_YIELD.get()), "dust on Relaxed");
                empty(plant);
                supply(plant);
                plant.items.setStackInSlot(1, raw(AetherMaterial.TIN, 5));
                while (plant.work(level)) {}
                helper.assertValueEqual(plant.sludge.getFluidAmount(), (int) (750 * Knob.SLUDGE_AMOUNT.get()), "sludge on Relaxed");
            } finally {
                AetherConfig.PRESET.set(before);
            }
            empty(plant);
        }).thenSucceed();
    }

    // ---- Lanes ----

    /** Three batches of different ores at once, with different acids, all of which end up in the same slots. */
    @GameTest(batch = "plants", template = "arena_large")
    public static void lanesWorkSideBySide(GameTestHelper helper) {
        OrePlantBlockEntity plant = plant(helper, POS, Direction.SOUTH, 3, 3, 3);
        helper.startSequence().thenExecuteAfter(3, () -> {
            plant.items.setStackInSlot(0, raw(AetherMaterial.IRON, 64));
            plant.items.setStackInSlot(1, raw(AetherMaterial.AETHERIUM, 64));
            plant.items.setStackInSlot(2, raw(AetherMaterial.GOLD, 64));
            finish(helper, plant);
            helper.assertTrue(results(plant, item(AetherMaterial.IRON, Form.DUST)) == 256 && results(plant, item(AetherMaterial.AETHERIUM, Form.DUST)) == 256
                    && results(plant, item(AetherMaterial.GOLD, Form.DUST)) == 256 && results(plant, item(AetherMaterial.SILVER, Form.NUGGET)) == 64
                    && results(plant, item(AetherMaterial.CHROMIUM, Form.NUGGET)) == 128, "wrong results from three lanes");
            empty(plant);
        }).thenSucceed();
    }

    /** Room is kept free for each batch that has begun, so a lane that finds too little left does not begin. */
    @GameTest(batch = "plants", template = "arena_large")
    public static void lanesDoNotFightOverRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OrePlantBlockEntity plant = plant(helper, POS, Direction.WEST, 3, 3, 3);
        Item dust = item(AetherMaterial.IRON, Form.DUST);
        helper.startSequence().thenExecuteAfter(3, () -> {
            // Seven free slots: one batch of iron needs six.
            for (int i = 0; i < 11; i++) plant.items.setStackInSlot(OrePlantBlockEntity.LANES + i, new ItemStack(Items.DIRT, 64));
            for (int i = 0; i < 3; i++) plant.items.setStackInSlot(i, raw(AetherMaterial.IRON, 64));
            supply(plant);
            helper.assertTrue(plant.work(level), "nothing starts");
            long running = IntStream.range(0, 3).filter(i -> plant.lane(i).running()).count(), full = IntStream.range(0, 3).filter(i -> plant.lane(i).status() == Status.RESULTS_FULL).count();
            helper.assertTrue(running == 1 && full == 2, running + " lanes run and " + full + " wait");
            // Taking other things out while it runs does no harm.
            plant.items.setStackInSlot(OrePlantBlockEntity.LANES, ItemStack.EMPTY);
            finish(helper, plant);
            helper.assertValueEqual(results(plant, dust), 256, "dust from the only batch with room");
            int ore = 0;
            for (int i = 0; i < 3; i++) ore += plant.items.getStackInSlot(i).getCount() + plant.lane(i).held().getCount();
            helper.assertValueEqual(ore, 128, "ore left");
            for (int i = 0; i < OrePlantBlockEntity.OUTPUTS; i++) plant.items.setStackInSlot(OrePlantBlockEntity.LANES + i, ItemStack.EMPTY);
            finish(helper, plant);
            helper.assertValueEqual(results(plant, dust), 512, "dust from the other two");
            helper.assertValueEqual(results(plant, item(AetherMaterial.CHROMIUM, Form.NUGGET)), 256, "chromium from the other two");
            empty(plant);
        }).thenSucceed();
    }

    /** Takes one thing away after the other in the middle of a batch. Nothing may be used while it waits, and nothing be lost. */
    @GameTest(batch = "plants", template = "arena_large")
    public static void batchesPauseAndGoOn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OrePlantBlockEntity plant = plant(helper, POS, Direction.NORTH, 0, 2, 0);
        helper.startSequence().thenExecuteAfter(3, () -> {
            supply(plant);
            plant.items.setStackInSlot(1, raw(AetherMaterial.LEAD, 64));
            for (int i = 0; i < 100; i++) plant.work(level);
            for (int what = 0; what < 4; what++) {
                Status expected = List.of(Status.NO_WATER, Status.NO_LUBRICANT, Status.NO_AETHER, Status.SLUDGE_FULL).get(what);
                FluidStack water = plant.water.getFluid().copy(), oil = plant.lubricant.getFluid().copy(), mud = plant.sludge.getFluid().copy();
                int power = plant.energy.stored(), tick = plant.lane(1).tick();
                switch (expected) {
                    case NO_WATER -> plant.water.setFluid(FluidStack.EMPTY);
                    case NO_LUBRICANT -> plant.lubricant.setFluid(FluidStack.EMPTY);
                    case NO_AETHER -> plant.energy.set(1);
                    default -> plant.sludge.setFluid(ModFluids.SLUDGE.stack(OrePlantBlockEntity.SLUDGE));
                }
                // Lubricant is only due every few ticks.
                int more = 0;
                while (plant.work(level) && more < 10) more++;
                helper.assertValueEqual(plant.lane(1).status(), expected, "status");
                helper.assertTrue(plant.lane(1).tick() == tick + more && (expected == Status.NO_LUBRICANT || more == 0), "went on without " + expected);
                int[] now = {plant.water.getFluidAmount(), plant.lubricant.getFluidAmount(), plant.energy.stored(), plant.sludge.getFluidAmount()};
                for (int i = 0; i < 20; i++) helper.assertFalse(plant.work(level), "works while something is missing");
                helper.assertTrue(Arrays.equals(now, new int[]{plant.water.getFluidAmount(), plant.lubricant.getFluidAmount(), plant.energy.stored(), plant.sludge.getFluidAmount()}), "a waiting lane uses something");
                switch (expected) {
                    case NO_WATER -> plant.water.setFluid(water);
                    case NO_LUBRICANT -> plant.lubricant.setFluid(oil);
                    case NO_AETHER -> plant.energy.set(power);
                    default -> plant.sludge.setFluid(mud);
                }
            }
            while (plant.work(level)) {}
            helper.assertTrue(plant.water.getFluidAmount() == OrePlantBlockEntity.WATER - 76_800 && plant.lubricant.getFluidAmount() == OrePlantBlockEntity.LUBRICANT - 128
                    && plant.sludge.getFluidAmount() == 9_600 && plant.energy.stored() == OrePlantBlockEntity.ENERGY - 921_600, "sums after the pauses");
            helper.assertValueEqual(results(plant, item(AetherMaterial.LEAD, Form.DUST)), 192, "dust after the pauses");
            empty(plant);
        }).thenSucceed();
    }

    @GameTest(batch = "plants", template = "arena_large")
    public static void stagesFollowTheFluidsAndTheButton(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OrePlantBlockEntity plant = plant(helper, POS, Direction.NORTH, 0, 3, 0);
        Lane lane = plant.lane(1);
        helper.startSequence().thenExecuteAfter(3, () -> {
            for (int round = 0; round < 6; round++) {
                supply(plant);
                plant.items.setStackInSlot(1, raw(AetherMaterial.ZINC, 32));
                // 32 raw zinc need 6,400 mB of acid or 38,400 mB of water.
                plant.chooseStage(round == 4 ? Stage.CRUSH : round == 5 ? Stage.LEACH : null);
                if (round == 1 || round == 5) plant.acids.get(0).setFluid(round == 1 ? acid().stack(6_399) : FluidStack.EMPTY);
                if (round == 2 || round == 3) plant.acids.get(0).setFluid(FluidStack.EMPTY);
                if (round == 2) plant.water.setFluid(new FluidStack(Fluids.WATER, 38_399));
                if (round == 3) plant.lubricant.setFluid(FluidStack.EMPTY);
                boolean works = plant.work(level);
                if (round == 3) helper.assertTrue(!works && lane.status() == Status.NO_LUBRICANT && !lane.running(), "starts without lubricant");
                else if (round == 5) {
                    helper.assertTrue(!works && lane.status() == Status.NO_ACID && !lane.running(), "washes though only leaching is chosen");
                    // With the stage chosen, a little is enough to begin.
                    plant.acids.get(0).setFluid(acid().stack(400));
                    helper.assertTrue(plant.work(level) && lane.stage() == Stage.LEACH, "does not begin with some acid");
                    while (plant.work(level)) {}
                    helper.assertTrue(lane.status() == Status.NO_ACID && lane.running(), "does not wait for more acid: " + lane.status());
                } else helper.assertTrue(works && lane.stage() == (round == 0 ? Stage.LEACH : round == 1 ? Stage.WASH : Stage.CRUSH), "round " + round + " does " + lane.stage());
                finish(helper, plant);
                empty(plant);
            }
            plant.chooseStage(null);

            // Waiting for a full stack.
            plant.setWaitForFull(true);
            supply(plant);
            plant.items.setStackInSlot(1, raw(AetherMaterial.ZINC, 10));
            for (int i = 0; i < 150; i++) helper.assertFalse(plant.work(level), "does not wait");
            helper.assertValueEqual(lane.status(), Status.NOT_FULL, "status");
            plant.items.setStackInSlot(1, raw(AetherMaterial.ZINC, 11));
            for (int i = 0; i < Lane.PATIENCE; i++) helper.assertFalse(plant.work(level), "new ore does not make it wait longer");
            helper.assertTrue(plant.work(level) && lane.held().getCount() == 11, "waits for ever");
            finish(helper, plant);
            plant.items.setStackInSlot(1, raw(AetherMaterial.ZINC, 64));
            supply(plant);
            helper.assertTrue(plant.work(level), "waits though the stack is full");
            finish(helper, plant);
            empty(plant);
        }).thenSucceed();
    }

    @GameTest(batch = "plants", template = "arena_large")
    public static void essencesAndUpgradesHelpAnOrePlant(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OrePlantBlockEntity plant = plant(helper, POS, Direction.NORTH, 3, 3, 0);
        Item dust = item(AetherMaterial.NICKEL, Form.DUST);
        helper.startSequence().thenExecuteAfter(3, () -> {
            plant.items.setStackInSlot(plant.essenceSlot(), new ItemStack(ModItems.essenceShard(Essence.TERRA)));
            helper.assertFalse(plant.items.isItemValid(plant.essenceSlot(), new ItemStack(ModItems.essenceShard(Essence.UMBRA))), "takes an essence of no use");
            // Two raw give eight dust, and a tenth of that is nothing, so no essence is spent.
            plant.items.setStackInSlot(0, raw(AetherMaterial.NICKEL, 2));
            finish(helper, plant);
            helper.assertTrue(results(plant, dust) == 8 && plant.essence.uses() == 0 && plant.items.getStackInSlot(plant.essenceSlot()).getCount() == 1, "an essence was wasted");
            empty(plant);
            plant.items.setStackInSlot(plant.essenceSlot(), new ItemStack(ModItems.essenceShard(Essence.TERRA)));
            for (int i = 0; i < 2; i++) plant.items.setStackInSlot(i, raw(AetherMaterial.NICKEL, 64));
            finish(helper, plant);
            helper.assertValueEqual(results(plant, dust), 2 * (256 + 25), "dust with Terra");
            helper.assertValueEqual(plant.essence.uses(), 2, "uses left after two batches at once");

            // The rest of the shard is used first, on two more batches.
            empty(plant);
            for (int i = 0; i < 2; i++) plant.items.setStackInSlot(i, raw(AetherMaterial.NICKEL, 5));
            finish(helper, plant);
            helper.assertTrue(results(plant, dust) == 44 && plant.essence.uses() == 0, "dust from the last of the shard: " + results(plant, dust));

            empty(plant);
            supply(plant);
            plant.items.setStackInSlot(plant.essenceSlot(), new ItemStack(ModItems.essenceShard(Essence.LUMEN)));
            plant.items.setStackInSlot(plant.firstUpgrade(), new ItemStack(ModItems.SPEED_UPGRADE.get(), 2));
            plant.items.setStackInSlot(0, raw(AetherMaterial.NICKEL, 10));
            int ticks = 0;
            while (plant.work(level)) ticks++;
            helper.assertValueEqual(ticks, 400, "ticks with two Speed Upgrades");
            helper.assertValueEqual(OrePlantBlockEntity.ENERGY - plant.energy.stored(), (int) Math.round(140_000 * 0.7 * 2.4 / 2), "aether with Lumen and two Speed Upgrades");
            empty(plant);

            // Crushing gains nothing from Terra, so a rest of it makes way for Lumen, but only when the batch really begins.
            CompoundTag rest = plant.essence.save();
            rest.putString("Essence", Essence.TERRA.id);
            rest.putInt("Uses", 3);
            plant.essence.load(rest);
            plant.chooseStage(Stage.CRUSH);
            plant.items.setStackInSlot(plant.essenceSlot(), new ItemStack(ModItems.essenceShard(Essence.LUMEN)));
            for (int i = 0; i < OrePlantBlockEntity.OUTPUTS; i++) plant.items.setStackInSlot(OrePlantBlockEntity.LANES + i, new ItemStack(Items.DIRT, 64));
            plant.items.setStackInSlot(0, raw(AetherMaterial.NICKEL, 10));
            supply(plant);
            helper.assertTrue(!plant.work(level) && plant.essence.uses() == 3 && plant.essence.essence() == Essence.TERRA, "Terra is given up without a batch");
            for (int i = 0; i < OrePlantBlockEntity.OUTPUTS; i++) plant.items.setStackInSlot(OrePlantBlockEntity.LANES + i, ItemStack.EMPTY);
            while (plant.work(level)) {}
            helper.assertTrue(plant.essence.uses() == 3 && plant.essence.essence() == Essence.LUMEN && plant.items.getStackInSlot(plant.essenceSlot()).isEmpty(), "Lumen did not take over");
            helper.assertValueEqual(OrePlantBlockEntity.ENERGY - plant.energy.stored(), 8_400, "aether for crushing with Lumen");
            empty(plant);
        }).thenSucceed();
    }

    // ---- Interrupted ----

    @GameTest(batch = "plants", template = "arena_large", timeoutTicks = 200)
    public static void brokenPlantsGiveTheOreBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Direction facing = Direction.NORTH;
        OrePlantBlockEntity plant = plant(helper, POS, facing, 3, 3, 3);
        Item raw = item(AetherMaterial.SILVER, Form.RAW), dust = item(AetherMaterial.SILVER, Form.DUST);
        BlockPos wall = OrePlantBlockEntity.PATTERN.positions(POS, facing, 0, 'W').getFirst();
        helper.startSequence().thenExecuteAfter(3, () -> {
            supply(plant);
            for (int i = 0; i < 3; i++) plant.items.setStackInSlot(i, raw(AetherMaterial.SILVER, 64));
            for (int i = 0; i < 799; i++) {
                plant.energy.set(OrePlantBlockEntity.ENERGY);
                plant.acids.get(0).setFluid(acid().stack(OrePlantBlockEntity.ACID));
                plant.work(level);
            }
            helper.assertTrue(plant.lane(0).tick() == 799 && plant.lane(2).tick() == 799 && allResults(plant) == 0, "not one tick before the end: " + plant.lane(0).tick());
            // New ore lies in one of the slots already, so only part of the old fits there again.
            plant.items.setStackInSlot(1, raw(AetherMaterial.SILVER, 40));
            // A rack less: only that lane is stopped.
            helper.setBlock(part(POS, facing, 2, 2), Blocks.AIR);
            plant.check();
            helper.assertTrue(plant.formed() && !plant.lane(2).running() && plant.items.getStackInSlot(2).getCount() == 64 && plant.lane(0).running(), "a lane goes on without its rack");
            plant.items.setStackInSlot(2, ItemStack.EMPTY);

            helper.setBlock(wall, Blocks.AIR);
            plant.check();
            helper.assertFalse(plant.formed() || plant.lane(0).running() || plant.lane(1).running(), "goes on with a hole in the wall");
            helper.assertValueEqual(plant.items.getStackInSlot(0).getCount(), 64, "ore back in the first slot");
            helper.assertValueEqual(plant.items.getStackInSlot(1).getCount(), 64, "ore back in the second slot");
            helper.assertValueEqual(dropped(helper, raw), 40, "ore that did not fit");
            helper.killAllEntities();
            helper.setBlock(wall, StructureContent.PLANT_CASING.get());
            plant.check();

            // Now the controller itself, with one lane at work and one waiting.
            supply(plant);
            plant.chooseStage(Stage.CRUSH);
            for (int i = 0; i < 50; i++) plant.work(level);
            helper.assertTrue(plant.lane(0).running() && plant.items.getStackInSlot(0).isEmpty(), "did not start again");
            plant.tanks().forEach(tank -> tank.setFluid(FluidStack.EMPTY));
            helper.setBlock(POS, Blocks.AIR);
            helper.assertValueEqual(dropped(helper, raw), 128, "ore dropped by the controller");
            helper.assertTrue(dropped(helper, dust) == 0 && dropped(helper, item(AetherMaterial.SILVER, Form.CRUSHED)) == 0, "results of unfinished batches");
            helper.killAllEntities();
        }).thenSucceed();
    }

    @GameTest(batch = "plants", template = "arena_large")
    public static void batchesAreSaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OrePlantBlockEntity plant = plant(helper, POS, Direction.NORTH, 0, 3, 2);
        var registries = level.registryAccess();
        helper.startSequence().thenExecuteAfter(3, () -> {
            supply(plant);
            plant.setWaitForFull(true);
            plant.items.setStackInSlot(1, raw(AetherMaterial.IRON, 64));
            for (int i = 0; i < 333; i++) plant.work(level);
            CompoundTag saved = plant.saveWithFullMetadata(registries);
            for (int i = 0; i < 100; i++) plant.work(level);
            plant.loadWithComponents(saved, registries);
            Lane lane = plant.lane(1);
            helper.assertTrue(plant.formed() && plant.waitsForFull() && plant.chosenStage() == null && lane.parts() == 3 && plant.lane(2).parts() == 2 && plant.lane(0).parts() == 0, "settings or shape were forgotten");
            helper.assertTrue(lane.held().getCount() == 64 && lane.tick() == 333 && lane.time() == 800 && lane.stage() == Stage.LEACH, "the batch was forgotten: " + lane.tick());
            helper.assertValueEqual(plant.water.getFluidAmount(), OrePlantBlockEntity.WATER, "water after loading");
            while (plant.work(level)) {}
            helper.assertTrue(plant.acids.get(0).getFluidAmount() == OrePlantBlockEntity.ACID - 12_800 && plant.energy.stored() == OrePlantBlockEntity.ENERGY - 896_000
                    && plant.lubricant.getFluidAmount() == OrePlantBlockEntity.LUBRICANT - 128, "sums after loading");
            helper.assertTrue(results(plant, item(AetherMaterial.IRON, Form.DUST)) == 256 && results(plant, item(AetherMaterial.CHROMIUM, Form.NUGGET)) == 128, "results after loading");
            empty(plant);

            // A data pack took the recipe away.
            supply(plant);
            plant.setWaitForFull(false);
            plant.items.setStackInSlot(1, raw(AetherMaterial.IRON, 64));
            for (int i = 0; i < 10; i++) plant.work(level);
            saved = plant.saveWithFullMetadata(registries);
            saved.getList("Lanes", Tag.TAG_COMPOUND).getCompound(1).putString("Recipe", "aetherworks:ore_plant/gone");
            plant.loadWithComponents(saved, registries);
            plant.lubricant.setFluid(FluidStack.EMPTY);
            helper.assertFalse(plant.work(level), "works by a recipe that is gone");
            helper.assertTrue(!lane.running() && plant.items.getStackInSlot(1).getCount() == 64 && allResults(plant) == 0, "the ore was not given back");

            // Clients learn what they draw, and nothing else.
            CompoundTag sent = plant.getUpdateTag(registries);
            helper.assertTrue(sent.contains("Look") && !sent.contains("Items") && !sent.contains("Lanes"), "sent to clients: " + sent.getAllKeys());
            empty(plant);
        }).thenSucceed();
    }

    /** The command copies the controller with its batch before it takes the old one away. */
    @GameTest(batch = "plants", template = "arena_large")
    public static void clonedOrePlantsKeepOneBatch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OrePlantBlockEntity plant = plant(helper, POS, Direction.NORTH, 0, 1, 0);
        supply(plant);
        plant.items.setStackInSlot(1, raw(AetherMaterial.IRON, 64));
        for (int i = 0; i < 10; i++) plant.work(level);
        BlockPos to = new BlockPos(2, 2, 2);
        BeltTests.clone(helper, POS, POS, to);
        OrePlantBlockEntity moved = helper.getBlockEntity(to);
        helper.assertBlockPresent(Blocks.AIR, POS);
        helper.assertValueEqual(dropped(helper, item(AetherMaterial.IRON, Form.RAW)), 0, "ore dropped as well");
        helper.assertValueEqual(moved.lane(1).held().getCount(), 64, "ore in the copy");
        // Nothing is around it there, so the batch ends.
        moved.check();
        helper.assertTrue(!moved.formed() && !moved.lane(1).running() && moved.items.getStackInSlot(1).getCount() == 64, "ore was not given back");
        empty(moved);
        helper.succeed();
    }

    // ---- Ports and screen ----

    @GameTest(batch = "plants", template = "arena_large")
    public static void orePlantPortsKeepThingsApart(GameTestHelper helper) {
        OrePlantBlockEntity plant = plant(helper, POS, Direction.NORTH, 1, 1, 1);
        ModFluids.Entry aqua = ModFluids.of(AetherMaterial.AQUA_AETHERIS);
        helper.startSequence().thenExecuteAfter(3, () -> {
            IFluidHandler in = plant.fluids(OrePlantBlockEntity.INPUT, null);
            helper.assertValueEqual(in.fill(new FluidStack(Fluids.WATER, 200_000), FluidAction.EXECUTE), OrePlantBlockEntity.WATER, "water taken");
            helper.assertValueEqual(in.fill(aqua.stack(10_000), FluidAction.EXECUTE), 10_000, "first acid taken");
            helper.assertValueEqual(in.fill(acid().stack(50_000), FluidAction.EXECUTE), OrePlantBlockEntity.ACID, "second acid taken");
            helper.assertValueEqual(in.fill(aqua.stack(10_000), FluidAction.EXECUTE), 6_000, "more of the first acid taken");
            helper.assertValueEqual(in.fill(aqua.stack(10), FluidAction.EXECUTE), 0, "acid taken by a full tank");
            helper.assertValueEqual(in.fill(OilFluids.LUBRICANT.stack(9_000), FluidAction.EXECUTE), OrePlantBlockEntity.LUBRICANT, "lubricant taken");
            helper.assertTrue(in.fill(OilFluids.NAPHTHA.stack(10), FluidAction.EXECUTE) == 0 && in.fill(ModFluids.SLUDGE.stack(10), FluidAction.EXECUTE) == 0, "takes what it cannot use");
            plant.sludge.setFluid(ModFluids.SLUDGE.stack(500));
            helper.assertTrue(in.drain(10, FluidAction.SIMULATE).isEmpty(), "an input port gives fluid");
            for (PortMode mode : List.of(PortMode.ALL, OrePlantBlockEntity.SLUDGE_ONLY)) {
                IFluidHandler out = plant.fluids(mode, null);
                helper.assertTrue(out.drain(10, FluidAction.SIMULATE).is(ModFluids.SLUDGE.source().get()) && out.drain(new FluidStack(Fluids.WATER, 10), FluidAction.SIMULATE).isEmpty(), mode.id() + " gives something else than sludge");
            }
            helper.assertValueEqual(plant.fluids(OrePlantBlockEntity.SLUDGE_ONLY, null).fill(new FluidStack(Fluids.WATER, 1), FluidAction.SIMULATE), 0, "water into a sludge port");

            // Items: 100 ore fill the first two lanes, and only results come out.
            empty(plant);
            ItemStack left = ItemHandlerHelper.insertItem(plant.items(OrePlantBlockEntity.INPUT, null), raw(AetherMaterial.IRON, 64), false);
            left.grow(ItemHandlerHelper.insertItem(plant.items(PortMode.ALL, null), raw(AetherMaterial.IRON, 36), false).getCount());
            helper.assertTrue(left.isEmpty() && plant.items.getStackInSlot(0).getCount() == 64 && plant.items.getStackInSlot(1).getCount() == 36, "ore was not taken");
            helper.assertFalse(ItemHandlerHelper.insertItem(plant.items(PortMode.ALL, null), new ItemStack(item(AetherMaterial.IRON, Form.DUST)), true).isEmpty(), "takes dust");
            helper.assertFalse(ItemHandlerHelper.insertItem(plant.items(OrePlantBlockEntity.RESULTS, null), raw(AetherMaterial.IRON, 1), true).isEmpty(), "ore into a port for results");
            plant.items.setStackInSlot(OrePlantBlockEntity.LANES + 5, new ItemStack(item(AetherMaterial.IRON, Form.DUST), 9));
            helper.assertTrue(plant.items(PortMode.ALL, null).extractItem(0, 64, true).isEmpty() && plant.items(OrePlantBlockEntity.INPUT, null).extractItem(1, 64, true).isEmpty(), "ore comes out again");
            helper.assertValueEqual(plant.items(OrePlantBlockEntity.RESULTS, null).extractItem(5, 64, false).getCount(), 9, "results through a port");
            empty(plant);
        }).thenSucceed();
    }

    /** Built across a chunk border, with real pipes and a chest on each side. */
    @GameTest(batch = "plants", template = "arena_large", timeoutTicks = 500)
    public static void orePlantsWorkAcrossAChunkBorder(GameTestHelper helper) {
        int border = 1;
        while ((helper.absolutePos(new BlockPos(border, 2, 8)).getX() & 15) != 0) border++;
        // Five blocks wide, and two more on each side for a pipe and a chest if there is room; those go to the back instead.
        BlockPos pos = new BlockPos(Math.clamp(border, 2, 14), 3, 13);
        Direction facing = Direction.SOUTH;
        OrePlantBlockEntity plant = build(helper, pos, facing, 1, 1, 1);
        helper.assertTrue(helper.absolutePos(pos.west(2)).getX() >> 4 != helper.absolutePos(pos.east(2)).getX() >> 4, "it stands in one chunk");
        BlockPos in = pos.offset(-1, 0, -4), out = pos.offset(1, 0, -4);
        for (BlockPos port : List.of(in, out)) {
            helper.setBlock(port, StructureContent.PLANT_PORT.get());
            helper.setBlock(port.north(), ModBlocks.ITEM_PIPE.get());
            helper.setBlock(port.north(2), Blocks.CHEST);
        }
        ChestBlockEntity from = helper.getBlockEntity(in.north(2)), to = helper.getBlockEntity(out.north(2));
        from.setItem(0, raw(AetherMaterial.TIN, 5));
        helper.startSequence().thenExecuteAfter(10, () -> {
            helper.assertTrue(plant.formed(), "did not form, missing " + plant.missing());
            supply(plant);
            plant.setWaitForFull(true);
            helper.<PortBlockEntity>getBlockEntity(in).setMode(OrePlantBlockEntity.INPUT);
            helper.<PortBlockEntity>getBlockEntity(out).setMode(OrePlantBlockEntity.RESULTS);
            helper.<PipeBlockEntity>getBlockEntity(in.north()).first().setMode(Direction.NORTH, Mode.EXTRACT);
            helper.<PipeBlockEntity>getBlockEntity(out.north()).first().setMode(Direction.SOUTH, Mode.EXTRACT);
        }).thenWaitUntil(() -> helper.assertValueEqual(to.countItem(item(AetherMaterial.TIN, Form.CRUSHED)), 10, "crushed ore in the chest")).thenExecute(() -> {
            helper.assertTrue(from.isEmpty() && allResults(plant) == 0 && plant.items.getStackInSlot(0).isEmpty() && !plant.lane(0).running(), "something is left over");
            helper.assertValueEqual(OrePlantBlockEntity.LUBRICANT - plant.lubricant.getFluidAmount(), 5, "lubricant used");
            empty(plant);
        }).thenSucceed();
    }

    @GameTest(batch = "plants", template = "arena_large")
    public static void theScreenShowsWhatIsThere(GameTestHelper helper) {
        OrePlantBlockEntity plant = plant(helper, POS, Direction.NORTH, 1, 1, 1);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.startSequence().thenExecuteAfter(3, () -> {
            supply(plant);
            OrePlantMenu menu = new OrePlantMenu(1, player.getInventory(), plant);
            helper.assertTrue(menu.energy() == OrePlantBlockEntity.ENERGY && menu.fluid(0).getAmount() == OrePlantBlockEntity.WATER && menu.fluid(4).isEmpty() && menu.formed(), "numbers above 16 bits");
            Stage[] order = {Stage.CRUSH, Stage.WASH, Stage.LEACH, null};
            for (Stage stage : order) {
                menu.clickMenuButton(player, OrePlantMenu.NEXT_STAGE);
                helper.assertTrue(plant.chosenStage() == stage && menu.chosenStage() == stage, "the button chose " + plant.chosenStage() + ", not " + stage);
            }
            menu.clickMenuButton(player, OrePlantMenu.PREVIOUS_STAGE);
            helper.assertTrue(plant.chosenStage() == Stage.LEACH, "backwards");
            plant.chooseStage(null);
            menu.clickMenuButton(player, OrePlantMenu.WAIT);
            helper.assertTrue(plant.waitsForFull() && menu.waitsForFull(), "the button for full stacks does nothing");
            menu.clickMenuButton(player, OrePlantMenu.WAIT);
            menu.clickMenuButton(player, 0);
            helper.assertTrue(plant.water.isEmpty() && !menu.clickMenuButton(player, 99), "button 0 does not empty the water tank");

            // Shift-clicks: ore to the lanes, upgrades and shards to the tab, results to the player.
            player.getInventory().setItem(9, raw(AetherMaterial.IRON, 64));
            player.getInventory().setItem(10, new ItemStack(ModItems.SPEED_UPGRADE.get(), 3));
            player.getInventory().setItem(11, new ItemStack(ModItems.essenceShard(Essence.LUMEN), 2));
            int first = plant.essenceSlot() + 1;
            for (int i = 0; i < 3; i++) menu.quickMoveStack(player, first + i);
            helper.assertTrue(plant.items.getStackInSlot(0).getCount() == 64 && plant.items.getStackInSlot(plant.firstUpgrade()).getCount() == 2 && plant.items.getStackInSlot(plant.essenceSlot()).getCount() == 2, "shift-click");
            plant.work(helper.getLevel());
            helper.assertTrue(menu.held(0).getCount() == 64 && menu.held(0).is(item(AetherMaterial.IRON, Form.RAW)) && menu.status(0) == Status.WORKING && menu.progress(0) > 0, "the batch is not shown");
            plant.items.setStackInSlot(OrePlantBlockEntity.LANES, new ItemStack(Items.IRON_NUGGET, 7));
            menu.quickMoveStack(player, OrePlantBlockEntity.LANES);
            helper.assertValueEqual(player.getInventory().countItem(Items.IRON_NUGGET), 7, "results taken");
            helper.assertFalse(menu.getSlot(OrePlantBlockEntity.LANES).mayPlace(raw(AetherMaterial.IRON, 1)), "ore goes into the results");
            plant.items.setStackInSlot(0, raw(AetherMaterial.IRON, 1));
            empty(plant);
        }).thenSucceed();
    }

    private PlantTests() {}
}
