package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.equipment.EquipmentContent;
import com.coreenergy.EnergyPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.HashMap;
import java.util.Map;

/** Stand-ins for other mods' blocks and items. Like the tests, not part of the finished mod. */
@EventBusSubscriber(modid = Aetherworks.MODID)
final class FeTestBlocks {
    /** Offers FE where a test has put some. */
    static final Block MACHINE = Blocks.LAPIS_BLOCK;
    /** Offers aether itself, where a test has put some. */
    static final Block PORT = Blocks.RAW_GOLD_BLOCK;
    /** Offers both, each on its own. */
    static final Block BOTH = Blocks.RAW_IRON_BLOCK;
    /** A careless pipe: hands FE to everything next to it at once, even back to where it came from. */
    static final Block PIPE = Blocks.RAW_COPPER_BLOCK;

    /** Holds FE, and takes ITEM_RATE of it at a time. */
    static final Item ITEM = Items.RECOVERY_COMPASS;
    static final int ITEM_CAPACITY = 3000, ITEM_RATE = 500;

    private static final Map<GlobalPos, IEnergyStorage> FE = new HashMap<>();
    private static final Map<GlobalPos, EnergyPort> CE = new HashMap<>();

    static <T extends IEnergyStorage> T machine(GameTestHelper helper, BlockPos pos, T storage) {
        FE.put(at(helper.getLevel(), helper.absolutePos(pos)), storage);
        place(helper, pos, MACHINE);
        return storage;
    }

    static <T extends EnergyPort> T port(GameTestHelper helper, BlockPos pos, T port) {
        CE.put(at(helper.getLevel(), helper.absolutePos(pos)), port);
        place(helper, pos, PORT);
        return port;
    }

    static void both(GameTestHelper helper, BlockPos pos, EnergyPort port, IEnergyStorage storage) {
        CE.put(at(helper.getLevel(), helper.absolutePos(pos)), port);
        FE.put(at(helper.getLevel(), helper.absolutePos(pos)), storage);
        place(helper, pos, BOTH);
    }

    private static void place(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        helper.getLevel().invalidateCapabilities(helper.absolutePos(pos));
    }

    private static GlobalPos at(Level level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), pos.immutable());
    }

    @SubscribeEvent
    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> FE.get(at(level, pos)), MACHINE, BOTH);
        event.registerBlock(CoreEnergy.BLOCK, (level, pos, state, be, side) -> CE.get(at(level, pos)), PORT, BOTH);
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> new Pipe(level, pos), PIPE);
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> new ComponentEnergyStorage(stack, EquipmentContent.STORED_AETHER.get(), ITEM_CAPACITY, ITEM_RATE, ITEM_RATE), ITEM);
        // Some mods offer FE for everything and then mostly give no answer. The tests that compare aether with FE must still pass.
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> null, BuiltInRegistries.BLOCK.get(Aetherworks.id("battery")));
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> null, EquipmentContent.STAFF.get());
    }

    private record Pipe(Level level, BlockPos pos) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int left = amount;
            for (Direction d : Direction.values()) {
                IEnergyStorage next = left <= 0 ? null : level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(d), d.getOpposite());
                if (next != null) left -= next.receiveEnergy(left, simulate);
            }
            return amount - left;
        }

        @Override public int extractEnergy(int amount, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return 0; }
        @Override public int getMaxEnergyStored() { return Integer.MAX_VALUE; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    }

    private FeTestBlocks() {}
}
