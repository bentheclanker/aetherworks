package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.vault.VaultRenderer;
import com.aetherworks.client.vault.VaultScreen;
import com.aetherworks.registry.ModContent;
import com.aetherworks.vault.CellBlock;
import com.aetherworks.vault.VaultContent;
import com.aetherworks.vault.VaultControllerBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** Screens and renderers of giant tanks and batteries. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class VaultClient {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(VaultContent.MENU.get(), VaultScreen::new);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(VaultContent.TANK_BE.get(), VaultRenderer::new);
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!(stack.getItem() instanceof BlockItem item)) return;
        var lines = event.getToolTip();
        if (item.getBlock() instanceof CellBlock cell) lines.add(grey("cell", VaultScreen.number(cell.capacity)));
        else if (item.getBlock() == VaultContent.VAULT_CASING.get()) lines.add(grey("casing"));
        else if (item.getBlock() instanceof VaultControllerBlock) {
            var fluid = stack.getOrDefault(ModContent.FLUID.get(), SimpleFluidContent.EMPTY).copy();
            long aether = stack.getOrDefault(VaultContent.STORED_ENERGY.get(), 0L);
            if (!fluid.isEmpty()) lines.add(Component.translatable("tooltip.aetherworks.vault.fluid", fluid.getHoverName(), VaultScreen.number(fluid.getAmount())));
            if (aether > 0) lines.add(Component.translatable("tooltip.aetherworks.vault.aether", VaultScreen.number(aether)));
            lines.add(grey("controller"));
            lines.add(Component.translatable("tooltip.aetherworks.structure_controller").withStyle(ChatFormatting.GRAY));
        }
    }

    private static Component grey(String key, Object... args) {
        return Component.translatable("tooltip.aetherworks.vault." + key, args).withStyle(ChatFormatting.GRAY);
    }

    private VaultClient() {}
}
