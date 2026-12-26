package com.aetherworks.network;

import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.fluid.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Locale;

/** What a conduit carries. One block holds at most one conduit of each kind. */
public enum PipeKind {
    /** Aether as energy, which moves through {@link CoreEnergy}. */
    POWER("power", 8, 8, 8),
    ITEM("item", 5, 14, 11),
    FLUID("fluid", 11, 2, 5),
    /** Liquid Aether only. */
    AETHER("liquid_aether", 14, 11, 2),
    REDSTONE("redstone", 2, 5, 14);

    /** Property names that mark a block as one that reacts to redstone. */
    private static final List<String> REACTS = List.of("powered", "lit", "open", "triggered", "extended", "enabled", "power");

    public final String id;
    /**
     * Centre of this conduit in a shared block, in pixels. No two kinds have a coordinate in common, on any axis, so conduits
     * never cut through each other, whichever way they go.
     */
    public final float x, y, z;

    PipeKind(String id, int x, int y, int z) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static PipeKind byId(String id) {
        for (PipeKind kind : values()) if (kind.id.equals(id)) return kind;
        return null;
    }

    /** Redstone signals have no speed, so there is only one kind of conduit for them. */
    public boolean hasTiers() {
        return this != REDSTONE;
    }

    public boolean hasFilter() {
        return this == ITEM || this == FLUID;
    }

    public boolean isFluid() {
        return this == FLUID || this == AETHER;
    }

    public boolean carries(FluidStack stack) {
        return this == FLUID || this == AETHER && stack.is(ModFluids.LIQUID_AETHER.source().get());
    }

    public String translationKey() {
        return "conduit.aetherworks." + name().toLowerCase(Locale.ROOT);
    }

    /** Whether a block that is not a conduit can use this kind on that side. Decides where conduits show a connection. */
    public boolean canServe(ServerLevel level, BlockPos pos, Direction side) {
        // Half of a double chest would load the other half to answer.
        if (this != REDSTONE && !PipeNetworks.isWhole(new Place(level, pos, side))) return false;
        return switch (this) {
            case POWER -> level.getCapability(CoreEnergy.BLOCK, pos, side) != null;
            case ITEM -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side) != null;
            case FLUID, AETHER -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side) != null;
            case REDSTONE -> reactsToRedstone(level, pos, level.getBlockState(pos), side);
        };
    }

    private static boolean reactsToRedstone(Level level, BlockPos pos, BlockState state, Direction side) {
        // The game asks which way the wire comes from, seen from the wire.
        if (state.canRedstoneConnectTo(level, pos, side) || state.hasProperty(BlockStateProperties.POWER)) return true;
        for (var property : state.getProperties()) if (REACTS.contains(property.getName())) return true;
        return false;
    }
}
