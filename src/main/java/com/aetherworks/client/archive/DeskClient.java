package com.aetherworks.client.archive;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.menu.DeskBlock;
import com.aetherworks.archive.menu.DeskContent;
import com.aetherworks.archive.menu.OpenPocketPayload;
import com.aetherworks.archive.menu.TerminalMenu;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Screens and keys of both desks and the Pocket Archive. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class DeskClient {
    /** Has no key until the player chooses one. */
    private static final KeyMapping OPEN_POCKET = new KeyMapping("key.aetherworks.pocket_archive", KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, "itemGroup.aetherworks");

    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.<TerminalMenu, TerminalScreen<TerminalMenu>>register(DeskContent.DESK_MENU.get(), TerminalScreen::new);
        event.<TerminalMenu, TerminalScreen<TerminalMenu>>register(DeskContent.POCKET_MENU.get(), TerminalScreen::new);
        event.register(DeskContent.CRAFTING_DESK_MENU.get(), CraftingDeskScreen::new);
    }

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_POCKET);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        while (OPEN_POCKET.consumeClick()) if (Minecraft.getInstance().screen == null) PacketDistributor.sendToServer(new OpenPocketPayload());
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        String key = stack.is(DeskContent.BROADCAST_UPGRADE.get()) ? "broadcast_upgrade"
                : stack.getItem() instanceof BlockItem item && item.getBlock() instanceof DeskBlock block ? block == DeskContent.DESK.get() ? "desk" : "crafting_desk" : null;
        if (key != null) event.getToolTip().add(Component.translatable("tooltip.aetherworks.desk." + key).withStyle(ChatFormatting.GRAY));
    }

    private DeskClient() {}
}
