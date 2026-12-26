package com.aetherworks.structure;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.node.Essence;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import static com.aetherworks.node.Essence.*;

/** The large machines built from many blocks, and what essences do for them. The id is that of the controller block. */
public enum Plant {
    PUMPJACK("pumpjack", 16, EssenceBonus.two(TERRA, Effect.SPARING_FIELD, GALE, Effect.FAST)),
    REFINERY("refinery", 16, EssenceBonus.two(LUMEN, Effect.CLEAN, EMBER, Effect.FAST)),
    ORE_PLANT("ore_plant", 4, EssenceBonus.two(TERRA, Effect.RICH_LOAD, LUMEN, Effect.THRIFTY)),
    NODE_CHAMBER("node_chamber", 2, EssenceBonus.two(LUMEN, Effect.SAFER, UMBRA, Effect.CHEAP_RISK)),
    /** No essence helps a reactor. */
    AETHER_REACTOR("aether_reactor", 1, List.of());

    public final String id;
    public final List<EssenceBonus> bonuses;
    private final int uses;

    Plant(String id, int uses, List<EssenceBonus> bonuses) {
        this.id = id;
        this.uses = uses;
        this.bonuses = bonuses;
    }

    @Nullable
    public Effect effect(@Nullable Essence essence) {
        return EssenceBonus.effect(bonuses, essence);
    }

    /** How many jobs one shard lasts. What a job is, each plant decides. */
    public int uses() {
        return Knob.ESSENCE_DURATION.scale(uses);
    }

    /** The controller. Empty for a plant that is not part of the mod yet. */
    public Optional<Block> block() {
        return BuiltInRegistries.BLOCK.getOptional(Aetherworks.id(id));
    }
}
