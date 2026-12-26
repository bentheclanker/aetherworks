package com.aetherworks.fluid;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.material.AetherMaterial;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** What happens when a fluid gets out. Fluids are added while they are registered; one that is not listed is harmless. */
public final class Hazards {
    /** Reach and time of a cloud of poisonous gas. */
    private static final int CLOUD_RANGE = 3, CLOUD_TICKS = 100;

    private record Hazard(ModFluids.Entry fluid, float corruption, boolean blocked, boolean poisonous) {}

    private static final List<Hazard> ADDED = new ArrayList<>();
    /** By fluid. Made when first asked for, because fluids are registered later than they are listed here. */
    @Nullable private static volatile Map<Fluid, Hazard> found;

    static {
        add(ModFluids.SLUDGE, Corruption.PER_SLUDGE_BUCKET, true);
        add(ModFluids.of(AetherMaterial.SULFURIC_ACID), 10, true);
        add(ModFluids.of(AetherMaterial.AQUA_AETHERIS), 10, true);
        add(new Hazard(ModFluids.of(AetherMaterial.CHLORINE), 0, false, true));
        add(ModFluids.of(AetherMaterial.ICHOR), 40, true);
        add(ModFluids.of(AetherMaterial.MIASMA), 20, true);
        add(ModFluids.of(AetherMaterial.HYDROCHLORIC_ACID), 10, true);
    }

    /**
     * @param corruption corruption for each bucket that gets out. Above 0, a bucket of it can also be poured on the ground.
     * @param blocked    whether a Fluid Drain only takes it with a redstone signal
     */
    public static void add(ModFluids.Entry fluid, float corruption, boolean blocked) {
        add(new Hazard(fluid, corruption, blocked, false));
    }

    private static synchronized void add(Hazard hazard) {
        ADDED.add(hazard);
        found = null;
    }

    @Nullable
    private static Hazard of(Fluid fluid) {
        Map<Fluid, Hazard> map = found;
        if (map == null) synchronized (Hazards.class) {
            map = new IdentityHashMap<>();
            for (Hazard hazard : ADDED) map.put(hazard.fluid.source().get(), hazard);
            found = map;
        }
        return map.get(fluid);
    }

    /** Before the world's settings are applied. */
    public static float corruptionPerBucket(Fluid fluid) {
        Hazard hazard = of(fluid);
        return hazard == null ? 0 : hazard.corruption;
    }

    public static boolean blocked(Fluid fluid) {
        Hazard hazard = of(fluid);
        return hazard != null && hazard.blocked;
    }

    /** Lets that much of a fluid loose. Call it for exactly what left a tank. */
    public static void spill(ServerLevel level, BlockPos pos, FluidStack fluid) {
        Hazard hazard = fluid.isEmpty() ? null : of(fluid.getFluid());
        if (hazard == null) return;
        Corruption.add(level, pos, hazard.corruption * fluid.getAmount() / 1000f);
        if (hazard.poisonous && AetherConfig.GAS_HAZARDS.get()) poison(level, pos, hazard.fluid.color());
    }

    private static void poison(ServerLevel level, BlockPos pos, int color) {
        Vec3 at = pos.getCenter();
        level.sendParticles(new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), 2f), at.x, at.y + 0.5, at.z, 30, 1.2, 0.6, 1.2, 0);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(CLOUD_RANGE)))
            entity.addEffect(new MobEffectInstance(MobEffects.POISON, CLOUD_TICKS));
    }

    private Hazards() {}
}
