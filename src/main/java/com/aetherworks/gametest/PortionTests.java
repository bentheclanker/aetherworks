package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.registry.ModBlocks;
import com.coreenergy.EnergyPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Conduits between blocks of other mods that only move fixed portions. Nothing may be copied or lost, whatever the portions are. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class PortionTests {
    /** Holds whatever a test has put there. */
    private static final Block STORE = Blocks.EMERALD_BLOCK;
    private static final Map<GlobalPos, Portions> STORES = new HashMap<>();
    // Something at 1, conduits at 2 to 4, something at 5.
    private static final BlockPos START = at(1), END = at(5);

    private static BlockPos at(int x) {
        return new BlockPos(x, 2, 4);
    }

    private static GlobalPos key(Level level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), pos.immutable());
    }

    @EventBusSubscriber(modid = Aetherworks.MODID)
    static final class Register {
        @SubscribeEvent
        static void register(RegisterCapabilitiesEvent event) {
            event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> STORES.get(key(level, pos)) instanceof ItemStore s ? s : null, STORE);
            event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, be, side) -> STORES.get(key(level, pos)) instanceof FluidStore s ? s : null, STORE);
        }
    }

    /** Gives and takes only whole portions. */
    private static class Portions {
        final int portion;
        int stored, capacity = 100_000;
        /** Takes back any amount, as a source that is asked to. */
        boolean loose;
        /** Promises to take everything, and then takes only one portion. */
        boolean liar;

        Portions(int portion, int stored) {
            this.portion = portion;
            this.stored = stored;
        }

        int take(int amount, boolean simulate) {
            int moved = Math.min(amount, capacity - stored);
            if (liar) moved = simulate ? moved : Math.min(moved, portion);
            else if (!loose) moved -= moved % portion;
            if (!simulate) stored += moved;
            return moved;
        }

        int give(int amount, boolean simulate) {
            int moved = Math.min(amount, stored);
            moved -= moved % portion;
            if (!simulate) stored -= moved;
            return moved;
        }
    }

    private static final class ItemStore extends Portions implements IItemHandler {
        ItemStore(int portion, int stored) { super(portion, stored); }

        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return new ItemStack(Items.DIAMOND, stored); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack.copyWithCount(stack.getCount() - take(stack.getCount(), simulate)); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return new ItemStack(Items.DIAMOND, give(Math.min(64, amount), simulate)); }
        @Override public int getSlotLimit(int slot) { return capacity; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return true; }
    }

    private static final class FluidStore extends Portions implements IFluidHandler {
        FluidStore(int portion, int stored) { super(portion, stored); }

        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return new FluidStack(Fluids.WATER, stored); }
        @Override public int getTankCapacity(int tank) { return capacity; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return true; }
        @Override public int fill(FluidStack resource, FluidAction action) { return take(resource.getAmount(), action.simulate()); }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return drain(resource.getAmount(), action); }
        @Override public FluidStack drain(int max, FluidAction action) { return new FluidStack(Fluids.WATER, give(max, action.simulate())); }
    }

    private static final class PowerStore extends Portions implements EnergyPort {
        PowerStore(int portion, int stored) { super(portion, stored); }

        @Override public long insert(long amount, boolean simulate) { return take((int) Math.min(amount, Integer.MAX_VALUE), simulate); }
        @Override public long extract(long amount, boolean simulate) { return give((int) Math.min(amount, Integer.MAX_VALUE), simulate); }
        @Override public long stored() { return stored; }
        @Override public long capacity() { return capacity; }
        @Override public boolean canInsert() { return true; }
        @Override public boolean canExtract() { return true; }
    }

    private static void put(GameTestHelper helper, BlockPos pos, Portions store) {
        if (store instanceof PowerStore power) {
            FeTestBlocks.port(helper, pos, power);
            return;
        }
        STORES.put(key(helper.getLevel(), helper.absolutePos(pos)), store);
        helper.setBlock(pos, STORE);
        helper.getLevel().invalidateCapabilities(helper.absolutePos(pos));
    }

    private static void line(GameTestHelper helper, Block conduit, Portions from, Portions to) {
        put(helper, START, from);
        put(helper, END, to);
        for (int x = 2; x <= 4; x++) helper.setBlock(at(x), conduit);
        helper.<PipeBlockEntity>getBlockEntity(at(2)).first().setMode(Direction.WEST, Mode.EXTRACT);
    }

    /** Lets a line of conduits empty one into the other, and checks in every tick that the sum stays the same. */
    private static void run(GameTestHelper helper, Block conduit, Portions from, Portions to, int delivered) {
        int total = from.stored + to.stored;
        line(helper, conduit, from, to);
        helper.onEachTick(() -> helper.assertValueEqual(from.stored + to.stored + dropped(helper), total, "sum of both ends"));
        helper.runAfterDelay(120, () -> {
            helper.assertValueEqual(to.stored, delivered, "delivered");
            helper.succeed();
        });
    }

    private static int dropped(GameTestHelper helper) {
        List<ItemEntity> found = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), e -> e.getItem().is(Items.DIAMOND));
        return found.stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    // ---- Portions that never fit together within one move: nothing may happen ----

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void itemPortionsThatNeverFitAreNotCopied(GameTestHelper helper) {
        run(helper, ModBlocks.ITEM_PIPE.get(), new ItemStore(4, 40), new ItemStore(3, 0), 0);
    }

    /** Not within a bucket either, which slow pipes try now and then. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void fluidPortionsThatNeverFitAreNotCopied(GameTestHelper helper) {
        run(helper, ModBlocks.FLUID_PIPE.get(), new FluidStore(400, 4000), new FluidStore(300, 0), 0);
    }

    /** The source gives 1000 or nothing, and the target has room for 500. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aetherPortionsThatNeverFitAreNotCopied(GameTestHelper helper) {
        PowerStore to = new PowerStore(1, 0);
        to.capacity = 500;
        run(helper, ModBlocks.CONDUIT.get(), new PowerStore(1000, 5000), to, 0);
    }

    // ---- Different portions that do fit: everything arrives ----

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void itemPortionsThatFitAreMoved(GameTestHelper helper) {
        run(helper, ModBlocks.ITEM_PIPE.get(), new ItemStore(2, 24), new ItemStore(3, 0), 24);
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void fluidPortionsThatFitAreMoved(GameTestHelper helper) {
        run(helper, ModBlocks.FLUID_PIPE.get(), new FluidStore(100, 1200), new FluidStore(150, 0), 1200);
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aetherPortionsThatFitAreMoved(GameTestHelper helper) {
        run(helper, ModBlocks.CONDUIT.get(), new PowerStore(100, 1200), new PowerStore(150, 0), 1200);
    }

    // ---- A target that takes less than it promised ----

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void brokenPromisesDoNotCopyItems(GameTestHelper helper) {
        ItemStore from = new ItemStore(4, 40), to = new ItemStore(3, 0);
        from.loose = to.liar = true;
        run(helper, ModBlocks.ITEM_PIPE.get(), from, to, 39);
    }

    /** The source does not take the rest back, so it falls out of the pipe. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void whatNobodyTakesBackIsDropped(GameTestHelper helper) {
        ItemStore from = new ItemStore(8, 8), to = new ItemStore(3, 0);
        to.liar = true;
        line(helper, ModBlocks.ITEM_PIPE.get(), from, to);
        // Looked at in the tick of the drop, because later the item may slide out of the arena.
        helper.onEachTick(() -> {
            if (from.stored == 8 && to.stored == 0) return;
            helper.assertValueEqual(from.stored, 0, "left in the source");
            helper.assertValueEqual(to.stored, 3, "delivered");
            helper.assertValueEqual(dropped(helper), 5, "dropped");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void brokenPromisesDoNotCopyFluids(GameTestHelper helper) {
        FluidStore from = new FluidStore(200, 400), to = new FluidStore(150, 0);
        from.loose = to.liar = true;
        run(helper, ModBlocks.FLUID_PIPE.get(), from, to, 300);
    }

    private PortionTests() {}
}
