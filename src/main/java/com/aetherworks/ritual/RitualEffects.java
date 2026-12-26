package com.aetherworks.ritual;

import com.aetherworks.Aetherworks;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.research.Facts;
import com.aetherworks.research.Research;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** What each kind of ritual does. The feature that owns a kind registers it while the mod is made, so the altar never changes. */
public final class RitualEffects {
    /** The altar has already checked the offerings and the aether, and shows whatever is returned here to the player. */
    public interface RitualEffect {
        /** Why the ritual cannot work here and now, or null if it can. Changes nothing. */
        @Nullable
        default Component obstacle(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
            return null;
        }

        /** Carries out the effect. Returns the reason if nothing happened; then all offerings are given back. */
        @Nullable
        Component perform(ServerLevel level, BlockPos altar, RitualRecipe recipe);

        /** Whether the obstacle can turn up halfway. If so it is looked for twice a second, and the offerings are given back when it does. */
        default boolean rechecks() {
            return false;
        }

        /** What lies on the altar afterwards. */
        default ItemStack remains(RitualRecipe recipe) {
            return ItemStack.EMPTY;
        }
    }

    /** Players this close to the altar learn from what happens there, in blocks. */
    public static final int WITNESS_RANGE = 16;
    private static final int CLEANSE_RADIUS = 2;
    private static final float CLEANSE_AMOUNT = 400f;
    private static final int BOSS_SPACING = 64;
    private static final ResourceLocation BOSS = Aetherworks.id("hollow_engineer");
    private static final Map<RitualRecipe.Effect, RitualEffect> EFFECTS = new ConcurrentHashMap<>();

    /** A kind can only have one owner. */
    public static void register(RitualRecipe.Effect kind, RitualEffect effect) {
        if (EFFECTS.putIfAbsent(kind, effect) != null) throw new IllegalStateException(kind + " already has an effect");
    }

    /** Null if the feature that owns it is not there. */
    @Nullable
    public static RitualEffect of(RitualRecipe.Effect kind) {
        return EFFECTS.get(kind);
    }

    /** As the effect says, or that nothing answers if no feature owns it. */
    @Nullable
    static Component obstacle(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
        RitualEffect effect = of(recipe.effect());
        return effect == null ? message("ritual_no_answer") : effect.obstacle(level, altar, recipe);
    }

    /** Nodes that an altar can use, nearest first. */
    public static List<NodeBlockEntity> nodes(ServerLevel level, BlockPos altar) {
        return NodeIndex.within(level, altar, AltarBlockEntity.NODE_RANGE);
    }

    /** Text with the key message.aetherworks.(key). */
    public static Component message(String key, Object... args) {
        return Component.translatable("message.aetherworks." + key, args);
    }

    static {
        register(RitualRecipe.Effect.CRAFT, new RitualEffect() {
            @Override public Component perform(ServerLevel level, BlockPos altar, RitualRecipe recipe) { return null; }
            @Override public ItemStack remains(RitualRecipe recipe) { return recipe.result().copy(); }
        });
        register(RitualRecipe.Effect.STABILISE, new RitualEffect() {
            @Override
            public Component obstacle(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
                List<NodeBlockEntity> nodes = nodes(level, altar);
                if (nodes.isEmpty()) return message("ritual_no_node", AltarBlockEntity.NODE_RANGE);
                return nodes.stream().noneMatch(node -> node.type().troubled) ? message("ritual_node_stable") : null;
            }

            /** The nearest node that needs it; the others answer false. */
            @Override
            public Component perform(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
                if (nodes(level, altar).stream().noneMatch(NodeBlockEntity::stabilise)) return message("ritual_node_stable");
                Research.noteNear(level, altar, WITNESS_RANGE, Facts.STABILISED);
                return null;
            }
        });
        register(RitualRecipe.Effect.CLEANSE, new RitualEffect() {
            @Override
            public Component obstacle(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
                for (int x = -CLEANSE_RADIUS; x <= CLEANSE_RADIUS; x++)
                    for (int z = -CLEANSE_RADIUS; z <= CLEANSE_RADIUS; z++)
                        if (Corruption.canCleanse(level, altar.offset(x * 16, 0, z * 16))) return null;
                return message("ritual_clean");
            }

            @Override
            public Component perform(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
                Corruption.cleanse(level, altar, CLEANSE_RADIUS, CLEANSE_AMOUNT);
                Research.noteNear(level, altar, WITNESS_RANGE, Facts.CLEANSED);
                return null;
            }
        });
        register(RitualRecipe.Effect.SUMMON, new Summon());
    }

    /** Calls the Hollow Engineer. */
    private static final class Summon implements RitualEffect {
        @Override
        public Component obstacle(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
            Optional<EntityType<?>> boss = BuiltInRegistries.ENTITY_TYPE.getOptional(BOSS);
            if (boss.isEmpty()) return message("ritual_no_answer");
            if (level.getDifficulty() == Difficulty.PEACEFUL) return message("ritual_peaceful");
            if (!level.getEntities(boss.get(), new AABB(altar).inflate(BOSS_SPACING), Entity::isAlive).isEmpty()) return message("ritual_boss_near");
            Vec3 at = above(altar);
            return level.noCollision(boss.get().getSpawnAABB(at.x, at.y, at.z)) ? null : message("ritual_no_space");
        }

        /** Someone may switch to Peaceful or build over the altar while the ritual runs. */
        @Override
        public boolean rechecks() {
            return true;
        }

        @Override
        public Component perform(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
            Component obstacle = obstacle(level, altar, recipe);
            if (obstacle != null) return obstacle;
            Entity boss = BuiltInRegistries.ENTITY_TYPE.get(BOSS).create(level);
            if (boss == null) return message("ritual_no_answer");
            Vec3 at = above(altar);
            boss.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360f, 0);
            if (boss instanceof Mob mob) EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(altar), MobSpawnType.MOB_SUMMONED, null);
            if (!level.tryAddFreshEntityWithPassengers(boss)) return message("ritual_no_answer");
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
            level.playSound(null, altar, SoundEvents.WITHER_SPAWN, SoundSource.BLOCKS, 1f, 0.7f);
            return null;
        }

        private static Vec3 above(BlockPos altar) {
            return Vec3.atBottomCenterOf(altar.above());
        }
    }

    private RitualEffects() {}
}
