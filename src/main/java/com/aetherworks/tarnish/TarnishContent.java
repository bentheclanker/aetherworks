package com.aetherworks.tarnish;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.node.NodeGenerator;
import com.aetherworks.node.NodeType;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualEffects;
import com.aetherworks.tarnish.world.TarnishWorld;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Registers the corrupted dimension, its blocks and the way there. Called from the mod constructor, before the shared registers are attached. */
public final class TarnishContent {
    /** Nodes of the Tarnish hold this much of what others do, in percent. */
    public static final int NODE_CAPACITY = 125;

    /** All natural ground: what features may dig into and stand on. */
    public static final TagKey<Block> TARNISH_GROUND = BlockTags.create(Aetherworks.id("tarnish_ground"));
    public static final ResourceKey<ConfiguredFeature<?, ?>> HUSHWOOD_TREE = ResourceKey.create(Registries.CONFIGURED_FEATURE, Aetherworks.id("hushwood_tree"));

    // ---- Rock ----

    public static final DeferredBlock<Block> TARNSTONE = ModBlocks.withItem("tarnstone", Block::new, stone(1.5f, 6f));
    public static final DeferredBlock<StairBlock> TARNSTONE_STAIRS = stairs("tarnstone_stairs", TARNSTONE);
    public static final DeferredBlock<SlabBlock> TARNSTONE_SLAB = ModBlocks.withItem("tarnstone_slab", SlabBlock::new, stone(2f, 6f));
    public static final DeferredBlock<WallBlock> TARNSTONE_WALL = ModBlocks.withItem("tarnstone_wall", WallBlock::new, stone(1.5f, 6f).forceSolidOn());
    public static final DeferredBlock<Block> POLISHED_TARNSTONE = ModBlocks.withItem("polished_tarnstone", Block::new, stone(1.5f, 6f));
    public static final DeferredBlock<Block> TARNSTONE_BRICKS = ModBlocks.withItem("tarnstone_bricks", Block::new, stone(1.5f, 6f));
    public static final DeferredBlock<StairBlock> TARNSTONE_BRICK_STAIRS = stairs("tarnstone_brick_stairs", TARNSTONE_BRICKS);
    public static final DeferredBlock<SlabBlock> TARNSTONE_BRICK_SLAB = ModBlocks.withItem("tarnstone_brick_slab", SlabBlock::new, stone(2f, 6f));
    public static final DeferredBlock<WallBlock> TARNSTONE_BRICK_WALL = ModBlocks.withItem("tarnstone_brick_wall", WallBlock::new, stone(1.5f, 6f).forceSolidOn());
    public static final DeferredBlock<Block> DEEP_TARNSTONE = ModBlocks.withItem("deep_tarnstone", Block::new, stone(3f, 6f).mapColor(MapColor.TERRACOTTA_BLACK).sound(SoundType.DEEPSLATE));

    // ---- Ground ----

