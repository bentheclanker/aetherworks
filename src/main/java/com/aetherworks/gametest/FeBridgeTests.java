package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.menu.DeskContent;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.equipment.AetherStaffItem;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.equipment.ascendant.AscendantContent;
import com.aetherworks.equipment.ascendant.AscendantStaffItem;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.SideMode;
import com.aetherworks.network.Conduit;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.oil.OilContent;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.structure.PortMode;
import com.aetherworks.vault.BatteryVaultBlockEntity;
import com.aetherworks.vault.VaultContent;
import com.aetherworks.vault.VaultControllerBlock;
import com.aetherworks.vault.VaultPortBlockEntity;
import com.coreenergy.EnergyBuffer;
import com.coreenergy.EnergyPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Trade with mods that use FE. Apart from {@link FeTestBlocks}, the only tests that know FE. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class FeBridgeTests {
    private static BlockPos at(int x) {
        return new BlockPos(x, 2, 4);
    }

    private static MachineBlockEntity battery(GameTestHelper helper, BlockPos pos, Direction front) {
        helper.setBlock(pos, ModBlocks.MACHINES.get(MachineType.BATTERY).get().defaultBlockState().setValue(MachineBlock.FACING, front));
        return helper.getBlockEntity(pos);
    }

    private static Conduit conduit(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CONDUIT.get());
        return ((PipeBlockEntity) helper.getBlockEntity(pos)).first();
    }

    @Nullable
    private static IEnergyStorage fe(GameTestHelper helper, BlockPos pos, @Nullable Direction side) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), side);
    }

    @Nullable
    private static EnergyPort ce(GameTestHelper helper, BlockPos pos, @Nullable Direction side) {
        return helper.getLevel().getCapability(CoreEnergy.BLOCK, helper.absolutePos(pos), side);
    }

    // ---- Trade ----

    /** An FE source, conduits, a battery, a conduit and an FE machine in a row. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void feTravelsThroughConduitsAndBatteries(GameTestHelper helper) {
        int total = 10_000;
        EnergyStorage from = FeTestBlocks.machine(helper, at(1), new EnergyStorage(total, total, total, total));
        EnergyStorage to = FeTestBlocks.machine(helper, at(6), new EnergyStorage(total));
        MachineBlockEntity battery = battery(helper, at(4), Direction.EAST);
        conduit(helper, at(3));
        conduit(helper, at(5));
        conduit(helper, at(2)).setMode(Direction.WEST, Mode.EXTRACT);
        boolean[] held = new boolean[1];
        helper.onEachTick(() -> {
            held[0] |= battery.energy.stored() > 0;
            helper.assertValueEqual(from.getEnergyStored() + battery.energy.stored() + to.getEnergyStored(), total, "aether and FE in all");
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(held[0], "nothing went through the battery");
            helper.assertValueEqual(to.getEnergyStored(), total, "FE delivered");
            helper.succeed();
        });
    }

    /** A block that offers both is one target, and the bridge leaves it alone. */
    @GameTest(template = "arena")
    public static void blocksWithBothAreCountedOnce(GameTestHelper helper) {
        EnergyBuffer store = new EnergyBuffer(100_000);
        IEnergyStorage own = new IEnergyStorage() {
            @Override public int receiveEnergy(int amount, boolean simulate) { return (int) store.insert(amount, simulate); }
            @Override public int extractEnergy(int amount, boolean simulate) { return (int) store.extract(amount, simulate); }
            @Override public int getEnergyStored() { return (int) store.stored(); }
            @Override public int getMaxEnergyStored() { return (int) store.capacity(); }
            @Override public boolean canExtract() { return true; }
            @Override public boolean canReceive() { return true; }
        };
        FeTestBlocks.both(helper, at(3), store, own);
        Conduit conduit = conduit(helper, at(2));
        helper.assertValueEqual(conduit.energyView(null).insert(1000, false), 1000L, "aether moved");
        helper.assertValueEqual(store.stored(), 1000L, "aether in the block");
        helper.assertTrue(fe(helper, at(3), Direction.WEST) == own && ce(helper, at(3), Direction.WEST) == store, "the bridge put itself in front of a block's own views");
        helper.succeed();
    }

    /** A square of conduits, closed by a pipe that hands FE back to where it came from. */
    @GameTest(template = "arena")
    public static void ringsWithFePipesCreateNothing(GameTestHelper helper) {
        BlockPos pipe = at(2), outside = at(1), start = new BlockPos(4, 2, 3);
        for (int x = 2; x <= 4; x++) for (int z = 3; z <= 5; z += 2) conduit(helper, new BlockPos(x, 2, z));
        conduit(helper, at(4));
        MachineBlockEntity battery = battery(helper, at(5), Direction.EAST);
        EnergyStorage machine = FeTestBlocks.machine(helper, outside, new EnergyStorage(100_000));
        helper.setBlock(pipe, FeTestBlocks.PIPE);

        EnergyPort conduit = ce(helper, start, null);
        conduit.insert(1000, true);
        helper.assertTrue(battery.energy.stored() == 0 && machine.getEnergyStored() == 0, "a simulation moved something");
        helper.assertValueEqual(conduit.insert(1000, false), 1000L, "aether into the ring");
        helper.assertTrue(battery.energy.stored() == 500 && machine.getEnergyStored() == 500, "shared as " + battery.energy.stored() + " and " + machine.getEnergyStored());
        helper.assertValueEqual(fe(helper, pipe, null).receiveEnergy(900, false), 900, "FE into the pipe");
        helper.assertValueEqual(battery.energy.stored() + machine.getEnergyStored(), 1900, "aether and FE in all");
        // With no room anywhere it must end too.
        battery.energy.set(battery.energy.capacity);
        machine.receiveEnergy(100_000, false);
        helper.assertTrue(conduit.insert(1000, false) == 0 && fe(helper, pipe, null).receiveEnergy(1000, false) == 0, "a full ring took something");
        helper.succeed();
    }

    // ---- The same on both sides ----

    /** Compares both views of a block on every side, and tells whether there were any. */
    private static boolean compare(GameTestHelper helper, BlockState state, BlockPos pos, BlockEntity block) {
        ServerLevel level = helper.getLevel();
        List<Direction> sides = new ArrayList<>(List.of(Direction.values()));
        sides.add(null);
        boolean any = false;
        for (Direction side : sides) {
            EnergyPort ce = level.getCapability(CoreEnergy.BLOCK, pos, state, block, side);
            IEnergyStorage fe = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, state, block, side);
            same(helper, ce, fe, state.getBlock() + " on side " + side);
            any |= ce != null;
        }
        return any;
    }

    private static void same(GameTestHelper helper, @Nullable EnergyPort ce, @Nullable IEnergyStorage fe, String what) {
        helper.assertTrue((ce == null) == (fe == null), what + " has " + (ce == null ? "FE" : "aether") + " only");
        if (ce != null) helper.assertTrue(ce.canInsert() == fe.canReceive() && ce.canExtract() == fe.canExtract() && ce.stored() == fe.getEnergyStored() && ce.capacity() == fe.getMaxEnergyStored(),
                what + " differs between aether and FE");
    }

    @GameTest(template = "arena")
    public static void ourBlocksOfferFeWhereTheyOfferAether(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(at(4));
        Set<Block> found = new HashSet<>();
        // Not placed, because some of them do things to the world around them.
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Aetherworks.MODID) || !(block instanceof EntityBlock maker)) continue;
            BlockEntity made = maker.newBlockEntity(pos, block.defaultBlockState());
            if (made == null) continue;
            made.setLevel(level);
            if (compare(helper, block.defaultBlockState(), pos, made)) found.add(block);
        }
        for (Block block : List.of(ModBlocks.MACHINES.get(MachineType.BATTERY).get(), ModBlocks.CONDUIT.get(), ModBlocks.PUMP.get(), ArchiveContent.HEART.get(), EverwellContent.EVERWELL.get()))
            helper.assertTrue(found.contains(block), block + " offers no aether");

        // Closed sides.
        MachineBlockEntity battery = battery(helper, at(2), Direction.EAST);
        while (battery.side(Direction.UP) != SideMode.OFF) battery.cycleSide(Direction.UP);
        Conduit conduit = conduit(helper, at(4));
        conduit.setMode(Direction.UP, Mode.OFF);
        for (BlockPos closed : List.of(at(2), at(4))) {
            helper.assertTrue(ce(helper, closed, Direction.UP) == null && fe(helper, closed, Direction.UP) == null, "a closed side is open");
            compare(helper, helper.getBlockState(closed), helper.absolutePos(closed), helper.getBlockEntity(closed));
        }
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void ourItemsOfferFeWhereTheyOfferAether(GameTestHelper helper) {
        Set<Item> found = new HashSet<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(Aetherworks.MODID)) continue;
            ItemStack stack = new ItemStack(item);
            EnergyPort ce = stack.getCapability(CoreEnergy.ITEM);
            same(helper, ce, stack.getCapability(Capabilities.EnergyStorage.ITEM), item.toString());
            if (ce != null) found.add(item);
        }
        for (ItemLike item : List.of(EquipmentContent.STAFF, OilContent.LEY_SOUNDER, DeskContent.POCKET_ARCHIVE, AscendantContent.CROWN, AscendantContent.PLATE, AscendantContent.GREAVES,
                AscendantContent.BOOTS, AscendantContent.STAFF, AscendantContent.TOOL)) helper.assertTrue(found.contains(item.asItem()), item.asItem() + " holds no aether");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void aetherMayBePassedOnByOtherBlocks(GameTestHelper helper) {
        helper.assertTrue(CoreEnergy.BLOCK.isProxyable(), "blocks that stand for another block leave aether out");
        helper.succeed();
    }

    // ---- Items ----

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void itemsAreChargedBothWays(GameTestHelper helper) {
        MachineBlockEntity battery = battery(helper, at(4), Direction.EAST);
        battery.energy.set(5000);
        ItemStack foreign = new ItemStack(FeTestBlocks.ITEM);
        helper.assertTrue(battery.acceptsItem(0, foreign), "the battery refuses an item with FE");
        battery.items.setStackInSlot(0, foreign);

        ItemStack staff = new ItemStack(EquipmentContent.STAFF.get());
        IEnergyStorage charger = staff.getCapability(Capabilities.EnergyStorage.ITEM);
        helper.assertValueEqual(charger.receiveEnergy(Integer.MAX_VALUE, true), AetherStaffItem.CHARGE_RATE, "FE promised to a staff");
        helper.assertValueEqual(charger.receiveEnergy(Integer.MAX_VALUE, false), AetherStaffItem.CHARGE_RATE, "FE into a staff");
        helper.assertValueEqual(staff.getOrDefault(EquipmentContent.STORED_AETHER.get(), 0), AetherStaffItem.CHARGE_RATE, "aether in the staff");

        ItemStack everfull = new ItemStack(AscendantContent.STAFF.get());
        everfull.set(AscendantContent.EVERFULL.get(), true);
        IEnergyStorage endless = everfull.getCapability(Capabilities.EnergyStorage.ITEM);
        helper.assertValueEqual(endless.getEnergyStored(), AscendantStaffItem.CAPACITY, "shown by an everfull staff");
        helper.assertTrue(!endless.canExtract() && !endless.canReceive() && endless.extractEnergy(1000, false) == 0 && endless.receiveEnergy(1000, false) == 0, "an everfull staff gives or takes FE");

        helper.runAfterDelay(20, () -> {
            int charged = battery.items.getStackInSlot(0).getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored();
            helper.assertValueEqual(charged, FeTestBlocks.ITEM_CAPACITY, "FE in the item");
            helper.assertValueEqual(battery.energy.stored(), 5000 - FeTestBlocks.ITEM_CAPACITY, "aether left in the battery");
            helper.succeed();
        });
    }

    // ---- Numbers ----

    /** Says that this much was moved, whatever it was asked for. */
    private static final class Liar implements IEnergyStorage {
        int answer, asked;

        @Override public int receiveEnergy(int amount, boolean simulate) { return extractEnergy(amount, simulate); }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            asked = amount;
            return answer;
        }

        @Override public int getEnergyStored() { return answer; }
        @Override public int getMaxEnergyStored() { return answer; }
        @Override public boolean canExtract() { return true; }
        @Override public boolean canReceive() { return true; }
    }

    @GameTest(template = "arena")
    public static void wrongAnswersAreCut(GameTestHelper helper) {
        Liar liar = FeTestBlocks.machine(helper, at(2), new Liar());
        EnergyPort seen = ce(helper, at(2), null);
        liar.answer = 5000;
        helper.assertTrue(seen.insert(100, false) == 100 && seen.extract(100, false) == 100, "believed that more was moved than was asked for");
        liar.answer = -5000;
        helper.assertTrue(seen.insert(100, false) == 0 && seen.extract(100, false) == 0 && seen.stored() == 0 && seen.capacity() == 0, "believed in less than nothing");
        liar.answer = Integer.MAX_VALUE;
        helper.assertTrue(seen.insert(5_000_000_000L, false) == Integer.MAX_VALUE && liar.asked == Integer.MAX_VALUE, "asked for " + liar.asked + " instead of the largest int");
        liar.asked = -1;
        helper.assertTrue(seen.insert(0, false) == 0 && seen.insert(-5, false) == 0 && seen.extract(0, false) == 0 && seen.extract(-5, false) == 0 && liar.asked == -1, "passed on a request for nothing");

        EnergyBuffer buffer = FeTestBlocks.port(helper, at(4), new EnergyBuffer(1000));
        buffer.set(500);
        IEnergyStorage shown = fe(helper, at(4), null);
        for (int amount : new int[]{0, -5, Integer.MIN_VALUE}) helper.assertTrue(shown.receiveEnergy(amount, false) == 0 && shown.extractEnergy(amount, false) == 0, "moved something for " + amount);
        helper.assertValueEqual(buffer.stored(), 500L, "aether after requests for nothing");
        helper.succeed();
    }

    /** What others see never goes down while it fills, and leaves as much room as there is, up to half an int. */
    @GameTest(template = "arena")
    public static void amountsBeyondAnIntAreShownSafely(GameTestHelper helper) {
        long room = 391L * 10_000_000 + 2_500_000;
        EnergyBuffer buffer = FeTestBlocks.port(helper, at(4), new EnergyBuffer(room));
        IEnergyStorage seen = fe(helper, at(4), null);
        helper.assertValueEqual(seen.getMaxEnergyStored(), Integer.MAX_VALUE, "room shown");
        int before = -1, half = Integer.MAX_VALUE / 2;
        for (long n = 0; n <= room; n += room / 1000) {
            buffer.set(n);
            int shown = seen.getEnergyStored();
            helper.assertTrue(shown >= before && Integer.MAX_VALUE - (long) shown >= Math.min(half, room - n) && shown <= n && shown >= Math.min(half, n), "shows " + shown + " for " + n);
            before = shown;
        }
        buffer.set(room);
        helper.assertValueEqual(seen.getEnergyStored(), Integer.MAX_VALUE, "shown when full");
        helper.succeed();
    }

    /** Mods remember the views of a terminal. Those must go when the walls are broken. */
    @GameTest(template = "arena_large", timeoutTicks = 200)
    public static void giantBatteriesTradeFeUntilTheyBreak(GameTestHelper helper) {
        BlockPos low = new BlockPos(3, 2, 3), high = low.offset(8, 9, 8), terminal = low.offset(8, 1, 1);
        for (BlockPos at : BlockPos.betweenClosed(low, high)) {
            boolean wall = at.getX() == low.getX() || at.getX() == high.getX() || at.getY() == low.getY() || at.getY() == high.getY() || at.getZ() == low.getZ() || at.getZ() == high.getZ();
            helper.setBlock(at.immutable(), wall ? VaultContent.VAULT_CASING.get() : VaultContent.DENSE_CHARGE_CELL.get());
        }
        helper.setBlock(terminal, VaultContent.BATTERY_TERMINAL.get());
        helper.setBlock(low.offset(1, 1, 0), VaultContent.BATTERY_CONTROLLER.get().defaultBlockState().setValue(VaultControllerBlock.FACING, Direction.NORTH));
        BatteryVaultBlockEntity battery = helper.getBlockEntity(low.offset(1, 1, 0));
        battery.check();
        long stored = 3_000_000_000L;
        List<IEnergyStorage> kept = new ArrayList<>();
        var cache = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, helper.getLevel(), helper.absolutePos(terminal), Direction.EAST);
        helper.startSequence().thenExecuteAfter(2, () -> {
            helper.assertTrue(battery.formed() && battery.capacity() > Integer.MAX_VALUE, "room for " + battery.capacity());
            helper.assertValueEqual(battery.energy(PortMode.ALL, null).insert(stored, false), stored, "aether taken in one go");
            IEnergyStorage view = cache.getCapability();
            helper.assertTrue(view != null, "a terminal offers no FE");
            kept.add(view);
            helper.assertTrue(view.getMaxEnergyStored() == Integer.MAX_VALUE && Integer.MAX_VALUE - (long) view.getEnergyStored() == battery.capacity() - stored, "shows " + view.getEnergyStored());
            // The limit of the terminal is the same, whichever way it is asked.
            int limit = VaultPortBlockEntity.TERMINAL_LIMIT;
            helper.assertValueEqual(view.extractEnergy(limit - 100, false), limit - 100, "FE taken out");
            helper.assertValueEqual(ce(helper, terminal, Direction.EAST).extract(1000, false), 100L, "aether taken out after that");
            helper.assertValueEqual(battery.stored(), stored - limit, "aether left");
            helper.setBlock(low.offset(4, 9, 4), Blocks.AIR);
            battery.check();
        }).thenWaitUntil(() -> helper.assertTrue(!battery.formed() && cache.getCapability() == null, "a broken battery still offers FE")).thenExecute(() -> {
            IEnergyStorage view = kept.getFirst();
            helper.assertTrue(view.extractEnergy(1000, false) == 0 && view.receiveEnergy(1000, false) == 0 && view.getEnergyStored() == 0, "a view from before still works");
            helper.assertValueEqual(battery.stored(), stored - VaultPortBlockEntity.TERMINAL_LIMIT, "aether kept by the controller");
        }).thenSucceed();
    }

    // ---- The setting ----

    @GameTest(template = "arena", batch = "fe_bridge")
    public static void theBridgeCanBeSwitchedOff(GameTestHelper helper) {
        MachineBlockEntity battery = battery(helper, at(1), Direction.WEST);
        EnergyPort conduit = conduit(helper, at(2)).energyView(null);
        EnergyStorage machine = FeTestBlocks.machine(helper, at(3), new EnergyStorage(100_000));
        ItemStack staff = new ItemStack(EquipmentContent.STAFF.get()), foreign = new ItemStack(FeTestBlocks.ITEM);
        boolean before = AetherConfig.FE_BRIDGE.get();
        try {
            AetherConfig.FE_BRIDGE.set(true);
            helper.assertValueEqual(conduit.insert(1000, false), 1000L, "aether moved with the bridge on");
            helper.assertTrue(battery.energy.stored() == 500 && machine.getEnergyStored() == 500, "shared as " + battery.energy.stored() + " and " + machine.getEnergyStored());
            IEnergyStorage fe = fe(helper, at(1), Direction.UP);
            EnergyPort ce = ce(helper, at(3), Direction.UP);
            helper.assertTrue(fe.canReceive() && ce.canInsert(), "nothing can be moved with the bridge on");

            AetherConfig.FE_BRIDGE.set(false);
            helper.assertTrue(fe(helper, at(1), Direction.UP) == null && staff.getCapability(Capabilities.EnergyStorage.ITEM) == null, "aether is still offered as FE");
            helper.assertTrue(ce(helper, at(3), Direction.UP) == null && foreign.getCapability(CoreEnergy.ITEM) == null, "FE is still offered as aether");
            helper.assertTrue(fe.receiveEnergy(100, false) == 0 && fe.extractEnergy(100, false) == 0 && fe.getEnergyStored() == 0 && fe.getMaxEnergyStored() == 0 && !fe.canReceive() && !fe.canExtract(), "a kept view of a battery still works");
            helper.assertTrue(ce.insert(100, false) == 0 && ce.extract(100, false) == 0 && ce.stored() == 0 && ce.capacity() == 0 && !ce.canInsert() && !ce.canExtract(), "a kept view of an FE machine still works");
            helper.assertTrue(staff.getCapability(CoreEnergy.ITEM) != null, "a staff no longer holds aether");
            helper.assertValueEqual(conduit.insert(1000, false), 1000L, "aether moved with the bridge off");
            helper.assertTrue(battery.energy.stored() == 1500 && machine.getEnergyStored() == 500, "shared as " + battery.energy.stored() + " and " + machine.getEnergyStored() + " with the bridge off");

            AetherConfig.FE_BRIDGE.set(true);
            helper.assertValueEqual(conduit.insert(1000, false), 1000L, "aether moved with the bridge on again");
            helper.assertTrue(battery.energy.stored() == 2000 && machine.getEnergyStored() == 1000, "shared as " + battery.energy.stored() + " and " + machine.getEnergyStored() + " in the end");
        } finally {
            AetherConfig.FE_BRIDGE.set(before);
        }
        helper.succeed();
    }

    private FeBridgeTests() {}
}
