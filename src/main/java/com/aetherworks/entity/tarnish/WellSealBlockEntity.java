package com.aetherworks.entity.tarnish;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.aetherworks.ritual.RitualEffects.message;

/**
 * Knows whether its boss is awake, when it can be called again, and what still belongs to somebody: an offering that was
 * given for nothing, and shares of players who were not there when the boss fell.
 */
public class WellSealBlockEntity extends BlockEntity implements Clearable {
    /** Ticks after a victory until the next fight. */
    public static final int REST = 24_000;
    private static final int CHECK = 20;
    /** Checks without the boss, while it should be loaded, until the seal gives up on it. */
    private static final int LOST = 10;

    @Nullable private UUID boss;
    /** Game time from which it can be used again. */
    private long readyAt;
    private ItemStack offering = ItemStack.EMPTY;
    private final Map<UUID, NonNullList<ItemStack>> shares = new HashMap<>();
    private int missing;

    public WellSealBlockEntity(BlockPos pos, BlockState state) {
        super(TarnishMobContent.WELL_SEAL_BE.get(), pos, state);
    }

    // ---- Use ----

    /** Gives a share first, then deals with offerings. The hand holds an offering or counts as empty. */
    void use(Player player, ItemStack hand) {
        if (!(level instanceof ServerLevel server)) return;
        if (claim(player)) return;
        if (boss != null) {
            player.displayClientMessage(message("well_awake"), true);
            return;
        }
        if (!offering.isEmpty() && player.isSecondaryUseActive()) {
            give(player, offering);
            offering = ItemStack.EMPTY;
            changed();
            return;
        }
        long left = readyAt - level.getGameTime();
        if (left > 0) {
            player.displayClientMessage(message("well_spent", (left + 1199) / 1200), true);
            return;
        }
        if (offering.isEmpty() && hand.isEmpty()) {
            player.displayClientMessage(message("well_asleep"), true);
            return;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            player.displayClientMessage(message("well_peaceful"), true);
            return;
        }
        if (!hasRoom(server)) {
            player.displayClientMessage(message("well_no_room"), true);
            return;
        }
        if (!offering.isEmpty()) offering = ItemStack.EMPTY;
        else hand.consume(1, player);
        boss = Wellmaw.rise(server, worldPosition).getUUID();
        missing = 0;
        changed();
    }

    /** Everything around the seal that the boss would stand in must be free, and no other one may be there. */
    private boolean hasRoom(ServerLevel level) {
        AABB body = TarnishMobContent.WELLMAW.get().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(worldPosition)).deflate(0.01);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            if (pos.equals(worldPosition)) continue;
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return false;
        }
        return level.getEntitiesOfClass(Wellmaw.class, body.inflate(8)).isEmpty();
    }

    private boolean claim(Player player) {
        NonNullList<ItemStack> share = shares.remove(player.getUUID());
        if (share == null) return false;
        share.forEach(stack -> give(player, stack));
        level.playSound(null, worldPosition, TarnishSounds.SEAL_CLAIM.get(), SoundSource.BLOCKS, 1f, 1f);
        player.displayClientMessage(message("well_share"), true);
        changed();
        return true;
    }

    private static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    // ---- What the boss reports ----

    /** Joins a boss that it does not know, such as one that was saved when the seal was not. */
    void adopt(Wellmaw boss) {
        if (this.boss != null) return;
        this.boss = boss.getUUID();
        changed();
    }

    /** Everyone left, so nothing is lost: the offering lies here again. */
    void returned(Wellmaw boss) {
        if (!boss.getUUID().equals(this.boss)) return;
        this.boss = null;
        offering = TarnishMobContent.WELL_OFFERING.toStack();
        changed();
    }

    void defeated(Wellmaw boss) {
        this.boss = null;
        readyAt = level.getGameTime() + REST;
        changed();
    }

    /** Keeps a share until its owner comes for it. */
    void keep(UUID owner, List<ItemStack> share) {
        shares.computeIfAbsent(owner, id -> NonNullList.create()).addAll(share);
        changed();
    }

    // ---- Running ----

    static void serverTick(Level level, BlockPos pos, BlockState state, WellSealBlockEntity seal) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), CHECK) != 0) return;
        ServerLevel server = (ServerLevel) level;
        if (seal.boss != null) {
            if (server.getEntity(seal.boss) instanceof Wellmaw || !server.isPositionEntityTicking(pos)) seal.missing = 0;
            else if (++seal.missing >= LOST) {
                // Something took it away without a fight. The well must not stay locked.
                seal.boss = null;
                seal.offering = TarnishMobContent.WELL_OFFERING.toStack();
                seal.setChanged();
            }
        }
        seal.show();
    }

    private void changed() {
        setChanged();
        show();
    }

    private void show() {
        if (level == null || !(getBlockState().getBlock() instanceof WellSealBlock)) return;
        WellSealBlock.State now = boss != null ? WellSealBlock.State.AWAKE : !offering.isEmpty() ? WellSealBlock.State.OFFERED
                : level.getGameTime() < readyAt ? WellSealBlock.State.SPENT : WellSealBlock.State.READY;
        if (getBlockState().getValue(WellSealBlock.STATE) != now) level.setBlock(worldPosition, getBlockState().setValue(WellSealBlock.STATE, now), Block.UPDATE_ALL);
    }

    void dropAll() {
        if (!offering.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), offering);
        shares.values().forEach(share -> Containers.dropContents(level, worldPosition, share));
        clearContent();
    }

    @Override
    public void clearContent() {
        offering = ItemStack.EMPTY;
        shares.clear();
    }

    // ---- Saving ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (boss != null) tag.putUUID("Boss", boss);
        tag.putLong("ReadyAt", readyAt);
        if (!offering.isEmpty()) tag.put("Offering", offering.save(registries));
        ListTag list = new ListTag();
        shares.forEach((owner, share) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Owner", owner);
            ListTag stacks = new ListTag();
            for (ItemStack stack : share) if (!stack.isEmpty()) stacks.add(stack.save(registries));
            entry.put("Items", stacks);
            list.add(entry);
        });
        tag.put("Shares", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        boss = tag.hasUUID("Boss") ? tag.getUUID("Boss") : null;
        readyAt = tag.getLong("ReadyAt");
        offering = ItemStack.parseOptional(registries, tag.getCompound("Offering"));
        shares.clear();
        for (Tag t : tag.getList("Shares", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            NonNullList<ItemStack> share = NonNullList.create();
            for (Tag stack : entry.getList("Items", Tag.TAG_COMPOUND)) ItemStack.parse(registries, stack).ifPresent(share::add);
            if (entry.hasUUID("Owner") && !share.isEmpty()) shares.put(entry.getUUID("Owner"), share);
        }
    }
}
