package com.aetherworks.archive;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A memory crystal for items or fluids. It works inside an Archive Shelf. */
public class CellItem extends Item {
    public final boolean fluid;
    /** Items or mB. */
    public final long capacity;
    /** Most different items or fluids. */
    public final int kinds;
    /** Aether in each tick. */
    public final int upkeep;

    public CellItem(boolean fluid, long capacity, int kinds, int upkeep, Properties properties) {
        super(properties);
        this.fluid = fluid;
        this.capacity = capacity;
        this.kinds = kinds;
        this.upkeep = upkeep;
    }

    /** Null while it was never used. */
    @Nullable
    public static CellLink link(ItemStack stack) {
        return stack.get(ArchiveContent.CELL_LINK.get());
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        CellLink link = link(stack);
        return link != null && link.amount() > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        CellLink link = link(stack);
        return link == null ? 0 : Mth.clamp((int) Math.ceil(13.0 * link.amount() / capacity), 1, 13);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        CellLink link = link(stack);
        return link != null && link.amount() >= capacity ? 0xE0603A : 0x4FE3D0;
    }

    /** A used one stays until someone picks it up. */
    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return link(stack) == null ? super.getEntityLifespan(stack, level) : Integer.MAX_VALUE;
    }

    /** Explosions and cacti do not break a used one. */
    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return link(stack) == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
}
