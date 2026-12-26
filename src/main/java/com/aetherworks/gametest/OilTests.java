package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.node.Essence;
import com.aetherworks.oil.LeySounderItem;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.OilField;
import com.aetherworks.oil.OilField.Kind;
import com.aetherworks.oil.OilFieldData;
import com.aetherworks.oil.OilFields;
import com.aetherworks.oil.OilPlantBlockEntity.Status;
import com.aetherworks.oil.OilTank;
import com.aetherworks.oil.PumpjackBlockEntity;
import com.aetherworks.oil.refinery.FlareBlock;
import com.aetherworks.oil.refinery.RefineryBlockEntity;
import com.aetherworks.oil.refinery.RefiningRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.PlantBlockEntity;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.PortBlockEntity;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import com.aetherworks.config.Preset;
import com.aetherworks.network.PipeNetworks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Oil fields, pumpjacks and refineries. Most call a plant's work themselves, many times in one tick, so that nothing around
 * them can get in between. Controllers stand at the same place of every arena, which puts each in a chunk of its own.
 */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class OilTests {
    private static final BlockPos POS = new BlockPos(8, 2, 8);

    // ---- Fields ----

    private static List<OilField> cells(long seed, String dimension, double frequency, int side) {
        List<OilField> found = new ArrayList<>();
        for (int x = -side / 2; x < side / 2; x++) for (int z = -side / 2; z < side / 2; z++) {
            OilField field = OilFields.roll(seed, dimension, x, z, frequency, (bx, bz) -> 1);
            if (field == null) continue;
            int cx = x, cz = z;
            if (!field.chunks().allMatch(c -> Math.floorDiv(c.x, OilFields.CELL) == cx && Math.floorDiv(c.z, OilFields.CELL) == cz)) throw new IllegalStateException(field + " leaves its cell");
            if (field.reserve() < 1_400_000 || field.reserve() > 10_400_000 || field.flow() < 3 || field.flow() > 10 || field.depth() < 40 || field.depth() > 90) throw new IllegalStateException("odd " + field);
            found.add(field);
        }
        return found;
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void fieldsComeFromTheSeed(GameTestHelper helper) {
        List<OilField> fields = cells(1234, "minecraft:overworld", 1, 100);
        helper.assertValueEqual(cells(1234, "minecraft:overworld", 1, 100), fields, "fields of the same seed");
        helper.assertFalse(cells(1235, "minecraft:overworld", 1, 100).equals(fields), "another seed gives the same fields");
        helper.assertFalse(cells(1234, "aetherworks:elsewhere", 1, 100).equals(fields), "another dimension gives the same fields");
        helper.assertTrue(fields.size() > 2700 && fields.size() < 3300, fields.size() + " fields in 10,000 cells, not about 3,000");
        long briny = fields.stream().filter(f -> f.kind() == Kind.BRINY).count(), gassy = fields.stream().filter(f -> f.kind() == Kind.GASSY).count();
        helper.assertTrue(briny > 350 && briny < 550 && gassy > 620 && gassy < 880, briny + " briny and " + gassy + " gassy");
        List<OilField> fewer = cells(1234, "minecraft:overworld", 0.75, 100);
        helper.assertTrue(fewer.size() < fields.size() && fields.containsAll(fewer), "a lower frequency moves fields");
        helper.assertTrue(OilFields.roll(1234, "a", 0, 0, 10, (x, z) -> 0) == null, "oil where the biome has none");
        helper.succeed();
    }

    private static OilField small(GameTestHelper helper, BlockPos pos, Kind kind, long buckets, float flow, int depth) {
        ChunkPos chunk = new ChunkPos(helper.absolutePos(pos));
        return new OilField(chunk.x, chunk.z, 0, kind, buckets * 1000, flow, depth);
    }

    /** What the sounder shows is what the code knows, and looking for it loads nothing. */
    @GameTest(template = "arena_large")
    public static void surveysTellTheTruth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OilFieldData data = OilFieldData.of(level);
        OilField field = small(helper, POS, Kind.GASSY, 5000, 7, 60);
        data.replace(field).take(1_000_000);
        var near = LeySounderItem.survey(level, Vec3.atCenterOf(helper.absolutePos(POS)));
        var first = near.fields().getFirst();
        int reserve = (int) (field.reserve() * Knob.OIL_RESERVE.get() / 1000);
        helper.assertTrue(first.x() == field.x() && first.z() == field.z() && first.kind() == Kind.GASSY && first.depth() == 60, "the nearest is " + first);
        helper.assertTrue(first.reserve() == reserve && first.left() == reserve - 1000 && first.wells() == 0, "amounts " + first);
        // A new well with no upgrades must give the flow that the map shows, also where machines are faster.
        Preset preset = AetherConfig.PRESET.get();
        try {
            for (Preset each : List.of(Preset.RELAXED, Preset.CHALLENGING, Preset.HARDCORE)) {
                AetherConfig.PRESET.set(each);
                double flow = 7 * Knob.OIL_FLOW.forPreset(each) * Upgrades.speedFactor(0, false, false);
                near(helper, LeySounderItem.survey(level, Vec3.atCenterOf(helper.absolutePos(POS))).fields().getFirst().flow(), flow, 0.051, "flow with the preset " + each);
            }
        } finally {
            AetherConfig.PRESET.set(preset);
        }
        helper.assertTrue(near.fields().stream().allMatch(f -> data.at(new ChunkPos(f.x(), f.z())) != null), "a field on the map was not written down");

        // Far from everything, somewhere with no field on the map but one further out.
        ChunkPos from = null;
        for (int i = 0; i < 5000 && from == null; i++) {
            ChunkPos at = new ChunkPos(10_000 + i * 5, 10_000);
            if (OilFields.near(level, at, LeySounderItem.RANGE).isEmpty() && !OilFields.near(level, at, LeySounderItem.FAR_RANGE).isEmpty()) from = at;
        }
        helper.assertTrue(from != null, "every place has oil or none");
        int written = data.all().size();
        var far = LeySounderItem.survey(level, new Vec3(from.getMiddleBlockX(), 64, from.getMiddleBlockZ()));
        OilField nearest = OilFields.near(level, from, LeySounderItem.FAR_RANGE).getFirst();
        double distance = 16 * Math.hypot(nearest.x() - from.x, nearest.z() - from.z);
        helper.assertTrue(far.fields().isEmpty() && Math.abs(far.distance() - distance) <= 2, "points " + far.distance() + " blocks, not " + distance);
        helper.assertValueEqual(data.all().size(), written, "fields written down by a sounding that shows none");
        helper.assertFalse(level.getChunkSource().hasChunk(from.x, from.z) || level.getChunkSource().hasChunk(nearest.x(), nearest.z()), "sounding loads chunks");
        helper.succeed();
    }

    /** Asked for the middle of a field that the seed made, far away, and for the chunk next to it. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void seepsMarkTheMiddleOfAField(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // The test world is kept from run to run, so each looks somewhere else.
        RandomSource random = RandomSource.create();
        OilField field = OilFields.near(level, new ChunkPos(20_000 + random.nextInt(20_000), 20_000 + random.nextInt(20_000)), 40).getFirst();
        ChunkPos middle = new ChunkPos(field.x(), field.z()), beside = new ChunkPos(field.x() + 1, field.z());
        var generator = level.getChunkSource().getGenerator();
        // The test world is flat and skips this step of making land, so what ordinary land would do is done by hand.
        var seep = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getHolderOrThrow(ResourceKey.create(Registries.PLACED_FEATURE, Aetherworks.id("oil_seep")));
        var steps = level.registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS).getGenerationSettings().features();
        helper.assertTrue(steps.get(GenerationStep.Decoration.LOCAL_MODIFICATIONS.ordinal()).contains(seep), "plains have no seeps");
        for (ChunkPos chunk : List.of(middle, beside)) {
            level.getChunk(chunk.x, chunk.z);
            int before = tarSand(level, chunk);
            boolean placed = seep.value().place(level, generator, random, chunk.getWorldPosition());
            int found = tarSand(level, chunk);
            if (chunk == beside) helper.assertTrue(!placed && found == 0 && before == 0, "tar sand beside the middle: " + found);
            else helper.assertTrue(placed && found - before >= 12 && found - before <= 24, found - before + " tar sand above the middle");
        }
        helper.succeed();
    }

    /** On the surface. The world may have placed its own there already. */
    private static int tarSand(ServerLevel level, ChunkPos chunk) {
        int found = 0;
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++)
            if (level.getBlockState(new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1, z)).is(OilContent.TAR_SAND)) found++;
        return found;
    }

    @GameTest(template = "arena")
    public static void soundersAreChargedAndNeedIt(GameTestHelper helper) {
        ItemStack sounder = new ItemStack(OilContent.LEY_SOUNDER.get());
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, sounder);
        helper.assertFalse(sounder.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "an empty sounder works");
        var energy = sounder.getCapability(Capabilities.EnergyStorage.ITEM);
        for (int i = 0; i < 3; i++) helper.assertValueEqual(energy.receiveEnergy(1_000_000, false), LeySounderItem.CHARGE_RATE, "aether taken at once");
        helper.assertTrue(sounder.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction() && player.isUsingItem(), "a charged sounder does not work");
        helper.succeed();
    }

    @GameTest(template = "arena_large")
    public static void fieldsAreSaved(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        OilFieldData data = new OilFieldData();
        OilField field = new OilField(40, -7, 2, Kind.BRINY, 4_000_000, 4.5f, 77);
        data.keep(field).take(123_456);
        OilFieldData loaded = OilFieldData.load(data.save(new net.minecraft.nbt.CompoundTag(), registries), registries);
        var stock = loaded.at(new ChunkPos(42, -7));
        helper.assertTrue(stock != null && stock.field.equals(field) && stock.reserve() - stock.left() == 123_456, "the field was not kept: " + loaded.all().size());
        helper.assertTrue(loaded.at(new ChunkPos(43, -7)) == null, "the field grew");
        helper.assertTrue(loaded.keep(field) == stock, "written down twice");
        // The last oil goes to one well only.
        stock.setLeft(5);
        helper.assertTrue(stock.take(3) == 3 && stock.take(3) == 2 && stock.take(3) == 0 && stock.pressure() == 0, "more was taken than was left");
        helper.succeed();
    }

    // ---- Pumpjack ----

    /** Only a few structures are looked at in each tick, and with many tests at once a new one may have to wait. */
    private static <T extends PlantBlockEntity> T checked(GameTestHelper helper, BlockPos pos) {
        T plant = helper.getBlockEntity(pos);
        plant.check();
        return plant;
    }

    /** The three blocks behind the wellhead and the post, then the wellhead itself. */
    private static PumpjackBlockEntity pumpjack(GameTestHelper helper, BlockPos pos, Direction facing) {
        for (char letter : new char[]{'C', 'S', 'P'}) for (BlockPos at : PumpjackBlockEntity.PATTERN.positions(pos, facing, 0, letter))
            helper.setBlock(at, letter == 'P' ? StructureContent.PLANT_PORT.get() : StructureContent.PLANT_CASING.get());
        helper.setBlock(pos, OilContent.PUMPJACK.get().defaultBlockState().setValue(PlantControllerBlock.FACING, facing));
        return checked(helper, pos);
    }

    private static ItemStack pipes(int count) {
        return new ItemStack(OilContent.WELL_PIPE.get(), count);
    }

    /** Works until the well is finished, with as much aether and as many pipes as it takes. */
    private static void drill(GameTestHelper helper, PumpjackBlockEntity jack) {
        ServerLevel level = helper.getLevel();
        jack.items.setStackInSlot(0, pipes(9));
        for (int i = 0; i < 2000 && jack.status() != Status.PUMPING; i++) {
            jack.energy.set(PumpjackBlockEntity.ENERGY);
            jack.work(level);
        }
        helper.assertValueEqual(jack.status(), Status.PUMPING, "status after drilling");
    }

    private static int oil(PumpjackBlockEntity jack) {
        return jack.crude.getFluidAmount() + jack.blight.getFluidAmount();
    }

    private static void near(GameTestHelper helper, double found, double expected, double error, String what) {
        helper.assertTrue(Math.abs(found - expected) <= error, what + ": " + found + ", not " + expected);
    }

    @GameTest(template = "arena_large")
    public static void pumpjacksFormInAllDirections(GameTestHelper helper) {
        var sequence = helper.startSequence();
        for (Direction facing : Direction.Plane.HORIZONTAL) sequence.thenExecute(() -> pumpjack(helper, POS, facing)).thenExecuteAfter(5, () -> {
            PumpjackBlockEntity jack = helper.getBlockEntity(POS);
            helper.assertTrue(jack.formed(), "does not form facing " + facing + ", missing " + jack.missing());
            helper.setBlock(POS.above(2), Blocks.STONE);
            helper.assertFalse(jack.missing().isEmpty(), "the beam goes through stone");
            for (BlockPos at : BlockPos.betweenClosed(POS.offset(-4, 0, -4), POS.offset(4, 3, 4))) helper.setBlock(at.immutable(), Blocks.AIR);
            helper.killAllEntities();
        });
        sequence.thenSucceed();
    }

    @GameTest(template = "arena_large")
    public static void drillingUsesPipesAndGivesThemBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OilFieldData.of(level).replace(small(helper, POS, Kind.PLAIN, 5000, 5, 45));
        PumpjackBlockEntity jack = pumpjack(helper, POS, Direction.NORTH);
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertTrue(jack.formed(), "did not form");
            jack.energy.set(0);
            jack.items.setStackInSlot(0, ItemStack.EMPTY);
            helper.assertTrue(!jack.work(level) && jack.status() == Status.NO_AETHER, "drills without aether");
            jack.energy.set(PumpjackBlockEntity.ENERGY);
            helper.assertTrue(!jack.work(level) && jack.status() == Status.NO_PIPE && jack.energy.stored() == PumpjackBlockEntity.ENERGY, "drills without pipes");

            jack.items.setStackInSlot(0, pipes(2));
            int ticks = 0;
            while (jack.work(level) && ticks < 1000) ticks++;
            int each = Knob.ENERGY_USE.scale(200), wanted = (int) Math.round(200 / Knob.MACHINE_SPEED.get());
            near(helper, ticks, wanted, 1, "ticks for 20 metres");
            helper.assertTrue(jack.depth() == 20 && jack.pipes() == 2 && jack.status() == Status.NO_PIPE, jack.depth() + " metres with 2 pipes");
            helper.assertValueEqual(PumpjackBlockEntity.ENERGY - jack.energy.stored(), ticks * each, "aether for 20 metres");

            // Saved in the middle of the job.
            jack.items.setStackInSlot(0, pipes(9));
            for (int i = 0; i < 15; i++) jack.work(level);
            var registries = level.registryAccess();
            PumpjackBlockEntity loaded = (PumpjackBlockEntity) BlockEntity.loadStatic(jack.getBlockPos(), jack.getBlockState(), jack.saveWithFullMetadata(registries), registries);
            helper.assertTrue(loaded.formed() && loaded.depth() == jack.depth() && loaded.pipes() == 3 && loaded.items.getStackInSlot(0).getCount() == 8, "the well was forgotten");

            for (int i = 0; i < 1000 && jack.status() != Status.PUMPING; i++) {
                jack.energy.set(PumpjackBlockEntity.ENERGY);
                jack.work(level);
            }
            helper.assertTrue(jack.depth() == 45 && jack.pipes() == 5 && jack.items.getStackInSlot(0).getCount() == 6, jack.pipes() + " pipes for 45 metres");
            helper.assertTrue(jack.comparatorLevel() >= 14, "comparator " + jack.comparatorLevel());
            helper.setBlock(POS, Blocks.AIR);
            helper.assertItemEntityCountIs(OilContent.WELL_PIPE.get(), POS, 3, 11);
            helper.killAllEntities();
        }).thenSucceed();
    }

    @GameTest(template = "arena_large")
    public static void nothingHappensWithoutOil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Whether the arena has oil is up to the seed of the test world, so this goes to the first chunk without any, far from every arena.
        ChunkPos chunk = new ChunkPos(helper.absolutePos(POS).offset(-4096, 0, 0));
        while (OilFields.at(level, chunk) != null) chunk = new ChunkPos(chunk.x - 1, chunk.z);
        level.getChunk(chunk.x, chunk.z);
        BlockPos pos = chunk.getMiddleBlockPosition(200).subtract(helper.absolutePos(BlockPos.ZERO));
        PumpjackBlockEntity jack = pumpjack(helper, pos, Direction.NORTH);
        helper.assertTrue(jack.formed() && new ChunkPos(jack.getBlockPos()).equals(chunk), "did not form in " + chunk + ", missing " + jack.missing());
        jack.energy.set(1000);
        jack.items.setStackInSlot(0, pipes(1));
        helper.assertTrue(!jack.work(level) && jack.status() == Status.NO_OIL, "drills with no oil below: " + jack.status());
        helper.assertTrue(jack.items.getStackInSlot(0).getCount() == 1 && jack.energy.stored() == 1000 && jack.comparatorLevel() == 0, "something was used");
        jack.clearContent();
        remove(helper, PumpjackBlockEntity.PATTERN, pos, Direction.NORTH, 0, "CSP");
        helper.succeed();
    }

    /** Takes away what was built outside the arena, where nothing else would. */
    private static void remove(GameTestHelper helper, FixedPattern pattern, BlockPos controller, Direction facing, int repeats, String letters) {
        helper.setBlock(controller, Blocks.AIR);
        for (char letter : letters.toCharArray()) pattern.positions(controller, facing, repeats, letter).forEach(at -> helper.setBlock(at, Blocks.AIR));
    }

    /** A thousand ticks give what the formula says, to the millibucket, and the field loses exactly that. */
    @GameTest(template = "arena_large")
    public static void outputFollowsTheFormula(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var stock = OilFieldData.of(level).replace(small(helper, POS, Kind.BRINY, 20, 7.3f, 40));
        PumpjackBlockEntity jack = pumpjack(helper, POS, Direction.EAST);
        helper.startSequence().thenExecuteAfter(3, () -> {
            Corruption.set(level, jack.getBlockPos(), 0);
            drill(helper, jack);
            jack.tanks().forEach(tank -> tank.drain(Integer.MAX_VALUE, FluidAction.EXECUTE));
            // Leftovers from before are less than 1 mB of each.
            long before = stock.left();
            double oil = 0, brine = 0;
            for (int i = 0; i < 1000; i++) {
                double p = stock.pressure(), salty = Math.max(0.3f, 0.6 * (1 - p)), liquid = 7.3f * Knob.OIL_FLOW.get() * (0.25 + 0.75 * p) * jack.speedFactor();
                oil += liquid * (1 - salty);
                brine += liquid * salty;
                jack.energy.set(PumpjackBlockEntity.ENERGY);
                helper.assertTrue(jack.work(level), "stopped: " + jack.status());
            }
            near(helper, jack.crude.getFluidAmount(), oil, 1.5, "oil");
            near(helper, jack.brine.getFluidAmount(), brine, 1.5, "brine");
            near(helper, jack.gas.getFluidAmount(), oil * 0.1, 1.5, "gas");
            if (AetherConfig.OIL_DEPLETES.get()) helper.assertValueEqual(before - stock.left(), (long) jack.crude.getFluidAmount(), "oil taken from the field");
        }).thenSucceed();
    }

    @GameTest(template = "arena_large")
    public static void emptyFieldsStillTrickle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var stock = OilFieldData.of(level).replace(small(helper, POS, Kind.PLAIN, 1000, 10, 40));
        PumpjackBlockEntity jack = pumpjack(helper, POS, Direction.SOUTH);
        helper.startSequence().thenExecuteAfter(3, () -> {
            Corruption.set(level, jack.getBlockPos(), 0);
            drill(helper, jack);
            jack.crude.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            stock.setLeft(100);
            for (int i = 0; i < 400; i++) {
                jack.energy.set(PumpjackBlockEntity.ENERGY);
                jack.work(level);
            }
            helper.assertTrue(stock.left() == 0 && stock.pressure() == 0 && jack.comparatorLevel() == 1, "left " + stock.left() + ", comparator " + jack.comparatorLevel());
            int had = jack.crude.getFluidAmount(), salt = jack.brine.getFluidAmount();
            for (int i = 0; i < 500; i++) {
                jack.energy.set(PumpjackBlockEntity.ENERGY);
                jack.work(level);
            }
            double liquid = 500 * 10 * 0.1 * Knob.OIL_FLOW.get() * jack.speedFactor();
            near(helper, jack.crude.getFluidAmount() - had, liquid * 0.4, 1, "trickle of oil");
            near(helper, jack.brine.getFluidAmount() - salt, liquid * 0.6, 1, "trickle of brine");

            boolean depletes = AetherConfig.OIL_DEPLETES.get();
            AetherConfig.OIL_DEPLETES.set(false);
            try {
                jack.energy.set(PumpjackBlockEntity.ENERGY);
                had = jack.crude.getFluidAmount();
                for (int i = 0; i < 10; i++) jack.work(level);
                near(helper, jack.crude.getFluidAmount() - had, 100 * Knob.OIL_FLOW.get() * jack.speedFactor(), 1, "oil from a field that never runs dry");
                helper.assertValueEqual(stock.left(), 0L, "oil left in a field that is not used up");
            } finally {
                AetherConfig.OIL_DEPLETES.set(depletes);
            }
        }).thenSucceed();
    }

    /** One, two and three wells give 1, 1.5 and 1.75 times the flow, and a full one leaves its share to the rest. */
    @GameTest(template = "arena_large")
    public static void wellsShareAField(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // One field below every chunk that the arena can touch.
        ChunkPos middle = new ChunkPos(helper.absolutePos(POS));
        var stock = OilFieldData.of(level).replace(new OilField(middle.x, middle.z, 0, Kind.PLAIN, 9_000_000, 8, 40));
        // All wellheads in the same chunk. A row of three needs five blocks, and one side or the other has them.
        int step = (helper.absolutePos(POS).getX() & 15) <= 11 ? 2 : -2;
        List<PumpjackBlockEntity> jacks = new ArrayList<>();
        for (int i = 0; i < 3; i++) jacks.add(pumpjack(helper, POS.offset(i * step, 0, 0), Direction.NORTH));
        helper.startSequence().thenExecuteAfter(3, () -> {
            Corruption.set(level, jacks.getFirst().getBlockPos(), 0);
            double[] flow = {1, 1.5, 1.75};
            for (int count = 1; count <= 3; count++) {
                drill(helper, jacks.get(count - 1));
                List<PumpjackBlockEntity> working = jacks.subList(0, count);
                working.forEach(jack -> jack.work(level));
                working.forEach(jack -> jack.crude.drain(Integer.MAX_VALUE, FluidAction.EXECUTE));
                for (int i = 0; i < 100; i++) for (PumpjackBlockEntity jack : working) {
                    jack.energy.set(PumpjackBlockEntity.ENERGY);
                    jack.work(level);
                }
                int total = working.stream().mapToInt(OilTests::oil).sum();
                // The field is still nearly full, so its pressure hardly matters.
                near(helper, total, 800 * flow[count - 1] * Knob.OIL_FLOW.get() * jacks.getFirst().speedFactor(), 8, "oil from " + count + " wells");
                helper.assertValueEqual(stock.wells(level.getGameTime()), count, "wells");
            }
            for (int i = 1; i < 3; i++) jacks.get(i).crude.fill(OilFluids.CRUDE_OIL.stack(PumpjackBlockEntity.TANK), FluidAction.EXECUTE);
        }).thenExecuteAfter(45, () -> {
            jacks.getFirst().crude.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            jacks.getFirst().energy.set(PumpjackBlockEntity.ENERGY);
            jacks.getFirst().work(level);
            helper.assertValueEqual(stock.wells(level.getGameTime()), 1, "wells while two are full");
        }).thenSucceed();
    }

    @GameTest(template = "arena_large")
    public static void fullTanksStopAPumpjack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var stock = OilFieldData.of(level).replace(small(helper, POS, Kind.GASSY, 5000, 10, 40));
        PumpjackBlockEntity jack = pumpjack(helper, POS, Direction.NORTH);
        helper.startSequence().thenExecuteAfter(3, () -> {
            Corruption.set(level, jack.getBlockPos(), 0);
            drill(helper, jack);
            for (OilTank tank : List.of(jack.crude, jack.brine)) {
                ModFluids.Entry fluid = tank == jack.crude ? OilFluids.CRUDE_OIL : OilFluids.BRINE;
                tank.fill(fluid.stack(PumpjackBlockEntity.TANK), FluidAction.EXECUTE);
                jack.energy.set(5000);
                long left = stock.left();
                helper.assertTrue(!jack.work(level) && jack.status() == Status.FULL, "goes on with a full tank of " + fluid.id());
                helper.assertTrue(jack.energy.stored() == 5000 && stock.left() == left, "a stopped pumpjack uses something");
                tank.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            }
            // Gas is burnt instead.
            jack.gas.fill(OilFluids.PETROLEUM_GAS.stack(PumpjackBlockEntity.TANK), FluidAction.EXECUTE);
            for (int i = 0; i < 500; i++) {
                jack.energy.set(PumpjackBlockEntity.ENERGY);
                helper.assertTrue(jack.work(level), "stops for gas: " + jack.status());
            }
            helper.assertValueEqual(jack.gas.getFluidAmount(), PumpjackBlockEntity.TANK, "gas");
            helper.assertTrue(!Corruption.enabled() || Corruption.get(level, jack.getBlockPos()) > 0.5f, "no corruption");
        }).thenSucceed();
    }

    @GameTest(template = "arena_large")
    public static void corruptedLandGivesBlightOil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OilFieldData.of(level).replace(small(helper, POS, Kind.PLAIN, 5000, 10, 40));
        PumpjackBlockEntity jack = pumpjack(helper, POS, Direction.NORTH);
        helper.startSequence().thenExecuteAfter(3, () -> {
            Corruption.set(level, jack.getBlockPos(), 0);
            drill(helper, jack);
            int crude = jack.crude.getFluidAmount();
            Corruption.set(level, jack.getBlockPos(), 600);
            try {
                for (int i = 0; i < 50; i++) jack.work(level);
            } finally {
                Corruption.set(level, jack.getBlockPos(), 0);
            }
            helper.assertTrue(jack.crude.getFluidAmount() == crude && jack.blight.getFluidAmount() > 300, "blight oil: " + jack.blight.getFluidAmount());
            helper.assertTrue(jack.blight.getFluid().is(OilFluids.BLIGHT_OIL.source().get()), "not blight oil");
            // So that nothing is spilt here afterwards.
            jack.blight.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
        }).thenSucceed();
    }

    /** Terra takes a quarter less from the field for the same oil, Gale and lubricant make it faster. */
    @GameTest(template = "arena_large")
    public static void essencesAndLubricantHelpAPumpjack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var stock = OilFieldData.of(level).replace(small(helper, POS, Kind.PLAIN, 9000, 10, 40));
        PumpjackBlockEntity jack = pumpjack(helper, POS, Direction.WEST);
        helper.startSequence().thenExecuteAfter(3, () -> {
            Corruption.set(level, jack.getBlockPos(), 0);
            drill(helper, jack);
            helper.assertTrue(jack.items.insertItem(jack.essenceSlot(), new ItemStack(ModItems.essenceShard(Essence.TERRA)), false).isEmpty(), "takes no Terra");
            jack.work(level);
            helper.assertTrue(jack.essence.has(Effect.SPARING_FIELD), "Terra does nothing");
            jack.crude.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            long before = stock.left();
            for (int i = 0; i < 500; i++) {
                jack.energy.set(PumpjackBlockEntity.ENERGY);
                jack.work(level);
            }
            int plain = jack.crude.getFluidAmount();
            if (AetherConfig.OIL_DEPLETES.get()) near(helper, before - stock.left(), plain * 0.75, 1, "oil taken with Terra");

            jack.lubricant.fill(OilFluids.LUBRICANT.stack(100), FluidAction.EXECUTE);
            jack.crude.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            for (int i = 0; i < 500; i++) {
                jack.energy.set(PumpjackBlockEntity.ENERGY);
                jack.work(level);
            }
            near(helper, jack.crude.getFluidAmount(), plain * 1.25, 15, "oil with lubricant");
            helper.assertValueEqual(jack.lubricant.getFluidAmount(), 75, "lubricant left after 25 seconds");
        }).thenSucceed();
    }

    /** What is left of a shard that can do nothing any more makes way for one that can, but is not thrown away for nothing. */
    @GameTest(template = "arena_large")
    public static void uselessEssencesMakeWay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var stock = OilFieldData.of(level).replace(small(helper, POS, Kind.PLAIN, 9000, 3, 40));
        PumpjackBlockEntity jack = pumpjack(helper, POS, Direction.WEST);
        Corruption.set(level, jack.getBlockPos(), 0);
        drill(helper, jack);
        ItemStack terra = new ItemStack(ModItems.essenceShard(Essence.TERRA)), gale = new ItemStack(ModItems.essenceShard(Essence.GALE));
        boolean depletes = AetherConfig.OIL_DEPLETES.get();
        AetherConfig.OIL_DEPLETES.set(true);
        try {
            jack.items.setStackInSlot(jack.essenceSlot(), terra.copy());
            pump(jack, level, 1);
            helper.assertTrue(jack.essence.has(Effect.SPARING_FIELD), "Terra does nothing");
            int uses = jack.essence.uses();
            helper.assertTrue(uses > 0, "one use from a shard");
            // Gale has to wait for its turn while Terra still helps.
            jack.items.setStackInSlot(jack.essenceSlot(), gale.copy());
            pump(jack, level, PumpjackBlockEntity.ESSENCE_TICKS);
            helper.assertTrue(jack.essence.has(Effect.SPARING_FIELD) && jack.essence.uses() == uses - 1, "Terra was thrown away while it helped");

            // More of the same is no reason to throw the old one away.
            jack.items.setStackInSlot(jack.essenceSlot(), terra.copy());
            stock.setLeft(0);
            pump(jack, level, PumpjackBlockEntity.ESSENCE_TICKS + 5);
            helper.assertTrue(jack.essence.uses() == uses - 1 && !jack.essence.has(Effect.SPARING_FIELD) && !jack.items.getStackInSlot(jack.essenceSlot()).isEmpty(), "Terra is used up on an empty field");
            jack.items.setStackInSlot(jack.essenceSlot(), gale.copy());
            pump(jack, level, 1);
            helper.assertTrue(jack.essence.has(Effect.FAST) && jack.essence.essence() == Essence.GALE && jack.items.getStackInSlot(jack.essenceSlot()).isEmpty(), "Gale waits behind Terra that does nothing");
            helper.assertValueEqual(jack.essence.uses(), uses, "uses of the new shard");
        } finally {
            AetherConfig.OIL_DEPLETES.set(depletes);
        }
        helper.succeed();
    }

    /** With room and aether for every tick. */
    private static void pump(PumpjackBlockEntity jack, ServerLevel level, int ticks) {
        for (int i = 0; i < ticks; i++) {
            jack.energy.set(PumpjackBlockEntity.ENERGY);
            jack.tanks().forEach(tank -> tank.drain(Integer.MAX_VALUE, FluidAction.EXECUTE));
            jack.work(level);
        }
    }

    /** Built across a chunk border, with real pipes and no help from the test but aether. In a batch of its own, because the oil field of its chunk may reach into the next arena. */
    @GameTest(batch = "oil_border", template = "arena_large", timeoutTicks = 200)
    public static void pumpjacksWorkAcrossAChunkBorder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int border = 1;
        while ((helper.absolutePos(new BlockPos(border, 2, 8)).getX() & 15) != 0) border++;
        boolean west = border >= 4;
        // The wellhead is on one side of the border and its port on the other, whichever way there is room. The arena is 17 blocks wide, so one of them always fits.
        BlockPos pos = new BlockPos(west ? Math.min(border + 1, 16) : border - 1, 2, 8);
        Direction facing = west ? Direction.EAST : Direction.WEST;
        BlockPos port = pos.relative(facing.getOpposite(), 3);
        // Pumpjacks that earlier tests left behind in this chunk would draw on the same field. Nothing else runs in this batch.
        for (var be : List.copyOf(level.getChunkAt(helper.absolutePos(pos)).getBlockEntities().values())) if (be instanceof PumpjackBlockEntity) level.setBlockAndUpdate(be.getBlockPos(), Blocks.AIR.defaultBlockState());
        var stock = OilFieldData.of(level).replace(small(helper, pos, Kind.PLAIN, 5000, 10, 40));
        PumpjackBlockEntity jack = pumpjack(helper, pos, facing);
        helper.assertTrue(helper.absolutePos(pos).getX() >> 4 != helper.absolutePos(port).getX() >> 4, "it stands in one chunk");
        helper.setBlock(port.north(), ModBlocks.FLUID_PIPE.get());
        helper.setBlock(port.north(2), ModBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(port.north(2));
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertTrue(jack.formed(), "did not form, missing " + jack.missing());
            helper.<PipeBlockEntity>getBlockEntity(port.north()).first().setMode(Direction.SOUTH, Mode.EXTRACT);
            PortBlockEntity way = helper.getBlockEntity(port);
            way.setMode(PumpjackBlockEntity.OIL);
            drill(helper, jack);
            jack.energy.set(PumpjackBlockEntity.ENERGY);
        }).thenExecuteAfter(100, () -> {
            helper.assertTrue(tank.tank.getFluid().is(OilFluids.CRUDE_OIL.source().get()), "no oil arrived");
            if (AetherConfig.OIL_DEPLETES.get()) helper.assertValueEqual(stock.reserve() - stock.left(), (long) (tank.tank.getFluidAmount() + jack.crude.getFluidAmount()), "oil altogether");
            helper.assertBlockProperty(pos, PlantControllerBlock.LIT, true);
        }).thenSucceed();
    }

    /** Its trays are not saved, so it has to count them before its first work and not whenever its turn comes. */
    @GameTest(template = "arena_tall")
    public static void loadedRefineriesWorkAtOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RefineryBlockEntity tower = refinery(helper, Direction.NORTH, true, tower(4));
        tower.crude.fill(OilFluids.CRUDE_OIL.stack(5000), FluidAction.EXECUTE);
        tower.energy.set(RefineryBlockEntity.ENERGY);
        var registries = level.registryAccess();
        RefineryBlockEntity loaded = (RefineryBlockEntity) BlockEntity.loadStatic(tower.getBlockPos(), tower.getBlockState(), tower.saveWithFullMetadata(registries), registries);
        level.setBlockEntity(loaded);
        loaded.getBlockState().getTicker(level, OilContent.REFINERY_BE.get()).tick(level, loaded.getBlockPos(), loaded.getBlockState(), loaded);
        helper.assertTrue(loaded.fractionTrays() == 4 && loaded.status() == Status.REFINING, "first tick after loading: " + loaded.status() + " with " + loaded.fractionTrays() + " trays");
        empty(loaded);
        helper.succeed();
    }

    /** The chunk of its controller is loaded well before the other, so the check that loading asks for comes too early. */
    @GameTest(template = "arena", timeoutTicks = 40_000)
    public static void refineriesOnAChunkBorderWorkAtOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Far from every arena. Two chunks beyond a forced one is the last that is loaded.
        ChunkPos near = new ChunkPos(helper.absolutePos(BlockPos.ZERO).offset(8192, 0, 0)), far = new ChunkPos(near.x + 1, near.z), before = new ChunkPos(near.x - 2, near.z);
        BlockPos at = new BlockPos(near.getMaxBlockX(), 200, near.getMinBlockZ() + 8), other = at.east(), pos = at.subtract(helper.absolutePos(BlockPos.ZERO));
        boolean[] back = new boolean[1];
        RefineryBlockEntity[] old = new RefineryBlockEntity[1];
        level.setChunkForced(near.x, near.z, true);
        helper.onEachTick(() -> {
            if (back[0] && PipeNetworks.isReady(level, at) && level.getBlockEntity(at) instanceof RefineryBlockEntity tower)
                helper.assertFalse(tower.status() == Status.TOO_FEW_TRAYS, "the tower does not know its trays");
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(PipeNetworks.isReady(level, at) && PipeNetworks.isReady(level, other) && PipeNetworks.isReady(level, other.east(16)), "not loaded yet"))
                .thenExecute(() -> {
                    trays(helper, pos, Direction.WEST, tower(4));
                    helper.setBlock(top(pos, Direction.WEST, 4), StructureContent.PLANT_CASING.get());
                    helper.setBlock(pos, OilContent.REFINERY.get().defaultBlockState().setValue(PlantControllerBlock.FACING, Direction.WEST));
                    old[0] = checked(helper, pos);
                    helper.assertTrue(old[0].formed(), "did not form, missing " + old[0].missing());
                    level.setChunkForced(near.x, near.z, false);
                })
                // A chunk that is wanted again before it is really gone comes back with the same block entities.
                .thenWaitUntil(() -> helper.assertTrue(old[0].isRemoved() && !PipeNetworks.isReady(level, at) && !PipeNetworks.isReady(level, other), "not unloaded yet"))
                .thenExecute(() -> level.setChunkForced(before.x, before.z, true))
                .thenWaitUntil(() -> helper.assertTrue(PipeNetworks.isReady(level, at), "the first chunk is not back yet"))
                .thenExecuteAfter(5, () -> {
                    helper.assertFalse(PipeNetworks.isReady(level, other), "both chunks came at once");
                    RefineryBlockEntity tower = helper.getBlockEntity(pos);
                    helper.assertTrue(tower.formed() && tower.fractionTrays() == 0, "it was looked at while half of it is missing");
                    tower.crude.fill(OilFluids.CRUDE_OIL.stack(20_000), FluidAction.EXECUTE);
                    tower.energy.set(RefineryBlockEntity.ENERGY);
                    back[0] = true;
                    level.setChunkForced(near.x, near.z, true);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(helper.<RefineryBlockEntity>getBlockEntity(pos).status(), Status.REFINING, "status"))
                .thenExecute(() -> {
                    helper.<RefineryBlockEntity>getBlockEntity(pos).clearContent();
                    back[0] = false;
                    remove(helper, RefineryBlockEntity.PATTERN, pos, Direction.WEST, 4, "CEGTF");
                    level.setChunkForced(before.x, before.z, false);
                    level.setChunkForced(near.x, near.z, false);
                })
                .thenSucceed();
    }

    /** What each way through a port lets a pipe do. */
    private static void ways(GameTestHelper helper, IFluidHandler fluids, PortMode mode, List<ModFluids.Entry> in, List<ModFluids.Entry> out) {
        for (ModFluids.Entry fluid : OilFluids.all()) {
            FluidStack one = fluid.stack(1);
            boolean gives = fluids.drain(one, FluidAction.SIMULATE).getAmount() == 1, takes = fluids.fill(one, FluidAction.SIMULATE) == 1;
            helper.assertTrue(gives == out.contains(fluid) && takes == in.contains(fluid), mode.id() + " gives " + gives + " and takes " + takes + " for " + fluid.id());
        }
    }

    @GameTest(template = "arena_large")
    public static void pumpjackPortsKeepFluidsApart(GameTestHelper helper) {
        PumpjackBlockEntity jack = pumpjack(helper, POS, Direction.NORTH);
        List<ModFluids.Entry> tanks = List.of(OilFluids.LUBRICANT, OilFluids.CRUDE_OIL, OilFluids.BLIGHT_OIL, OilFluids.PETROLEUM_GAS, OilFluids.BRINE);
        for (int i = 0; i < tanks.size(); i++) jack.tanks().get(i).fill(tanks.get(i).stack(100), FluidAction.EXECUTE);
        var all = tanks.subList(1, 5);
        ways(helper, jack.fluids(PortMode.ALL, null), PortMode.ALL, List.of(OilFluids.LUBRICANT), all);
        ways(helper, jack.fluids(PumpjackBlockEntity.INPUT, null), PumpjackBlockEntity.INPUT, List.of(OilFluids.LUBRICANT), List.of());
        ways(helper, jack.fluids(PumpjackBlockEntity.OIL, null), PumpjackBlockEntity.OIL, List.of(), List.of(OilFluids.CRUDE_OIL, OilFluids.BLIGHT_OIL));
        ways(helper, jack.fluids(PumpjackBlockEntity.GAS, null), PumpjackBlockEntity.GAS, List.of(), List.of(OilFluids.PETROLEUM_GAS));
        ways(helper, jack.fluids(PumpjackBlockEntity.BRINE, null), PumpjackBlockEntity.BRINE, List.of(), List.of(OilFluids.BRINE));
        var items = jack.items(PortMode.ALL, null);
        helper.assertTrue(items.insertItem(0, pipes(3), false).isEmpty() && items.extractItem(0, 1, false).isEmpty(), "well pipes can be pulled out again");
        jack.tanks().forEach(tank -> tank.drain(Integer.MAX_VALUE, FluidAction.EXECUTE));
        helper.succeed();
    }

    // ---- Refinery ----

    private static void trays(GameTestHelper helper, BlockPos pos, Direction facing, Block... trays) {
        int n = trays.length;
        for (char letter : new char[]{'C', 'G'}) for (BlockPos at : RefineryBlockEntity.PATTERN.positions(pos, facing, n, letter)) helper.setBlock(at, StructureContent.PLANT_CASING.get());
        helper.setBlock(RefineryBlockEntity.PATTERN.positions(pos, facing, n, 'E').getFirst(), OilContent.EMBER_COIL.get());
        BlockPos base = RefineryBlockEntity.PATTERN.positions(pos, facing, n, 'E').getFirst();
        for (int i = 0; i < n; i++) helper.setBlock(base.above(i + 1), trays[i]);
    }

    private static BlockPos top(BlockPos pos, Direction facing, int trays) {
        return RefineryBlockEntity.PATTERN.positions(pos, facing, trays, 'F').getFirst();
    }

    private static RefineryBlockEntity refinery(GameTestHelper helper, Direction facing, boolean flare, Block... trays) {
        trays(helper, POS, facing, trays);
        helper.setBlock(top(POS, facing, trays.length), flare ? OilContent.FLARE_STACK.get() : StructureContent.PLANT_CASING.get());
        helper.setBlock(POS, OilContent.REFINERY.get().defaultBlockState().setValue(PlantControllerBlock.FACING, facing));
        return checked(helper, POS);
    }

    private static Block[] tower(int fraction, Block... more) {
        return Stream.concat(Stream.generate(OilContent.FRACTION_TRAY::get).limit(fraction), Stream.of(more)).toArray(Block[]::new);
    }

    private static void empty(RefineryBlockEntity tower) {
        tower.tanks().forEach(tank -> tank.drain(Integer.MAX_VALUE, FluidAction.EXECUTE));
        for (int i = 0; i < 3; i++) tower.items.setStackInSlot(i, ItemStack.EMPTY);
    }

    /** Works up that much crude oil, however long it takes. */
    private static void run(GameTestHelper helper, RefineryBlockEntity tower, int crude) {
        ServerLevel level = helper.getLevel();
        tower.crude.fill(OilFluids.CRUDE_OIL.stack(crude), FluidAction.EXECUTE);
        for (int i = 0; i < 5000 && tower.crude.getFluidAmount() >= 100; i++) {
            tower.energy.set(RefineryBlockEntity.ENERGY);
            helper.assertTrue(tower.work(level), "stopped: " + tower.status());
        }
        helper.assertValueEqual(tower.crude.getFluidAmount(), 0, "crude oil left");
    }

    private static void products(GameTestHelper helper, RefineryBlockEntity tower, String what, int... amounts) {
        for (int i = 0; i < amounts.length; i++) helper.assertValueEqual(tower.products.get(i).getFluidAmount(), amounts[i], what + ": " + RefiningRecipe.PRODUCTS.get(i).id());
    }

    @GameTest(template = "arena_tall", timeoutTicks = 200)
    public static void refineriesSplitAsTheTableSays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // From 100 mB: gas, naphtha, diesel, lubricant, residue.
        int[][] table = {{3, 10, 20, 0, 0, 60}, {4, 12, 23, 25, 0, 35}, {5, 13, 25, 33, 6, 20}, {8, 14, 27, 37, 8, 14}, {12, 14, 27, 37, 8, 14}};
        var sequence = helper.startSequence();
        for (int[] row : table) sequence.thenExecute(() -> refinery(helper, Direction.NORTH, false, tower(row[0]))).thenExecuteAfter(3, () -> {
            RefineryBlockEntity tower = helper.getBlockEntity(POS);
            int trays = row[0];
            helper.assertTrue(tower.formed() && tower.repeats() == trays && tower.fractionTrays() == trays, "with " + trays + " trays: " + tower.missing());
            helper.assertValueEqual(tower.crude.getCapacity(), 16_000 + 2_000 * trays, "room for crude oil");
            empty(tower);
            run(helper, tower, 1000);
            products(helper, tower, trays + " trays", row[1] * 10, row[2] * 10, row[3] * 10, row[4] * 10, row[5] * 10);
            helper.assertTrue(tower.products.stream().mapToInt(FluidTank::getFluidAmount).sum() <= 1000, "more came out than went in");

            // Speed and aether.
            empty(tower);
            tower.crude.fill(OilFluids.CRUDE_OIL.stack(10_000), FluidAction.EXECUTE);
            tower.energy.set(RefineryBlockEntity.ENERGY);
            for (int i = 0; i < 100; i++) tower.work(level);
            near(helper, 10_000 - tower.crude.getFluidAmount(), 100 * 5 * trays * Knob.MACHINE_SPEED.get(), 100, "crude oil in 100 ticks");
            helper.assertValueEqual(RefineryBlockEntity.ENERGY - tower.energy.stored(), 100 * (int) Math.ceil(20 * trays * tower.energyFactor()), "aether in 100 ticks");
            empty(tower);
            helper.setBlock(POS, Blocks.AIR);
        });
        sequence.thenSucceed();
    }

    /** Fast enough for more than four batches in a tick. In a batch of its own, because the setting applies to the whole server. */
    @GameTest(template = "arena_tall", batch = "oil_refinery_speed", timeoutTicks = 200)
    public static void fastRefineriesReachTheirRate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        refinery(helper, Direction.NORTH, true, tower(12));
        helper.runAfterDelay(3, () -> {
            RefineryBlockEntity tower = helper.getBlockEntity(POS);
            empty(tower);
            tower.items.setStackInSlot(tower.firstUpgrade(), new ItemStack(PartItems.CHRONAL_UPGRADE.get()));
            tower.items.setStackInSlot(tower.firstUpgrade() + 1, new ItemStack(ModItems.SPEED_UPGRADE.get(), 2));
            tower.items.setStackInSlot(tower.essenceSlot(), new ItemStack(ModItems.essenceShard(Essence.EMBER), 16));
            Preset before = AetherConfig.PRESET.get();
            try {
                AetherConfig.PRESET.set(Preset.RELAXED);
                tower.crude.fill(OilFluids.CRUDE_OIL.stack(40_000), FluidAction.EXECUTE);
                // The first tick takes the shard.
                tower.energy.set(RefineryBlockEntity.ENERGY);
                tower.work(level);
                int full = tower.crude.getFluidAmount();
                double rate = RefineryBlockEntity.SPEED * 12 * tower.speedFactor();
                helper.assertTrue(rate > 450, "a rate of only " + rate);
                for (int i = 0; i < 50; i++) {
                    tower.energy.set(RefineryBlockEntity.ENERGY);
                    helper.assertTrue(tower.work(level), "stopped: " + tower.status());
                }
                near(helper, full - tower.crude.getFluidAmount(), 50 * rate, 100, "crude oil in 50 ticks");
            } finally {
                AetherConfig.PRESET.set(before);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "arena_tall", timeoutTicks = 200)
    public static void refineriesNeedThreeToTwelveTrays(GameTestHelper helper) {
        var sequence = helper.startSequence();
        for (Direction facing : Direction.Plane.HORIZONTAL) sequence.thenExecute(() -> refinery(helper, facing, true, tower(3))).thenExecuteAfter(3, () -> {
            RefineryBlockEntity tower = helper.getBlockEntity(POS);
            helper.assertTrue(tower.formed(), "does not form facing " + facing + ", missing " + tower.missing());
            for (BlockPos at : BlockPos.betweenClosed(POS.offset(-3, 0, -3), POS.offset(3, 5, 3))) helper.setBlock(at.immutable(), Blocks.AIR);
            helper.killAllEntities();
        });
        sequence.thenExecute(() -> refinery(helper, Direction.NORTH, true, tower(2)))
                .thenExecuteAfter(3, () -> helper.assertFalse(helper.<RefineryBlockEntity>getBlockEntity(POS).formed(), "forms with two trays"))
                .thenExecute(() -> refinery(helper, Direction.NORTH, true, tower(2, OilContent.WASHING_TRAY.get())))
                .thenExecuteAfter(3, () -> {
                    RefineryBlockEntity tower = helper.getBlockEntity(POS);
                    helper.assertTrue(tower.formed(), "washing trays do not count as trays");
                    tower.crude.fill(OilFluids.CRUDE_OIL.stack(1000), FluidAction.EXECUTE);
                    tower.energy.set(10_000);
                    helper.assertTrue(!tower.work(helper.getLevel()) && tower.status() == Status.TOO_FEW_TRAYS && tower.energy.stored() == 10_000, "works with two fraction trays");
                    empty(tower);
                }).thenSucceed();
    }

    @GameTest(template = "arena_tall")
    public static void traysCrackAndWash(GameTestHelper helper) {
        RefineryBlockEntity tower = refinery(helper, Direction.WEST, false, tower(3, OilContent.CRACKING_TRAY.get(), OilContent.CRACKING_TRAY.get(),
                OilContent.WASHING_TRAY.get(), OilContent.WASHING_TRAY.get(), OilContent.WASHING_TRAY.get()));
        ItemStack soda = new ItemStack(MaterialItems.item(AetherMaterial.CAUSTIC_SODA, Form.DUST));
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertTrue(tower.formed(), "did not form: " + tower.missing());
            // Without caustic soda it only cracks: 10 mB of residue of each batch into 4 naphtha and 4 diesel.
            run(helper, tower, 1000);
            products(helper, tower, "cracked", 100, 240, 40, 0, 500);
            helper.assertTrue(tower.items.getStackInSlot(RefineryBlockEntity.COKE).is(PartItems.COKE.get()) && tower.items.getStackInSlot(RefineryBlockEntity.COKE).getCount() == 2, "coke");
            helper.assertTrue(tower.items.getStackInSlot(RefineryBlockEntity.SULFUR).isEmpty(), "sulphur without caustic soda");

            // Two of the three washing trays work, so ten batches take two.
            empty(tower);
            helper.assertTrue(tower.items(RefineryBlockEntity.INPUT, null).insertItem(0, soda.copyWithCount(5), false).isEmpty(), "takes no caustic soda");
            run(helper, tower, 1000);
            helper.assertValueEqual(tower.items.getStackInSlot(RefineryBlockEntity.SODA).getCount(), 3, "caustic soda left");
            helper.assertValueEqual(tower.items.getStackInSlot(RefineryBlockEntity.SULFUR).getCount(), 2, "sulphur");

            // Half used up, then saved: the tenths must not be lost.
            run(helper, tower, 300);
            var registries = helper.getLevel().registryAccess();
            RefineryBlockEntity loaded = (RefineryBlockEntity) BlockEntity.loadStatic(tower.getBlockPos(), tower.getBlockState(), tower.saveWithFullMetadata(registries), registries);
            helper.assertTrue(loaded.crude.getCapacity() == tower.crude.getCapacity() && loaded.products.get(4).getFluidAmount() == tower.products.get(4).getFluidAmount(), "tanks were forgotten");
            tower.loadWithComponents(tower.saveWithFullMetadata(registries), registries);
            run(helper, tower, 700);
            helper.assertValueEqual(tower.items.getStackInSlot(RefineryBlockEntity.SODA).getCount(), 1, "caustic soda left after loading");
            helper.assertValueEqual(tower.items.getStackInSlot(RefineryBlockEntity.SULFUR).getCount(), 4, "sulphur after loading");
            empty(tower);
        }).thenSucceed();
    }

    @GameTest(template = "arena_tall", timeoutTicks = 200)
    public static void fullProductsStopARefinery(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RefineryBlockEntity tower = refinery(helper, Direction.NORTH, true, tower(5));
        BlockPos flare = top(POS, Direction.NORTH, 5);
        helper.startSequence().thenExecuteAfter(3, () -> {
            for (int i = 1; i < 5; i++) {
                FluidTank tank = tower.products.get(i);
                tank.fill(RefiningRecipe.PRODUCTS.get(i).stack(tank.getCapacity() - 1), FluidAction.EXECUTE);
                tower.crude.fill(OilFluids.CRUDE_OIL.stack(100), FluidAction.EXECUTE);
                tower.energy.set(10_000);
                for (int t = 0; t < 10; t++) helper.assertFalse(tower.work(level), "goes on without room for product " + i);
                helper.assertTrue(tower.status() == Status.FULL && tower.crude.getFluidAmount() == 100 && tower.energy.stored() == 10_000, "a stopped tower uses something");
                empty(tower);
            }
            // Coke has nowhere to go either, but this tower makes none, so what lies there does no harm.
            tower.items.setStackInSlot(RefineryBlockEntity.COKE, new ItemStack(PartItems.COKE.get(), 64));
            run(helper, tower, 500);
            empty(tower);
            FluidTank gas = tower.products.getFirst();
            gas.fill(OilFluids.PETROLEUM_GAS.stack(gas.getCapacity()), FluidAction.EXECUTE);
            run(helper, tower, 1000);
            helper.assertTrue(gas.getFluidAmount() == gas.getCapacity(), "gas");
            tower.crude.fill(OilFluids.CRUDE_OIL.stack(10_000), FluidAction.EXECUTE);
            tower.energy.set(RefineryBlockEntity.ENERGY);
        }).thenExecuteAfter(10, () -> {
            helper.assertBlockProperty(flare, FlareBlock.LIT, true);
            helper.setBlock(POS, Blocks.AIR);
            helper.assertBlockProperty(flare, FlareBlock.LIT, false);
            // The same without a flare.
            helper.setBlock(flare, StructureContent.PLANT_CASING.get());
            helper.setBlock(POS, OilContent.REFINERY.get().defaultBlockState().setValue(PlantControllerBlock.FACING, Direction.NORTH));
        }).thenExecuteAfter(3, () -> {
            RefineryBlockEntity plain = checked(helper, POS);
            FluidTank gas = plain.products.getFirst();
            gas.fill(OilFluids.PETROLEUM_GAS.stack(gas.getCapacity()), FluidAction.EXECUTE);
            plain.crude.fill(OilFluids.CRUDE_OIL.stack(1000), FluidAction.EXECUTE);
            plain.energy.set(10_000);
            helper.assertTrue(!plain.work(level) && plain.status() == Status.FULL, "gas vanished without a flare");
            empty(plain);
        }).thenSucceed();
    }

    /** A tower that is made shorter keeps what it holds, takes no more, and gives it out as usual. */
    @GameTest(template = "arena_tall", timeoutTicks = 200)
    public static void shorterTowersKeepTheirContents(GameTestHelper helper) {
        RefineryBlockEntity tower = refinery(helper, Direction.NORTH, false, tower(8));
        BlockPos middle = top(POS, Direction.NORTH, 3);
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertValueEqual(tower.crude.getCapacity(), 32_000, "room with 8 trays");
            tower.crude.fill(OilFluids.CRUDE_OIL.stack(32_000), FluidAction.EXECUTE);
            helper.setBlock(middle, StructureContent.PLANT_CASING.get());
            tower.check();
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(tower.formed() && tower.repeats() == 3 && tower.crude.getCapacity() == 22_000, "did not shrink to 3 trays: " + tower.repeats());
            helper.assertValueEqual(tower.crude.getFluidAmount(), 32_000, "crude oil in the shorter tower");
            helper.assertTrue(tower.crude.fill(OilFluids.CRUDE_OIL.stack(50_000), FluidAction.EXECUTE) == 0 && tower.crude.getFluidAmount() == 32_000, "filling changed an overfull tank");
            var registries = helper.getLevel().registryAccess();
            tower.loadWithComponents(tower.saveWithFullMetadata(registries), registries);
            helper.assertValueEqual(tower.crude.getFluidAmount(), 32_000, "crude oil after loading");
            tower.crude.drain(20_000, FluidAction.EXECUTE);
            helper.assertValueEqual(tower.crude.fill(OilFluids.CRUDE_OIL.stack(50_000), FluidAction.EXECUTE), 10_000, "taken once there is room");
            empty(tower);
        }).thenSucceed();
    }

    @GameTest(template = "arena_tall")
    public static void refineryPortsKeepFluidsApart(GameTestHelper helper) {
        RefineryBlockEntity tower = refinery(helper, Direction.NORTH, false, tower(3));
        tower.crude.fill(OilFluids.CRUDE_OIL.stack(100), FluidAction.EXECUTE);
        for (int i = 0; i < 5; i++) tower.products.get(i).fill(RefiningRecipe.PRODUCTS.get(i).stack(100), FluidAction.EXECUTE);
        ways(helper, tower.fluids(PortMode.ALL, null), PortMode.ALL, List.of(OilFluids.CRUDE_OIL), RefiningRecipe.PRODUCTS);
        ways(helper, tower.fluids(RefineryBlockEntity.INPUT, null), RefineryBlockEntity.INPUT, List.of(OilFluids.CRUDE_OIL), List.of());
        for (int i = 0; i < 5; i++) {
            PortMode mode = RefineryBlockEntity.PRODUCT_MODES.get(i);
            ways(helper, tower.fluids(mode, null), mode, List.of(), List.of(RefiningRecipe.PRODUCTS.get(i)));
        }
        tower.items.setStackInSlot(RefineryBlockEntity.COKE, new ItemStack(PartItems.COKE.get(), 3));
        helper.assertTrue(tower.items(RefineryBlockEntity.INPUT, null).extractItem(0, 1, false).isEmpty(), "an input port gives something");
        helper.assertValueEqual(tower.items(RefineryBlockEntity.ITEMS, null).extractItem(RefineryBlockEntity.COKE, 5, false).getCount(), 3, "coke through an item port");
        empty(tower);
        helper.succeed();
    }

    /** Taken down in the middle of its work: the slots drop, and the flame goes out. */
    @GameTest(template = "arena_tall", timeoutTicks = 200)
    public static void refineriesCanBeBrokenAtWork(GameTestHelper helper) {
        RefineryBlockEntity tower = refinery(helper, Direction.EAST, false, tower(4, OilContent.CRACKING_TRAY.get()));
        BlockPos tray = top(POS, Direction.EAST, 5).below(3);
        int[] left = new int[1];
        helper.startSequence().thenExecuteAfter(3, () -> {
            tower.crude.fill(OilFluids.CRUDE_OIL.stack(20_000), FluidAction.EXECUTE);
            tower.energy.set(RefineryBlockEntity.ENERGY);
        }).thenExecuteAfter(60, () -> {
            left[0] = tower.crude.getFluidAmount();
            helper.assertTrue(left[0] < 20_000, "does not work by itself: " + tower.status());
            helper.setBlock(tray, Blocks.AIR);
            tower.check();
            left[0] = tower.crude.getFluidAmount();
        }).thenExecuteAfter(20, () -> {
            helper.assertTrue(!tower.formed() && tower.crude.getFluidAmount() == left[0], "goes on with a tray missing");
            tower.tanks().forEach(tank -> tank.drain(Integer.MAX_VALUE, FluidAction.EXECUTE));
            tower.items.setStackInSlot(RefineryBlockEntity.SODA, new ItemStack(MaterialItems.item(AetherMaterial.CAUSTIC_SODA, Form.DUST), 7));
            helper.setBlock(POS, Blocks.AIR);
            helper.assertItemEntityCountIs(MaterialItems.item(AetherMaterial.CAUSTIC_SODA, Form.DUST), POS, 3, 7);
            helper.killAllEntities();
        }).thenSucceed();
    }

    private OilTests() {}
}
