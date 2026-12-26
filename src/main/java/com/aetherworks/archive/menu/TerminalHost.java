package com.aetherworks.archive.menu;

import com.aetherworks.archive.Archive;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** What a terminal window belongs to: a desk or a Pocket Archive. Server only. */
public interface TerminalHost {
    /** Null while it has no archive that runs. */
    @Nullable
    Archive archive();

    /** Whether the player may go on using it. If not, the window closes. */
    boolean stillValid(Player player);

    /** Called once a tick while the window is open. */
    default void tick() {}
}
