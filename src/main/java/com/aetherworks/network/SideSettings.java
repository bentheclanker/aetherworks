package com.aetherworks.network;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

import java.util.Arrays;
import java.util.Locale;

/** Everything a player can choose for one side of one conduit. */
public final class SideSettings {
    public static final int FILTER_SLOTS = 9, COLOURS = 16, MAX_PRIORITY = 9;

    /** What the conduit does with the block on that side. Saved by position, so new values go at the end. */
    public enum Mode {
        INSERT, EXTRACT, OFF, BOTH;

        public boolean inserts() {
            return this == INSERT || this == BOTH;
        }

        public boolean extracts() {
            return this == EXTRACT || this == BOTH;
        }

        /** Reading and sending the same signal would keep it on forever, so redstone has no BOTH. */
        public Mode next(PipeKind kind) {
            return switch (this) {
                case INSERT -> EXTRACT;
                case EXTRACT -> kind == PipeKind.REDSTONE ? OFF : BOTH;
                case BOTH -> OFF;
                case OFF -> INSERT;
            };
        }

        public Component text(PipeKind kind) {
            String key = name().toLowerCase(Locale.ROOT);
            return Component.translatable("message.aetherworks.pipe_mode." + (kind == PipeKind.REDSTONE && this != OFF ? "signal_" : "") + key);
        }
    }

    /** When the side works. Saved by position. */
    public enum Control {
        ALWAYS, WITH_SIGNAL, WITHOUT_SIGNAL;

        public Component text() {
            return Component.translatable("gui.aetherworks.conduit.control." + name().toLowerCase(Locale.ROOT));
        }
    }

    public Mode mode = Mode.INSERT;
    public int priority;
    /** Goods only travel between sides of the same colour. Uses the numbers of vanilla's dyes. */
    public int channel;
    public Control control = Control.ALWAYS;
    /** Which colour of a redstone conduit in the same block counts as a signal for control. */
    public int signal;
    /** The filter lists what may not pass, instead of what may. */
    public boolean deny;
    /** The filter also compares names, enchantments and other details. */
    public boolean exact;
    public final ItemStack[] filter = new ItemStack[FILTER_SLOTS];

    SideSettings() {
        Arrays.fill(filter, ItemStack.EMPTY);
    }

    public boolean hasFilter() {
        for (ItemStack sample : filter) if (!sample.isEmpty()) return true;
        return false;
    }

    public boolean allows(ItemStack stack) {
        if (!hasFilter()) return true;
        for (ItemStack sample : filter)
            if (!sample.isEmpty() && (exact ? ItemStack.isSameItemSameComponents(sample, stack) : ItemStack.isSameItem(sample, stack))) return !deny;
        return deny;
    }

    public boolean allows(FluidStack stack) {
        if (!hasFilter()) return true;
        for (ItemStack sample : filter) {
            FluidStack fluid = sample.isEmpty() ? FluidStack.EMPTY : FluidUtil.getFluidContained(sample).orElse(FluidStack.EMPTY);
            if (!fluid.isEmpty() && (exact ? FluidStack.isSameFluidSameComponents(fluid, stack) : FluidStack.isSameFluid(fluid, stack))) return !deny;
        }
        return deny;
    }

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putByte("Mode", (byte) mode.ordinal());
        tag.putByte("Priority", (byte) priority);
        tag.putByte("Channel", (byte) channel);
        tag.putByte("Control", (byte) control.ordinal());
        tag.putByte("Signal", (byte) signal);
        tag.putBoolean("Deny", deny);
        tag.putBoolean("Exact", exact);
        if (hasFilter()) {
            ListTag list = new ListTag();
            for (ItemStack sample : filter) list.add(sample.saveOptional(registries));
            tag.put("Filter", list);
        }
        return tag;
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        mode = Mode.values()[Math.floorMod(tag.getByte("Mode"), Mode.values().length)];
        priority = Math.clamp(tag.getByte("Priority"), 0, MAX_PRIORITY);
        channel = tag.getByte("Channel") & COLOURS - 1;
        control = Control.values()[Math.floorMod(tag.getByte("Control"), Control.values().length)];
        signal = tag.getByte("Signal") & COLOURS - 1;
        deny = tag.getBoolean("Deny");
        exact = tag.getBoolean("Exact");
        loadFilter(tag.getList("Filter", Tag.TAG_COMPOUND), registries);
    }

    private void loadFilter(ListTag list, HolderLookup.Provider registries) {
        for (int i = 0; i < FILTER_SLOTS; i++) filter[i] = i < list.size() ? ItemStack.parseOptional(registries, list.getCompound(i)) : ItemStack.EMPTY;
    }
}
