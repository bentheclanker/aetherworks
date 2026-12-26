package com.aetherworks.archive.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Clearable;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.BlockState;

/** An Archive Desk with a crafting grid and a place to write blueprints. What lies in them stays when the window closes. */
public class CraftingDeskBlockEntity extends DeskBlockEntity implements Clearable {
    static final int BLANK = 0, WRITTEN = 1;

    private final DeskGrid grid = new DeskGrid(this::setChanged);
    private final SimpleContainer blueprints = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            CraftingDeskBlockEntity.this.setChanged();
        }
    };
    private boolean substitutes;

    public CraftingDeskBlockEntity(BlockPos pos, BlockState state) {
        super(DeskContent.CRAFTING_DESK_BE.get(), pos, state);
    }

    public DeskGrid grid() {
        return grid;
    }

    /** Blank ones, then the written one. */
    public SimpleContainer blueprints() {
        return blueprints;
    }

    /** Whether the grid may be filled with other things that the recipe accepts. */
    public boolean substitutes() {
        return substitutes;
    }

    void setSubstitutes(boolean substitutes) {
        this.substitutes = substitutes;
        setChanged();
    }

    @Override
    TerminalMenu menu(int id, Inventory inventory) {
        return new CraftingDeskMenu(id, inventory, this);
    }

    void dropContents() {
        Containers.dropContents(level, worldPosition, grid);
        Containers.dropContents(level, worldPosition, blueprints);
        // An open window must not find them again.
        clearContent();
    }

    @Override
    public void clearContent() {
        grid.clearContent();
        blueprints.clearContent();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Grid", grid.save(registries));
        tag.put("Blueprints", ContainerHelper.saveAllItems(new CompoundTag(), blueprints.getItems(), registries));
        tag.putBoolean("Substitutes", substitutes);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        grid.load(tag.getCompound("Grid"), registries);
        blueprints.getItems().clear();
        ContainerHelper.loadAllItems(tag.getCompound("Blueprints"), blueprints.getItems(), registries);
        substitutes = tag.getBoolean("Substitutes");
    }
}
