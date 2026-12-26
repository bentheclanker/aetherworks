package com.aetherworks.client.archive;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.CellItem;
import com.aetherworks.archive.CellLink;
import com.aetherworks.archive.block.ConnectorBlock;
import com.aetherworks.archive.block.HeartBlock;
import com.aetherworks.archive.block.ShelfBlock;
import com.aetherworks.client.vault.VaultScreen;
import com.aetherworks.vault.VaultContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.List;

/** Screens and tooltips of the parts of an archive that store things. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class ArchiveClient {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(ArchiveContent.HEART_MENU.get(), HeartScreen::new);
        event.register(ArchiveContent.SHELF_MENU.get(), ShelfScreen::new);
        event.register(ArchiveContent.CONNECTOR_MENU.get(), ConnectorScreen::new);
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        var lines = event.getToolTip();
        if (stack.getItem() instanceof CellItem cell) crystal(lines, stack, cell, event.getFlags().isAdvanced());
        else if (stack.getItem() instanceof BlockItem item) {
            if (item.getBlock() instanceof ShelfBlock) lines.add(grey("shelf"));
            else if (item.getBlock() instanceof ConnectorBlock) lines.add(grey(BuiltInRegistries.BLOCK.getKey(item.getBlock()).getPath().substring("archive_".length())));
            else if (item.getBlock() instanceof HeartBlock) {
                long aether = stack.getOrDefault(VaultContent.STORED_ENERGY.get(), 0L);
                if (aether > 0) lines.add(Component.translatable("tooltip.aetherworks.vault.aether", VaultScreen.number(aether)));
                lines.add(grey("heart"));
            }
        }
    }

    private static void crystal(List<Component> lines, ItemStack stack, CellItem cell, boolean advanced) {
        CellLink link = CellItem.link(stack);
        long unit = cell.fluid ? FluidType.BUCKET_VOLUME : 1;
        String kind = cell.fluid ? "fluid_crystal" : "crystal", capacity = VaultScreen.number(cell.capacity / unit);
        if (link == null) lines.add(grey(kind, capacity, cell.kinds));
        else {
            lines.add(Component.translatable("tooltip.aetherworks.archive." + kind + ".used", VaultScreen.number(link.amount() / unit), capacity, link.kinds(), cell.kinds));
            if (link.unknown() > 0) lines.add(Component.translatable("tooltip.aetherworks.archive.crystal.unknown", link.unknown()).withStyle(ChatFormatting.RED));
            if (advanced) lines.add(Component.literal(link.id().toString()).withStyle(ChatFormatting.DARK_GRAY));
        }
        lines.add(grey("crystal.use"));
    }

    private static Component grey(String key, Object... args) {
        return Component.translatable("tooltip.aetherworks.archive." + key, args).withStyle(ChatFormatting.GRAY);
    }

    private ArchiveClient() {}
}
