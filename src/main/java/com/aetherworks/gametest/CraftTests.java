package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.api.ConduitLinks;
import com.aetherworks.api.ConduitLinks.Link;
import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.JobBoard.JobState;
import com.aetherworks.archive.JobBoard.Plan;
import com.aetherworks.archive.JobBoard.PlanState;
import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.archive.block.ShelfBlockEntity;
import com.aetherworks.archive.craft.AssemblerBlockEntity;
import com.aetherworks.archive.craft.BlueprintData;
import com.aetherworks.archive.craft.BlueprintData.Crafting;
import com.aetherworks.archive.craft.BlueprintData.Processing;
import com.aetherworks.archive.craft.Blueprints;
import com.aetherworks.archive.craft.CraftCommand;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.archive.craft.ForemanBlockEntity;
import com.aetherworks.archive.craft.JobData;
import com.aetherworks.archive.craft.MakerBlock;
import com.aetherworks.archive.craft.MakerBlockEntity;
import com.aetherworks.archive.craft.MakerMenu;
import com.aetherworks.archive.craft.PlanningCoreBlockEntity;
import com.aetherworks.config.Knob;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Blueprints, planning and jobs. Nothing may be lost or made twice, whatever stops a job. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class CraftTests {
    private static final BlockPos MIDDLE = new BlockPos(4, 2, 4);

    // ---- Building ----

    /** An archive in memory with real devices. Each tick it is checked that everything together is worth as much as at the start. */
    private static final class Site {
        final GameTestHelper helper;
        final TestArchive archive;
        JobData board;
        private final List<MakerBlockEntity> makers = new ArrayList<>();
        /** Where things of the jobs can be. */
        private final List<BlockPos> machines = new ArrayList<>();
        /** What one item or mB is worth. Things that are not in it are not counted. */
        final Map<ArchiveKey, Integer> worth = new HashMap<>();
        private long total = -1;
        boolean ticking = true;

        Site(GameTestHelper helper) {
            this.helper = helper;
            archive = new TestArchive(helper.getLevel());
            board = (JobData) CraftContent.board(archive);
            archive.jobs = board;
            helper.onEachTick(this::onTick);
        }

        /** Not after the end. The game takes away everything on the ground then, and this may still be called in the same tick. */
        private void onTick() {
            if (ticking && !helper.testInfo.isDone()) tick();
        }

        private void tick() {
            for (MakerBlockEntity maker : makers) if (!maker.isRemoved()) maker.connect(archive);
            for (BlockPos pos : machines) if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof MachineBlockEntity machine) machine.energy.set(machine.type.energy);
            board.tick();
            check("after a tick");
        }

        void check(String when) {
            if (total >= 0 && total() != total) helper.fail("everything " + when + " is worth " + total() + ", not " + total + ": stored " + archive.contents() + ", jobs " + board.held() + ", on the ground "
                    + helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MIDDLE)).inflate(24)).stream().filter(e -> worth(e.getItem()) > 0).map(e -> e.getItem() + " at " + e.position().subtract(helper.absolutePos(MIDDLE).getCenter())).toList());
        }

        /** From now on nothing may be lost. */
        void watch() {
            total = total();
        }

        /** What someone changes by hand. */
        void changeBy(long by) {
            total += by;
        }

        private long worth(ItemStack stack) {
            return stack.isEmpty() ? 0 : (long) worth.getOrDefault(ArchiveKey.of(stack), 0) * stack.getCount();
        }

        private long total() {
            long[] sum = {0};
            archive.contents().forEach((key, amount) -> sum[0] += worth.getOrDefault(key, 0) * amount);
            board.held().forEach((key, amount) -> sum[0] += worth.getOrDefault(key, 0) * amount);
            for (BlockPos pos : machines) {
                var be = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
                if (be instanceof MachineBlockEntity machine) {
                    for (int i = 0; i < machine.items.getSlots(); i++) sum[0] += worth(machine.items.getStackInSlot(i));
                    for (var tank : machine.tanks) if (!tank.isEmpty()) sum[0] += (long) worth.getOrDefault(ArchiveKey.of(tank.getFluid()), 0) * tank.getFluidAmount();
                } else if (be instanceof Container container) for (int i = 0; i < container.getContainerSize(); i++) sum[0] += worth(container.getItem(i));
            }
            for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MIDDLE)).inflate(6))) sum[0] += worth(item.getItem());
            return sum[0];
        }

        void put(ArchiveKey key, long amount) {
            helper.assertValueEqual(archive.insert(key, amount, false), amount, "stored " + key);
        }

        void put(ItemLike item, long amount) {
            put(key(item), amount);
        }

        private <T extends MakerBlockEntity> T maker(BlockPos pos, Block block, BlueprintData... blueprints) {
            helper.setBlock(pos, block);
            T maker = helper.getBlockEntity(pos);
            for (int i = 0; i < blueprints.length; i++) helper.assertTrue(maker.items().insertItem(i, Blueprints.written(blueprints[i]), false).isEmpty(), "a blueprint does not fit");
            maker.connect(archive);
            makers.add(maker);
            archive.providers.add(maker);
            return maker;
        }

        ForemanBlockEntity foreman(BlockPos pos, BlueprintData... blueprints) {
            return maker(pos, CraftContent.FOREMAN.get(), blueprints);
        }

        AssemblerBlockEntity assembler(BlockPos pos, BlueprintData... blueprints) {
            return maker(pos, CraftContent.ASSEMBLER.get(), blueprints);
        }

        MachineBlockEntity machine(BlockPos pos, MachineType type) {
            helper.setBlock(pos, ModBlocks.MACHINES.get(type).get());
            machines.add(pos);
            MachineBlockEntity machine = helper.getBlockEntity(pos);
            machine.energy.set(type.energy);
            return machine;
        }

        Plan plan(ArchiveKey key, long amount) {
            UUID id = board.plan(null, key, amount);
            for (int i = 0; i < 200 && board.plan(id).state() == PlanState.WORKING; i++) board.tick();
            return board.plan(id);
        }

        UUID order(ArchiveKey key, long amount) {
            Plan plan = plan(key, amount);
            helper.assertTrue(plan.state() == PlanState.READY, "cannot make " + key + ", missing " + plan.missing());
            UUID job = board.start(plan.id());
            helper.assertTrue(job != null, "the job does not start");
            check("after the start");
            return job;
        }

        @Nullable
        JobBoard.Job job(UUID id) {
            return board.jobs().stream().filter(j -> j.id().equals(id)).findFirst().orElse(null);
        }

        void has(ItemLike item, long amount) {
            helper.assertValueEqual(archive.amount(key(item)), amount, "stored " + item.asItem());
        }

        void done() {
            helper.assertTrue(board.jobs().isEmpty(), "still at work: " + board.jobs());
            helper.assertTrue(board.held().isEmpty(), "something is left over: " + board.held());
        }

        void waitsFor(UUID job, String reason) {
            helper.assertTrue(job(job) != null, "the job is gone");
            helper.assertTrue(job(job).steps().stream().anyMatch(s -> s.waiting() != null && s.waiting().toString().contains("craft.wait." + reason + "'")), "it does not wait because of " + reason + ": " + job(job).steps());
        }

        /** As when the server stops and starts again. */
        void restart() {
            restart(tag -> {});
        }

        void restart(Consumer<CompoundTag> change) {
            board = JobData.reload(archive, change);
            archive.jobs = board;
            check("after a restart");
        }
    }

    private static ArchiveKey key(ItemLike item) {
        return ArchiveKey.of(new ItemStack(item));
    }

    private static ArchiveKey water() {
        return ArchiveKey.of(new FluidStack(Fluids.WATER, 1));
    }

    private static Amount of(ItemLike item, long amount) {
        return new Amount(key(item), amount);
    }

    /** Work for a made-up machine. */
    private static Processing work(List<Amount> in, Amount... out) {
        return new Processing(in, List.of(out), Optional.empty(), Optional.empty());
    }

    private static Processing in(MachineType type, List<Amount> in, Amount... out) {
        return new Processing(in, List.of(out), Optional.of(Aetherworks.id(type.id)), Optional.empty());
    }

    private static Crafting crafting(String recipe, boolean substitutes, Amount result, @Nullable ItemLike... grid) {
        List<Optional<ItemKey>> places = new ArrayList<>();
        for (int i = 0; i < 9; i++) places.add(i < grid.length && grid[i] != null ? Optional.of((ItemKey) key(grid[i])) : Optional.empty());
        return new Crafting(ResourceLocation.parse(recipe), places, result, substitutes);
    }

    private static Crafting planks(boolean substitutes) {
        return crafting("oak_planks", substitutes, of(Items.OAK_PLANKS, 4), Items.OAK_LOG);
    }

    private static Crafting sticks(boolean substitutes) {
        return crafting("stick", substitutes, of(Items.STICK, 4), Items.OAK_PLANKS, null, null, Items.OAK_PLANKS);
    }

    /** The blueprint for whatever makes that in a machine. */
    private static Processing recipe(GameTestHelper helper, MachineType type, String name) {
        var recipe = helper.getLevel().getRecipeManager().byKey(Aetherworks.id(type.id + "/" + name)).orElseThrow(() -> new IllegalStateException("no recipe " + name));
        Processing data = Blueprints.of((MachineRecipe) recipe.value());
        helper.assertTrue(data != null && Blueprints.work(helper.getLevel(), data) != null, name + " cannot be written down");
        return data;
    }

    private static void wood(Site site) {
        site.worth.put(key(Items.OAK_LOG), 8);
        site.worth.put(key(Items.OAK_PLANKS), 2);
        site.worth.put(key(Items.STICK), 1);
    }

    private static Processing crushing(GameTestHelper helper) {
        return in(MachineType.CRUSHER, List.of(of(Items.RAW_IRON, 1)), new Amount(crushed(), 2));
    }

    private static ArchiveKey crushed() {
        return ArchiveKey.of(new ItemStack(com.aetherworks.registry.MaterialItems.item(com.aetherworks.material.AetherMaterial.IRON, com.aetherworks.material.Form.CRUSHED)));
    }

    /** A Foreman with crushers around it and raw iron to crush. */
    private static Site crushers(GameTestHelper helper, int crushers, int iron) {
        Site site = new Site(helper);
        site.foreman(MIDDLE, crushing(helper));
        List<Direction> sides = List.of(Direction.EAST, Direction.WEST, Direction.NORTH);
        for (int i = 0; i < crushers; i++) site.machine(MIDDLE.relative(sides.get(i)), MachineType.CRUSHER);
        site.worth.put(key(Items.RAW_IRON), 2);
        site.worth.put(crushed(), 1);
        site.put(Items.RAW_IRON, iron);
        site.watch();
        return site;
    }

    // ---- Blueprints ----

    @GameTest(template = "arena")
    public static void blueprintsKnowWhatTheyDo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (BlueprintData data : List.of(sticks(true), crushing(helper), recipe(helper, MachineType.PRESS, "iron_plate")))
            helper.assertValueEqual(BlueprintData.CODEC.parse(ops, BlueprintData.CODEC.encodeStart(ops, data).getOrThrow()).getOrThrow(), data, "a saved blueprint");
        var cake = Blueprints.work(level, crafting("cake", false, of(Items.CAKE, 1), Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT));
        helper.assertTrue(cake != null && cake.out(key(Items.BUCKET)) == 3 && cake.main().key().equals(key(Items.CAKE)), "the buckets of a cake are forgotten");
        helper.assertTrue(Blueprints.work(level, crafting("no_such_recipe", false, of(Items.CAKE, 1), Items.EGG)) == null, "a recipe that does not exist");
        helper.assertTrue(Blueprints.work(level, crafting("oak_planks", false, of(Items.OAK_PLANKS, 5), Items.OAK_LOG)) == null, "it gives more than the recipe");
        helper.assertTrue(Blueprints.work(level, in(MachineType.CRUSHER, List.of(of(Items.RAW_IRON, 1)), of(Items.DIAMOND, 1))) == null, "a crusher makes diamonds");
        helper.assertTrue(Blueprints.work(level, in(MachineType.CRUSHER, List.of(of(Items.RAW_IRON, 1)), new Amount(crushed(), 3))) == null, "a crusher gives too much");
        var four = Blueprints.work(level, in(MachineType.CRUSHER, List.of(of(Items.RAW_IRON, 4)), new Amount(crushed(), 8)));
        helper.assertTrue(four != null && four.main().amount() == 8 && four.single().inputs().getFirst().count() == 1, "four at once do not work");
        // Every recipe of every machine can be written down, and means the same afterwards. Only air is made from nothing, so there is nothing to bring.
        for (var holder : level.getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get())) {
            if (holder.value().inputs().isEmpty() && holder.value().fluidInputs().isEmpty()) {
                helper.assertTrue(holder.value().machine().equals(MachineType.AIR_SEPARATOR.id), holder.id() + " needs nothing");
                continue;
            }
            Processing data = Blueprints.of(holder.value());
            helper.assertTrue(data != null && Blueprints.work(level, data) != null, holder.id() + " cannot be written down");
        }
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void blueprintsCanBeCleared(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, Blueprints.written(sticks(false)).copyWithCount(5));
        helper.assertTrue(player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getObject().has(CraftContent.BLUEPRINT_DATA.get()), "it was cleared without sneaking");
        player.setShiftKeyDown(true);
        ItemStack blank = player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getObject();
        helper.assertTrue(blank.getCount() == 5 && Blueprints.data(blank) == null && ItemStack.isSameItemSameComponents(blank, new ItemStack(CraftContent.BLUEPRINT.get())), "it is not blank");
        helper.succeed();
    }

    // ---- Planning ----

    /** Paper to diamonds over four other things. Eight of the last need so many of the first. */
    @GameTest(template = "arena")
    public static void plansGoDownAChain(GameTestHelper helper) {
        Site site = new Site(helper);
        List<ItemLike> chain = List.of(Items.PAPER, Items.CLAY_BALL, Items.BRICK, Items.FLINT, Items.COAL, Items.DIAMOND);
        BlueprintData[] steps = new BlueprintData[5];
        for (int i = 0; i < 5; i++) steps[i] = work(List.of(of(chain.get(i), 2)), of(chain.get(i + 1), 1));
        site.foreman(MIDDLE, steps);
        site.put(Items.PAPER, 100);
        site.put(Items.DIAMOND, 50);
        Plan plan = site.plan(key(Items.DIAMOND), 3);
        helper.assertTrue(plan.state() == PlanState.READY && plan.stored().equals(Map.of(key(Items.PAPER), 96L)), "takes " + plan.stored() + ", lacks " + plan.missing());
        helper.assertValueEqual(plan.made().get(key(Items.CLAY_BALL)), 48L, "clay made");
        helper.assertValueEqual(plan.made().get(key(Items.DIAMOND)), 3L, "diamonds made");
        // Four more than there is paper for.
        plan = site.plan(key(Items.DIAMOND), 4);
        helper.assertTrue(plan.state() == PlanState.MISSING && plan.missing().equals(Map.of(key(Items.PAPER), 28L)), "lacks " + plan.missing());
        helper.assertTrue(site.board.start(plan.id()) == null && site.archive.amount(key(Items.PAPER)) == 100, "a job started without everything");
        helper.assertValueEqual(site.board.craftable(), Set.copyOf(chain.subList(1, 6).stream().map(CraftTests::key).toList()), "things that can be made");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void plansDoNotGoInCircles(GameTestHelper helper) {
        Site site = new Site(helper);
        site.foreman(MIDDLE, work(List.of(of(Items.COAL, 9)), of(Items.COAL_BLOCK, 1)), work(List.of(of(Items.COAL_BLOCK, 1)), of(Items.COAL, 9)),
                work(List.of(of(Items.SUGAR, 1)), of(Items.SUGAR, 1)));
        Plan plan = site.plan(key(Items.COAL), 5);
        helper.assertTrue(plan.state() == PlanState.MISSING && plan.missing().equals(Map.of(key(Items.COAL), 9L)), "lacks " + plan.missing());
        site.put(Items.COAL_BLOCK, 1);
        helper.assertTrue(site.plan(key(Items.COAL), 5).state() == PlanState.READY, "a block is not enough");
        // What only comes back is never made.
        helper.assertTrue(site.plan(key(Items.SUGAR), 1).state() == PlanState.MISSING, "sugar out of sugar");
        helper.succeed();
    }

    /** What an order takes of the ordered thing itself is made as well. Taking ingots apart to make them again is no way to get more. */
    @GameTest(template = "arena")
    public static void ordersOnlyBorrowWhatTheyMake(GameTestHelper helper) {
        Site site = new Site(helper);
        site.foreman(MIDDLE, work(List.of(of(Items.IRON_NUGGET, 9)), of(Items.IRON_INGOT, 1)), work(List.of(of(Items.IRON_INGOT, 1)), of(Items.IRON_NUGGET, 9)),
                work(List.of(of(Items.RAW_IRON, 1)), of(Items.IRON_INGOT, 1)), work(List.of(of(Items.WHEAT_SEEDS, 1), of(Items.BONE_MEAL, 1)), of(Items.WHEAT_SEEDS, 2)));
        site.put(Items.IRON_INGOT, 100);
        Plan plan = site.plan(key(Items.IRON_INGOT), 2);
        helper.assertTrue(plan.state() == PlanState.MISSING && plan.stored().isEmpty(), "ingots out of ingots: " + plan);
        site.put(Items.RAW_IRON, 5);
        plan = site.plan(key(Items.IRON_INGOT), 2);
        helper.assertTrue(plan.state() == PlanState.READY && plan.stored().equals(Map.of(key(Items.RAW_IRON), 2L)), "takes " + plan.stored() + ", lacks " + plan.missing());
        site.put(Items.WHEAT_SEEDS, 1);
        site.put(Items.BONE_MEAL, 9);
        plan = site.plan(key(Items.WHEAT_SEEDS), 5);
        helper.assertTrue(plan.state() == PlanState.READY && plan.stored().equals(Map.of(key(Items.WHEAT_SEEDS), 1L, key(Items.BONE_MEAL), 5L)), "takes " + plan.stored() + ", lacks " + plan.missing());
        helper.succeed();
    }

    /** Two branches use the same thing, the leftovers of one are used by the other, and a mould comes back each time. */
    @GameTest(template = "arena")
    public static void plansShareAndUseLeftovers(GameTestHelper helper) {
        Site site = new Site(helper);
        site.foreman(MIDDLE, work(List.of(of(Items.IRON_INGOT, 1)), of(Items.IRON_NUGGET, 9)),
                work(List.of(of(Items.IRON_NUGGET, 4)), of(Items.CHAIN, 1)), work(List.of(of(Items.IRON_NUGGET, 5)), of(Items.LANTERN, 1)),
                work(List.of(of(Items.CHAIN, 1), of(Items.LANTERN, 1)), of(Items.BELL, 1)),
                work(List.of(of(Items.BUCKET, 1), of(Items.DIRT, 1)), of(Items.MUD, 1), of(Items.BUCKET, 1)));
        site.put(Items.IRON_INGOT, 2);
        site.put(Items.BUCKET, 1);
        site.put(Items.DIRT, 64);
        Plan plan = site.plan(key(Items.BELL), 2);
        helper.assertTrue(plan.state() == PlanState.READY && plan.stored().equals(Map.of(key(Items.IRON_INGOT), 2L)), "takes " + plan.stored() + ", lacks " + plan.missing());
        plan = site.plan(key(Items.BELL), 3);
        helper.assertTrue(plan.missing().equals(Map.of(key(Items.IRON_INGOT), 1L)), "lacks " + plan.missing());
        plan = site.plan(key(Items.MUD), 64);
        helper.assertTrue(plan.state() == PlanState.READY && plan.stored().equals(Map.of(key(Items.BUCKET), 1L, key(Items.DIRT), 64L)), "takes " + plan.stored() + ", lacks " + plan.missing());
        helper.succeed();
    }

    /** The first way has the higher priority. If it lacks something the other is taken, and if both do the one that lacks less is shown. */
    @GameTest(template = "arena")
    public static void plansTryAnotherWay(GameTestHelper helper) {
        Site site = new Site(helper);
        BlueprintData gold = work(List.of(of(Items.GOLD_INGOT, 3)), of(Items.CLOCK, 1)), copper = work(List.of(of(Items.COPPER_INGOT, 5)), of(Items.CLOCK, 1));
        ForemanBlockEntity first = site.foreman(MIDDLE, gold), second = site.foreman(MIDDLE.above(), copper);
        press(helper, first, MakerMenu.HIGHER, 1);
        site.put(Items.GOLD_INGOT, 3);
        site.put(Items.COPPER_INGOT, 10);
        helper.assertTrue(site.plan(key(Items.CLOCK), 1).stored().containsKey(key(Items.GOLD_INGOT)), "priority does not count");
        Plan plan = site.plan(key(Items.CLOCK), 2);
        helper.assertTrue(plan.state() == PlanState.READY && plan.stored().equals(Map.of(key(Items.COPPER_INGOT), 10L)), "takes " + plan.stored() + ", lacks " + plan.missing());
        plan = site.plan(key(Items.CLOCK), 3);
        helper.assertTrue(plan.missing().equals(Map.of(key(Items.COPPER_INGOT), 5L)), "lacks " + plan.missing());
        press(helper, first, MakerMenu.LOWER, 2);
        site.archive.providers.remove(first);
        site.archive.providers.add(first);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(site.plan(key(Items.CLOCK), 1).stored().containsKey(key(Items.COPPER_INGOT)), "the changed priority does not count");
            press(helper, second, MakerMenu.CONTROL, 1);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(site.plan(key(Items.CLOCK), 1).stored().containsKey(key(Items.GOLD_INGOT)), "one without a signal still works");
                helper.succeed();
            });
        });
    }

    /** Everything needs two of the two things below it, in two ways each. That is far too much to look at, and must not hold up the game. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void plansGiveUp(GameTestHelper helper) {
        Site site = new Site(helper);
        List<ItemLike> items = List.of(Items.WHITE_WOOL, Items.ORANGE_WOOL, Items.MAGENTA_WOOL, Items.LIGHT_BLUE_WOOL, Items.YELLOW_WOOL, Items.LIME_WOOL, Items.PINK_WOOL, Items.GRAY_WOOL,
                Items.LIGHT_GRAY_WOOL, Items.CYAN_WOOL, Items.PURPLE_WOOL, Items.BLUE_WOOL, Items.BROWN_WOOL, Items.GREEN_WOOL, Items.RED_WOOL, Items.BLACK_WOOL, Items.WHITE_BED, Items.ORANGE_BED);
        List<BlueprintData> all = new ArrayList<>();
        for (int i = 2; i < items.size(); i++) for (int way = 1; way <= 2; way++) all.add(work(List.of(of(items.get(i - 1), way), of(items.get(i - 2), way)), of(items.get(i), 1)));
        for (int i = 0; i * 9 < all.size(); i++) site.foreman(new BlockPos(1 + i, 2, 1), all.subList(i * 9, Math.min(all.size(), i * 9 + 9)).toArray(BlueprintData[]::new));
        UUID plan = site.board.plan(null, key(items.getLast()), 1);
        helper.onEachTick(() -> {
            if (helper.getTick() < 5) helper.assertTrue(site.board.plan(plan).state() == PlanState.WORKING, "it is done too soon to test anything");
        });
        helper.succeedWhen(() -> helper.assertTrue(site.board.plan(plan).state() == PlanState.TOO_COMPLICATED, "still planning"));
    }

    /** The blueprint shows oak. Birch and spruce do as well, and are mixed when neither is enough. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void substitutesAreUsed(GameTestHelper helper) {
        Site site = new Site(helper);
        AssemblerBlockEntity assembler = site.assembler(MIDDLE, sticks(false));
        for (var item : List.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS)) site.worth.put(key(item), 2);
        site.worth.put(key(Items.STICK), 1);
        site.put(Items.OAK_PLANKS, 1);
        site.put(Items.BIRCH_PLANKS, 4);
        site.put(Items.SPRUCE_PLANKS, 1);
        site.watch();
        helper.assertTrue(site.plan(key(Items.STICK), 4).state() == PlanState.MISSING, "other planks were taken without asking");
        assembler.items().setStackInSlot(0, Blueprints.written(sticks(true)));
        site.order(key(Items.STICK), 12);
        helper.succeedWhen(() -> {
            site.done();
            site.has(Items.STICK, 12);
            site.has(Items.BIRCH_PLANKS, 0);
        });
    }

    // ---- Jobs in an Assembler ----

    /** Logs to planks to sticks. The restart is in the middle of a craft. */
    @GameTest(template = "arena", timeoutTicks = 600)
    public static void assemblersCraftThroughARestart(GameTestHelper helper) {
        Site site = new Site(helper);
        AssemblerBlockEntity assembler = site.assembler(MIDDLE, planks(false), sticks(false));
        wood(site);
        site.put(Items.OAK_LOG, 5);
        site.watch();
        long power = site.archive.power;
        site.order(key(Items.STICK), 21);
        helper.assertValueEqual(site.archive.amount(key(Items.OAK_LOG)), 2L, "logs left in storage");
        helper.runAfterDelay(30, () -> helper.assertTrue(assembler.getBlockState().getValue(MakerBlock.LIT), "it is not lit"));
        for (int at : new int[]{7, 33, 34, 90}) helper.runAfterDelay(at, site::restart);
        helper.runAfterDelay(50, () -> {
            site.archive.setOnline(false);
            site.waitsFor(site.board.jobs().getFirst().id(), "offline");
        });
        helper.runAfterDelay(70, () -> site.archive.setOnline(true));
        helper.startSequence().thenWaitUntil(site::done).thenExecute(() -> {
            // Three logs make twelve planks, and those six times four sticks.
            site.has(Items.STICK, 24);
            site.has(Items.OAK_PLANKS, 0);
            site.has(Items.OAK_LOG, 2);
            helper.assertValueEqual(power - site.archive.power, 9L * assembler.time() * Knob.ARCHIVE_POWER.scale(Blueprints.CRAFT_POWER), "aether used");
        }).thenIdle(30).thenExecute(() -> helper.assertFalse(assembler.getBlockState().getValue(MakerBlock.LIT), "it is still lit")).thenSucceed();
    }

    /** Cancelled in the middle of a craft, once with a full storage. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void cancellingGivesEverythingBack(GameTestHelper helper) {
        Site site = new Site(helper);
        site.assembler(MIDDLE, planks(false), sticks(false));
        wood(site);
        site.put(Items.OAK_LOG, 6);
        site.watch();
        UUID job = site.order(key(Items.STICK), 48);
        site.has(Items.OAK_LOG, 0);
        helper.runAfterDelay(50, () -> {
            site.archive.capacity = 0;
            helper.assertTrue(site.board.cancel(job), "cannot be cancelled");
            site.check("after cancelling");
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(site.job(job) != null && site.job(job).state() == JobState.NO_ROOM, "a full storage does not hold it up");
            site.restart();
            helper.assertTrue(site.job(job) != null, "it is gone after a restart");
            site.archive.capacity = 1000;
        });
        helper.runAfterDelay(110, () -> {
            site.done();
            site.has(Items.OAK_LOG, 4);
            helper.assertFalse(site.board.cancel(job), "it can be cancelled twice");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 600)
    public static void assemblersAreFasterWithUpgradesAndStopWithoutPower(GameTestHelper helper) {
        Site site = new Site(helper);
        AssemblerBlockEntity assembler = site.assembler(MIDDLE, planks(false));
        wood(site);
        site.put(Items.OAK_LOG, 10);
        int time = assembler.time();
        helper.assertTrue(assembler.upgrades().insertItem(0, new ItemStack(ModItems.EFFICIENCY_UPGRADE.get()), false).getCount() == 1, "takes a wrong upgrade");
        helper.assertTrue(assembler.upgrades().insertItem(0, new ItemStack(ModItems.SPEED_UPGRADE.get(), 3), false).getCount() == 1, "takes a wrong number of upgrades");
        helper.assertValueEqual(assembler.time(), time / 4, "ticks with two upgrades");
        site.archive.power = 0;
        site.watch();
        UUID job = site.order(key(Items.OAK_PLANKS), 4);
        helper.runAfterDelay(20, () -> {
            site.waitsFor(job, "no_power");
            site.archive.power = 1_000_000;
        });
        helper.runAfterDelay(60, () -> {
            site.done();
            // Broken in the middle of the next one. Everything stays with the job.
            UUID next = site.order(key(Items.OAK_PLANKS), 4);
            site.board.tick();
            helper.getLevel().destroyBlock(helper.absolutePos(MIDDLE), true);
            helper.runAfterDelay(15, () -> {
                site.waitsFor(next, "no_assembler");
                helper.assertValueEqual(site.board.held(), Map.of(key(Items.OAK_LOG), 1L), "what the job has");
                helper.assertValueEqual(dropped(helper, CraftContent.BLUEPRINT.get()), 1, "blueprints dropped");
                helper.assertValueEqual(dropped(helper, ModItems.SPEED_UPGRADE.get()), 2, "upgrades dropped");
                helper.assertValueEqual(dropped(helper, CraftContent.ASSEMBLER), 1, "Assemblers dropped");
                site.assembler(MIDDLE.above(), planks(false));
            });
            helper.runAfterDelay(80, () -> {
                site.done();
                site.has(Items.OAK_PLANKS, 8);
                helper.succeed();
            });
        });
    }

    private static int dropped(GameTestHelper helper, ItemLike item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MIDDLE)).inflate(3)).stream().map(ItemEntity::getItem).filter(s -> s.is(item.asItem())).mapToInt(ItemStack::getCount).sum();
    }

    /** Three cakes use the same three buckets of milk only once each, and give the buckets back. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void bucketsComeBack(GameTestHelper helper) {
        Site site = new Site(helper);
        site.assembler(MIDDLE, crafting("cake", false, of(Items.CAKE, 1), Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT));
        site.put(Items.MILK_BUCKET, 9);
        site.put(Items.SUGAR, 6);
        site.put(Items.EGG, 3);
        site.put(Items.WHEAT, 9);
        site.worth.put(key(Items.MILK_BUCKET), 1);
        site.worth.put(key(Items.BUCKET), 1);
        site.watch();
        site.order(key(Items.CAKE), 3);
        helper.succeedWhen(() -> {
            site.done();
            site.has(Items.CAKE, 3);
            site.has(Items.BUCKET, 9);
        });
    }

    /** A mod of one of the ingredients is gone. The job ends, what is known goes to storage, and the rest is kept until the mod is back. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void thingsOfMissingModsAreKept(GameTestHelper helper) {
        Site site = new Site(helper);
        site.assembler(MIDDLE, crafting("cake", false, of(Items.CAKE, 1), Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT));
        for (var item : List.of(Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.WHEAT)) site.put(item, 6);
        site.order(key(Items.CAKE), 2);
        helper.runAfterDelay(10, () -> {
            site.restart(tag -> rename(tag, "minecraft:egg", "gone_mod:egg"));
            helper.assertTrue(site.board.jobs().isEmpty() && !site.board.isEmpty(), "it does not know that something is kept");
        });
        helper.runAfterDelay(40, () -> {
            for (var item : List.of(Items.MILK_BUCKET, Items.WHEAT)) site.has(item, 6);
            site.has(Items.EGG, 4);
            site.restart();
            site.restart(tag -> rename(tag, "gone_mod:egg", "minecraft:egg"));
        });
        helper.runAfterDelay(70, () -> {
            site.has(Items.EGG, 6);
            site.has(Items.SUGAR, 6);
            helper.assertTrue(site.board.isEmpty(), "something is left");
            helper.succeed();
        });
    }

    private static void rename(Tag tag, String from, String to) {
        if (tag instanceof ListTag list) list.forEach(each -> rename(each, from, to));
        if (tag instanceof CompoundTag compound) for (String name : Set.copyOf(compound.getAllKeys())) {
            if (compound.getString(name).equals(from)) compound.putString(name, to);
            else rename(compound.get(name), from, to);
        }
    }

    /** Whoever ordered gets the advancement when the job is finished, but not for a cancelled one. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void delegationIsRewarded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var advancement = level.getServer().getAdvancements().get(Aetherworks.id("progress/" + CraftContent.DELEGATION));
        helper.assertTrue(advancement != null && advancement.value().criteria().keySet().equals(Set.of(CraftContent.DELEGATION)), "no such advancement");
        Site site = new Site(helper);
        site.ticking = false;
        site.assembler(MIDDLE, planks(false));
        site.put(Items.OAK_LOG, 2);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "craft-tester"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        try {
            for (boolean cancelled : new boolean[]{true, false}) {
                UUID plan = site.board.plan(player.getUUID(), key(Items.OAK_PLANKS), 4);
                site.board.tick();
                UUID job = site.board.start(plan);
                helper.assertTrue(job != null, "the job does not start");
                if (cancelled) site.board.cancel(job);
                for (int i = 0; i < 100; i++) site.board.tick();
                site.done();
                helper.assertValueEqual(player.getAdvancements().getOrStartProgress(advancement).isDone(), !cancelled, "earned");
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    // ---- Jobs in machines ----

    /** As the blueprint would have been written before 1.0, when some jobs gave less. Null if nothing was different. */
    @Nullable
    private static Processing old(MachineRecipe recipe) {
        Processing now = Blueprints.of(recipe);
        if (now == null) return null;
        List<Amount> out = now.outputs().stream().filter(a -> !isNew(a.key())).toList();
        return out.isEmpty() || out.size() == now.outputs().size() || now.inputs().stream().anyMatch(a -> isNew(a.key())) ? null : new Processing(now.inputs(), out, now.machine(), now.catalyst());
    }

    private static boolean isNew(ArchiveKey key) {
        for (AetherMaterial m : AetherMaterial.values()) {
            if (!m.isAscendanceAge()) continue;
            if (key instanceof ArchiveKey.FluidKey fluid ? m.kind.isFluid() && fluid.stack(1).is(ModFluids.of(m).source().get())
                    : Stream.of(Form.values()).anyMatch(f -> m.has(f) && ((ItemKey) key).stack(1).is(MaterialItems.item(m, f)))) return true;
        }
        return false;
    }

    /** Several jobs of 0.3 give a new metal as well. Blueprints that do not know of it still work, and it is stored too. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void blueprintsOfOlderVersionsStillWork(GameTestHelper helper) {
        Set<String> changed = new HashSet<>();
        for (var holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get())) {
            Processing data = old(holder.value());
            // These two came with 1.0. They give something old beside something new.
            if (data == null || Set.of("electrolyser/deuterium", "chemical_reactor/helium").contains(holder.id().getPath())) continue;
            changed.add(holder.id().getPath());
            helper.assertTrue(Blueprints.work(helper.getLevel(), data) != null, "a blueprint for " + holder.id() + " from 0.3 is of no use");
        }
        helper.assertValueEqual(changed, Set.of("leaching_vat/titanium", "leaching_vat/tungsten", "leaching_vat/monazite", "centrifuge/brine"), "jobs that give more than in 0.3");

        Site site = new Site(helper);
        Processing monazite = old((MachineRecipe) helper.getLevel().getRecipeManager().byKey(Aetherworks.id("leaching_vat/monazite")).orElseThrow().value());
        MachineBlockEntity vat = site.machine(MIDDLE, MachineType.LEACHING_VAT);
        site.foreman(MIDDLE.west(), monazite);
        for (Amount in : monazite.inputs()) site.put(in.key(), 2 * in.amount());
        ArchiveKey neodymium = monazite.outputs().getFirst().key(), thorium = key(MaterialItems.item(AetherMaterial.THORIUM, Form.NUGGET));
        site.order(neodymium, 8);
        helper.startSequence().thenWaitUntil(site::done).thenExecute(() -> {
            helper.assertValueEqual(site.archive.amount(neodymium), 8L, "neodymium");
            long inside = 0;
            for (int i = 0; i < vat.items.getSlots(); i++) if (thorium instanceof ItemKey k && k.matches(vat.items.getStackInSlot(i))) inside += vat.items.getStackInSlot(i).getCount();
            helper.assertValueEqual(site.archive.amount(thorium) + inside, 4L, "thorium stored and in the vat");
        }).thenSucceed();
    }

    /** Murksteel gave four ingots in 0.3 and gives two now. A blueprint that still promises four is refused rather than believed. */
    @GameTest(template = "arena")
    public static void blueprintsThatPromiseTooMuchAreRefused(GameTestHelper helper) {
        Processing now = recipe(helper, MachineType.AETHER_FORGE, "murksteel");
        helper.assertValueEqual(now.outputs().getFirst().amount(), 2L, "murksteel");
        Processing old = new Processing(now.inputs(), List.of(new Amount(now.outputs().getFirst().key(), 4)), now.machine(), now.catalyst());
        helper.assertTrue(Blueprints.work(helper.getLevel(), old) == null, "four ingots are still promised");
        Site site = new Site(helper);
        site.foreman(MIDDLE, old);
        for (Amount in : now.inputs()) site.put(in.key(), in.amount());
        helper.assertFalse(site.board.craftable().contains(now.outputs().getFirst().key()), "murksteel can be ordered with an old blueprint");
        helper.succeed();
    }

    /** As the jobs would have been saved when a crusher still gave four. */
    private static void promiseFour(CompoundTag saved) {
        for (Tag each : saved.getList("Jobs", Tag.TAG_COMPOUND)) {
            CompoundTag job = (CompoundTag) each, wanted = job.getCompound("Wanted");
            wanted.putLong("amount", 2 * wanted.getLong("amount"));
            for (Tag step : job.getList("Steps", Tag.TAG_COMPOUND)) ((CompoundTag) step).getCompound("Blueprint").getList("outputs", Tag.TAG_COMPOUND).getCompound(0).putLong("amount", 4);
            for (Tag run : job.getList("Runs", Tag.TAG_COMPOUND)) ((CompoundTag) run).getList("Expected", Tag.TAG_COMPOUND).getCompound(0).putLong("amount", 4);
        }
    }

    /** The recipe gives less than when the job began. Nothing is lost or made up, and the machine is free again. */
    @GameTest(template = "arena", timeoutTicks = 1100)
    public static void jobsOutliveASmallerYield(GameTestHelper helper) {
        Site site = crushers(helper, 1, 4);
        UUID first = site.order(crushed(), 4);
        UUID[] next = {null};
        helper.runAfterDelay(30, () -> site.restart(CraftTests::promiseFour));
        helper.runAfterDelay(300, () -> {
            // One set was in the crusher. The other cannot begin.
            site.waitsFor(first, "broken");
            helper.assertValueEqual(site.job(first).steps().getFirst().running(), 0L, "sets at work");
            helper.assertValueEqual(site.board.held(), Map.of(crushed(), 2L, key(Items.RAW_IRON), 1L), "what the job has");
            next[0] = site.order(crushed(), 2);
        });
        helper.runAfterDelay(460, () -> {
            helper.assertTrue(site.job(next[0]) == null, "the crusher is not free: " + site.board.jobs());
            helper.assertTrue(site.board.cancel(first), "cannot be cancelled");
        });
        helper.runAfterDelay(480, () -> {
            site.done();
            helper.assertValueEqual(site.archive.amount(crushed()), 4L, "crushed iron");
            site.has(Items.RAW_IRON, 2);
            // With nothing left to begin the job ends by itself.
            next[0] = site.order(crushed(), 2);
        });
        helper.runAfterDelay(510, () -> site.restart(CraftTests::promiseFour));
        helper.runAfterDelay(800, () -> {
            site.done();
            helper.assertValueEqual(site.archive.amount(crushed()), 6L, "crushed iron in the end");
            site.has(Items.RAW_IRON, 1);
            helper.succeed();
        });
    }

    /** Three crushers work at the same time, through a restart. */
    @GameTest(template = "arena", timeoutTicks = 700)
    public static void ordersUseSeveralMachines(GameTestHelper helper) {
        Site site = crushers(helper, 3, 6);
        UUID job = site.order(crushed(), 12);
        helper.runAfterDelay(15, () -> helper.assertValueEqual(site.job(job).steps().getFirst().running(), 3L, "crushers at work"));
        helper.runAfterDelay(60, site::restart);
        helper.runAfterDelay(125, site::restart);
        // Two rounds of 120 ticks. One crusher alone would need six.
        helper.runAfterDelay(330, () -> {
            site.done();
            helper.assertValueEqual(site.archive.amount(crushed()), 12L, "crushed iron");
            helper.succeed();
        });
    }

    /** A crusher breaks in the middle. What was in it lies on the ground, and the job takes more from storage, or says what is missing. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void brokenMachinesAreReplaced(GameTestHelper helper) {
        Site site = crushers(helper, 2, 3);
        UUID job = site.order(crushed(), 4);
        helper.runAfterDelay(50, () -> breakAndPickUp(site, MIDDLE.east()));
        helper.runAfterDelay(320, () -> {
            site.done();
            helper.assertValueEqual(site.archive.amount(crushed()), 4L, "crushed iron");
            site.has(Items.RAW_IRON, 0);
            // Now there is none left, so the next loss cannot be made up for.
            site.put(Items.RAW_IRON, 1);
            site.changeBy(2);
            UUID next = site.order(crushed(), 2);
            helper.runAfterDelay(40, () -> breakAndPickUp(site, MIDDLE.west()));
            helper.runAfterDelay(70, () -> {
                site.waitsFor(next, "missing");
                site.machine(MIDDLE.north(), MachineType.CRUSHER);
                site.put(Items.RAW_IRON, 1);
                site.changeBy(2);
            });
            helper.runAfterDelay(260, () -> {
                site.done();
                helper.assertValueEqual(site.archive.amount(crushed()), 6L, "crushed iron after the second loss");
                helper.succeed();
            });
        });
        helper.assertTrue(job != null, "no job");
    }

    /** Breaks a crusher at work. Its raw iron must lie there, and is taken away, because tests nearby could do something to it. */
    private static void breakAndPickUp(Site site, BlockPos pos) {
        site.helper.getLevel().destroyBlock(site.helper.absolutePos(pos), true);
        site.check("after breaking a machine");
        site.helper.assertValueEqual(dropped(site.helper, Items.RAW_IRON), 1, "raw iron on the ground");
        for (ItemEntity item : site.helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(site.helper.absolutePos(MIDDLE)).inflate(3))) item.discard();
        site.changeBy(-2);
    }

    /** Without a Foreman the machine finishes, and its things stay there until another one comes. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void brokenForemenAreReplaced(GameTestHelper helper) {
        Site site = crushers(helper, 1, 2);
        UUID job = site.order(crushed(), 4);
        helper.runAfterDelay(50, () -> helper.getLevel().destroyBlock(helper.absolutePos(MIDDLE), true));
        helper.runAfterDelay(170, () -> {
            site.waitsFor(job, "unreachable");
            helper.assertValueEqual(site.board.held(), Map.of(key(Items.RAW_IRON), 1L), "what the job has");
            site.restart();
            site.foreman(MIDDLE, crushing(helper));
        });
        helper.runAfterDelay(330, () -> {
            site.done();
            helper.assertValueEqual(site.archive.amount(crushed()), 4L, "crushed iron");
            helper.succeed();
        });
    }

    /** One set is in the machine when the job is cancelled. It is finished, the rest goes back at once. */
    @GameTest(template = "arena", timeoutTicks = 500)
    public static void cancellingLetsMachinesFinish(GameTestHelper helper) {
        Site site = crushers(helper, 1, 5);
        UUID job = site.order(crushed(), 10);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(site.board.cancel(job), "cannot be cancelled");
            site.board.tick();
            site.has(Items.RAW_IRON, 4);
            helper.assertTrue(site.job(job).state() == JobState.CANCELLING, "it is " + site.job(job).state());
            helper.assertFalse(site.board.abandon(job), "it gives up on a machine that works");
            site.restart();
        });
        helper.runAfterDelay(170, () -> {
            site.done();
            helper.assertValueEqual(site.archive.amount(crushed()), 2L, "crushed iron");
            helper.succeed();
        });
    }

    /** A machine that never gives anything. Only a cancelled job may give up on it, and only after a minute. */
    @GameTest(template = "arena", timeoutTicks = 1700)
    public static void silentMachinesCanBeGivenUp(GameTestHelper helper) {
        Site site = new Site(helper);
        site.foreman(MIDDLE, work(List.of(of(Items.RAW_IRON, 1)), of(Items.IRON_INGOT, 1)));
        helper.setBlock(MIDDLE.below(), Blocks.FURNACE);
        site.machines.add(MIDDLE.below());
        site.worth.put(key(Items.RAW_IRON), 1);
        site.put(Items.RAW_IRON, 2);
        site.watch();
        UUID job = site.order(key(Items.IRON_INGOT), 2);
        helper.runAfterDelay(JobData.SILENCE - 100, () -> {
            helper.assertFalse(site.board.abandon(job), "a job that goes on is given up");
            site.board.cancel(job);
            helper.assertFalse(site.board.abandon(job), "it is given up too soon");
            site.restart();
        });
        helper.runAfterDelay(JobData.SILENCE + 60, () -> {
            site.waitsFor(job, "silent");
            helper.assertTrue(site.board.abandon(job), "it cannot be given up");
        });
        helper.runAfterDelay(JobData.SILENCE + 80, () -> {
            site.done();
            site.has(Items.RAW_IRON, 1);
            helper.assertTrue(helper.<FurnaceBlockEntity>getBlockEntity(MIDDLE.below()).getItem(0).is(Items.RAW_IRON), "what is in the machine is gone");
            helper.succeed();
        });
    }

    /** Over a conduit. Without a die nothing goes in, and the job says so. */
    @GameTest(template = "arena", timeoutTicks = 700)
    public static void pressesNeedTheirDie(GameTestHelper helper) {
        Site site = new Site(helper);
        Processing plates = recipe(helper, MachineType.PRESS, "iron_plate");
        ArchiveKey ingot = plates.inputs().getFirst().key(), plate = plates.outputs().getFirst().key();
        site.foreman(new BlockPos(2, 2, 4), plates);
        for (int x = 3; x <= 5; x++) conduit(helper, new BlockPos(x, 2, 4), PipeKind.ITEM);
        MachineBlockEntity press = site.machine(new BlockPos(6, 2, 4), MachineType.PRESS);
        site.worth.put(ingot, 1);
        site.worth.put(plate, 1);
        site.put(ingot, 3);
        site.watch();
        UUID job = site.order(plate, 3);
        helper.runAfterDelay(30, () -> {
            site.waitsFor(job, "no_catalyst");
            helper.assertTrue(press.items.getStackInSlot(0).isEmpty(), "something went in");
            press.items.setStackInSlot(1, ((ItemKey) plates.catalyst().orElseThrow()).stack(1));
        });
        helper.startSequence().thenWaitUntil(site::done).thenExecute(() -> {
            helper.assertValueEqual(site.archive.amount(plate), 3L, "plates");
            helper.assertTrue(((ItemKey) plates.catalyst().get()).matches(press.items.getStackInSlot(1)), "the die is gone");
        }).thenSucceed();
    }

    private static PipeBlockEntity conduit(GameTestHelper helper, BlockPos pos, PipeKind kind) {
        helper.setBlock(pos, ModBlocks.CONDUIT.get());
        PipeBlockEntity bundle = helper.getBlockEntity(pos);
        conduit(helper, pos, kind, bundle);
        return bundle;
    }

    private static void conduit(GameTestHelper helper, BlockPos pos, PipeKind kind, PipeBlockEntity bundle) {
        if (bundle.conduit(kind) == null) bundle.add(kind, ConduitTier.BASIC);
    }

    /** Logs, dust and water into one machine that touches the Foreman. */
    @GameTest(template = "arena", timeoutTicks = 700)
    public static void itemsAndFluidsGoTogether(GameTestHelper helper) {
        Site site = new Site(helper);
        Processing paper = recipe(helper, MachineType.CHEMICAL_REACTOR, "paper");
        site.foreman(MIDDLE, paper);
        MachineBlockEntity reactor = site.machine(MIDDLE.east(), MachineType.CHEMICAL_REACTOR);
        for (Amount input : paper.inputs()) site.put(input.key(), input.amount() * 3);
        // Counted by the logs. Twelve sheets come from two of them.
        site.worth.put(paper.inputs().getFirst().key(), 6);
        site.worth.put(key(Items.PAPER), 1);
        site.watch();
        UUID job = site.order(key(Items.PAPER), 36);
        // Something else in a tank would spoil the work.
        helper.runAfterDelay(60, () -> helper.assertTrue(reactor.progress() > 0, "the reactor does not work: " + site.job(job).steps()));
        helper.startSequence().thenWaitUntil(site::done).thenExecute(() -> {
            site.has(Items.PAPER, 36);
            helper.assertValueEqual(site.archive.amount(water()), 0L, "water left");
        }).thenSucceed();
    }

    /** Items and water over one bundle of conduits. The colours have to be the same at both ends. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void conduitsNeedTheSameColour(GameTestHelper helper) {
        Site site = new Site(helper);
        Processing paper = recipe(helper, MachineType.CHEMICAL_REACTOR, "paper");
        site.foreman(new BlockPos(2, 2, 4), paper);
        PipeBlockEntity first = conduit(helper, new BlockPos(3, 2, 4), PipeKind.ITEM);
        conduit(helper, new BlockPos(3, 2, 4), PipeKind.FLUID, first);
        PipeBlockEntity last = conduit(helper, new BlockPos(4, 2, 4), PipeKind.ITEM);
        conduit(helper, new BlockPos(4, 2, 4), PipeKind.FLUID, last);
        site.machine(new BlockPos(5, 2, 4), MachineType.CHEMICAL_REACTOR);
        for (Amount input : paper.inputs()) site.put(input.key(), input.amount() * 2);
        site.worth.put(paper.inputs().getFirst().key(), 6);
        site.worth.put(key(Items.PAPER), 1);
        site.watch();
        first.conduit(PipeKind.FLUID).change(Direction.WEST, s -> s.channel = 5);
        UUID job = site.order(key(Items.PAPER), 24);
        helper.runAfterDelay(20, () -> {
            site.waitsFor(job, "closed");
            helper.assertValueEqual(site.board.held().get(water()), 1000L, "water of the job");
            last.conduit(PipeKind.FLUID).change(Direction.EAST, s -> s.channel = 5);
        });
        helper.startSequence().thenWaitUntil(site::done).thenExecute(() -> site.has(Items.PAPER, 24)).thenSucceed();
    }

    /** Somebody takes the raw iron out of a crusher while it works, and later puts it into storage. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void emptiedMachinesAreFilledAgain(GameTestHelper helper) {
        Site site = crushers(helper, 1, 2);
        UUID job = site.order(crushed(), 2);
        helper.runAfterDelay(50, () -> {
            MachineBlockEntity crusher = helper.getBlockEntity(MIDDLE.east());
            helper.assertValueEqual(crusher.items.getStackInSlot(0).getCount(), 1, "raw iron in the crusher");
            crusher.items.setStackInSlot(0, ItemStack.EMPTY);
            site.put(Items.RAW_IRON, 1);
            helper.assertTrue(site.job(job) != null, "the job is gone");
        });
        helper.startSequence().thenWaitUntil(site::done).thenExecute(() -> {
            helper.assertValueEqual(site.archive.amount(crushed()), 2L, "crushed iron");
            site.has(Items.RAW_IRON, 1);
        }).thenSucceed();
    }

    /** Nothing is put into a machine that somebody else uses, or whose side is closed. */
    @GameTest(template = "arena", timeoutTicks = 600)
    public static void machinesOfOthersAreLeftAlone(GameTestHelper helper) {
        Site site = crushers(helper, 1, 1);
        MachineBlockEntity crusher = helper.getBlockEntity(MIDDLE.east());
        crusher.items.setStackInSlot(0, new ItemStack(Items.RAW_COPPER, 1));
        UUID job = site.order(crushed(), 2);
        helper.runAfterDelay(20, () -> {
            site.waitsFor(job, "busy");
            helper.assertTrue(crusher.items.getStackInSlot(0).is(Items.RAW_COPPER), "the copper is gone");
            crusher.items.setStackInSlot(0, ItemStack.EMPTY);
            while (crusher.side(Direction.WEST) != com.aetherworks.machine.SideMode.OFF) crusher.cycleSide(Direction.WEST);
        });
        helper.runAfterDelay(40, () -> {
            site.waitsFor(job, "closed");
            helper.setBlock(MIDDLE.east(), Blocks.CHEST);
        });
        helper.runAfterDelay(60, () -> {
            site.waitsFor(job, "no_machine");
            helper.succeed();
        });
    }

    /** Two jobs with one crusher. Neither gets the results of the other, and a Planning Core lets both run. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void jobsTakeTurns(GameTestHelper helper) {
        Site site = crushers(helper, 2, 4);
        site.assembler(MIDDLE.above(), planks(false));
        site.put(Items.OAK_LOG, 1);
        UUID first = site.order(crushed(), 4), second = site.order(key(Items.OAK_PLANKS), 4);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(site.job(second) != null, "the second job did not wait");
            site.waitsFor(second, "queued");
            helper.setBlock(new BlockPos(1, 2, 1), CraftContent.PLANNING_CORE.get());
            PlanningCoreBlockEntity core = helper.getBlockEntity(new BlockPos(1, 2, 1));
            core.connect(site.archive);
            site.archive.providers.add(core);
        });
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(site.job(second) == null && site.job(first) != null, "the second job did not run beside the first");
            site.has(Items.OAK_PLANKS, 4);
        });
        helper.runAfterDelay(170, () -> {
            site.done();
            helper.succeed();
        });
    }

    /** More than one set in a machine at once, and results that come back through storage. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void resultsMayComeThroughStorage(GameTestHelper helper) {
        Site site = new Site(helper);
        ForemanBlockEntity foreman = site.foreman(MIDDLE, work(List.of(of(Items.RAW_IRON, 1)), of(Items.IRON_INGOT, 1)));
        press(helper, foreman, ForemanBlockEntity.MORE, 2);
        BlockPos below = MIDDLE.below();
        helper.setBlock(below, Blocks.FURNACE);
        FurnaceBlockEntity furnace = helper.getBlockEntity(below);
        furnace.setItem(1, new ItemStack(Items.COAL, 4));
        site.machines.add(below);
        site.worth.put(key(Items.RAW_IRON), 1);
        site.worth.put(key(Items.IRON_INGOT), 1);
        site.put(Items.RAW_IRON, 3);
        site.watch();
        UUID job = site.order(key(Items.IRON_INGOT), 3);
        helper.runAfterDelay(35, () -> helper.assertValueEqual(furnace.getItem(0).getCount(), 3, "raw iron in the furnace"));
        // Something like an Intake at another side empties it, before the Foreman does.
        helper.onEachTick(() -> {
            ItemStack made = furnace.getItem(2);
            if (made.isEmpty()) return;
            furnace.setItem(2, ItemStack.EMPTY);
            helper.assertValueEqual(site.archive.insert(ArchiveKey.of(made), made.getCount(), false), (long) made.getCount(), "ingots taken");
        });
        helper.startSequence().thenWaitUntil(site::done).thenExecute(() -> {
            site.has(Items.IRON_INGOT, 3);
            helper.assertTrue(site.job(job) == null, "it is not done");
        }).thenSucceed();
    }

    /** What nobody ordered only leaves a machine while there is room, and is never lost. */
    @GameTest(template = "arena", timeoutTicks = 600)
    public static void fullStorageStopsResults(GameTestHelper helper) {
        Site site = crushers(helper, 1, 1);
        site.order(crushed(), 2);
        helper.runAfterDelay(20, () -> site.archive.capacity = 1);
        helper.runAfterDelay(160, () -> {
            helper.assertTrue(site.board.jobs().size() == 1 && site.board.jobs().getFirst().state() == JobState.NO_ROOM, "it is " + site.board.jobs());
            helper.assertValueEqual(site.archive.amount(crushed()), 1L, "crushed iron that fits");
            site.restart();
        });
        helper.runAfterDelay(180, () -> {
            site.archive.setOnline(false);
            site.board.tick();
            helper.assertValueEqual(site.board.held(), Map.of(crushed(), 1L), "what the job has");
            site.ticking = false;
            site.archive.setOnline(true);
            site.archive.capacity = 100;
            site.ticking = true;
        });
        helper.runAfterDelay(200, () -> {
            site.done();
            helper.assertValueEqual(site.archive.amount(crushed()), 2L, "crushed iron");
            helper.succeed();
        });
    }

    /** As much as wanted is kept there, by one job after the other. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void stockIsKept(GameTestHelper helper) {
        Site site = new Site(helper);
        site.assembler(MIDDLE, planks(false));
        wood(site);
        site.put(Items.OAK_LOG, 10);
        site.watch();
        helper.assertTrue(site.board.keep(key(Items.OAK_PLANKS), 7), "cannot be kept");
        for (int i = 0; i < JobBoard.MAX_STOCK - 1; i++) helper.assertTrue(site.board.keep(key(BuiltInRegistries.ITEM.byId(100 + i)), 1), "too few kinds");
        helper.assertFalse(site.board.keep(key(Items.NETHER_STAR), 1), "too many kinds");
        for (int i = 0; i < JobBoard.MAX_STOCK - 1; i++) site.board.keep(key(BuiltInRegistries.ITEM.byId(100 + i)), 0);
        helper.assertValueEqual(site.board.stock(), Map.of(key(Items.OAK_PLANKS), 7L), "stock");
        helper.runAfterDelay(45, () -> {
            helper.assertValueEqual(site.board.jobs().size(), 1, "jobs");
            site.restart();
            helper.assertValueEqual(site.board.stock(), Map.of(key(Items.OAK_PLANKS), 7L), "stock after a restart");
        });
        helper.runAfterDelay(200, () -> {
            site.done();
            site.has(Items.OAK_PLANKS, 8);
            site.archive.extract(key(Items.OAK_PLANKS), 2, false);
            site.changeBy(-4);
        });
        helper.runAfterDelay(300, () -> {
            site.has(Items.OAK_PLANKS, 10);
            helper.assertFalse(site.board.isEmpty(), "stock is not worth keeping");
            site.board.keep(key(Items.OAK_PLANKS), 0);
            helper.assertTrue(site.board.isEmpty(), "something is left");
            helper.succeed();
        });
    }

    // ---- What once went wrong ----

    /** Things on the ground vanish when a test ends, which must not count as a loss. */
    @GameTest(template = "arena")
    public static void theEndOfATestIsNoLoss(GameTestHelper helper) {
        Site site = crushers(helper, 0, 1);
        helper.runAfterDelay(5, () -> {
            helper.spawnItem(Items.RAW_IRON, 4.5f, 3, 4.5f);
            site.changeBy(2);
            site.check("with raw iron on the ground");
            helper.succeed();
            site.onTick();
        });
    }

    /** Fluid that an essence has spared, of the wrong kind or too much of it, must not block an Infuser for good. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void leftoverFluidIsPutAway(GameTestHelper helper) {
        Site site = new Site(helper);
        Processing umbra = recipe(helper, MachineType.INFUSER, "umbra_from_ichor"), cores = recipe(helper, MachineType.INFUSER, "aether_core");
        ArchiveKey aether = ArchiveKey.of(ModFluids.LIQUID_AETHER.stack(1));
        site.foreman(MIDDLE, umbra, cores);
        MachineBlockEntity infuser = site.machine(MIDDLE.east(), MachineType.INFUSER);
        for (Processing data : List.of(umbra, cores)) for (Amount input : data.inputs()) site.put(input.key(), input.amount());
        infuser.tanks[0].fill(ModFluids.LIQUID_AETHER.stack(250), IFluidHandler.FluidAction.EXECUTE);
        site.archive.capacity = site.archive.contents().values().stream().mapToLong(Long::longValue).sum() - umbra.inputs().stream().mapToLong(Amount::amount).sum();
        UUID job = site.order(umbra.outputs().getFirst().key(), 4);
        helper.runAfterDelay(30, () -> {
            site.waitsFor(job, "leftover");
            helper.assertValueEqual(infuser.tanks[0].getFluidAmount(), 250, "liquid aether while storage is full");
            // Room for a part of it.
            site.archive.capacity += 100;
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(infuser.tanks[0].getFluidAmount() == 150 && site.archive.amount(aether) == 350, "liquid aether in the tank " + infuser.tanks[0].getFluidAmount() + ", stored " + site.archive.amount(aether));
            site.archive.capacity = Long.MAX_VALUE;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(helper.getTick() > 60, "too soon")).thenWaitUntil(site::done).thenExecute(() -> {
            helper.assertValueEqual(site.archive.amount(umbra.outputs().getFirst().key()), 4L, "Umbra shards");
            helper.assertValueEqual(site.archive.amount(aether), 500L, "liquid aether stored");
            // Now a tank with the right fluid that is full.
            infuser.tanks[0].fill(ModFluids.LIQUID_AETHER.stack(8000), IFluidHandler.FluidAction.EXECUTE);
            site.order(cores.outputs().getFirst().key(), 2);
        }).thenWaitUntil(site::done).thenExecute(() -> {
            helper.assertValueEqual(site.archive.amount(cores.outputs().getFirst().key()), 2L, "Aether Cores");
            helper.assertValueEqual(site.archive.amount(aether) + infuser.tanks[0].getFluidAmount(), 500L + 8000 - 250, "liquid aether altogether");
        }).thenSucceed();
    }

    /** Water that a machine is working on belongs to somebody, even if no item lies in it. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void fluidsInUseStayInTheirMachine(GameTestHelper helper) {
        Site site = new Site(helper);
        Processing water = recipe(helper, MachineType.ELECTROLYSER, "water");
        site.foreman(MIDDLE, water);
        MachineBlockEntity cell = site.machine(MIDDLE.east(), MachineType.ELECTROLYSER);
        cell.items.setStackInSlot(cell.type.itemsIn - 1, ((ItemKey) water.catalyst().orElseThrow()).stack(1));
        cell.tanks[0].fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
        site.put(water(), 1000);
        UUID job = site.order(water.outputs().getFirst().key(), 1000);
        helper.runAfterDelay(60, () -> {
            site.waitsFor(job, "busy");
            helper.assertTrue(site.archive.amount(water()) == 0 && cell.tanks[0].getFluidAmount() == 8000, "water was taken: " + site.archive.contents());
            helper.succeed();
        });
    }

    /** The first Foreman reaches the mixer with items only. The second one sends the things and must get the slurry. */
    @GameTest(template = "arena", timeoutTicks = 500)
    public static void allForemenBringResults(GameTestHelper helper) {
        Site site = new Site(helper);
        Processing slurry = recipe(helper, MachineType.SLURRY_MIXER, "iron");
        ForemanBlockEntity items = site.foreman(new BlockPos(2, 2, 4));
        press(helper, items, MakerMenu.HIGHER, 1);
        for (int x = 3; x <= 4; x++) conduit(helper, new BlockPos(x, 2, 4), PipeKind.ITEM);
        site.machine(new BlockPos(5, 2, 4), MachineType.SLURRY_MIXER);
        site.foreman(new BlockPos(6, 2, 4), slurry);
        for (Amount input : slurry.inputs()) site.put(input.key(), input.amount() * 2);
        ArchiveKey made = slurry.outputs().getFirst().key();
        long each = Blueprints.work(helper.getLevel(), slurry).main().amount();
        site.order(made, 2 * each);
        helper.startSequence().thenWaitUntil(site::done).thenExecute(() -> helper.assertValueEqual(site.archive.amount(made), 2 * each, "slurry")).thenSucceed();
    }

    /** Something else empties the crusher each time before the Foreman looks. The job must not feed it all the raw iron there is. */
    @GameTest(template = "arena", timeoutTicks = 1300)
    public static void resultsThatGoElsewhereAreNotMadeAgain(GameTestHelper helper) {
        Site site = crushers(helper, 1, 6);
        MachineBlockEntity crusher = helper.getBlockEntity(MIDDLE.east());
        ItemStack[] chest = {ItemStack.EMPTY};
        boolean[] taking = {true};
        // In this order, so that the Foreman never comes first.
        site.ticking = false;
        helper.onEachTick(() -> {
            if (helper.testInfo.isDone()) return;
            for (int slot = crusher.type.itemsIn; taking[0] && slot < crusher.type.firstUpgrade(); slot++) {
                ItemStack out = crusher.items.extractItem(slot, 64, false);
                if (out.isEmpty()) continue;
                site.changeBy(-site.worth(out));
                chest[0] = out.copyWithCount(out.getCount() + chest[0].getCount());
            }
            site.tick();
        });
        UUID job = site.order(crushed(), 2);
        helper.runAfterDelay(300, site::restart);
        helper.runAfterDelay(600, () -> {
            site.waitsFor(job, "elsewhere");
            site.has(Items.RAW_IRON, 5);
            helper.assertValueEqual(chest[0].getCount(), 2, "crushed iron taken away");
            // Somebody brings it.
            site.changeBy(site.worth(chest[0]));
            site.put(crushed(), 2);
        });
        UUID[] next = {null};
        helper.runAfterDelay(630, () -> {
            site.done();
            helper.assertValueEqual(site.archive.amount(crushed()), 2L, "crushed iron");
            next[0] = site.order(crushed(), 2 + 2);
        });
        helper.runAfterDelay(1000, () -> {
            site.waitsFor(next[0], "elsewhere");
            site.has(Items.RAW_IRON, 3);
            helper.assertValueEqual(site.board.held(), Map.of(key(Items.RAW_IRON), 1L), "what the job has");
            site.board.cancel(next[0]);
        });
        helper.runAfterDelay(1030, () -> {
            site.done();
            site.has(Items.RAW_IRON, 4);
            helper.succeed();
        });
    }

    /** Of two sets the first is finished and carried off, and the second is taken out unused. Only the second is done again. */
    @GameTest(template = "arena", timeoutTicks = 1300)
    public static void onlyUnusedSetsAreSentAgain(GameTestHelper helper) {
        Site site = crushers(helper, 1, 4);
        press(helper, (ForemanBlockEntity) site.makers.getFirst(), ForemanBlockEntity.MORE, 1);
        MachineBlockEntity crusher = helper.getBlockEntity(MIDDLE.east());
        int[] taken = {0};
        site.ticking = false;
        helper.onEachTick(() -> {
            if (helper.testInfo.isDone()) return;
            if (taken[0] == 0) for (int slot = crusher.type.itemsIn; slot < crusher.type.firstUpgrade(); slot++) {
                ItemStack out = crusher.items.extractItem(slot, 64, false);
                if (out.isEmpty()) continue;
                taken[0] += out.getCount();
                helper.assertValueEqual(crusher.items.getStackInSlot(0).getCount(), 1, "raw iron of the second set");
                crusher.items.setStackInSlot(0, ItemStack.EMPTY);
                site.changeBy(-site.worth(out) - 2);
            }
            site.tick();
        });
        UUID job = site.order(crushed(), 4);
        helper.runAfterDelay(700, () -> {
            site.waitsFor(job, "elsewhere");
            helper.assertValueEqual(taken[0], 2, "crushed iron taken away");
            // Two were ordered for, and one more has replaced the one that was taken out.
            site.has(Items.RAW_IRON, 1);
            site.changeBy(2);
            site.put(crushed(), 2);
        });
        helper.runAfterDelay(730, () -> {
            site.done();
            helper.assertValueEqual(site.archive.amount(crushed()), 4L, "crushed iron");
            site.has(Items.RAW_IRON, 1);
            helper.succeed();
        });
    }

    /** Forty are wanted, but the logs are only enough for twenty. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void stockIsFilledAsFarAsPossible(GameTestHelper helper) {
        Site site = new Site(helper);
        site.assembler(MIDDLE, planks(false));
        wood(site);
        site.put(Items.OAK_LOG, 6);
        site.watch();
        site.board.keep(key(Items.OAK_PLANKS), 40);
        helper.startSequence().thenWaitUntil(() -> site.has(Items.OAK_PLANKS, 24)).thenExecute(() -> {
            site.has(Items.OAK_LOG, 0);
            site.put(Items.OAK_LOG, 10);
            site.changeBy(80);
        }).thenWaitUntil(() -> site.has(Items.OAK_PLANKS, 40)).thenIdle(100).thenExecute(() -> {
            site.done();
            site.has(Items.OAK_LOG, 6);
        }).thenSucceed();
    }

    /** With hundreds of stuck jobs it matters how often each of them tries. */
    @GameTest(template = "arena", timeoutTicks = 1200)
    public static void stuckJobsTryLessOften(GameTestHelper helper) {
        Site site = new Site(helper);
        site.assembler(MIDDLE, planks(false));
        site.put(Items.OAK_LOG, 1);
        UUID job = site.order(key(Items.OAK_PLANKS), 4);
        // As if what it had taken was lost.
        site.restart(tag -> tag.getList("Jobs", Tag.TAG_COMPOUND).forEach(saved -> ((CompoundTag) saved).remove("Buffer")));
        site.archive.requests = 0;
        helper.runAfterDelay(1000, () -> {
            site.waitsFor(job, "missing");
            helper.assertTrue(site.archive.requests > 5 && site.archive.requests < 40, "it has tried " + site.archive.requests + " times");
            site.put(Items.OAK_LOG, 1);
        });
        helper.runAfterDelay(1150, () -> {
            site.done();
            site.has(Items.OAK_PLANKS, 4);
            helper.succeed();
        });
    }

    // ---- The blocks ----

    @GameTest(template = "arena")
    public static void makersTakeTheirBlueprints(GameTestHelper helper) {
        Site site = new Site(helper);
        site.ticking = false;
        AssemblerBlockEntity assembler = site.assembler(MIDDLE);
        ForemanBlockEntity foreman = site.foreman(MIDDLE.above());
        ItemStack stick = Blueprints.written(sticks(true)), crush = Blueprints.written(crushing(helper)), blank = new ItemStack(CraftContent.BLUEPRINT.get());
        helper.assertTrue(assembler.items().isItemValid(0, stick) && !assembler.items().isItemValid(0, crush) && !assembler.items().isItemValid(0, blank), "wrong blueprints in an Assembler");
        helper.assertTrue(foreman.items().isItemValid(0, crush) && !foreman.items().isItemValid(0, stick) && !foreman.items().isItemValid(0, blank), "wrong blueprints in a Foreman");
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(0, stick.copyWithCount(3));
        MakerMenu menu = new MakerMenu(1, player.getInventory(), assembler);
        int from = menu.slots.size() - 9;
        menu.quickMoveStack(player, from);
        helper.assertValueEqual(assembler.items().getStackInSlot(0).getCount(), 1, "blueprints in the first slot");
        int inside = 0;
        for (int i = 0; i < MakerBlockEntity.SLOTS; i++) inside += assembler.items().getStackInSlot(i).getCount();
        helper.assertValueEqual(inside + player.getInventory().getItem(0).getCount(), 3, "blueprints altogether");
        assembler.items().setStackInSlot(8, Blueprints.written(crafting("no_such_recipe", false, of(Items.CAKE, 1), Items.EGG)));
        press(helper, assembler, MakerMenu.HIGHER, 20);
        press(helper, assembler, MakerMenu.CONTROL, 1);
        press(helper, foreman, ForemanBlockEntity.MORE, 40);
        helper.assertTrue(assembler.priority() == MakerBlockEntity.MAX_PRIORITY && foreman.sets() == ForemanBlockEntity.MAX_SETS, "settings have no end");
        helper.assertFalse(menu.clickMenuButton(player, ForemanBlockEntity.MORE), "an Assembler has a button of a Foreman");
        MakerMenu fresh = new MakerMenu(1, player.getInventory(), assembler);
        helper.assertTrue(fresh.isBroken(8) && !fresh.isBroken(0), "the broken blueprint is not marked");
        helper.assertTrue(assembler.blueprints().stream().allMatch(b -> b.equals(sticks(true))), "a broken blueprint is offered");
        helper.assertFalse(assembler.available(), "it works without a signal");
        helper.setBlock(MIDDLE.east(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(assembler.available(), "it does not work with a signal");
        // Saved and loaded.
        var registries = helper.getLevel().registryAccess();
        AssemblerBlockEntity copy = new AssemblerBlockEntity(assembler.getBlockPos(), assembler.getBlockState());
        copy.loadWithComponents(assembler.saveWithoutMetadata(registries), registries);
        helper.assertTrue(copy.priority() == assembler.priority() && copy.control() == Control.WITH_SIGNAL && ItemStack.matches(copy.items().getStackInSlot(0), assembler.items().getStackInSlot(0)), "settings are lost");
        ForemanBlockEntity other = new ForemanBlockEntity(foreman.getBlockPos(), foreman.getBlockState());
        other.loadWithComponents(foreman.saveWithoutMetadata(registries), registries);
        helper.assertValueEqual(other.sets(), ForemanBlockEntity.MAX_SETS, "sets after loading");
        helper.succeed();
    }

    /** The real thing: a Heart with a shelf. It is taken away in the middle of the job and put elsewhere, and the job goes on. */
    @GameTest(template = "arena", timeoutTicks = 900)
    public static void jobsMoveWithTheirHeart(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, ArchiveContent.HEART.get());
        helper.setBlock(at.east(), ArchiveContent.SHELF.get());
        helper.setBlock(at.east(2), CraftContent.ASSEMBLER.get());
        helper.setBlock(at.east(3), CraftContent.PLANNING_CORE.get());
        HeartBlockEntity[] heart = {helper.getBlockEntity(at)};
        heart[0].energy().insert(HeartBlockEntity.CAPACITY, false);
        helper.<ShelfBlockEntity>getBlockEntity(at.east()).crystals().insertItem(0, new ItemStack(ArchiveContent.CRYSTAL_4K.get()), false);
        AssemblerBlockEntity assembler = helper.getBlockEntity(at.east(2));
        assembler.items().setStackInSlot(0, Blueprints.written(planks(false)));
        assembler.items().setStackInSlot(1, Blueprints.written(sticks(false)));
        UUID[] plan = {null};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(heart[0].online() && heart[0].providers().size() == 2, "the Heart does not start")).thenIdle(5).thenExecute(() -> {
            helper.assertValueEqual(heart[0].insert(key(Items.OAK_LOG), 8, false), 8L, "logs stored");
            plan[0] = heart[0].jobs().plan(null, key(Items.STICK), 32);
        }).thenIdle(2).thenExecute(() -> helper.assertTrue(heart[0].jobs().start(plan[0]) != null, "the job does not start")).thenIdle(50).thenExecute(() -> {
            UUID id = heart[0].id();
            helper.getLevel().destroyBlock(helper.absolutePos(at), true);
            ItemEntity item = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(3)).stream().filter(e -> e.getItem().is(ArchiveContent.HEART.asItem())).findFirst().orElseThrow();
            helper.assertValueEqual(item.getItem().get(ArchiveContent.HEART_ID.get()), id, "id in the item");
            // The command gives the same.
            ItemStack restored = CraftCommand.restored(List.of(id), id);
            helper.assertValueEqual(restored.get(ArchiveContent.HEART_ID.get()), id, "id in the restored one");
            helper.assertTrue(CraftCommand.restored(List.of(), id) == null, "a Heart of an unknown archive");
            BlockPos next = at.east(2).south();
            helper.setBlock(next, ArchiveContent.HEART.get());
            heart[0] = helper.getBlockEntity(next);
            heart[0].applyComponentsFromItemStack(item.getItem());
            heart[0].energy().insert(HeartBlockEntity.CAPACITY, false);
            item.discard();
        }).thenWaitUntil(() -> {
            helper.assertTrue(heart[0].online() && heart[0].jobs().isEmpty(), "the job is not done: " + heart[0].state() + " " + heart[0].jobs().jobs());
            helper.assertValueEqual(heart[0].amount(key(Items.STICK)), 32L, "sticks");
            helper.assertValueEqual(heart[0].amount(key(Items.OAK_LOG)), 4L, "logs left");
        }).thenSucceed();
    }

    // ---- Unloaded machines ----

    /** A made-up portal to a machine in the Nether. */
    private record Portal(ResourceLocation id, Place here, Place there) implements ConduitLinks.Resolver, GameTestListener {
        void force(boolean on) {
            ChunkPos chunk = new ChunkPos(there.pos());
            there.level().setChunkForced(chunk.x, chunk.z, on);
        }

        @Nullable
        @Override
        public Link resolve(ServerLevel level, BlockPos pos, Direction side) {
            Place asked = new Place(level, pos, side);
            return asked.equals(here) ? new Link(there) : asked.equals(there) ? new Link(here) : null;
        }

        private void end() {
            ConduitLinks.unregister(id);
            force(false);
        }

        @Override public void testStructureLoaded(GameTestInfo info) {}
        @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { end(); }
        @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { end(); }
        @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
    }

    /** The machine's chunk unloads in the middle of the work. The job waits, loads nothing, and goes on later. */
    @GameTest(template = "arena", timeoutTicks = 60_000)
    public static void unloadedMachinesAreWaitedFor(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos here = helper.absolutePos(MIDDLE), there = new ChunkPos(here.offset(700 * 9, 0, 0)).getMiddleBlockPosition(200);
        // The portal is the side of the crusher itself, seen from the Foreman.
        Portal portal = new Portal(Aetherworks.id("test_craft_link"), new Place(helper.getLevel(), here, Direction.EAST), new Place(nether, there.west(), Direction.EAST));
        ConduitLinks.register(portal.id, portal);
        portal.force(true);
        helper.testInfo.addListener(portal);
        Site site = new Site(helper);
        site.foreman(MIDDLE, crushing(helper));
        site.put(Items.RAW_IRON, 1);
        UUID[] job = {null};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(nether.isPositionEntityTicking(there), "the far chunk does not tick yet")).thenExecute(() -> {
            nether.setBlockAndUpdate(there.west(), ModBlocks.MACHINES.get(MachineType.CRUSHER).get().defaultBlockState());
            job[0] = site.order(crushed(), 2);
        }).thenIdle(15).thenExecute(() -> {
            MachineBlockEntity crusher = (MachineBlockEntity) nether.getBlockEntity(there.west());
            helper.assertTrue(crusher.items.getStackInSlot(0).is(Items.RAW_IRON), "nothing went in: " + site.job(job[0]).steps());
            portal.force(false);
        }).thenWaitUntil(() -> helper.assertFalse(PipeNetworks.isReady(nether, there), "the far chunk is still loaded")).thenIdle(30).thenExecute(() -> {
            site.waitsFor(job[0], "far");
            helper.assertFalse(PipeNetworks.isReady(nether, there), "it loaded the chunk");
            site.restart();
            portal.force(true);
        }).thenWaitUntil(() -> helper.assertTrue(nether.isPositionEntityTicking(there), "the far chunk does not come back")).thenExecute(() -> {
            MachineBlockEntity crusher = (MachineBlockEntity) nether.getBlockEntity(there.west());
            helper.assertTrue(crusher.items.getStackInSlot(0).is(Items.RAW_IRON), "the machine forgot its iron");
            crusher.energy.set(crusher.type.energy);
        }).thenWaitUntil(site::done).thenExecute(() -> {
            helper.assertValueEqual(site.archive.amount(crushed()), 2L, "crushed iron");
            nether.setBlockAndUpdate(there.west(), Blocks.AIR.defaultBlockState());
        }).thenSucceed();
    }

    private static void press(GameTestHelper helper, MakerBlockEntity maker, int button, int times) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        MakerMenu menu = new MakerMenu(1, player.getInventory(), maker);
        for (int i = 0; i < times; i++) helper.assertTrue(menu.clickMenuButton(player, button), "a button does nothing");
    }
}
