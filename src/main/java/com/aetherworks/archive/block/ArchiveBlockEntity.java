package com.aetherworks.archive.block;

import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveDevice;
import com.aetherworks.archive.ArchiveNet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/** What all devices of an archive share. It tells the network when it comes and goes. */
public abstract class ArchiveBlockEntity extends BlockEntity implements ArchiveDevice {
    /** Register this as the energy capability of a device, so that conduits show an arm to it. The Heart pays for its power. */
    public static final IEnergyStorage NO_ENERGY = new EnergyStorage(0, 0, 0);

    @Nullable private Archive archive;

    protected ArchiveBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Its archive, or null if there is none or it is not online. */
    @Nullable
    public final Archive archive() {
        return archive != null && archive.online() ? archive : null;
    }

    /** The Heart that it is joined to, whether that is online or not. Null on a device without one. */
    @Nullable
    final HeartBlockEntity heart() {
        return archive instanceof HeartBlockEntity heart ? heart : null;
    }

    @Override
    public final void connect(@Nullable Archive archive) {
        if (this.archive == archive) return;
        Archive before = this.archive;
        this.archive = archive;
        connected(before, archive);
    }

    /** Called after it changed to another archive, or to none. A place to move listeners. */
    protected void connected(@Nullable Archive before, @Nullable Archive now) {}

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) ArchiveNet.changed(server, worldPosition);
    }

    /** Also called when its chunk unloads. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!(level instanceof ServerLevel server)) return;
        connect(null);
        ArchiveNet.changed(server, worldPosition);
    }
}
