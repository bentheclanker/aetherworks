package com.aetherworks.archive.craft;

import com.aetherworks.archive.Provider;
import com.aetherworks.archive.block.ArchiveBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Lets its archive work on one more job at the same time. It is a provider without blueprints, so that the jobs can count it. */
public class PlanningCoreBlockEntity extends ArchiveBlockEntity implements Provider {
    public static final int UPKEEP = 5;

    public PlanningCoreBlockEntity(BlockPos pos, BlockState state) {
        super(CraftContent.PLANNING_CORE_BE.get(), pos, state);
    }

    @Override
    public int upkeep() {
        return UPKEEP;
    }

    @Override
    public Provider provider() {
        return this;
    }

    @Override
    public List<BlueprintData> blueprints() {
        return List.of();
    }

    @Override
    public GlobalPos position() {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    @Override
    public boolean available() {
        return !isRemoved() && archive() != null;
    }
}
