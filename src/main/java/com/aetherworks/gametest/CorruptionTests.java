package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.config.Preset;
import com.aetherworks.corruption.CleansingSaltItem;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.corruption.CorruptionEffects;
import com.aetherworks.corruption.CorruptionStage;
import com.aetherworks.corruption.CorruptionContent;
import com.aetherworks.corruption.CorruptionTicker;
import com.aetherworks.fluid.AetherBucketItem;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Several test arenas share one chunk, so each test finishes within a single tick and leaves its chunks clean.
 * They have their own batch because they also wipe corruption left by other features' tests.
 */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class CorruptionTests {
    private static final String BATCH = "corruption";
    private static final BlockPos CENTRE = new BlockPos(4, 2, 4);

    /** Runs the test on clean, loaded chunks and cleans up even if it fails. */
    private static void run(GameTestHelper helper, BiConsumer<ServerLevel, BlockPos> test) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(CENTRE);
        clean(level, pos);
        try {
            test.accept(level, pos);
        } finally {
            clean(level, pos);
        }
        helper.succeed();
    }

    private static void clean(ServerLevel level, BlockPos pos) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                level.getChunkAt(pos.offset(x * 16, 0, z * 16));
                Corruption.set(level, pos.offset(x * 16, 0, z * 16), 0);
            }
        }
    }

    private static void assertNear(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.05, what + " is " + actual + ", expected " + expected);
    }

    private static float gain(float amount) {
        return amount * (float) Knob.CORRUPTION_GAIN.get();
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionAddsAndClamps(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            Corruption.add(level, pos, 10);
            Corruption.add(level, pos, 20);
            assertNear(helper, Corruption.get(level, pos), gain(30), "corruption");
            Corruption.add(level, pos, -5);
            assertNear(helper, Corruption.get(level, pos), gain(30), "corruption after a negative amount");
            assertNear(helper, Corruption.get(level, pos.offset(16, 0, 0)), 0, "the next chunk");
            Corruption.add(level, pos, 1_000_000);
            assertNear(helper, Corruption.get(level, pos), Corruption.MAX, "clamped corruption");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionCleanseRespectsRadius(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            for (int x = 0; x <= 2; x++) Corruption.set(level, pos.offset(x * 16, 0, 0), 100);
            Corruption.cleanse(level, pos, 1, 30);
            assertNear(helper, Corruption.get(level, pos), 70, "centre");
            assertNear(helper, Corruption.get(level, pos.offset(16, 0, 0)), 70, "edge of the radius");
            assertNear(helper, Corruption.get(level, pos.offset(32, 0, 0)), 100, "outside the radius");
            Corruption.cleanse(level, pos, 0, 500);
            assertNear(helper, Corruption.get(level, pos), 0, "over-cleansed chunk");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionSpreadConservesTotal(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            Corruption.set(level, pos, 900);
            Corruption.set(level, pos.offset(0, 0, 16), 200);
            double before = CorruptionTicker.total(level);
            for (int i = 0; i < 20; i++) CorruptionTicker.spread(level);
            assertNear(helper, CorruptionTicker.total(level), before, "total");
            float centre = Corruption.get(level, pos), side = Corruption.get(level, pos.offset(16, 0, 0));
            helper.assertTrue(side > 1, "nothing spread to the neighbour");
            helper.assertTrue(centre < 900 && centre > side, "centre is " + centre + ", neighbour is " + side);
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionTraceAmountsDoNotSpread(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            Corruption.set(level, pos, 20);
            CorruptionTicker.spread(level);
            assertNear(helper, Corruption.get(level, pos), 20, "small amount");
            assertNear(helper, Corruption.get(level, pos.offset(16, 0, 0)), 0, "neighbour");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionDecaysToNothing(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            Corruption.set(level, pos, 100);
            CorruptionTicker.decay(level);
            float after = Corruption.get(level, pos);
            helper.assertTrue(after < 100 && after > 90, "after one step corruption is " + after);
            Corruption.set(level, pos, 0.001f);
            CorruptionTicker.decay(level);
            helper.assertTrue(Corruption.get(level, pos) == 0, "a trace never fades");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionStopsWhenSwitchedOff(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            LevelChunk chunk = level.getChunkAt(pos);
            Corruption.set(level, pos, 800);
            boolean before = AetherConfig.CORRUPTION.get();
            AetherConfig.CORRUPTION.set(false);
            try {
                Corruption.add(level, pos, 50);
                Corruption.cleanse(level, pos, 1, 50);
                CorruptionTicker.step(level);
                assertNear(helper, Corruption.stored(chunk), 800, "frozen corruption");
                helper.assertTrue(Corruption.get(level, pos) == 0, "corruption still has effects");
            } finally {
                AetherConfig.CORRUPTION.set(before);
            }
            assertNear(helper, Corruption.get(level, pos), 800, "corruption after switching back on");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionSurvivesSaving(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            LevelChunk chunk = level.getChunkAt(pos);
            chunk.setUnsaved(false);
            Corruption.set(level, pos, 123.5f);
            helper.assertTrue(chunk.isUnsaved(), "the chunk was not marked for saving");
            helper.assertTrue(reload(level, chunk) == 123.5f, "loaded value is " + reload(level, chunk));
            Corruption.set(level, pos, 0);
            helper.assertTrue(reload(level, chunk) == 0, "a clean chunk loads as corrupted");
        });
    }

    private static float reload(ServerLevel level, LevelChunk chunk) {
        CompoundTag saved = ChunkSerializer.write(level, chunk);
        LevelChunk copy = new LevelChunk(level, new ChunkPos(chunk.getPos().toLong()));
        copy.readAttachmentsFromNBT(level.registryAccess(), saved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY));
        return Corruption.stored(copy);
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionFromSludgeBucket(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            var bucket = (AetherBucketItem) ModFluids.SLUDGE.bucket().get();
            helper.assertTrue(bucket.emptyContents(null, level, pos, null, new ItemStack(bucket)), "the sludge was not poured out");
            assertNear(helper, Corruption.get(level, pos), gain(Corruption.PER_SLUDGE_BUCKET), "corruption");
            var harmless = (AetherBucketItem) ModFluids.LIQUID_AETHER.bucket().get();
            helper.assertFalse(harmless.emptyContents(null, level, pos, null, new ItemStack(harmless)), "liquid aether was poured out");
            assertNear(helper, Corruption.get(level, pos), gain(Corruption.PER_SLUDGE_BUCKET), "corruption after liquid aether");
        });
    }

    /** 500 from each of nine chunks, and only for a bucket that is used. A drain gets nothing from it, and clean land costs nothing. */
    @GameTest(template = "arena", batch = BATCH)
    public static void panaceaCleansesNineChunks(GameTestHelper helper) {
        helper.setBlock(CENTRE, ModBlocks.DRAIN.get());
        run(helper, (level, pos) -> {
            var panacea = ModFluids.of(AetherMaterial.PANACEA);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(pos.above().getCenter());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(panacea.bucket().get()));
            helper.assertTrue(player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND).getObject().is(panacea.bucket().get()), "used up on clean land");

            for (int x = -2; x <= 2; x++) Corruption.set(level, pos.offset(x * 16, 0, 16), 800);
            Corruption.set(level, pos, 300);
            IFluidHandler drain = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
            helper.assertValueEqual(drain.fill(panacea.stack(1000), IFluidHandler.FluidAction.EXECUTE), 1000, "panacea in a drain");
            assertNear(helper, Corruption.get(level, pos), 300, "corruption after draining panacea");

            var result = player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(result.getResult().consumesAction() && result.getObject().is(Items.BUCKET), "left in the hand: " + result.getObject());
            assertNear(helper, Corruption.get(level, pos), 0, "its own chunk");
            for (int x = -2; x <= 2; x++) assertNear(helper, Corruption.get(level, pos.offset(x * 16, 0, 16)), Math.abs(x) <= 1 ? 300 : 800, "the chunk " + x + " beside");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionFromPoweredDrain(GameTestHelper helper) {
        helper.setBlock(CENTRE, ModBlocks.DRAIN.get());
        run(helper, (level, pos) -> {
            IFluidHandler drain = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
            helper.assertTrue(drain != null, "the drain takes no fluids");
            helper.assertTrue(drain.fill(ModFluids.SLUDGE.stack(500), IFluidHandler.FluidAction.EXECUTE) == 0, "an unpowered drain took sludge");
            assertNear(helper, Corruption.get(level, pos), 0, "corruption from an unpowered drain");
            helper.setBlock(CENTRE.east(), Blocks.REDSTONE_BLOCK);
            helper.assertTrue(drain.fill(ModFluids.SLUDGE.stack(500), IFluidHandler.FluidAction.SIMULATE) == 500, "a powered drain refused sludge");
            assertNear(helper, Corruption.get(level, pos), 0, "corruption from a simulated fill");
            drain.fill(ModFluids.SLUDGE.stack(500), IFluidHandler.FluidAction.EXECUTE);
            assertNear(helper, Corruption.get(level, pos), gain(Corruption.PER_SLUDGE_BUCKET / 2), "corruption");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionSaltIsOnlyUsedWhenNeeded(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            var ground = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CorruptionContent.CLEANSING_SALT.get(), 2));
            helper.useBlock(CENTRE.below(), player, ground);
            helper.assertTrue(player.getMainHandItem().getCount() == 2, "salt was wasted on clean ground");
            Corruption.set(level, pos, 100);
            helper.useBlock(CENTRE.below(), player, ground);
            helper.assertTrue(player.getMainHandItem().getCount() == 1, "salt was not used up");
            assertNear(helper, Corruption.get(level, pos), 100 - CleansingSaltItem.AMOUNT, "corruption");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionSlowsCrops(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            helper.assertTrue(growths(level, pos) == 400, "crops fail on clean land");
            Corruption.set(level, pos, Corruption.CROPS - 1);
            helper.assertTrue(growths(level, pos) == 400, "crops fail too early");
            // One in ten attempts should succeed here.
            Corruption.set(level, pos, Corruption.MAX);
            int grown = growths(level, pos);
            helper.assertTrue(grown > 0 && grown < 200, grown + " of 400 crops grew on ruined land");
        });
    }

    private static int growths(ServerLevel level, BlockPos pos) {
        int grown = 0;
        for (int i = 0; i < 400; i++) if (CommonHooks.canCropGrow(level, pos, Blocks.WHEAT.defaultBlockState(), true)) grown++;
        return grown;
    }

    @GameTest(template = "arena", batch = BATCH, setupTicks = 20)
    public static void corruptionMutatesMonsters(GameTestHelper helper) {
        run(helper, (level, pos) -> {
            helper.assertTrue(mutations(level, pos, MobSpawnType.NATURAL) == 0, "monsters mutate on clean land");
            Corruption.set(level, pos, Corruption.MAX);
            helper.assertTrue(mutations(level, pos, MobSpawnType.SPAWNER) == 0, "spawner monsters mutate");
            int mutated = mutations(level, pos, MobSpawnType.NATURAL);
            helper.assertTrue(mutated > 0 && mutated < 60, mutated + " of 60 monsters mutated");
            boolean before = AetherConfig.MUTATED_MOBS.get();
            AetherConfig.MUTATED_MOBS.set(false);
            try {
                helper.assertTrue(mutations(level, pos, MobSpawnType.NATURAL) == 0, "monsters mutate when the setting is off");
            } finally {
                AetherConfig.MUTATED_MOBS.set(before);
            }
        });
    }

    /** Offers 60 zombies for spawning. Each replaced zombie must leave exactly one Aetherworks mob behind. */
    private static int mutations(ServerLevel level, BlockPos pos, MobSpawnType reason) {
        int replaced = 0;
        for (int i = 0; i < 60; i++) {
            Mob zombie = EntityType.ZOMBIE.create(level);
            zombie.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
            EventHooks.finalizeMobSpawn(zombie, level, level.getCurrentDifficultyAt(pos), reason, null);
            var mutants = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(3),
                    m -> BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getNamespace().equals(Aetherworks.MODID));
            mutants.forEach(Mob::discard);
            if (mutants.size() != (zombie.isSpawnCancelled() ? 1 : 0))
                throw new IllegalStateException(mutants.size() + " mutants spawned, original cancelled: " + zombie.isSpawnCancelled());
            replaced += mutants.size();
        }
        return replaced;
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionHurtsOnlySurvivalPlayers(GameTestHelper helper) {
        Player survivor = helper.makeMockPlayer(GameType.SURVIVAL);
        float health = survivor.getHealth();
        helper.assertFalse(CorruptionEffects.hurt(survivor, Corruption.DAMAGE - 1), "hurt below the threshold");
        helper.assertTrue(CorruptionEffects.hurt(survivor, Corruption.MAX), "not hurt at full corruption");
        assertNear(helper, health - survivor.getHealth(), CorruptionEffects.damage(Corruption.MAX), "damage");
        helper.assertTrue(survivor.damageSources().source(CorruptionContent.DAMAGE).is(DamageTypeTags.BYPASSES_ARMOR), "armour blocks corruption");
        helper.assertFalse(CorruptionEffects.hurt(helper.makeMockPlayer(GameType.CREATIVE), Corruption.MAX), "creative player was hurt");
        helper.assertFalse(CorruptionEffects.hurt(helper.makeMockPlayer(GameType.SPECTATOR), Corruption.MAX), "spectator was hurt");
        helper.succeed();
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionWarningsDoNotFlicker(GameTestHelper helper) {
        var haze = CorruptionStage.of(Corruption.HAZE, CorruptionStage.CLEAR);
        helper.assertTrue(haze == CorruptionStage.HAZE, "haze starts at " + haze);
        helper.assertTrue(CorruptionStage.of(Corruption.HAZE - 1, haze) == haze, "a tiny drop leaves the stage");
        helper.assertTrue(CorruptionStage.of(Corruption.HAZE - 50, haze) == CorruptionStage.CLEAR, "a large drop keeps the stage");
        helper.assertTrue(CorruptionStage.of(Corruption.MAX, haze) == CorruptionStage.DAMAGE, "stages were skipped wrongly");
        helper.succeed();
    }

    // ---- Land that is corrupted by nature ----

    /** Gives the two chunks at pos and east of it a base for the time of the test. */
    private static void runWithBase(GameTestHelper helper, float here, float east, BiConsumer<ServerLevel, BlockPos> test) {
        ServerLevel level = helper.getLevel();
        ChunkPos at = new ChunkPos(helper.absolutePos(CENTRE));
        run(helper, (l, pos) -> {
            Corruption.setBase(level.dimension(), (where, chunk) -> chunk.getPos().equals(at) ? here : chunk.getPos().equals(new ChunkPos(at.x + 1, at.z)) ? east : 0);
            try {
                test.accept(level, pos);
                // The values belong to this base, so they must go before it does.
                for (int x = 0; x <= 1; x++) Corruption.set(level, pos.offset(x * 16, 0, 0), Corruption.base(level, pos.offset(x * 16, 0, 0)));
            } finally {
                Corruption.removeBase(level.dimension());
            }
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionStartsAtItsBase(GameTestHelper helper) {
        runWithBase(helper, 300, 0, (level, pos) -> {
            LevelChunk chunk = level.getChunkAt(pos);
            assertNear(helper, Corruption.get(level, pos), 300, "untouched land");
            assertNear(helper, Corruption.get(level, pos.offset(16, 0, 0)), 0, "land without a base");
            helper.assertFalse(Corruption.isChanged(chunk), "untouched land is saved");
            Corruption.add(level, pos, 10);
            assertNear(helper, Corruption.get(level, pos), 300 + gain(10), "corruption added to the base");
            assertNear(helper, reload(level, chunk), 300 + gain(10), "loaded value");
            Corruption.set(level, pos, 0);
            helper.assertTrue(reload(level, chunk) == 0, "clean land loads at its base");
            Corruption.set(level, pos, 300);
            helper.assertFalse(Corruption.isChanged(chunk), "land at its base is saved");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void cleansingStopsBelowTheBase(GameTestHelper helper) {
        runWithBase(helper, 300, 100, (level, pos) -> {
            helper.assertTrue(Corruption.canCleanse(level, pos), "land at its base cannot be cleansed");
            Corruption.cleanse(level, pos, 1, 1000);
            assertNear(helper, Corruption.get(level, pos), 300 - Corruption.BELOW_BASE, "cleansed land");
            assertNear(helper, Corruption.get(level, pos.offset(16, 0, 0)), 0, "land with a low base");
            helper.assertFalse(Corruption.canCleanse(level, pos), "it could be cleansed for ever");
            // Set lower by hand, it must not rise by cleansing.
            Corruption.set(level, pos, 50);
            Corruption.cleanse(level, pos, 0, 10);
            assertNear(helper, Corruption.get(level, pos), 50, "land below the limit");
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void corruptionReturnsToItsBase(GameTestHelper helper) {
        runWithBase(helper, 300, 0, (level, pos) -> {
            for (float start : new float[]{400, 200}) {
                Corruption.set(level, pos, start);
                CorruptionTicker.decay(level);
                float after = Corruption.get(level, pos);
                helper.assertTrue(Math.abs(after - 300) < 100 && Math.abs(after - 300) > 90, "from " + start + " to " + after);
                Corruption.set(level, pos, 300 + Math.signum(start - 300) * 0.001f);
                CorruptionTicker.decay(level);
                helper.assertTrue(Corruption.get(level, pos) == 300, "it never reaches the base");
            }
        });
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void onlyCorruptionAboveTheBaseSpreads(GameTestHelper helper) {
        runWithBase(helper, 600, 980, (level, pos) -> {
            BlockPos east = pos.offset(16, 0, 0), west = pos.offset(-16, 0, 0);
            Corruption.set(level, pos, 640);
            CorruptionTicker.spread(level);
            assertNear(helper, Corruption.get(level, pos), 640, "land a little above its base");
            Corruption.set(level, pos, 1000);
            double before = Corruption.get(level, pos) + Corruption.get(level, east) + Corruption.get(level, west);
            for (int i = 0; i < 20; i++) CorruptionTicker.spread(level);
            float after = Corruption.get(level, east);
            helper.assertTrue(after > 980 && after <= Corruption.MAX, "the neighbour with a high base has " + after);
            helper.assertTrue(Corruption.get(level, west) > 1 && Corruption.get(level, pos) < 1000, "nothing spread");
            double sides = Corruption.get(level, pos.offset(0, 0, 16)) + Corruption.get(level, pos.offset(0, 0, -16));
            helper.assertTrue(Corruption.get(level, pos) + after + Corruption.get(level, west) + sides <= before + 0.1, "corruption came from nothing");
        });
    }

    /** At the fastest spread, land cleansed far below its base all around must not pull a chunk below its own. */
    @GameTest(template = "arena", batch = BATCH)
    public static void cleansedLandPullsNoHarder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        run(helper, (l, pos) -> {
            ChunkPos at = new ChunkPos(pos);
            var preset = AetherConfig.PRESET.get();
            ModConfigSpec.DoubleValue speed = AetherConfig.SERVER_SPEC.getValues().get(List.of("corruptionMultipliers", Knob.CORRUPTION_SPREAD.key()));
            double before = speed.get();
            Corruption.setBase(level.dimension(), (where, chunk) -> chunk.getPos().equals(at) ? 100 : 300);
            try {
                AetherConfig.PRESET.set(Preset.CUSTOM);
                speed.set(10.0);
                Corruption.set(level, pos, 160);
                double sum = 160;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    Corruption.set(level, pos.relative(side, 16), 300 - Corruption.BELOW_BASE);
                    sum += 300 - Corruption.BELOW_BASE;
                }
                CorruptionTicker.spread(level);
                float left = Corruption.get(level, pos);
                helper.assertTrue(left >= 100 && left < 160, "land with a base of 100 went from 160 to " + left);
                double after = left;
                for (Direction side : Direction.Plane.HORIZONTAL) after += Corruption.get(level, pos.relative(side, 16));
                assertNear(helper, after, sum, "corruption altogether");
            } finally {
                speed.set(before);
                AetherConfig.PRESET.set(preset);
                Corruption.removeBase(level.dimension());
            }
        });
    }
}
