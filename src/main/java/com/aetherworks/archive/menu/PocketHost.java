package com.aetherworks.archive.menu;

import com.aetherworks.archive.Archive;
import com.aetherworks.archive.HeartData;
import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.network.PipeNetworks;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A Pocket Archive in one slot of a player's inventory. It finds the Heart, and pays for the time that its window is open. */
final class PocketHost implements TerminalHost {
    private final ServerPlayer player;
    private final int slot;
    private final ArchiveLink link;
    /** Already told why it closes. */
    private boolean closed;

    PocketHost(ServerPlayer player, int slot, ArchiveLink link) {
        this.player = player;
        this.slot = slot;
        this.link = link;
    }

    int slot() {
        return slot;
    }

    private ItemStack stack() {
        return player.getInventory().getItem(slot);
    }

    private boolean isHeld() {
        return stack().getItem() instanceof PocketArchiveItem && link.equals(stack().get(DeskContent.LINK.get()));
    }

    /** The Heart if it is loaded, wherever it is. Loads nothing. */
    @Nullable
    private HeartBlockEntity heart() {
        GlobalPos pos = HeartData.of(player.server).place(link.archive());
        ServerLevel level = pos == null ? null : player.server.getLevel(pos.dimension());
        return level != null && PipeNetworks.isReady(level, pos.pos()) && level.getBlockEntity(pos.pos()) instanceof HeartBlockEntity heart && link.archive().equals(heart.id()) ? heart : null;
    }

    private boolean isNear(HeartBlockEntity heart) {
        return PocketArchiveItem.isBroadcasting(stack())
                || heart.getLevel() == player.level() && player.position().closerThan(heart.getBlockPos().getCenter(), PocketArchiveItem.RANGE);
    }

    private boolean hasPower() {
        return player.hasInfiniteMaterials() || PocketArchiveItem.stored(stack()) >= PocketArchiveItem.cost();
    }

    /** Why it does not work, or null. */
    @Nullable
    String problem() {
        if (!isHeld()) return "not_held";
        HeartBlockEntity heart = heart();
        if (heart == null) return "not_loaded";
        if (!isNear(heart)) return "too_far";
        if (!heart.online()) return "not_running";
        return hasPower() ? null : "empty";
    }

    @Nullable
    @Override
    public Archive archive() {
        return problem() == null ? heart() : null;
    }

    @Override
    public boolean stillValid(Player player) {
        String problem = problem();
        if (problem == null) return true;
        if (!closed && !problem.equals("not_held")) player.displayClientMessage(Component.translatable("message.aetherworks.pocket." + problem), true);
        closed = true;
        return false;
    }

    @Override
    public void tick() {
        if (problem() == null && !player.hasInfiniteMaterials()) PocketArchiveItem.use(stack());
    }
}
