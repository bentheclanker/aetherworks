package com.aetherworks.node;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.node.aura.NodeAuras;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.common.Tags;

import java.util.Arrays;
import java.util.List;

/**
 * A node's aether, regeneration and behaviour.
 *
 * <p>Balance: a node regains {@code capacity / 800} aether a second, so natural nodes (400-1600) regain 0.5-2 before
 * their type is counted, about 1 for a typical stable one. Each of up to three ley links adds half as much again. A node
 * tap draws 2 aether every 5 ticks, 8 a second. A stable 800 node therefore feeds a tap flat out for about 100 seconds
 * (720 aether above the safe level, falling by 7 a second), and after that sustains 1/8 of its full output alone or
 * 2.5/8 with three links. Three linked nodes are worth far more than one, but no stable node keeps a tap running
 * non-stop; only a large, fully linked bright node (2 x 2 x 2.5 = 10 a second) can. A degraded one regains a quarter less.
 */
public class NodeBlockEntity extends BlockEntity {
    /** Capacity that regains one aether a second. */
    private static final float CAPACITY_PER_REGENERATION = 800f;
    private static final float LINK_BONUS = 0.5f;
    /** Chance of lasting harm for each aether taken from below the safe level: about 1 in 3 for emptying an 800 node. */
    private static final double RISK_PER_AETHER = 0.005;
    private static final float CORRUPTION_PER_OVERDRAWN = 0.1f;
    private static final float TAINT_PER_TEN_SECONDS = 1.5f;
    private static final int DISCHARGE_SECONDS = 60;
    private static final double DISCHARGE_RANGE = 5, PULL_RANGE = 8, BITE_RANGE = 2;
    private static final float DISCHARGE_DAMAGE = 5f, BITE_DAMAGE = 3f;

    private NodeContents contents = NodeContents.DEFAULT;
    private List<BlockPos> links = List.of();
    private float carry;
    private boolean unsynced;
    /** Set when a player put this node here, so that the lens can tell it from a natural one. */
    private boolean placed;

    public NodeBlockEntity(BlockPos pos, BlockState state) {
        super(NodeFeatureContent.NODE_BE.get(), pos, state);
    }

    // ---- State ----

    /** Aether held right now. */
    public int aether() {
        return contents.aether();
    }

    public int capacity() {
        return contents.capacity();
    }

    public NodeType type() {
        return contents.type();
    }

    public NodeContents contents() {
        return contents;
    }

    public void setContents(NodeContents next) {
        if (next.equals(contents)) return;
        contents = next;
        unsynced = true;
        setChanged();
    }

    public boolean isPlaced() {
        return placed;
    }

    public void markPlaced() {
        placed = true;
        setChanged();
    }

    /** Nodes joined to this one by ley lines. All of them are loaded on the server. */
    public List<BlockPos> links() {
        return links;
    }

    void setLinks(List<BlockPos> next) {
        if (next.equals(links)) return;
        links = List.copyOf(next);
        unsynced = true;
    }

    /** Aether at 10% of capacity. Drawing below it puts the node at risk. */
    public int safeLevel() {
        return Math.round(capacity() * MachineBlockEntity.SAFE_LEVEL);
    }

    /** Aether regained each second at the current settings. */
    public float regeneration() {
        return capacity() / CAPACITY_PER_REGENERATION * type().regeneration * (contents.degraded() ? NodeContents.DEGRADED_REGENERATION : 1) * (1 + LINK_BONUS * links.size()) * (float) Knob.NODE_REGEN.get();
    }

    // ---- Use by other features ----

    /** Removes up to amount and returns what was removed. Taking a node below 10% may permanently weaken it. */
    public int drain(int amount) {
        return drain(amount, level == null ? RandomSource.create() : level.random);
    }

    /** As {@link #drain(int)}, but the node is never weakened. Overdrawing still causes corruption. */
    public int drainGently(int amount) {
        return drain(amount, null);
    }

    /** As {@link #drain(int)}, with a chosen source of luck. Without one, nothing can go wrong. */
    public int drain(int amount, @Nullable RandomSource random) {
        int taken = Math.min(Math.max(0, amount), aether());
        if (taken == 0) return 0;
        int left = aether() - taken;
        int overdrawn = Mth.clamp(safeLevel() - left, 0, taken);
        setContents(contents.withAether(left));
        if (overdrawn > 0) {
            if (level instanceof ServerLevel server) Corruption.add(server, worldPosition, overdrawn * CORRUPTION_PER_OVERDRAWN);
            if (random != null && AetherConfig.NODE_DEGRADES.get() && random.nextDouble() < degradationChance(overdrawn)) degrade(random);
        }
        return taken;
    }

    /** Chance that taking this much aether from below the safe level does lasting harm. */
    public static double degradationChance(int overdrawn) {
        return 1 - Math.pow(1 - Math.min(1, RISK_PER_AETHER * Knob.NODE_DEGRADATION.get()), overdrawn);
    }

