package com.aetherworks.finale;

import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.border.WorldBorder;

/**
 * The game gives the world border of the overworld to every dimension, and to every player wherever they are. The arenas
 * stand where they stand, so the Crucible keeps the widest border there is. This sets it back after each change.
 */
public record CrucibleBorder(ServerLevel level) implements BorderChangeListener {
    /** Call this when the game has linked the borders, so that this listener is asked last. */
    public static void keep(ServerLevel level) {
        CrucibleBorder border = new CrucibleBorder(level);
        level.getServer().overworld().getWorldBorder().addListener(border);
        border.reset();
    }

    /** The game has just told this player about the border of the overworld. */
    static void send(ServerPlayer player) {
        if (CrucibleArena.isHere(player.level())) player.connection.send(new ClientboundInitializeBorderPacket(player.level().getWorldBorder()));
    }

    private void reset() {
        level.getWorldBorder().setAbsoluteMaxSize((int) WorldBorder.MAX_CENTER_COORDINATE);
        level.getWorldBorder().applySettings(WorldBorder.DEFAULT_SETTINGS);
        level.players().forEach(CrucibleBorder::send);
    }

    @Override public void onBorderSizeSet(WorldBorder border, double size) { reset(); }
    @Override public void onBorderSizeLerping(WorldBorder border, double from, double to, long time) { reset(); }
    @Override public void onBorderCenterSet(WorldBorder border, double x, double z) { reset(); }
    @Override public void onBorderSetWarningTime(WorldBorder border, int time) { reset(); }
    @Override public void onBorderSetWarningBlocks(WorldBorder border, int blocks) { reset(); }
    @Override public void onBorderSetDamagePerBlock(WorldBorder border, double damage) { reset(); }
    @Override public void onBorderSetDamageSafeZOne(WorldBorder border, double blocks) { reset(); }
}
