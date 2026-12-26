package com.aetherworks.archive.craft;

import com.aetherworks.archive.craft.BlueprintData.Crafting;
import com.aetherworks.config.Knob;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Crafts for the jobs of its archive, one thing at a time. */
public class AssemblerBlockEntity extends MakerBlockEntity {
    public AssemblerBlockEntity(BlockPos pos, BlockState state) {
        super(CraftContent.ASSEMBLER_BE.get(), pos, state);
    }

    @Override
    boolean accepts(@Nullable BlueprintData data) {
        return data instanceof Crafting;
    }

    @Override
    boolean hasUpgrades() {
        return true;
    }

    /** Ticks for one craft. */
    public int time() {
        return Math.max(1, (int) Math.round(Blueprints.CRAFT_TIME / (Knob.CRAFT_SPEED.get() * speed())));
    }
}
