package com.aetherworks.registry;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.DrainBlock;
import com.aetherworks.fluid.DrainHandler;
import com.aetherworks.fluid.PumpBlock;
import com.aetherworks.fluid.TankBlock;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineType;
import com.aetherworks.network.ConduitItem;
import com.aetherworks.network.ConduitTier;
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
import java.util.stream.Stream;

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
    /** Every conduit, by kind and tier. */
    public static final Map<PipeKind, Map<ConduitTier, DeferredBlock<PipeBlock>>> CONDUITS = new EnumMap<>(PipeKind.class);
    public static final DeferredBlock<PipeBlock> CONDUIT = conduits(PipeKind.POWER, "aether_conduit");
    public static final DeferredBlock<PipeBlock> ITEM_PIPE = conduits(PipeKind.ITEM, "item_pipe");
    public static final DeferredBlock<PipeBlock> FLUID_PIPE = conduits(PipeKind.FLUID, "fluid_pipe");
    public static final DeferredBlock<PipeBlock> LIQUID_AETHER_CONDUIT = conduits(PipeKind.AETHER, "liquid_aether_conduit");
    public static final DeferredBlock<PipeBlock> REDSTONE_CONDUIT = conduits(PipeKind.REDSTONE, "redstone_conduit");
    public static final DeferredBlock<TankBlock> TANK = withItem("portable_tank", TankBlock::new, metal().noOcclusion());
    public static final DeferredBlock<PumpBlock> PUMP = withItem("pump", PumpBlock::new, metal());
    /** Its fluid handling is {@link DrainHandler}. */
    public static final DeferredBlock<DrainBlock> DRAIN = withItem("fluid_drain", DrainBlock::new, metal());

    public static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties pipe() {
        // The shape depends on the block entity. A facade makes it a full block, which must still not carry redstone or smother anyone.
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1f, 3f).sound(SoundType.COPPER).noOcclusion().dynamicShape()
                // Otherwise water would wash it away.
                .forceSolidOn()
                .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    /** Registers all tiers of a kind and returns the first. */
    private static DeferredBlock<PipeBlock> conduits(PipeKind kind, String id) {
        Map<ConduitTier, DeferredBlock<PipeBlock>> tiers = new EnumMap<>(ConduitTier.class);
        for (ConduitTier tier : kind.hasTiers() ? ConduitTier.values() : new ConduitTier[]{ConduitTier.BASIC}) {
            String name = tier == ConduitTier.BASIC ? id : tier.id + "_" + id;
            DeferredBlock<PipeBlock> block = BLOCKS.registerBlock(name, p -> new PipeBlock(kind, tier, p), pipe());
            ModItems.ITEMS.registerItem(name, p -> new ConduitItem(block.get(), p));
            tiers.put(tier, block);
        }
        CONDUITS.put(kind, tiers);
        return tiers.get(ConduitTier.BASIC);
    }

    public static PipeBlock conduit(PipeKind kind, ConduitTier tier) {
        return CONDUITS.get(kind).get(tier).get();
    }

    public static Stream<PipeBlock> allConduits() {
        return CONDUITS.values().stream().flatMap(tiers -> tiers.values().stream()).map(DeferredBlock::get);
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
