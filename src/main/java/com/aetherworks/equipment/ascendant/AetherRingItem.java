package com.aetherworks.equipment.ascendant;

import com.aetherworks.Aetherworks;
import com.aetherworks.compat.curios.CuriosHooks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/** Pulls items on the ground towards its bearer. Works in the hotbar, in the off hand or, with Curios, on a finger. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class AetherRingItem extends Item {
    public static final double RANGE = 8;
    private static final double SPEED = 0.45, CLOSE = 0.8;
    /** Other mods set this on items that must stay where they are. */
    private static final String STAY = "PreventRemoteMovement";

    public AetherRingItem(Properties properties) {
        super(properties);
    }

    public static boolean isWorking(ItemStack stack) {
        return stack.getItem() instanceof AetherRingItem && !AscendantContent.isAlternate(stack);
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide && player.isAlive() && !player.isSpectator() && !player.isShiftKeyDown() && isWorn(player)) pull(player);
    }

    static boolean isWorn(Player player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) if (isWorking(inventory.getItem(slot))) return true;
        return isWorking(player.getOffhandItem()) || CuriosHooks.wears(player, AetherRingItem::isWorking);
    }

    static void pull(Player player) {
        Vec3 to = player.position().add(0, player.getBbHeight() / 2, 0);
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(RANGE), i -> mayPull(player, i))) {
            Vec3 way = to.subtract(item.position());
            double distance = way.length();
            if (distance > RANGE || distance < CLOSE) continue;
            item.setDeltaMovement(way.scale(Math.min(SPEED, distance) / distance));
            // Tells the clients at once.
            item.hasImpulse = true;
        }
    }

    /** Not what was just thrown away, belongs to somebody else or finds no room. */
    private static boolean mayPull(Player player, ItemEntity item) {
        if (!item.isAlive() || item.hasPickUpDelay() || item.getPersistentData().getBoolean(STAY) || item.getTarget() != null && !item.getTarget().equals(player.getUUID())) return false;
        Inventory inventory = player.getInventory();
        return inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(item.getItem()) >= 0;
    }

    /** Switches it on or off. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack ring = player.getItemInHand(hand);
        if (!level.isClientSide) {
            AscendantContent.alternate(ring);
            player.displayClientMessage(AscendantContent.message(isWorking(ring) ? "ring.on" : "ring.off"), true);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, isWorking(ring) ? 1.4f : 0.8f);
        }
        return InteractionResultHolder.sidedSuccess(ring, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(AscendantContent.tooltip("ring", (int) RANGE).withStyle(ChatFormatting.GRAY));
        lines.add(AscendantContent.tooltip(isWorking(stack) ? "ring.on" : "ring.off").withStyle(ChatFormatting.GRAY));
    }
}
