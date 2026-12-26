package com.aetherworks.archive.craft;

import com.aetherworks.archive.craft.BlueprintData.Processing;
import com.aetherworks.archive.craft.Target.Way;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

/** Knows machines, beside it or over conduits, and the blueprints for them. The jobs use it to bring things there and back. */
public class ForemanBlockEntity extends MakerBlockEntity {
    public static final int MAX_SETS = 16;
    public static final int FEWER = MakerMenu.OWN, MORE = MakerMenu.OWN + 1;

    /** Sets that may be in one machine at once. */
    private int sets = 1;
    private Map<GlobalPos, Target> targets = Map.of();
    private int foundAt = Integer.MIN_VALUE / 2;
    /** When the conduits at a side have brought everything where it goes, for items and for fluids. */
    private final Map<Direction, Integer> itemsBusy = new EnumMap<>(Direction.class), fluidsBusy = new EnumMap<>(Direction.class);

    public ForemanBlockEntity(BlockPos pos, BlockState state) {
        super(CraftContent.FOREMAN_BE.get(), pos, state);
    }

    @Override
    boolean accepts(@Nullable BlueprintData data) {
        return data instanceof Processing;
    }

    public int sets() {
        return sets;
    }

    @Override
    void press(int button) {
        sets = Math.clamp(sets + (button == MORE ? 1 : -1), 1, MAX_SETS);
        setChanged();
    }

    // ---- Machines ----

    /** Looks at the conduits at most once a tick, and only while there is work. */
    private void find() {
        int now = level.getServer().getTickCount();
        if (now == foundAt) return;
        foundAt = now;
        targets = Target.around((ServerLevel) level, worldPosition);
    }

    Collection<Target> targets() {
        find();
        return targets.values();
    }

    @Nullable
    Target target(GlobalPos place) {
        find();
        return targets.get(place);
    }

    /** Machines that it could work with, for its window. */
    int machines() {
        int count = 0;
        for (Target target : targets()) if (target.isLoaded() && target.isMachine()) count++;
        return count;
    }

    private Map<Direction, Integer> busy(boolean fluid) {
        return fluid ? fluidsBusy : itemsBusy;
    }

    /** Whether the conduits to a machine have caught up. Blocks that touch need no time. */
    boolean isFree(Target target, int now) {
        for (Way way : target.ways()) {
            if (way.kind() == null) continue;
            int until = busy(way.kind().isFluid()).getOrDefault(way.side(), now);
            if (until > now && until - now <= Way.MAX_DELAY) return false;
        }
        return true;
    }

    void sent(Way way, long amount, boolean fluid, int now) {
        int delay = way.delay(amount, fluid);
        if (delay > 0) busy(fluid).merge(way.side(), now + delay, Math::max);
    }

    // ---- Saving ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putByte("Sets", (byte) sets);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sets = Math.clamp(tag.getByte("Sets"), 1, MAX_SETS);
    }
}
