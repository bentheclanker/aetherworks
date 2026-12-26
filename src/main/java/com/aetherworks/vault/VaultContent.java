package com.aetherworks.vault;

import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.StructureBlock;
import com.aetherworks.structure.StructureContent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.function.Function;
import java.util.function.Supplier;

/** Giant tanks and batteries. */
public final class VaultContent {
    public static final DeferredBlock<StructureBlock> VAULT_CASING = ModBlocks.withItem("vault_casing", StructureBlock::new, StructureContent.plating());
    public static final DeferredBlock<VaultControllerBlock> TANK_CONTROLLER = controller("tank_controller", p -> new VaultControllerBlock(() -> VaultContent.TANK_BE.get(), p));
    public static final DeferredBlock<VaultControllerBlock> BATTERY_CONTROLLER = controller("battery_controller", p -> new VaultControllerBlock(() -> VaultContent.BATTERY_BE.get(), p));
    public static final DeferredBlock<VaultPortBlock> VAULT_VALVE = ModBlocks.withItem("vault_valve", VaultPortBlock::new, StructureContent.litPlating());
    public static final DeferredBlock<VaultPortBlock> BATTERY_TERMINAL = ModBlocks.withItem("battery_terminal", VaultPortBlock::new, StructureContent.litPlating());
    public static final DeferredBlock<CellBlock> CHARGE_CELL = ModBlocks.withItem("charge_cell", p -> new CellBlock(2_500_000, p), StructureContent.plating().lightLevel(s -> 5));
    public static final DeferredBlock<CellBlock> DENSE_CHARGE_CELL = ModBlocks.withItem("dense_charge_cell", p -> new CellBlock(10_000_000, p), StructureContent.plating().lightLevel(s -> 9));

    public static final Supplier<BlockEntityType<TankVaultBlockEntity>> TANK_BE = ModContent.BLOCK_ENTITIES.register("tank_vault",
            () -> BlockEntityType.Builder.of(TankVaultBlockEntity::new, TANK_CONTROLLER.get()).build(null));
    public static final Supplier<BlockEntityType<BatteryVaultBlockEntity>> BATTERY_BE = ModContent.BLOCK_ENTITIES.register("battery_vault",
            () -> BlockEntityType.Builder.of(BatteryVaultBlockEntity::new, BATTERY_CONTROLLER.get()).build(null));
    public static final Supplier<BlockEntityType<VaultPortBlockEntity>> PORT_BE = ModContent.BLOCK_ENTITIES.register("vault_port",
            () -> BlockEntityType.Builder.of(VaultPortBlockEntity::new, VAULT_VALVE.get(), BATTERY_TERMINAL.get()).build(null));
    public static final Supplier<MenuType<VaultMenu>> MENU = ModContent.MENUS.register("vault", () -> IMenuTypeExtension.create(VaultMenu::fromNetwork));

    /** Aether kept by the item of a battery controller. A long, because a giant battery holds more than an int can say. */
    public static final Supplier<DataComponentType<Long>> STORED_ENERGY = ModContent.COMPONENTS.registerComponentType("stored_energy",
            b -> b.persistent(Codec.LONG.validate(n -> n >= 0 ? DataResult.success(n) : DataResult.error(() -> "Less than no aether: " + n))).networkSynchronized(ByteBufCodecs.VAR_LONG));

    /** Everything a vault holds is in its controller, so any tool gets it back, no common explosion breaks it, and its item does not burn. */
    private static DeferredBlock<VaultControllerBlock> controller(String id, Function<BlockBehaviour.Properties, VaultControllerBlock> factory) {
        DeferredBlock<VaultControllerBlock> block = ModBlocks.BLOCKS.registerBlock(id, factory, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                .strength(4f, 1200f).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> s.getValue(VaultControllerBlock.LIT) ? 6 : 0));
        ModItems.ITEMS.registerSimpleBlockItem(block, new Item.Properties().stacksTo(1).fireResistant());
        return block;
    }

    /** Called once, before the registers are attached. Capabilities, payloads and everything else that needs the bus is added here. */
    public static void register(IEventBus modBus) {
        modBus.addListener(VaultContent::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PORT_BE.get(), VaultPortBlockEntity::fluids);
        event.registerBlockEntity(CoreEnergy.BLOCK, PORT_BE.get(), VaultPortBlockEntity::energy);
    }

    private VaultContent() {}
}