    public static final DeferredBlock<Block> RUST_PLATE = ModBlocks.withItem("rust_plate", Block::new,
            Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.8f, 6f).sound(SoundType.COPPER).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> ASH_SOIL = ModBlocks.withItem("ash_soil", Block::new, Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).strength(0.6f).sound(SoundType.GRAVEL));
    public static final DeferredBlock<Block> SLUDGE_ICE = ModBlocks.withItem("sludge_ice", Block::new,
            Properties.of().mapColor(MapColor.TERRACOTTA_GREEN).strength(0.8f).friction(0.95f).sound(SoundType.GLASS));
    /** Has no item: it cannot be carried. */
    public static final DeferredBlock<SludgeBlock> TARN_SLUDGE = ModBlocks.BLOCKS.registerBlock("tarn_sludge", SludgeBlock::new,
            Properties.of().mapColor(MapColor.TERRACOTTA_GREEN).strength(100f).sound(SoundType.SLIME_BLOCK).noCollission().noOcclusion().noLootTable()
                    .pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).isValidSpawn((s, l, p, t) -> false));
    /** The only fluid of the mod that lies in the world. It has no item of its own; a bucket takes it. */
    public static final DeferredBlock<IchorBlock> ICHOR = ModBlocks.BLOCKS.registerBlock("ichor", p -> new IchorBlock(ModFluids.of(AetherMaterial.ICHOR).source().get(), p),
            Properties.of().mapColor(MapColor.COLOR_RED).replaceable().noCollission().strength(100f).pushReaction(PushReaction.DESTROY).noLootTable().liquid().sound(SoundType.EMPTY));

    // ---- Hushwood ----

    private static final BlockSetType HUSHWOOD_SET = BlockSetType.register(new BlockSetType(Aetherworks.id("hushwood").toString()));
    public static final WoodType HUSHWOOD = WoodType.register(new WoodType(Aetherworks.id("hushwood").toString(), HUSHWOOD_SET));
    private static final TreeGrower GROWER = new TreeGrower(Aetherworks.id("hushwood").toString(), Optional.empty(), Optional.of(HUSHWOOD_TREE), Optional.empty());

    public static final DeferredBlock<RotatedPillarBlock> HUSHWOOD_LOG = ModBlocks.withItem("hushwood_log", RotatedPillarBlock::new, wood(2f));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_HUSHWOOD_LOG = ModBlocks.withItem("stripped_hushwood_log", RotatedPillarBlock::new, wood(2f));
    public static final DeferredBlock<Block> HUSHWOOD_PLANKS = ModBlocks.withItem("hushwood_planks", Block::new, planks());
    public static final DeferredBlock<StairBlock> HUSHWOOD_STAIRS = stairs("hushwood_stairs", HUSHWOOD_PLANKS);
    public static final DeferredBlock<SlabBlock> HUSHWOOD_SLAB = ModBlocks.withItem("hushwood_slab", SlabBlock::new, planks());
    public static final DeferredBlock<DoorBlock> HUSHWOOD_DOOR = ModBlocks.BLOCKS.registerBlock("hushwood_door", p -> new DoorBlock(HUSHWOOD_SET, p),
            planks().strength(3f).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<DoubleHighBlockItem> HUSHWOOD_DOOR_ITEM =
            ModItems.ITEMS.registerItem("hushwood_door", p -> new DoubleHighBlockItem(HUSHWOOD_DOOR.get(), p));
    public static final DeferredBlock<TrapDoorBlock> HUSHWOOD_TRAPDOOR = ModBlocks.withItem("hushwood_trapdoor", p -> new TrapDoorBlock(HUSHWOOD_SET, p),
            planks().strength(3f).noOcclusion().isValidSpawn((s, l, p, t) -> false));
    public static final DeferredBlock<LeavesBlock> HUSHWOOD_LEAVES = ModBlocks.withItem("hushwood_leaves", LeavesBlock::new,
            Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.2f).randomTicks().sound(SoundType.WOOL).noOcclusion().isValidSpawn((s, l, p, t) -> false)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).ignitedByLava().pushReaction(PushReaction.DESTROY).isRedstoneConductor((s, l, p) -> false));
    public static final DeferredBlock<SaplingBlock> HUSHWOOD_SAPLING = ModBlocks.withItem("hushwood_sapling", p -> new SaplingBlock(GROWER, p) {
        /** The land it grows on is too dark for other plants. */
        @Override
        protected boolean mayPlaceOn(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
            return state.is(ASH_SOIL.get()) || super.mayPlaceOn(state, level, pos);
        }
    }, Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).noCollission().randomTicks().instabreak().sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY));

    // ---- Finds ----

    public static final DeferredBlock<AmethystClusterBlock> VEXALITE_CLUSTER = ModBlocks.withItem("vexalite_cluster", p -> new AmethystClusterBlock(7, 3, p),
            Properties.of().mapColor(MapColor.COLOR_MAGENTA).forceSolidOn().noOcclusion().sound(SoundType.AMETHYST_CLUSTER).strength(1.5f).lightLevel(s -> 6).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<DeadConduitBlock> DEAD_CONDUIT = ModBlocks.withItem("dead_conduit", DeadConduitBlock::new,
            Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1f, 3f).sound(SoundType.COPPER).noOcclusion().requiresCorrectToolForDrops());
    public static final DeferredBlock<QuietLanternBlock> QUIET_LANTERN = ModBlocks.withItem("quiet_lantern", QuietLanternBlock::new,
            Properties.of().mapColor(MapColor.METAL).forceSolidOn().strength(3.5f).sound(SoundType.LANTERN).lightLevel(s -> 15).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final Supplier<BlockEntityType<QuietLanternBlockEntity>> QUIET_LANTERN_BE = ModContent.BLOCK_ENTITIES.register("quiet_lantern",
            () -> BlockEntityType.Builder.of(QuietLanternBlockEntity::new, QUIET_LANTERN.get()).build(null));

    // ---- The way ----

    /** Has no item. It cannot be broken, only closed with a wrench. It counts as solid, as signs do, because fluids would wash it away otherwise. */
    public static final DeferredBlock<RiftBlock> RIFT = ModBlocks.BLOCKS.registerBlock("tarnish_rift", RiftBlock::new,
            Properties.of().mapColor(MapColor.NONE).noCollission().forceSolidOn().noOcclusion().noLootTable().strength(-1f, 3_600_000f).lightLevel(s -> s.getValue(RiftBlock.OPEN) ? 10 : 3)
                    .sound(SoundType.AMETHYST).pushReaction(PushReaction.BLOCK).isValidSpawn((s, l, p, t) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    public static final Supplier<BlockEntityType<RiftBlockEntity>> RIFT_BE = ModContent.BLOCK_ENTITIES.register("tarnish_rift",
            () -> BlockEntityType.Builder.of(RiftBlockEntity::new, RIFT.get()).build(null));

    public static final DeferredItem<Item> RIFT_ANCHOR = ModItems.ITEMS.registerSimpleItem("rift_anchor", new Item.Properties().stacksTo(16).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<HomewardBellItem> HOMEWARD_BELL = ModItems.ITEMS.registerItem("homeward_bell", HomewardBellItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<RiftCompassItem> RIFT_COMPASS = ModItems.ITEMS.registerItem("rift_compass", RiftCompassItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** The well that a compass points to. */
    public static final Supplier<DataComponentType<GlobalPos>> WELL_TARGET = ModContent.COMPONENTS.registerComponentType("well_target",
            b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    private static Properties stone(float hardness, float resistance) {
        return Properties.of().mapColor(MapColor.TERRACOTTA_PURPLE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(hardness, resistance).sound(SoundType.STONE);
    }

    private static Properties wood(float hardness) {
        return Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASS).strength(hardness).sound(SoundType.WOOD).ignitedByLava();
    }

    private static Properties planks() {
        return wood(2f).strength(2f, 3f);
    }

    private static DeferredBlock<StairBlock> stairs(String id, DeferredBlock<Block> of) {
        return ModBlocks.withItem(id, p -> new StairBlock(of.get().defaultBlockState(), p), id.startsWith("hushwood") ? planks() : stone(1.5f, 6f));
    }

    /** Every block of the rock set and the hushwood set that is a plain part of building. */
    public static List<DeferredBlock<? extends Block>> building() {
        return List.of(TARNSTONE, TARNSTONE_STAIRS, TARNSTONE_SLAB, TARNSTONE_WALL, POLISHED_TARNSTONE, TARNSTONE_BRICKS, TARNSTONE_BRICK_STAIRS, TARNSTONE_BRICK_SLAB,
                TARNSTONE_BRICK_WALL, DEEP_TARNSTONE, HUSHWOOD_LOG, STRIPPED_HUSHWOOD_LOG, HUSHWOOD_PLANKS, HUSHWOOD_STAIRS, HUSHWOOD_SLAB, HUSHWOOD_DOOR, HUSHWOOD_TRAPDOOR);
    }

    public static void register(IEventBus modBus) {
        TarnishWorld.register(modBus);
        NodeGenerator.region(TarnishKeys.IS_TARNISH, Map.of(NodeType.TAINTED, 60, NodeType.RAVENOUS, 15, NodeType.VOLATILE, 15, NodeType.BRIGHT, 10), NODE_CAPACITY);
        RitualEffects.register(RitualRecipe.Effect.OPEN_RIFT, new RiftRitual());
        modBus.addListener(TarnishContent::payloads);
        NeoForge.EVENT_BUS.addListener(TarnishContent::strip);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(StormPayload.TYPE, StormPayload.CODEC, StormPayload::handle);
    }

    private static void strip(BlockEvent.BlockToolModificationEvent event) {
        var state = event.getState();
        if (event.getItemAbility() == ItemAbilities.AXE_STRIP && state.is(HUSHWOOD_LOG.get()))
            event.setFinalState(STRIPPED_HUSHWOOD_LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS)));
    }

    private TarnishContent() {}
}
