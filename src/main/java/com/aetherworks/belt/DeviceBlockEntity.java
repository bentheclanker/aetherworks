package com.aetherworks.belt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A splitter or sorter: half a belt that leads to its middle, where each pile is given to one of three exits. */
public class DeviceBlockEntity extends BeltBlockEntity implements GhostHolder {
    /** Left, front and right, seen in the direction of travel. */
    public static final int LEFT = 0, FRONT = 1, RIGHT = 2, EXITS = 3, SAMPLES = 6;
    private static final int[] SPLITTER_ORDER = {FRONT, LEFT, RIGHT};

    private final Outlet[] outlets = new Outlet[EXITS];
    /** The exit that comes first next time. */
    private int turn;
    /** Splitter: the other exits only get what the front refuses. */
    boolean frontFirst;
    private final GhostSlots samples = new GhostSlots(EXITS * SAMPLES);
    /** Sorter: exits for everything that has no exit of its own. */
    public final boolean[] rest = {false, true, false};

    public DeviceBlockEntity(BlockPos pos, BlockState state) {
        super(BeltContent.DEVICE_BE.get(), pos, state);
    }

    @Override
    boolean isDevice() {
        return true;
    }

    private boolean sorts() {
        return ((BeltDeviceBlock) getBlockState().getBlock()).sorts;
    }

    static Direction direction(Direction facing, int exit) {
        return switch (exit) {
            case LEFT -> facing.getCounterClockWise();
            case RIGHT -> facing.getClockWise();
            default -> facing;
        };
    }

    private Outlet outlet(int exit) {
        if (outlets[exit] == null) outlets[exit] = new Outlet(engine, worldPosition, direction(facing(), exit), 0, false, this);
        return outlets[exit];
    }

    @Override
    void closeOutlets() {
        super.closeOutlets();
        // Called by the constructor of the class above before there are any.
        if (outlets != null) for (int i = 0; i < EXITS; i++) {
            if (outlets[i] != null) outlets[i].close();
            outlets[i] = null;
        }
    }

    @Override
    void releaseTargets() {
        for (Outlet outlet : outlets) if (outlet != null && outlet.belt != null) engine.stir(outlet.belt);
    }

    @Override
    boolean facesInventory() {
        for (int i = 0; i < EXITS; i++) if (outlet(i).worthAsking()) return true;
        return false;
    }

    @Override
    boolean handOn(Pile pile) {
        return sorts() ? sort(pile) : split(pile);
    }

    private boolean split(Pile pile) {
        if (frontFirst && outlet(FRONT).offer(pile, this)) return true;
        for (int i = 0; i < EXITS; i++) {
            int place = (turn + i) % EXITS, exit = SPLITTER_ORDER[place];
            if (frontFirst && exit == FRONT || !outlet(exit).offer(pile, this)) continue;
            turn = (place + 1) % EXITS;
            return true;
        }
        return false;
    }

    /** An exit that wants the item and is blocked makes it wait, so nothing ever goes to the wrong place. */
    private boolean sort(Pile pile) {
        boolean wanted = false;
        for (int exit = 0; exit < EXITS; exit++) wanted |= wants(exit, pile);
        for (int i = 0; i < EXITS; i++) {
            int exit = (turn + i) % EXITS;
            if (!(wanted ? wants(exit, pile) : rest[exit]) || !outlet(exit).offer(pile, this)) continue;
            turn = (exit + 1) % EXITS;
            return true;
        }
        return false;
    }

    private boolean wants(int exit, Pile pile) {
        return samples.contains(pile.stack, exit * SAMPLES, SAMPLES);
    }

    @Override
    public GhostSlots samples() {
        return samples;
    }

    @Override
    public void settingsChanged() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        if (engine == null) return;
        // It may be waiting for an exit that it does not want any more. That belt must not keep a gap for it.
        for (Outlet outlet : outlets) if (outlet != null && outlet.belt != null) outlet.belt.forget(this);
        releaseTargets();
        engine.nudge(worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putByte("Turn", (byte) turn);
        tag.putBoolean("FrontFirst", frontFirst);
        tag.putByte("Rest", (byte) ((rest[0] ? 1 : 0) | (rest[1] ? 2 : 0) | (rest[2] ? 4 : 0)));
        samples.save(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        turn = Math.floorMod(tag.getByte("Turn"), EXITS);
        frontFirst = tag.getBoolean("FrontFirst");
        if (tag.contains("Rest")) for (int i = 0; i < EXITS; i++) rest[i] = (tag.getByte("Rest") & 1 << i) != 0;
        samples.load(tag, registries);
    }
}
