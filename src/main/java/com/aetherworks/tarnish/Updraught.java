package com.aetherworks.tarnish;

import com.aetherworks.Aetherworks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Columns of rising air in the Weeping Spires. Where they are follows from the place alone, so client and server agree
 * without a word. Whoever sneaks is not lifted.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class Updraught {
    /** There is one column in each square of this many blocks. */
    public static final int CELL = 32;
    public static final int RADIUS = 2, HEIGHT = 48;
    private static final double PUSH = 0.09, FASTEST = 0.55;

    /** The middle of the column that belongs to the square around x and z. */
    public static BlockPos column(int x, int z) {
        int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
        long mix = Mth.getSeed(cx, 71, cz);
        int room = CELL - 2 * RADIUS;
        return new BlockPos(cx * CELL + RADIUS + (int) Math.floorMod(mix, room), 0, cz * CELL + RADIUS + (int) Math.floorMod(mix >> 24, room));
    }

    /** Whether a place is inside a column, which begins at the ground in its middle. Only for loaded places. */
    public static boolean isIn(Level level, Vec3 at) {
        BlockPos column = column(Mth.floor(at.x), Mth.floor(at.z));
        double dx = at.x - column.getX() - 0.5, dz = at.z - column.getZ() - 0.5;
        if (dx * dx + dz * dz > (RADIUS + 0.5) * (RADIUS + 0.5)) return false;
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
        return at.y >= ground - 1 && at.y < ground + HEIGHT && level.getBiome(BlockPos.containing(at)).is(TarnishKeys.WEEPING_SPIRES);
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Level level = player.level();
        if (level.dimension() != TarnishKeys.LEVEL || player.isSpectator() || player.isShiftKeyDown() || player.isPassenger() || player.getAbilities().flying) return;
        if (!level.isLoaded(player.blockPosition()) || !isIn(level, player.position())) return;
        Vec3 speed = player.getDeltaMovement();
        if (speed.y < FASTEST) player.setDeltaMovement(speed.x, Math.min(FASTEST, speed.y + PUSH + 0.08), speed.z);
        player.resetFallDistance();
        // A server that forbids flying would take this for it and throw the player out before the top.
        if (player instanceof ServerPlayer lifted) lifted.connection.aboveGroundTickCount = 0;
    }

    private Updraught() {}
}
