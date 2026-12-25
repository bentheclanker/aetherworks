package com.aetherworks.ritual;

import com.aetherworks.Aetherworks;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Runs rituals: checks the offerings, draws aether from nearby nodes, uses up the offerings one by one, then acts. */
public class AltarBlockEntity extends PedestalBlockEntity {
    public static final int PEDESTAL_RANGE = 4, MAX_PEDESTALS = 8;
    public static final int NODE_RANGE = 16;
    /** Length of a ritual in ticks. The last offering goes a little before the end. */
    public static final int DURATION = 100;
    private static final int OFFERINGS_GONE = 90;
    private static final int CLEANSE_RADIUS = 2;
    private static final float CLEANSE_AMOUNT = 400f;
    private static final float FAILURE_CORRUPTION = 10f;
    private static final int BOSS_SPACING = 64;
    /** Share of a node that is only touched once every node in range is down to it, because lower levels harm the node. */
    private static final float NODE_RESERVE = 0.1f;
    private static final ResourceLocation BOSS = Aetherworks.id("hollow_engineer");
    private static final DustParticleOptions AETHER = new DustParticleOptions(Vec3.fromRGB24(0x4FE3D0).toVector3f(), 1f);

    /** An offering still to be used up. */
    private record Offering(BlockPos pos, ItemStack item) {}

    @Nullable private ResourceLocation ritual;
    private int time;
    private int drawn;
    /** What lay on the altar when the ritual began. */
    private ItemStack centre = ItemStack.EMPTY;
    private final List<Offering> offerings = new ArrayList<>();
    private final List<ItemStack> spent = new ArrayList<>();

    public AltarBlockEntity(BlockPos pos, BlockState state) {
        super(RitualContent.ALTAR_BE.get(), pos, state);
    }

    public boolean isActive() {
        return ritual != null;
    }

    // ---- Starting ----

    /** Begins the ritual that fits the offerings, if there is one. Returns what to tell the player either way. */
    public Component start() {
        ServerLevel server = (ServerLevel) level;
        if (isActive()) return message("ritual_busy");
        List<Offering> found = findOfferings(server);
        if (item().isEmpty() || found.isEmpty()) return message("ritual_empty");
        RecipeHolder<RitualRecipe> match = findRitual(server, found);
        if (match == null) return message("ritual_unknown");
        RitualRecipe recipe = match.value();
        Component obstacle = obstacle(server, recipe);
        if (obstacle != null) return obstacle;
        int available = nodes(server).stream().mapToInt(NodeBlockEntity::aether).sum();
        if (available < recipe.aether()) return message("ritual_needs_aether", recipe.aether(), available);

        ritual = match.id();
        time = drawn = 0;
        centre = item().copy();
        offerings.addAll(found);
        sync();
        play(SoundEvents.BEACON_ACTIVATE, 1f, 1.2f);
        return message("ritual_started", RitualContent.ritualName(ritual));
    }

