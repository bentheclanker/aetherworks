package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.entity.HollowEngineer;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.PumpBlockEntity;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineMenu;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.SideSettings;
import com.aetherworks.registry.ModBlocks;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.PumpjackBlockEntity;
import com.aetherworks.ritual.PedestalBlockEntity;
import com.aetherworks.ritual.RitualContent;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One test for each important fault found by review, so it cannot come back. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ReviewTests {
    private static final BlockPos POS = new BlockPos(4, 2, 4);

    private static MachineBlockEntity machine(GameTestHelper helper, MachineType type) {
        helper.setBlock(POS, ModBlocks.MACHINES.get(type).get());
        return helper.getBlockEntity(POS);
    }

    /** The game opens menus for spectators itself, so the machine must send its own position. */
    @GameTest(template = "arena")
    public static void machineMenuDataComesFromTheMachine(GameTestHelper helper) {
        MachineBlockEntity crusher = machine(helper, MachineType.CRUSHER);
        Player player = helper.makeMockPlayer(GameType.SPECTATOR);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        crusher.writeClientSideData(crusher.createMenu(1, player.getInventory(), player), buffer);
        helper.assertValueEqual(buffer.readBlockPos(), crusher.getBlockPos(), "position sent");
        helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void pipeDoesNotRefillItsOwnDoubleChest(GameTestHelper helper) {
        BlockPos left = new BlockPos(2, 2, 3), right = new BlockPos(3, 2, 3), far = new BlockPos(6, 2, 4);
        helper.setBlock(left, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(right, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        helper.assertValueEqual(ChestBlock.getConnectedDirection(helper.getBlockState(left)), Direction.EAST, "chest halves joined towards");
        helper.setBlock(far, Blocks.CHEST);
        for (int x = 2; x <= 5; x++) helper.setBlock(new BlockPos(x, 2, 4), ModBlocks.ITEM_PIPE.get());
        helper.<ChestBlockEntity>getBlockEntity(left).setItem(0, new ItemStack(Items.COBBLESTONE, 32));
        helper.runAfterDelay(5, () -> helper.<PipeBlockEntity>getBlockEntity(new BlockPos(2, 2, 4)).first().setMode(Direction.NORTH, SideSettings.Mode.EXTRACT));
        helper.succeedWhen(() -> helper.assertValueEqual(helper.<ChestBlockEntity>getBlockEntity(far).countItem(Items.COBBLESTONE), 32, "items delivered"));
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void pumpFillsCauldron(GameTestHelper helper) {
        helper.setBlock(POS, ModBlocks.PUMP.get());
        helper.setBlock(POS.below(), Blocks.LAVA);
        helper.setBlock(POS.above(), Blocks.CAULDRON);
        PumpBlockEntity pump = helper.getBlockEntity(POS);
        pump.energy.set(pump.energy.capacity);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.LAVA_CAULDRON, POS.above());
            helper.assertTrue(pump.tank.isEmpty(), "the pump kept a copy of the lava");
        });
    }

    @GameTest(template = "arena")
    public static void bucketTakesSludgePastCleanSlurry(GameTestHelper helper) {
        MachineBlockEntity washer = machine(helper, MachineType.SLURRY_WASHER);
        int out = washer.type.tanksIn;
        washer.tanks[out].fill(ModFluids.CLEAN.get(AetherMaterial.TIN).stack(300), FluidAction.EXECUTE);
        washer.tanks[out + 1].fill(new FluidStack(ModFluids.SLUDGE.source().get(), 8000), FluidAction.EXECUTE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        helper.assertTrue(washer.useContainer(player, InteractionHand.MAIN_HAND), "the bucket was refused");
        helper.assertValueEqual(washer.tanks[out + 1].getFluidAmount(), 7000, "sludge left");
        helper.assertValueEqual(washer.tanks[out].getFluidAmount(), 300, "slurry left");
        helper.assertTrue(player.getMainHandItem().is(ModFluids.SLUDGE.source().get().getBucket()), "got " + player.getMainHandItem());
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void batteryKeepsItsAether(GameTestHelper helper) {
        MachineBlockEntity battery = machine(helper, MachineType.BATTERY);
        battery.energy.set(654_321);
        var drops = Block.getDrops(battery.getBlockState(), helper.getLevel(), battery.getBlockPos(), battery);
        helper.assertValueEqual(drops.size(), 1, "stacks dropped");
        helper.setBlock(POS, Blocks.AIR);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, drops.getFirst());
        helper.placeAt(player, player.getMainHandItem(), POS.below(), Direction.UP);
        helper.assertValueEqual(helper.<MachineBlockEntity>getBlockEntity(POS).energy.stored(), 654_321, "aether after moving the battery");
        helper.succeed();
    }

    /** Another mod may hold on to a machine's handler for a moment after the machine is broken. */
    @GameTest(template = "arena")
    public static void brokenMachineAcceptsNothing(GameTestHelper helper) {
        MachineBlockEntity mixer = machine(helper, MachineType.SLURRY_MIXER);
        var fluids = mixer.fluidView(null);
        var items = machine(helper, MachineType.CRUSHER).itemView(null);
        ItemStack ore = new ItemStack(Items.RAW_IRON);
        helper.assertTrue(items.insertItem(0, ore, true).isEmpty(), "a working crusher refused raw iron");
        helper.setBlock(POS, Blocks.AIR);
        helper.assertValueEqual(items.insertItem(0, ore, false).getCount(), 1, "items refused");
        helper.assertValueEqual(fluids.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE), 0, "fluid accepted");
        helper.succeed();
    }

    /** The command copies a block with its contents before it takes the old one away, so the old one must not drop them as well. */
    @GameTest(template = "arena")
    public static void clonedBlocksMoveTheirContentsOnce(GameTestHelper helper) {
        BlockPos crusher = new BlockPos(1, 2, 1), pedestal = new BlockPos(2, 2, 1), altar = new BlockPos(3, 2, 1), mixer = new BlockPos(4, 2, 1), jack = new BlockPos(5, 2, 1);
        helper.setBlock(crusher, ModBlocks.MACHINES.get(MachineType.CRUSHER).get());
        helper.<MachineBlockEntity>getBlockEntity(crusher).items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 5));
        helper.setBlock(pedestal, RitualContent.PEDESTAL.get());
        helper.<PedestalBlockEntity>getBlockEntity(pedestal).setItem(new ItemStack(Items.DIAMOND));
        helper.setBlock(altar, RitualContent.ALTAR.get());
        helper.<PedestalBlockEntity>getBlockEntity(altar).setItem(new ItemStack(Items.EMERALD));
        helper.setBlock(mixer, ModBlocks.MACHINES.get(MachineType.SLURRY_MIXER).get());
        helper.<MachineBlockEntity>getBlockEntity(mixer).tanks[0].fill(new FluidStack(Fluids.WATER, 700), FluidAction.EXECUTE);
        helper.setBlock(jack, OilContent.PUMPJACK.get());
        PumpjackBlockEntity pumpjack = helper.getBlockEntity(jack);
        pumpjack.items.setStackInSlot(0, new ItemStack(OilContent.WELL_PIPE.get(), 7));
        pumpjack.crude.fill(OilFluids.CRUDE_OIL.stack(900), FluidAction.EXECUTE);
        // As if it had drilled 20 metres.
        var registries = helper.getLevel().registryAccess();
        var tag = pumpjack.saveWithFullMetadata(registries);
        tag.putInt("Pipes", 2);
        tag.putInt("Depth", 20);
        pumpjack.loadWithComponents(tag, registries);

        BeltTests.clone(helper, crusher, jack, crusher.south(4));
        helper.assertBlockPresent(Blocks.AIR, crusher);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).isEmpty(), "something was dropped as well");
        helper.assertValueEqual(helper.<MachineBlockEntity>getBlockEntity(crusher.south(4)).items.getStackInSlot(0).getCount(), 5, "raw iron in the crusher");
        helper.assertTrue(helper.<PedestalBlockEntity>getBlockEntity(pedestal.south(4)).item().is(Items.DIAMOND), "the pedestal is empty");
        helper.assertTrue(helper.<PedestalBlockEntity>getBlockEntity(altar.south(4)).item().is(Items.EMERALD), "the altar is empty");
        helper.assertValueEqual(helper.<MachineBlockEntity>getBlockEntity(mixer.south(4)).tanks[0].getFluidAmount(), 700, "water in the mixer");
        PumpjackBlockEntity moved = helper.getBlockEntity(jack.south(4));
        helper.assertTrue(moved.pipes() == 2 && moved.depth() == 20 && moved.items.getStackInSlot(0).getCount() == 7 && moved.crude.getFluidAmount() == 900, "the pumpjack lost something");
        moved.clearContent();
        helper.succeed();
    }

    /** A target in a tunnel too low for the boss must not be able to wear it down for free. */
    @GameTest(template = "arena_large", timeoutTicks = 350)
    public static void bossShieldsItselfFromTunnels(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(6, 2, 1, 15, 9, 15))
            if (pos.getZ() != 8 || pos.getY() > 3 || pos.getX() > 11) helper.setBlock(pos, Blocks.STONE);
        var prey = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(10, 2, 8));
        HollowEngineer boss = helper.spawn(EntityContent.HOLLOW_ENGINEER.get(), new BlockPos(3, 2, 8));
        boss.setHealth(boss.getMaxHealth() * 0.8f);
        helper.onEachTick(() -> boss.setTarget(prey));
        helper.succeedWhen(() -> {
            helper.assertTrue(boss.phase() == 1 && boss.isPowered(), "the boss stands unshielded at " + helper.relativePos(boss.blockPosition()));
            helper.assertTrue(boss.getHealth() > boss.getMaxHealth() * 0.8f, "the boss did not heal");
            boss.discard();
            prey.discard();
        });
    }
}
