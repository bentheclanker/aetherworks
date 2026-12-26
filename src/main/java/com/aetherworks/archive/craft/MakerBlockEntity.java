package com.aetherworks.archive.craft;

import com.aetherworks.archive.Archive;
import com.aetherworks.archive.Provider;
import com.aetherworks.archive.block.ArchiveBlockEntity;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.StructureIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** What Foreman and Assembler share: blueprints, priority and a redstone switch. Nothing that a job uses is ever in them. */
public abstract class MakerBlockEntity extends ArchiveBlockEntity implements Provider, Clearable {
    public static final int SLOTS = 9, MAX_PRIORITY = 9, UPKEEP = 2;
    /** Ticks for which it looks busy after it did something. */
    private static final int SHOWN = 20;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return accepts(Blueprints.data(stack)); }
        @Override public int getSlotLimit(int slot) { return 1; }

        @Override
        protected void onContentsChanged(int slot) {
            known = null;
            setChanged();
            if (archive() != null && archive().jobs() instanceof JobData jobs) jobs.waysChanged();
        }
    };
    private final ItemStackHandler upgrades = new ItemStackHandler(1) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return hasUpgrades() && stack.is(ModItems.SPEED_UPGRADE.get()); }
        @Override public int getSlotLimit(int slot) { return Upgrades.PER_SLOT; }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private int priority;
    private Control control = Control.ALWAYS;
    private int shownUntil;

    /** Blueprints that work with the recipes of that manager. Null after a change. */
    @Nullable private List<BlueprintData> known;
    @Nullable private RecipeManager knownFrom;

    protected MakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Whether it can work with that blueprint. Null is a blank one. */
    abstract boolean accepts(@Nullable BlueprintData data);

    boolean hasUpgrades() {
        return false;
    }

    public ItemStackHandler items() {
        return items;
    }

    public ItemStackHandler upgrades() {
        return upgrades;
    }

    int speed() {
        return 1 << Math.min(Upgrades.PER_SLOT, upgrades.getStackInSlot(0).getCount());
    }

    // ---- What the archive asks ----

    @Override
    public Provider provider() {
        return this;
    }

    @Override
    public List<BlueprintData> blueprints() {
        if (known == null || knownFrom != level.getRecipeManager()) {
            knownFrom = level.getRecipeManager();
            List<BlueprintData> list = new ArrayList<>();
            for (int slot = 0; slot < SLOTS; slot++) {
                BlueprintData data = Blueprints.data(items.getStackInSlot(slot));
                if (data != null && Blueprints.work(level, data) != null) list.add(data);
            }
            known = List.copyOf(list);
        }
        return known;
    }

    /** One bit for each slot with a blueprint whose recipe is gone. */
    int broken() {
        int bits = 0;
        for (int slot = 0; slot < SLOTS; slot++) {
            BlueprintData data = Blueprints.data(items.getStackInSlot(slot));
            if (data != null && Blueprints.work(level, data) == null) bits |= 1 << slot;
        }
        return bits;
    }

    @Override
    public int priority() {
        return priority;
    }

    @Override
    public GlobalPos position() {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    @Override
    public boolean available() {
        return !isRemoved() && archive() != null && isSwitchedOn();
    }

    /** A signal can come through a block beside it, so from two blocks away. Asking for it must not load a chunk. */
    private boolean isSwitchedOn() {
        return control == Control.ALWAYS || StructureIndex.isReady(level, new BoundingBox(worldPosition).inflatedBy(2)) && level.hasNeighborSignal(worldPosition) == (control == Control.WITH_SIGNAL);
    }

    @Override
    public int upkeep() {
        return UPKEEP;
    }

    // ---- Looks ----

    /** Lights up for a moment. */
    void show(int now) {
        shownUntil = now + SHOWN;
        light(true);
    }

    void serverTick() {
        if (getBlockState().getValue(MakerBlock.LIT) && level.getServer().getTickCount() > shownUntil) light(false);
    }

    private void light(boolean lit) {
        if (!isRemoved() && getBlockState().getValue(MakerBlock.LIT) != lit) level.setBlock(worldPosition, getBlockState().setValue(MakerBlock.LIT, lit), Block.UPDATE_CLIENTS);
    }

    // ---- Settings, lifecycle and saving ----

    void setPriority(int value) {
        priority = Math.clamp(value, -MAX_PRIORITY, MAX_PRIORITY);
        setChanged();
    }

    public Control control() {
        return control;
    }

    void nextControl() {
        control = Control.values()[(control.ordinal() + 1) % Control.values().length];
        setChanged();
    }

    /** Buttons that only one of them has. */
    void press(int button) {}

    void dropContents() {
        for (ItemStackHandler handler : List.of(items, upgrades)) for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            handler.setStackInSlot(slot, ItemStack.EMPTY);
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
        }
    }

    @Override
    public void clearContent() {
        for (int slot = 0; slot < SLOTS; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
        upgrades.setStackInSlot(0, ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Blueprints", items.serializeNBT(registries));
        tag.put("Upgrades", upgrades.serializeNBT(registries));
        tag.putByte("Priority", (byte) priority);
        tag.putByte("Control", (byte) control.ordinal());
    }

    private static void load(ItemStackHandler handler, CompoundTag tag, int size, HolderLookup.Provider registries) {
        CompoundTag saved = tag.copy();
        saved.putInt("Size", size);
        handler.deserializeNBT(registries, saved);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        load(items, tag.getCompound("Blueprints"), SLOTS, registries);
        load(upgrades, tag.getCompound("Upgrades"), 1, registries);
        priority = Math.clamp(tag.getByte("Priority"), -MAX_PRIORITY, MAX_PRIORITY);
        control = Control.values()[Math.floorMod(tag.getByte("Control"), Control.values().length)];
        known = null;
    }
}
