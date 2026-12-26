package com.aetherworks.reactor;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.AetherglassBlock;
import com.aetherworks.structure.StructureBlock;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.function.Supplier;

/** Blocks, items and menus of the Aether Reactor. */
public final class ReactorContent {
    public static final DeferredBlock<ReactorBlock> REACTOR = ModBlocks.withItem("aether_reactor", ReactorBlock::new,
            StructureContent.plating().lightLevel(s -> s.getValue(ReactorBlock.ALERT) > 0 ? 10 : s.getValue(ReactorBlock.LIT) ? 6 : 0));
    public static final DeferredBlock<StructureBlock> CASING = ModBlocks.withItem("reactor_casing", StructureBlock::new, StructureContent.plating());
    public static final DeferredBlock<AetherglassBlock> WINDOW = ModBlocks.withItem("reactor_window", AetherglassBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3f, 12f).sound(SoundType.GLASS).noOcclusion()
                    .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    public static final DeferredBlock<StructureBlock> CORE = ModBlocks.withItem("reactor_core", StructureBlock::new, StructureContent.plating().lightLevel(s -> 12));
    public static final DeferredBlock<StructureBlock> COIL = ModBlocks.withItem("reactor_coil", StructureBlock::new, StructureContent.plating().lightLevel(s -> 5));
    public static final DeferredBlock<StructureBlock> VENT = ModBlocks.withItem("reactor_vent", StructureBlock::new, StructureContent.plating());
    public static final DeferredBlock<ReactorPortBlock> PORT = ModBlocks.withItem("reactor_port", ReactorPortBlock::new, StructureContent.litPlating());
    /** What is left of a core after a meltdown that did not blow it to pieces. */
    public static final DeferredBlock<StructureBlock> RUINED_CORE = ModBlocks.withItem("ruined_core", StructureBlock::new, StructureContent.plating());

    public static final DeferredItem<QuenchChargeItem> QUENCH_CHARGE = ModItems.ITEMS.registerItem("quench_charge", QuenchChargeItem::new);
    public static final DeferredItem<CoreRepairItem> CORE_REPAIR = ModItems.ITEMS.registerItem("reactor_core_repair", CoreRepairItem::new);

    /** How much of a fuel cell is used up, out of {@link ReactorModel#CELL_LIFE}. A new cell does not have it. */
    public static final Supplier<DataComponentType<Integer>> FUEL_USED = ModContent.COMPONENTS.registerComponentType("fuel_used",
            b -> b.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final Supplier<BlockEntityType<ReactorBlockEntity>> REACTOR_BE = ModContent.BLOCK_ENTITIES.register("aether_reactor",
            () -> BlockEntityType.Builder.of(ReactorBlockEntity::new, REACTOR.get()).build(null));
    public static final Supplier<MenuType<ReactorMenu>> REACTOR_MENU = ModContent.MENUS.register("aether_reactor", () -> IMenuTypeExtension.create(ReactorMenu::fromNetwork));

    public static final ResourceKey<DamageType> STEAM_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Aetherworks.id("reactor_steam"));
    public static final ResourceKey<DamageType> MELTDOWN_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Aetherworks.id("meltdown"));

    /** Advancements that the reactor gives itself. Each has one criterion of the same name. */
    public static final String CONTROLLED_BURN = "controlled_burn", CLOSE_CALL = "close_call", LOAD_BEARING = "load_bearing";

    /** Called from the mod constructor, before the shared registers are attached. */
    public static void register(IEventBus modBus) {
        modBus.addListener(ReactorContent::ports);
    }

    private static void ports(BlockEntityTypeAddBlocksEvent event) {
        event.modify(StructureContent.PORT_BE.get(), PORT.get());
    }

    private ReactorContent() {}
}
