package com.aetherworks.registry;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.DrainBlock;
import com.aetherworks.fluid.DrainHandler;
import com.aetherworks.fluid.PumpBlock;
import com.aetherworks.fluid.TankBlock;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineType;
import com.aetherworks.network.PipeBlock;
import com.aetherworks.network.PipeKind;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

/** Shared block register, plus the machine, pipe and fluid blocks. Other features register their own blocks into BLOCKS. */
public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Aetherworks.MODID);

    public static final Map<MachineType, DeferredBlock<MachineBlock>> MACHINES = new EnumMap<>(MachineType.class);

    static {
        for (MachineType type : MachineType.values())
            MACHINES.put(type, withItem(type.id, p -> new MachineBlock(type, p), metal().lightLevel(s -> s.getValue(MachineBlock.LIT) ? 9 : 0)));
    }

    /** Plain crafting block that every machine is built from. */
    public static final DeferredBlock<Block> MACHINE_FRAME = withItem("machine_frame", Block::new, metal());
    public static final DeferredBlock<PipeBlock> CONDUIT = withItem("aether_conduit", p -> new PipeBlock(PipeKind.AETHER, p), pipe());
    public static final DeferredBlock<PipeBlock> ITEM_PIPE = withItem("item_pipe", p -> new PipeBlock(PipeKind.ITEM, p), pipe());
    public static final DeferredBlock<PipeBlock> FLUID_PIPE = withItem("fluid_pipe", p -> new PipeBlock(PipeKind.FLUID, p), pipe());
    public static final DeferredBlock<TankBlock> TANK = withItem("portable_tank", TankBlock::new, metal().noOcclusion());
    public static final DeferredBlock<PumpBlock> PUMP = withItem("pump", PumpBlock::new, metal());
    /** Its fluid handling is {@link DrainHandler}. */
    public static final DeferredBlock<DrainBlock> DRAIN = withItem("fluid_drain", DrainBlock::new, metal());

    public static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties pipe() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1f, 3f).sound(SoundType.COPPER).noOcclusion();
    }

    /** Registers a block together with a plain item for it. */
    public static <B extends Block> DeferredBlock<B> withItem(String id, Function<BlockBehaviour.Properties, B> factory, BlockBehaviour.Properties properties) {
        DeferredBlock<B> block = BLOCKS.registerBlock(id, factory, properties);
        ModItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    static void init() {}

    private ModBlocks() {}
}
