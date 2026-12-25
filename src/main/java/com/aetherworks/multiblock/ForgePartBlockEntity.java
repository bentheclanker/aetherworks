package com.aetherworks.multiblock;

import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.network.SharedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Function;

/** Links a port or vent to the controller of its forge. The link is worked out again after loading, so it is not saved. */
public class ForgePartBlockEntity extends BlockEntity implements SharedBlock {
    /** Catches changes nobody reports, such as something placed in the core or a chunk unloading. */
    private static final int CHECK_INTERVAL = 10;

    @Nullable private BlockPos controller;
    private boolean checked;

    public ForgePartBlockEntity(BlockPos pos, BlockState state) {
        super(ForgeContent.PART_BE.get(), pos, state);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, ForgePartBlockEntity part) {
        if (!part.checked || (level.getGameTime() + pos.asLong()) % CHECK_INTERVAL == 0) part.refresh();
    }

    /** Rechecks every other port and vent that could share a forge with the block at pos. A new one checks itself on its first tick. */
    public static void refreshNear(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, -3, -2), pos.offset(2, 3, 2)))
            if (!at.equals(pos) && level.isLoaded(at) && level.getBlockState(at).getBlock() instanceof ForgePartBlock
                    && level.getBlockEntity(at) instanceof ForgePartBlockEntity part) part.refresh();
    }

    private void refresh() {
        // Reports can arrive while this block itself is being removed.
        BlockState state = level.getBlockState(worldPosition);
        if (isRemoved() || !state.is(getBlockState().getBlock())) return;
        checked = true;
        BlockPos found = controller != null && ForgePattern.isPartOf(level, worldPosition, controller) ? controller
                : ForgePattern.findController(level, worldPosition);
        boolean changed = !Objects.equals(found, controller);
        controller = found;
        // Invalidate first: the block update below makes pipes look at this port again.
        if (changed) level.invalidateCapabilities(worldPosition);
        boolean lit = found != null && (!(state.getBlock() instanceof ForgeVentBlock) || level.getBlockState(found).getValue(MachineBlock.LIT));
        if (state.getValue(ForgePartBlock.LIT) != lit) level.setBlock(worldPosition, state.setValue(ForgePartBlock.LIT, lit), Block.UPDATE_ALL);
    }

    /** The controller this part is linked to, or null. */
    @Nullable
    public BlockPos controller() {
        return controller;
    }

    @Nullable
    @Override
    public BlockPos owner() {
        return controller;
    }

    /** One of the controller's handlers, or null unless this is a port in a complete forge. */
    @Nullable
    <T> T view(Function<MachineBlockEntity, T> handler) {
        if (controller == null || getBlockState().getBlock() instanceof ForgeVentBlock || !level.isLoaded(controller)) return null;
        return level.getBlockEntity(controller) instanceof MachineBlockEntity machine ? handler.apply(machine) : null;
    }
}
