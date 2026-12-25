package com.aetherworks.compat.modulararms;

import com.aetherworks.config.AetherConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.conditions.ICondition;

import java.util.Optional;

/**
 * Passes when the connection is switched on and the module is installed (the core mod if none is named).
 * With tier_limits set, the tier limit switch must also have that value.
 */
public record ModularArmsCondition(Optional<String> module, Optional<Boolean> tierLimits) implements ICondition {
    public static final MapCodec<ModularArmsCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.optionalFieldOf("module").forGetter(ModularArmsCondition::module),
            Codec.BOOL.optionalFieldOf("tier_limits").forGetter(ModularArmsCondition::tierLimits)
    ).apply(i, ModularArmsCondition::new));

    public static ModularArmsCondition module(String id) {
        return new ModularArmsCondition(Optional.of(id), Optional.empty());
    }

    public boolean test() {
        return ModList.get().isLoaded(module.orElse(ModularArmsHooks.CORE)) && value(AetherConfig.MODULAR_ARMS)
                && (tierLimits.isEmpty() || tierLimits.get() == value(AetherConfig.MODULAR_ARMS_TIERS));
    }

    @Override
    public boolean test(IContext context) {
        return test();
    }

    /** The common config is loaded before any data pack, except in tools such as data generation. */
    private static boolean value(ModConfigSpec.BooleanValue setting) {
        return AetherConfig.COMMON_SPEC.isLoaded() ? setting.get() : setting.getDefault();
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
