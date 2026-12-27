package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.material.PartItems;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.Plant;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** Registers the machine screen, the settings screen and hints on machine parts. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
final class MachineClient {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(ModContent.MACHINE_MENU.get(), MachineScreen::new);
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        ModList.get().getModContainerById(Aetherworks.MODID)
                .ifPresent(mod -> mod.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new));
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        for (var item : new DeferredItem<?>[]{ModItems.SPEED_UPGRADE, ModItems.EFFICIENCY_UPGRADE, ModItems.CONDUIT_UPGRADE, ModItems.PRESERVATION_UPGRADE, ModItems.SIPHON_UPGRADE, PartItems.WARD_UPGRADE,
                PartItems.UNFINISHED_PLATE, PartItems.GODSPARK,
                ModItems.PLATE_DIE, ModItems.GEAR_DIE, ModItems.ROD_DIE, ModItems.WIRE_DIE, ModItems.WRENCH, ModItems.PIPE_FILTER, ModItems.HOLLOW_CORE})
            if (event.getItemStack().is(item.get()))
                event.getToolTip().add(Component.translatable(item.get().getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        if (Upgrades.isChronal(event.getItemStack()))
            event.getToolTip().add(Component.translatable("item.aetherworks.chronal_upgrade.tooltip", Math.round(100 * Upgrades.CHRONAL)).withStyle(ChatFormatting.GRAY));
    }

    /** What the better upgrades do and which machines take them, and the level of a machine. */
    @SubscribeEvent
    static void levelTooltips(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        Upgrades.Module module = Upgrades.module(stack);
        if (module != null && module.step() > 0) {
            event.getToolTip().add(Component.translatable(stack.getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
            boolean plants = module.kind() != Upgrades.Kind.SIPHON;
            event.getToolTip().add(Component.translatable("tooltip.aetherworks.needs_level" + (plants ? ".or_plant" : ""), module.step() + 1).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (module != null && module.kind() == Upgrades.Kind.EFFICIENCY)
            event.getToolTip().add(Component.translatable("tooltip.aetherworks.efficiency_most", Math.round(100 * (1 - Upgrades.LEAST_USE))).withStyle(ChatFormatting.DARK_GRAY));
        if (Block.byItem(stack.getItem()) instanceof MachineBlock) {
            Integer level = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(MachineBlock.LEVEL);
            if (level != null && level > 0) event.getToolTip().add(Component.translatable("tooltip.aetherworks.machine_level", level + 1).withStyle(ChatFormatting.AQUA));
        }
    }

    /** Tells which machines and plants a shard is good for. */
    @SubscribeEvent
    static void shardTooltips(ItemTooltipEvent event) {
        Essence essence = EssenceBonus.shard(event.getItemStack());
        if (essence == null) return;
        event.getToolTip().add(Component.translatable("tooltip.aetherworks.shard").withStyle(ChatFormatting.GRAY));
        for (MachineType type : MachineType.values()) for (EssenceBonus bonus : EssenceBonus.of(type)) if (bonus.essence() == essence)
            event.getToolTip().add(Component.literal(" ").append(ModBlocks.MACHINES.get(type).get().getName()).append(": ").append(bonus.text()).withStyle(ChatFormatting.DARK_GRAY));
        for (Plant plant : Plant.values()) plant.block().ifPresent(block -> {
            for (EssenceBonus bonus : plant.bonuses) if (bonus.essence() == essence)
                event.getToolTip().add(Component.literal(" ").append(block.getName()).append(": ").append(bonus.text()).withStyle(ChatFormatting.DARK_GRAY));
        });
    }

    private MachineClient() {}
}
