package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.SideMode;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class PowerTests {
    /** Burner, three conduits, battery: aether must arrive, and none may appear from nowhere. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void burnerChargesBatteryThroughConduit(GameTestHelper helper) {
        BlockPos burner = new BlockPos(1, 2, 4), battery = new BlockPos(5, 2, 4);
        helper.setBlock(burner, ModBlocks.MACHINES.get(MachineType.AETHER_BURNER).get());
        for (int x = 2; x <= 4; x++) helper.setBlock(new BlockPos(x, 2, 4), ModBlocks.CONDUIT.get());
        helper.setBlock(battery, ModBlocks.MACHINES.get(MachineType.BATTERY).get().defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        MachineBlockEntity source = helper.getBlockEntity(burner);
        source.items.setStackInSlot(0, new ItemStack(Items.COAL));
        helper.runAfterDelay(100, () -> {
            MachineBlockEntity target = helper.getBlockEntity(battery);
            helper.assertTrue(target.energy.stored() > 3000, "battery only holds " + target.energy.stored());
            helper.assertTrue(target.energy.stored() + source.energy.stored() <= 40 * 101, "aether was duplicated");
            helper.succeed();
        });
    }

    // ---- Node Taps with a Conduit Upgrade ----

    private static final BlockPos TAP = new BlockPos(3, 2, 4);

    private static MachineBlockEntity machine(GameTestHelper helper, BlockPos pos, MachineType type, Direction facing) {
        helper.setBlock(pos, ModBlocks.MACHINES.get(type).get().defaultBlockState().setValue(MachineBlock.FACING, facing));
        return helper.getBlockEntity(pos);
    }

    private static void upgrade(MachineBlockEntity tap, int count) {
        tap.items.setStackInSlot(tap.type.firstUpgrade(), new ItemStack(ModItems.CONDUIT_UPGRADE.get(), count));
    }

    /** Puts aether into the conduit west of the tap, after checking that a simulation promises the same amount. */
    private static int send(GameTestHelper helper, int amount) {
        IEnergyStorage conduit = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(TAP.west()), Direction.WEST);
        int promised = conduit.receiveEnergy(amount, true), moved = conduit.receiveEnergy(amount, false);
        helper.assertValueEqual(moved, promised, "aether moved compared with simulated");
        return moved;
    }

    @GameTest(template = "arena")
    public static void conduitUpgradeLetsAetherThroughATap(GameTestHelper helper) {
        helper.setBlock(TAP.west(), ModBlocks.CONDUIT.get());
        MachineBlockEntity tap = machine(helper, TAP, MachineType.NODE_TAP, Direction.NORTH);
        helper.setBlock(TAP.east(), ModBlocks.CONDUIT.get());
        MachineBlockEntity far = machine(helper, TAP.east(2), MachineType.BATTERY, Direction.EAST);
        MachineBlockEntity beside = machine(helper, TAP.south(), MachineType.BATTERY, Direction.SOUTH);

        helper.assertValueEqual(send(helper, 1000), 0, "aether through a plain tap");
        upgrade(tap, 1);
        helper.assertValueEqual(send(helper, 1000), 1000, "aether through an upgraded tap");
        helper.assertTrue(far.energy.stored() == 500 && beside.energy.stored() == 500, "shared as " + far.energy.stored() + " and " + beside.energy.stored());
        helper.assertValueEqual(tap.energy.stored(), 0, "aether kept by the tap");

        // Both, input, output, off, and back to both.
        int[] expected = {0, 500, 0, 500};
        for (int gain : expected) {
            SideMode mode = tap.cycleSide(Direction.EAST);
            int before = far.energy.stored();
            helper.assertValueEqual(send(helper, 1000), 1000, "aether sent with the east side on " + mode);
            helper.assertValueEqual(far.energy.stored() - before, gain, "aether past the east side on " + mode);
        }

        // A machine placed later is noticed.
        MachineBlockEntity late = machine(helper, TAP.north(), MachineType.BATTERY, Direction.NORTH);
        send(helper, 900);
        helper.assertValueEqual(late.energy.stored(), 300, "aether in a battery placed later");

        // Taking the upgrade out stops it, and so does breaking the tap.
        upgrade(tap, 0);
        helper.assertValueEqual(send(helper, 1000), 0, "aether after removing the upgrade");
        upgrade(tap, 1);
        helper.assertValueEqual(send(helper, 900), 900, "aether after putting it back");
        helper.setBlock(TAP, Blocks.AIR);
        helper.assertValueEqual(send(helper, 1000), 0, "aether after breaking the tap");
        helper.succeed();
    }

    /** Aether can go round this ring, and reach the battery from two sides. It must still be counted once. */
    @GameTest(template = "arena")
    public static void upgradedTapsInALoopNeitherLoseNorCreateAether(GameTestHelper helper) {
        for (BlockPos pos : List.of(TAP.west(), TAP.west().above(), TAP.above(), TAP.east().above(), TAP.east(2).above(), TAP.east(3).above(), TAP.east(3)))
            helper.setBlock(pos, ModBlocks.CONDUIT.get());
        MachineBlockEntity first = machine(helper, TAP, MachineType.NODE_TAP, Direction.NORTH), second = machine(helper, TAP.east(), MachineType.NODE_TAP, Direction.NORTH);
        MachineBlockEntity battery = machine(helper, TAP.east(2), MachineType.BATTERY, Direction.NORTH);
        upgrade(first, 1);
        upgrade(second, 2);
        helper.assertValueEqual(send(helper, 1000), 1000, "aether into the ring");
        helper.assertValueEqual(battery.energy.stored(), 1000, "aether in the battery");
        battery.energy.set(battery.energy.capacity - 100);
        helper.assertValueEqual(send(helper, 1000), 100, "aether into a nearly full battery");
        // One-way sides split the ring into networks that feed each other. That must end, and add up.
        first.cycleSide(Direction.EAST);
        second.cycleSide(Direction.WEST);
        second.cycleSide(Direction.WEST);
        battery.energy.set(0);
        int moved = send(helper, 1000);
        helper.assertValueEqual(battery.energy.stored(), moved, "aether in the battery with one-way sides");
        helper.assertTrue(first.energy.stored() == 0 && second.energy.stored() == 0, "a tap kept aether");
        helper.succeed();
    }

    /** Two one-way taps lead from the same conduits to one battery, which must not promise its space twice. */
    @GameTest(template = "arena")
    public static void parallelOneWayTapsCountABatteryOnce(GameTestHelper helper) {
        BlockPos lower = TAP.south();
        for (BlockPos pos : List.of(TAP.west(), lower.west(), TAP.east(), lower.east())) helper.setBlock(pos, ModBlocks.CONDUIT.get());
        for (BlockPos pos : List.of(TAP, lower)) {
            MachineBlockEntity tap = machine(helper, pos, MachineType.NODE_TAP, Direction.NORTH);
            upgrade(tap, 1);
            tap.cycleSide(Direction.WEST);
            // Keeps the two taps apart, so that there really are two ways through.
            for (int i = 0; i < 3; i++) tap.cycleSide(pos == TAP ? Direction.SOUTH : Direction.NORTH);
        }
        MachineBlockEntity battery = machine(helper, TAP.east(2), MachineType.BATTERY, Direction.EAST);
        battery.energy.set(battery.energy.capacity - 100);
        helper.assertValueEqual(send(helper, 1000), 100, "aether into 100 of space");
        battery.energy.set(0);
        helper.assertValueEqual(send(helper, 1000), 1000, "aether into an empty battery");
        helper.assertValueEqual(battery.energy.stored(), 1000, "aether in the battery");
        // Nothing comes back the other way.
        IEnergyStorage behind = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(lower.east()), Direction.EAST);
        MachineBlockEntity front = machine(helper, TAP.west(2), MachineType.BATTERY, Direction.WEST);
        behind.receiveEnergy(500, false);
        helper.assertValueEqual(front.energy.stored(), 0, "aether that went backwards");
        helper.succeed();
    }

    /** Every tap in this row is a network of its own, and aether still has to get through all of them. */
    @GameTest(template = "arena")
    public static void aetherPassesARowOfOneWayTaps(GameTestHelper helper) {
        List<PipeNetworks.Network> networks = new ArrayList<>();
        helper.setBlock(TAP.west(), ModBlocks.CONDUIT.get());
        for (int i = 0; i < 4; i++) {
            MachineBlockEntity tap = machine(helper, TAP.east(i), MachineType.NODE_TAP, Direction.NORTH);
            upgrade(tap, 1);
            tap.cycleSide(Direction.WEST);
        }
        for (int i = 0; i < 4; i++) networks.add(PipeNetworks.get((MachineBlockEntity) helper.getBlockEntity(TAP.east(i))));
        helper.assertValueEqual((int) networks.stream().distinct().count(), 4, "separate networks");
        MachineBlockEntity battery = machine(helper, TAP.east(4), MachineType.BATTERY, Direction.EAST);
        helper.assertValueEqual(send(helper, 1000), 1000, "aether through the row");
        battery.energy.set(battery.energy.capacity);
        helper.assertValueEqual(send(helper, 1000), 0, "aether into a full battery");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void upgradedTapStillGivesItsOwnAether(GameTestHelper helper) {
        MachineBlockEntity tap = machine(helper, TAP, MachineType.NODE_TAP, Direction.NORTH), other = machine(helper, TAP.east(), MachineType.NODE_TAP, Direction.NORTH);
        MachineBlockEntity battery = machine(helper, TAP.east(2), MachineType.BATTERY, Direction.EAST);
        upgrade(tap, 1);
        upgrade(other, 1);
        tap.energy.set(5000);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(tap.energy.stored() == 0 && other.energy.stored() == 0 && battery.energy.stored() == 5000, "battery holds " + battery.energy.stored());
            // Reloading keeps the upgrade working.
            var registries = helper.getLevel().registryAccess();
            MachineBlockEntity copy = new MachineBlockEntity(tap.getBlockPos(), tap.getBlockState());
            copy.loadWithComponents(tap.saveWithoutMetadata(registries), registries);
            helper.assertTrue(copy.carries() == PipeKind.AETHER, "the upgrade was forgotten");
            // Only taps can use it.
            ItemStack upgrade = new ItemStack(ModItems.CONDUIT_UPGRADE.get());
            MachineBlockEntity crusher = machine(helper, new BlockPos(1, 2, 1), MachineType.CRUSHER, Direction.NORTH);
            helper.assertTrue(tap.acceptsItem(tap.type.firstUpgrade(), upgrade) && !crusher.acceptsItem(crusher.type.firstUpgrade(), upgrade), "wrong machines take the upgrade");
            helper.succeed();
        });
    }
}