    /** Usually costs a tenth of the capacity; sometimes, or when there is none left to lose, the type gets worse. */
    private void degrade(RandomSource random) {
        NodeContents next = contents.asDegraded();
        if (capacity() <= NodeContents.MIN_CAPACITY || random.nextInt(4) == 0) next = next.withType(type().worse(random));
        if (next.type() == type()) next = next.withLessCapacity(Math.max(1, capacity() / 10));
        setContents(next);
        if (level instanceof ServerLevel server) {
            Vec3 c = centre();
            server.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 30, 0.4, 0.4, 0.4, 0.02);
            server.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1f, 0.7f);
        }
    }

    /** Random essence, weighted by this node's mix. */
    public Essence strongestEssence() {
        return contents.strongestEssence();
    }

    /** Turns a troubled node into a stable one. Returns false if it already is. Lost capacity does not come back. */
    public boolean stabilise() {
        if (!type().troubled) return false;
        setContents(contents.withType(NodeType.STABLE));
        return true;
    }

    // ---- Ticking ----

    static void serverTick(Level level, BlockPos pos, BlockState state, NodeBlockEntity node) {
        ServerLevel server = (ServerLevel) level;
        // Offset by position so that nodes do not all work on the same tick.
        long time = level.getGameTime() + Math.floorMod(pos.hashCode(), 200);
        if (time % 4 == 0 && node.type() == NodeType.RAVENOUS) node.pullEntities(server);
        if (time % 20 == 0) node.tickSecond(server, time / 20);
    }

    private void tickSecond(ServerLevel level, long second) {
        if (aether() < capacity()) {
            carry += regeneration();
            int whole = (int) carry;
            carry -= whole;
            if (whole > 0) setContents(contents.withAether(aether() + whole));
        }
        switch (type()) {
            case VOLATILE -> {
                if (level.random.nextInt(DISCHARGE_SECONDS) == 0) discharge(level);
            }
            case TAINTED -> {
                if (second % 10 == 0) Corruption.add(level, worldPosition, TAINT_PER_TEN_SECONDS);
            }
            case RAVENOUS -> biteEntities(level);
            default -> {}
        }
        NodeAuras.tend(level, this);
        // Clients only draw the level and mix, so once a second is often enough.
        if (unsynced) {
            unsynced = false;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** A volatile node throws off a twentieth of its capacity, striking everything it can see nearby. */
    public void discharge(ServerLevel level) {
        int cost = Math.max(1, capacity() / 20);
        if (aether() - cost < safeLevel()) return;
        setContents(contents.withAether(aether() - cost));
        Vec3 c = centre();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 60, 0.5, 0.5, 0.5, 0.6);
        level.playSound(null, worldPosition, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.8f, 1.4f);
        for (LivingEntity target : visibleEntities(level, DISCHARGE_RANGE)) {
            Vec3 to = target.getBoundingBox().getCenter().subtract(c);
            for (int i = 1; i <= 10; i++)
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x + to.x * i / 10, c.y + to.y * i / 10, c.z + to.z * i / 10, 2, 0.05, 0.05, 0.05, 0);
            hurt(level, target, DISCHARGE_DAMAGE);
        }
        if (AetherConfig.DISCHARGE_BLOCK_DAMAGE.get()) breakNearbyBlock(level);
    }

    /** Breaks one soft block at most, and never anything that holds data. */
    private void breakNearbyBlock(ServerLevel level) {
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos pos = worldPosition.offset(level.random.nextInt(7) - 3, level.random.nextInt(7) - 3, level.random.nextInt(7) - 3);
            BlockState state = level.getBlockState(pos);
            float hardness = state.getDestroySpeed(level, pos);
            if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity() || hardness < 0 || hardness > 2) continue;
            level.destroyBlock(pos, true);
            return;
        }
    }

    /** Drags visible creatures towards a ravenous node. Weak enough at the edge to walk away from. */
    public void pullEntities(ServerLevel level) {
        if (!AetherConfig.RAVENOUS_NODES.get()) return;
        for (LivingEntity target : visibleEntities(level, PULL_RANGE)) {
            Vec3 to = centre().subtract(target.getBoundingBox().getCenter());
            double strength = 0.1 + 0.25 * (1 - to.length() / PULL_RANGE);
            target.push(to.normalize().scale(strength));
            // Players move themselves, so they need to be told.
            target.hurtMarked = true;
        }
    }

    private void biteEntities(ServerLevel level) {
        if (!AetherConfig.RAVENOUS_NODES.get()) return;
        for (LivingEntity target : visibleEntities(level, BITE_RANGE))
            if (hurt(level, target, BITE_DAMAGE)) setContents(contents.withAether(aether() + 5));
    }

    private static boolean hurt(ServerLevel level, LivingEntity target, float amount) {
        return target.hurt(level.damageSources().source(NodeFeatureContent.NODE_DAMAGE), amount * (float) Knob.MOB_DAMAGE.get());
    }

    /** Walls give shelter from nodes, and bosses ignore them. */
    private List<LivingEntity> visibleEntities(ServerLevel level, double range) {
        Vec3 c = centre();
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(range), EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(e ->
                e.isAlive() && !e.getType().is(Tags.EntityTypes.BOSSES) && e.getBoundingBox().getCenter().closerThan(c, range)
                        && level.clip(new ClipContext(c, e.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS));
    }

    private Vec3 centre() {
        return Vec3.atCenterOf(worldPosition);
    }

    // ---- Loading, saving and syncing ----

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) NodeIndex.add(server, this);
    }

    /** Called both when the block is removed and when its chunk unloads. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel server) NodeIndex.remove(server, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Node", NodeContents.CODEC.encodeStart(NbtOps.INSTANCE, contents).getOrThrow());
        if (placed) tag.putBoolean("Placed", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Node")) contents = NodeContents.CODEC.parse(NbtOps.INSTANCE, tag.get("Node")).result().orElse(contents);
        placed = tag.getBoolean("Placed");
        // Only sent to clients: the server works links out again whenever nodes load.
        if (tag.contains("Links")) links = Arrays.stream(tag.getLongArray("Links")).mapToObj(BlockPos::of).toList();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putLongArray("Links", links.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
