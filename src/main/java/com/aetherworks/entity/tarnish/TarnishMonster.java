package com.aetherworks.entity.tarnish;

import com.aetherworks.config.Knob;
import com.aetherworks.entity.MobScaling;
import net.minecraft.core.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

/** What the hostile creatures of the Tarnish have in common. */
abstract class TarnishMonster extends Monster {
    TarnishMonster(EntityType<? extends TarnishMonster> type, Level level) {
        super(type, level);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        MobScaling.apply(this, Knob.MOB_HEALTH, Knob.MOB_DAMAGE);
    }

    /** Those that belong to a ruin wait there for the first visitor. */
    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData group) {
        if (reason == MobSpawnType.STRUCTURE) setPersistenceRequired();
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    /** The sky of the Tarnish always gives some light. */
    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 0;
    }
}
