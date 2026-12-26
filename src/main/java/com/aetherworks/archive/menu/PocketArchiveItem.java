package com.aetherworks.archive.menu;

import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.config.Knob;
import com.aetherworks.equipment.AetherStaffItem;
import com.aetherworks.equipment.EquipmentContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** A desk to carry around. Used on a Heart it remembers that archive. Charged in an Aether Battery like the staff. */
public class PocketArchiveItem extends Item {
    public static final int CAPACITY = 200_000, CHARGE_RATE = 2000, UPKEEP = 10;
    /** Blocks from the Heart, without a Broadcast Upgrade. */
    public static final int RANGE = 128;

    public PocketArchiveItem(Properties properties) {
        super(properties);
    }

    public static int stored(ItemStack stack) {
        return AetherStaffItem.stored(stack);
    }

    /** For each tick that the window is open. */
    public static int cost() {
        return Knob.ARCHIVE_POWER.scale(UPKEEP);
    }

    static void use(ItemStack stack) {
        stack.set(EquipmentContent.STORED_AETHER.get(), Math.max(0, stored(stack) - cost()));
    }

    public static boolean isBroadcasting(ItemStack stack) {
        return stack.getOrDefault(DeskContent.BROADCAST.get(), false);
    }

    // ---- Using it ----

    /** Before the Heart opens its own window. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HeartBlockEntity heart) || context.getPlayer() == null) return InteractionResult.PASS;
        if (!context.getLevel().isClientSide) {
            boolean known = heart.id() != null;
            if (known) stack.set(DeskContent.LINK.get(), new ArchiveLink(heart.id(), GlobalPos.of(context.getLevel().dimension(), context.getClickedPos())));
            tell(context.getPlayer(), known ? "linked" : "not_running");
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) open(server, hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Opens the Pocket Archive in a slot of the inventory, or tells why it cannot. */
    static void open(ServerPlayer player, int slot) {
        if (player.isSpectator()) return;
        ItemStack stack = player.getInventory().getItem(slot);
        ArchiveLink link = stack.get(DeskContent.LINK.get());
        if (link == null) {
            tell(player, "not_linked");
            return;
        }
        PocketHost host = new PocketHost(player, slot, link);
        if (host.stillValid(player)) TerminalMenu.open(player, stack.getHoverName(), (id, inventory) -> new TerminalMenu(DeskContent.POCKET_MENU.get(), id, inventory, host));
    }

    /** The first one in the inventory, for the key. */
    static void openAny(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) if (inventory.getItem(slot).getItem() instanceof PocketArchiveItem) {
            open(player, slot);
            return;
        }
    }

    private static void tell(Player player, String key) {
        player.displayClientMessage(Component.translatable("message.aetherworks.pocket." + key), true);
    }

    /** A right click with a Broadcast Upgrade puts it in. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (action != ClickAction.SECONDARY || !other.is(DeskContent.BROADCAST_UPGRADE.get()) || isBroadcasting(stack) || !slot.allowModification(player)) return false;
        other.shrink(1);
        stack.set(DeskContent.BROADCAST.get(), true);
        return true;
    }

    // ---- Looks ----

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * Math.min(stored(stack), CAPACITY) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x4FE3D0;
    }

    /** It loses aether all the time while its window is open. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ArchiveLink link = stack.get(DeskContent.LINK.get());
        tooltip.add(Component.translatable("tooltip.aetherworks.desk.aether", stored(stack), CAPACITY));
        if (link == null) tooltip.add(grey("pocket.unlinked"));
        else tooltip.add(grey("pocket.linked", link.pos().pos().toShortString()));
        tooltip.add(isBroadcasting(stack) ? grey("pocket.anywhere") : grey("pocket.range", RANGE));
    }

    private static Component grey(String key, Object... args) {
        return Component.translatable("tooltip.aetherworks.desk." + key, args).withStyle(ChatFormatting.GRAY);
    }
}
