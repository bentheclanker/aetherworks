package com.aetherworks.tarnish;

import com.aetherworks.compat.farwritten.RiftBook;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.node.NodeType;
import com.aetherworks.structure.StructureIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import static com.aetherworks.ritual.RitualEffects.message;

/**
 * The lower half of a rift. An entrance makes the far end, and sleeps while its Tainted node is missing. The way back
 * always works. The pair itself is in {@link RiftData}; a rift that is in no pair vanishes.
 */
public class RiftBlockEntity extends BlockEntity {
    /** Blocks between an entrance and the Tainted node that keeps it open. */
    public static final int NODE_RANGE = 24;
    private static final int CHECK = 20, NODE_CHECK = 100;
    /** How long the way back lasts after the entrance was closed, counted only while the land around it is loaded. */
    public static final int FADING = 12_000;
    private static final int CONFIRM = 100;

    private int pair = -1;
    private int faded;
    @Nullable private RiftSearch search;
    /** Who used a wrench last, and when. Not saved: after loading one simply starts again. */
    @Nullable private UUID closer;
    private long closing;

    public RiftBlockEntity(BlockPos pos, BlockState state) {
        super(TarnishContent.RIFT_BE.get(), pos, state);
    }

    /** Opens a new rift here. The far end is found over the next ticks. */
    public static RiftData.Pair open(ServerLevel level, BlockPos pos) {
        RiftData.Pair pair = RiftData.of(level.getServer()).create(GlobalPos.of(level.dimension(), pos.immutable()));
        RiftBlock.place(level, pos, false).join(pair);
        return pair;
    }

    private void join(RiftData.Pair pair) {
        this.pair = pair.id;
        setChanged();
    }

    // ---- Which end this is ----

    @Nullable
    private RiftData.Pair pair() {
        return level instanceof ServerLevel server ? RiftData.of(server.getServer()).get(pair) : null;
    }

    private boolean isEntrance(RiftData.Pair pair) {
        return pair.entrance.dimension() == level.dimension() && pair.entrance.pos().equals(worldPosition);
    }

    private boolean isExit(RiftData.Pair pair) {
        return level.dimension() == TarnishKeys.LEVEL && worldPosition.equals(pair.exit());
    }

