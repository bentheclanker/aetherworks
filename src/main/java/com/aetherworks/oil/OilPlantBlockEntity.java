package com.aetherworks.oil;

import com.aetherworks.corruption.Corruption;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.structure.Plant;
import com.aetherworks.structure.PlantBlockEntity;
import com.aetherworks.structure.PortMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/** What the pumpjack and the refinery have in common: a status for the screen, essence that lasts for a time, and corruption that is saved up. */
public abstract class OilPlantBlockEntity extends PlantBlockEntity {
    /** Working time that one use of an essence lasts. */
    public static final int ESSENCE_TICKS = 600;

    /** Why a plant does or does not work. Sent by number. */
    public enum Status {
        NOT_FORMED, NO_OIL, NO_PIPE, NO_AETHER, FULL, DRILLING, PUMPING, TOO_FEW_TRAYS, NO_CRUDE, REFINING;

        public Component text() {
            return Component.translatable("gui.aetherworks.oil.status." + name().toLowerCase(Locale.ROOT));
        }

        public boolean good() {
            return this == DRILLING || this == PUMPING || this == REFINING;
        }
    }

    private Status status = Status.NOT_FORMED;
    private int essenceTicks;
    /** Corruption caused but not yet released. Small amounts are not worth changing a chunk for. */
    private float soot;

    protected OilPlantBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Plant plant, int aether, int ownSlots) {
        super(type, pos, state, plant, aether, ownSlots);
    }

    /** Every tank, always in the same order. The screens go by it. */
    @Override
    public abstract List<FluidTank> tanks();

    /** Own slots that pipes may empty. The others can only be filled. */
    protected abstract boolean isOutput(int slot);

    /** Numbers for the screen, each from 0 to 65535. */
    public abstract int menuData(int index);

    public abstract int menuDataCount();

    public Status status() {
        return formed() ? status : Status.NOT_FORMED;
    }

    /** Remembers the reason and returns whether that counts as work. */
    protected boolean status(Status status) {
        this.status = status;
        return status.good();
    }

    /** Call once for each tick of work. A use of the essence lasts for {@link #ESSENCE_TICKS} of them, and is only started if it helps. */
    protected void useEssence(Predicate<Effect> helps) {
        if (essenceTicks > 0) {
            essenceTicks--;
            return;
        }
        essence.endJob();
        Effect next = essence.next();
        if (next != null && helps.test(next) && essence.use()) essenceTicks = ESSENCE_TICKS - 1;
    }

    protected void pollute(ServerLevel level, float corruption) {
        soot += cleaned(corruption);
        if (soot < 0.5f) return;
        Corruption.add(level, worldPosition, soot);
        soot = 0;
    }

    // ---- Ports ----

    @Override
    public IItemHandler items(PortMode mode, Direction side) {
        return new IItemHandler() {
            @Override public int getSlots() { return ownSlots; }
            @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return isOutput(slot) ? stack : items.insertItem(slot, stack, simulate); }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return isOutput(slot) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return !isOutput(slot) && items.isItemValid(slot, stack); }
        };
    }

    @Override
    public IEnergyStorage energy(PortMode mode, Direction side) {
        return energy.view(true, false);
    }

    // ---- Saving ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("EssenceTicks", essenceTicks);
        tag.putFloat("Soot", soot);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        essenceTicks = tag.getInt("EssenceTicks");
        soot = tag.getFloat("Soot");
    }
}
