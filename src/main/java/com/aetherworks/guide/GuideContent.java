package com.aetherworks.guide;

import com.aetherworks.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.registries.DeferredItem;

/** The guide book, and the free copy each new player gets. */
public final class GuideContent {
    public static final DeferredItem<GuideItem> GUIDE = ModItems.ITEMS.registerItem("aether_guide", GuideItem::new, new Item.Properties().stacksTo(1));
    private static final String GIVEN = "aetherworks:guide_given";

    /** Called from the mod constructor, before the shared registers are attached. */
    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(GuideContent::onJoin);
    }

    private static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        giveOnce(event.getEntity());
    }

    /** Gives the player a guide unless they have had one before. The note of it is kept after death. */
    public static boolean giveOnce(Player player) {
        CompoundTag data = player.getPersistentData();
        CompoundTag kept = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (kept.getBoolean(GIVEN)) return false;
        kept.putBoolean(GIVEN, true);
        data.put(Player.PERSISTED_NBT_TAG, kept);
        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(GUIDE.get()));
        return true;
    }

    private GuideContent() {}
}