    // ---- Running ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, RiftBlockEntity rift) {
        ServerLevel server = (ServerLevel) level;
        RiftData.Pair pair = rift.pair();
        long time = level.getGameTime() + pos.asLong();
        if (pair != null && !pair.closed() && rift.isEntrance(pair)) {
            if (pair.exit() == null) rift.search(server, pair);
            else if (Math.floorMod(time, NODE_CHECK) == 0) rift.checkNode(server);
        } else if (Math.floorMod(time, CHECK) == 0) {
            if (pair == null || !rift.isExit(pair)) RiftBlock.remove(server, pos);
            else if (pair.closed()) rift.fade(server, pair);
        }
    }

    private void fade(ServerLevel server, RiftData.Pair pair) {
        faded += CHECK;
        setChanged();
        if (faded < FADING) return;
        RiftData.of(server.getServer()).remove(pair);
        RiftBlock.remove(server, worldPosition);
    }

    private void search(ServerLevel server, RiftData.Pair pair) {
        ServerLevel tarnish = server.getServer().getLevel(TarnishKeys.LEVEL);
        if (tarnish == null) return;
        if (search == null) search = new RiftSearch(tarnish, worldPosition, RiftSearch.RADIUS);
        BlockPos exit = search.step();
        if (exit == null) return;
        search = null;
        RiftData.of(server.getServer()).setExit(pair, exit);
        RiftBlock.place(tarnish, exit, true).join(pair);
        checkNode(server);
        server.playSound(null, worldPosition, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.7f, 0.7f);
        BlockPos arrival = RiftGround.beside(tarnish, exit, 1);
        RiftBook.give(server, worldPosition, GlobalPos.of(TarnishKeys.LEVEL, arrival == null ? exit : arrival));
    }

    /** Without a Tainted node the entrance sleeps. Nothing changes while part of the land around it is not loaded. */
    public void checkNode(ServerLevel server) {
        if (!StructureIndex.isReady(server, new BoundingBox(worldPosition).inflatedBy(NODE_RANGE))) return;
        boolean open = NodeIndex.nearest(server, worldPosition, NODE_RANGE, node -> node.type() == NodeType.TAINTED) != null;
        if (open != getBlockState().getValue(RiftBlock.OPEN)) RiftBlock.setOpen(server, worldPosition, open);
    }

    // ---- Travel ----

    /** Null refuses the journey. */
    @Nullable
    public DimensionTransition destination(Entity entity) {
        RiftData.Pair pair = pair();
        if (pair == null || entity.isVehicle() || entity.isPassenger() || entity.getType().is(Tags.EntityTypes.BOSSES)
                || entity.getType().is(Tags.EntityTypes.TELEPORTING_NOT_SUPPORTED)) return null;
        if (isExit(pair)) return home(entity, pair.entrance);
        ServerLevel tarnish = level.getServer().getLevel(TarnishKeys.LEVEL);
        if (!isEntrance(pair) || pair.closed() || pair.exit() == null || tarnish == null || !getBlockState().getValue(RiftBlock.OPEN)) return null;
        if (!restore(tarnish, pair)) return null;
        DimensionTransition way = to(tarnish, pair.exit(), entity);
        if (way != null && entity instanceof Player) RiftData.of(level.getServer()).setHome(entity.getUUID(), pair.entrance);
        return way;
    }

    /** Puts the far end back if something took it away. If it is built over, a new place is looked for. */
    private boolean restore(ServerLevel tarnish, RiftData.Pair pair) {
        BlockPos exit = pair.exit();
        if (tarnish.getBlockState(exit).getBlock() instanceof RiftBlock) return true;
        if (RiftGround.gives(tarnish.getBlockState(exit)) && RiftGround.gives(tarnish.getBlockState(exit.above()))) {
            RiftBlock.place(tarnish, exit, true).join(pair);
            return true;
        }
        RiftData.of(tarnish.getServer()).setExit(pair, null);
        RiftBlock.setOpen((ServerLevel) level, worldPosition, false);
        return false;
    }

    /** Back to an entrance, or beside where it was, or to where the traveller would wake up. Only players have such a place. */
    @Nullable
    public static DimensionTransition home(Entity entity, @Nullable GlobalPos entrance) {
        ServerLevel level = entrance == null ? null : entity.getServer().getLevel(entrance.dimension());
        if (level != null) {
            boolean there = level.getBlockState(entrance.pos()).getBlock() instanceof RiftBlock;
            BlockPos at = there || RiftGround.canStand(level, entrance.pos()) ? entrance.pos() : RiftGround.beside(level, entrance.pos(), 8);
            DimensionTransition way = at == null ? null : to(level, at, entity);
            if (way != null) return way;
        }
        return entity instanceof ServerPlayer player ? player.findRespawnPositionAndUseSpawnBlock(true, arrive()) : null;
    }

    /** Arrives inside the rift, which holds nobody up. Creatures that are too large for the place are refused. */
    @Nullable
    private static DimensionTransition to(ServerLevel level, BlockPos pos, Entity entity) {
        Vec3 at = Vec3.atBottomCenterOf(pos);
        if (!(entity instanceof Player) && !level.noCollision(entity.getType().getDimensions().makeBoundingBox(at).deflate(1e-3))) return null;
        return new DimensionTransition(level, at, Vec3.ZERO, entity.getYRot(), entity.getXRot(), arrive());
    }

    private static DimensionTransition.PostDimensionTransition arrive() {
        return DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET).then(e -> {
            e.setPortalCooldown(RiftBlock.COOLDOWN);
            e.resetFallDistance();
        });
    }

    // ---- Handling ----

    Component status() {
        RiftData.Pair pair = pair();
        if (pair == null) return message("rift_fading");
        if (isExit(pair)) return message(pair.closed() ? "rift_fading" : "rift_back");
        return message(pair.exit() == null ? "rift_opening" : getBlockState().getValue(RiftBlock.OPEN) ? "rift_open" : "rift_dormant", NODE_RANGE);
    }

    /** Closes the rift the second time. Only the entrance can be closed, or people would lock themselves in. */
    public Component wrench(Player player) {
        RiftData.Pair pair = pair();
        if (pair == null || !isEntrance(pair)) return message("rift_other_side");
        if (!player.getUUID().equals(closer) || level.getGameTime() > closing) {
            closer = player.getUUID();
            closing = level.getGameTime() + CONFIRM;
            return message("rift_close");
        }
        RiftData.of(level.getServer()).close(pair);
        RiftBlock.remove((ServerLevel) level, worldPosition);
        return message("rift_closed");
    }

    // ---- Saving ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Pair", pair);
        tag.putInt("Faded", faded);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pair = tag.contains("Pair") ? tag.getInt("Pair") : -1;
        faded = tag.getInt("Faded");
    }
}
