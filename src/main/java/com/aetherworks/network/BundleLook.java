package com.aetherworks.network;

import com.aetherworks.network.SideSettings.Mode;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Everything that decides how a block of conduits is drawn. Never changes, because chunks are drawn on other threads. */
public record BundleLook(List<Part> parts, @Nullable BlockState facade) {
    public static final ModelProperty<BundleLook> PROPERTY = new ModelProperty<>();

    /** The numbers have one bit for each side. Modes are only for sides in ends. */
    public record Part(PipeKind kind, ConduitTier tier, int links, int ends, int plates, List<Mode> modes) {
        public boolean arm(Direction side) {
            return has(links | ends, side);
        }
    }

    public boolean alone() {
        return parts.size() == 1;
    }

    public static boolean has(int sides, Direction side) {
        return (sides & 1 << side.ordinal()) != 0;
    }
}