    /** Up to eight filled pedestals, nearest first, then put in circular order so they empty one after another around the altar. */
    private List<Offering> findOfferings(ServerLevel server) {
        List<Offering> found = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(worldPosition.offset(-PEDESTAL_RANGE, -1, -PEDESTAL_RANGE), worldPosition.offset(PEDESTAL_RANGE, 1, PEDESTAL_RANGE)))
            if (server.isLoaded(at) && server.getBlockState(at).is(RitualContent.PEDESTAL.get())
                    && server.getBlockEntity(at) instanceof PedestalBlockEntity pedestal && !pedestal.item().isEmpty())
                found.add(new Offering(at.immutable(), pedestal.item().copy()));
        found.sort(Comparator.comparingDouble(o -> o.pos.distSqr(worldPosition)));
        if (found.size() > MAX_PEDESTALS) found.subList(MAX_PEDESTALS, found.size()).clear();
        found.sort(Comparator.comparingDouble(o -> Mth.atan2(o.pos.getZ() - worldPosition.getZ(), o.pos.getX() - worldPosition.getX())));
        return found;
    }

    /** If several rituals fit, the most demanding one wins. */
    @Nullable
    private RecipeHolder<RitualRecipe> findRitual(ServerLevel server, List<Offering> found) {
        List<ItemStack> stacks = found.stream().map(Offering::item).toList();
        return server.getRecipeManager().getAllRecipesFor(ModContent.RITUAL_RECIPE.get()).stream()
                .filter(h -> h.value().matches(item(), stacks))
                .max(Comparator.<RecipeHolder<RitualRecipe>>comparingInt(h -> h.value().aether()).thenComparing(RecipeHolder::id))
                .orElse(null);
    }

    /** Why this ritual cannot work here and now, or null if it can. */
    @Nullable
    private Component obstacle(ServerLevel server, RitualRecipe recipe) {
        switch (recipe.effect()) {
            case CRAFT -> {}
            case STABILISE -> {
                if (nodes(server).isEmpty()) return message("ritual_no_node", NODE_RANGE);
                if (nodes(server).stream().noneMatch(node -> node.type().troubled)) return message("ritual_node_stable");
            }
            case CLEANSE -> {
                if (!isCorrupted(server)) return message("ritual_clean");
            }
            case SUMMON -> {
                Optional<EntityType<?>> boss = BuiltInRegistries.ENTITY_TYPE.getOptional(BOSS);
                if (boss.isEmpty()) return message("ritual_no_answer");
                if (server.getDifficulty() == Difficulty.PEACEFUL) return message("ritual_peaceful");
                if (!server.getEntities(boss.get(), new AABB(worldPosition).inflate(BOSS_SPACING), Entity::isAlive).isEmpty()) return message("ritual_boss_near");
                Vec3 at = bossPosition();
                if (!server.noCollision(boss.get().getSpawnAABB(at.x, at.y, at.z))) return message("ritual_no_space");
            }
        }
        return null;
    }

    private boolean isCorrupted(ServerLevel server) {
        for (int x = -CLEANSE_RADIUS; x <= CLEANSE_RADIUS; x++) {
            for (int z = -CLEANSE_RADIUS; z <= CLEANSE_RADIUS; z++) {
                BlockPos at = worldPosition.offset(x * 16, 0, z * 16);
                if (server.isLoaded(at) && Corruption.get(server, at) > 0) return true;
            }
        }
        return false;
    }

    private Vec3 bossPosition() {
        return Vec3.atBottomCenterOf(worldPosition.above());
    }

    private List<NodeBlockEntity> nodes(ServerLevel server) {
        return NodeIndex.within(server, worldPosition, NODE_RANGE);
    }

    // ---- Running ----

    static void serverTick(Level level, BlockPos pos, BlockState state, AltarBlockEntity altar) {
        if (altar.isActive()) altar.tickRitual((ServerLevel) level);
    }

    private void tickRitual(ServerLevel server) {
        // Pedestals across a chunk border may be unloaded for a while. Wait for them rather than failing.
        for (Offering o : offerings) if (!server.isLoaded(o.pos)) return;
        RitualRecipe recipe = server.getRecipeManager().byKey(ritual)
                .map(RecipeHolder::value).map(r -> r instanceof RitualRecipe ritualRecipe ? ritualRecipe : null).orElse(null);
        if (recipe == null) {
            fail(server, message("ritual_unknown"));
            return;
        }
        if (!undisturbed(server)) {
            fail(server, message("ritual_disturbed"));
            return;
        }
        // Someone may switch to Peaceful or build over the altar while the ritual runs.
        Component obstacle = recipe.effect() == RitualRecipe.Effect.SUMMON && time % 10 == 0 ? obstacle(server, recipe) : null;
        if (obstacle != null) {
            refund(server);
            fail(server, obstacle);
            return;
        }

        time++;
        int wanted = recipe.aether() * time / DURATION;
        drawn += draw(server, wanted - drawn);
        if (drawn < wanted) {
            fail(server, message("ritual_ran_out"));
            return;
        }
        int total = recipe.pedestals().size();
        if (!offerings.isEmpty() && total - offerings.size() < total * time / OFFERINGS_GONE) useOffering(server, offerings.removeFirst());
        if (time % 4 == 0) ambience(server);
        if (time >= DURATION) finish(server, recipe);
        else setChanged();
    }

    private boolean undisturbed(ServerLevel server) {
        if (!ItemStack.matches(item(), centre)) return false;
        for (Offering o : offerings)
            if (!(server.getBlockEntity(o.pos) instanceof PedestalBlockEntity pedestal) || !ItemStack.matches(pedestal.item(), o.item)) return false;
        return true;
    }

    /** Takes aether from nearby nodes, leaving each its reserve for as long as others can give more. */
    private int draw(ServerLevel server, int amount) {
        int got = 0;
        List<NodeBlockEntity> nodes = nodes(server);
        for (float reserve : new float[]{NODE_RESERVE, 0}) {
            for (NodeBlockEntity node : nodes) {
                int take = Math.min(amount - got, node.aether() - Mth.ceil(node.capacity() * reserve));
                if (take <= 0) continue;
                got += node.drain(take);
                if (time % 4 == 0) beam(server, Vec3.atCenterOf(node.getBlockPos()));
            }
        }
        return got;
    }

    private void useOffering(ServerLevel server, Offering offering) {
        if (!(server.getBlockEntity(offering.pos) instanceof PedestalBlockEntity pedestal)) return;
        // Something that leaves a container behind, such as a filled bucket, is not fully gone and so not refunded.
        if (!offering.item.hasCraftingRemainingItem()) spent.add(offering.item);
        pedestal.setItem(offering.item.getCraftingRemainingItem());
        Vec3 at = Vec3.atBottomCenterOf(offering.pos).add(0, 1.2, 0);
        server.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.02);
        server.sendParticles(AETHER, at.x, at.y, at.z, 12, 0.15, 0.2, 0.15, 0);
        server.playSound(null, offering.pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2f, 0.7f + 0.6f * time / DURATION);
    }

    /** Gives back what was used up, for when something other than the player's handling stopped the ritual. */
    private void refund(ServerLevel server) {
        for (ItemStack stack : spent) Containers.dropItemStack(server, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), stack.copy());
    }

    private void finish(ServerLevel server, RitualRecipe recipe) {
        Component problem = perform(server, recipe);
        if (problem != null) {
            // The player did everything right, so give back what was used up.
            refund(server);
            fail(server, problem);
            return;
        }
        Component done = message("ritual_done", RitualContent.ritualName(ritual));
        reset();
        Vec3 at = top();
        server.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 40, 0.2, 0.2, 0.2, 0.12);
        play(SoundEvents.ENCHANTMENT_TABLE_USE, 1.5f, 0.8f);
        announce(server, done);
    }

    /** Carries out the effect and uses up the altar's item. Returns the reason if nothing happened. */
    @Nullable
    private Component perform(ServerLevel server, RitualRecipe recipe) {
        switch (recipe.effect()) {
            case CRAFT -> {}
            case STABILISE -> {
                // The nearest node that needs it; the others answer false.
                if (nodes(server).stream().noneMatch(NodeBlockEntity::stabilise)) return message("ritual_node_stable");
            }
            case CLEANSE -> Corruption.cleanse(server, worldPosition, CLEANSE_RADIUS, CLEANSE_AMOUNT);
            case SUMMON -> {
                Component obstacle = obstacle(server, recipe);
                if (obstacle != null) return obstacle;
                if (!summon(server)) return message("ritual_no_answer");
            }
        }
        setItem(recipe.effect() == RitualRecipe.Effect.CRAFT ? recipe.result().copy() : ItemStack.EMPTY);
        return null;
    }

    private boolean summon(ServerLevel server) {
        Entity boss = BuiltInRegistries.ENTITY_TYPE.get(BOSS).create(server);
        if (boss == null) return false;
        Vec3 at = bossPosition();
        boss.moveTo(at.x, at.y, at.z, server.random.nextFloat() * 360f, 0);
        if (boss instanceof Mob mob) EventHooks.finalizeMobSpawn(mob, server, server.getCurrentDifficultyAt(worldPosition), MobSpawnType.MOB_SUMMONED, null);
        if (!server.tryAddFreshEntityWithPassengers(boss)) return false;
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
        play(SoundEvents.WITHER_SPAWN, 1f, 0.7f);
        return true;
    }

    private void fail(ServerLevel server, Component reason) {
        reset();
        Vec3 at = top();
        server.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 25, 0.3, 0.2, 0.3, 0.02);
        play(SoundEvents.BEACON_DEACTIVATE, 1.5f, 0.7f);
        Corruption.add(server, worldPosition, FAILURE_CORRUPTION);
        announce(server, message("ritual_failed", reason));
    }

    private void reset() {
        ritual = null;
        time = drawn = 0;
        centre = ItemStack.EMPTY;
        offerings.clear();
        spent.clear();
        sync();
    }

    @Override
    void onBroken() {
        if (isActive() && level instanceof ServerLevel server) fail(server, message("ritual_disturbed"));
        super.onBroken();
    }

    /** A ritual ends without failing. If the altar was moved, the copy goes on with it. */
    @Override
    public void clearContent() {
        reset();
        super.clearContent();
    }

    // ---- Show ----

    private Vec3 top() {
        return Vec3.atBottomCenterOf(worldPosition).add(0, 1.4, 0);
    }

    private void ambience(ServerLevel server) {
        Vec3 at = top();
        // With a count of 0 the offset is where the particle starts, and it flies from there to the altar.
        for (Offering o : offerings)
            server.sendParticles(ParticleTypes.ENCHANT, at.x, at.y, at.z, 0, o.pos.getX() - worldPosition.getX(), o.pos.getY() - worldPosition.getY() - 0.3,
                    o.pos.getZ() - worldPosition.getZ(), 1);
        double angle = time * 0.25;
        for (int i = 0; i < 3; i++, angle += Math.PI * 2 / 3)
            server.sendParticles(AETHER, at.x + Math.cos(angle) * 0.8, worldPosition.getY() + 1 + time * 0.01, at.z + Math.sin(angle) * 0.8, 1, 0, 0, 0, 0);
        if (time % 20 == 0) play(SoundEvents.BEACON_AMBIENT, 1.5f, 0.8f + 0.8f * time / DURATION);
    }

    private void beam(ServerLevel server, Vec3 from) {
        Vec3 to = top();
        int steps = Math.max(2, (int) (from.distanceTo(to) * 1.5));
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, (double) i / steps);
            server.sendParticles(AETHER, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void announce(ServerLevel server, Component text) {
        for (ServerPlayer player : server.players())
            if (player.blockPosition().closerThan(worldPosition, 32)) player.displayClientMessage(text, true);
    }

    private static Component message(String key, Object... args) {
        return Component.translatable("message.aetherworks." + key, args);
    }

    // ---- Saving ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (ritual == null) return;
        tag.putString("Ritual", ritual.toString());
        tag.putInt("Time", time);
        tag.putInt("Drawn", drawn);
        tag.put("Centre", centre.save(registries));
        ListTag left = new ListTag();
        for (Offering o : offerings) {
            CompoundTag entry = new CompoundTag();
            // Stored relative to the altar, so a copied or moved structure still works.
            entry.putIntArray("Offset", new int[]{o.pos.getX() - worldPosition.getX(), o.pos.getY() - worldPosition.getY(), o.pos.getZ() - worldPosition.getZ()});
            entry.put("Item", o.item.save(registries));
            left.add(entry);
        }
        tag.put("Offerings", left);
        ListTag gone = new ListTag();
        for (ItemStack stack : spent) gone.add(stack.save(registries));
        tag.put("Spent", gone);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ritual = tag.contains("Ritual") ? ResourceLocation.tryParse(tag.getString("Ritual")) : null;
        time = tag.getInt("Time");
        drawn = tag.getInt("Drawn");
        centre = ItemStack.parseOptional(registries, tag.getCompound("Centre"));
        offerings.clear();
        for (Tag t : tag.getList("Offerings", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            int[] offset = entry.getIntArray("Offset");
            if (offset.length == 3) offerings.add(new Offering(worldPosition.offset(offset[0], offset[1], offset[2]),
                    ItemStack.parseOptional(registries, entry.getCompound("Item"))));
        }
        spent.clear();
        for (Tag t : tag.getList("Spent", Tag.TAG_COMPOUND)) spent.add(ItemStack.parseOptional(registries, (CompoundTag) t));
    }
}
