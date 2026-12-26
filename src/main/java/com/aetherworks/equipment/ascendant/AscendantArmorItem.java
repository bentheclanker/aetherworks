package com.aetherworks.equipment.ascendant;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.List;

/** A piece of the last armour. It never wears out. Without aether it is only armour. */
public final class AscendantArmorItem extends ArmorItem implements Charge.Holder {
    public static final int CAPACITY = 2_000_000;

    public AscendantArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public int capacity() {
        return CAPACITY;
    }

    public static int worn(LivingEntity wearer) {
        int worn = 0;
        for (ItemStack piece : wearer.getArmorSlots()) if (piece.getItem() instanceof AscendantArmorItem) worn++;
        return worn;
    }

    /** Whether all four pieces are worn and none of them is empty. */
    public static boolean isSetCharged(LivingEntity wearer) {
        int charged = 0;
        for (ItemStack piece : wearer.getArmorSlots()) if (piece.getItem() instanceof AscendantArmorItem && Charge.stored(piece) > 0) charged++;
        return charged == 4;
    }

    /** How full the emptiest piece is, from 0 to 1. Flight ends with it. */
    public static float lowestShare(LivingEntity wearer) {
        float lowest = 1;
        for (ItemStack piece : wearer.getArmorSlots()) lowest = Math.min(lowest, Charge.share(piece));
        return lowest;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Charge.tooltip(stack, lines);
        for (Power power : Power.values()) {
            if (!power.isOn(stack) || power == Power.FLIGHT) continue;
            Component text = AscendantContent.tooltip("power." + power.id());
            lines.add(power.isSwitchedOff(stack) ? AscendantContent.tooltip("off", text).withStyle(ChatFormatting.DARK_GRAY) : text.copy().withStyle(ChatFormatting.GRAY));
        }
        lines.add(AscendantContent.tooltip("set").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    // ---- Enchanting. The game asks for durability, which this has not. ----

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return AscendantContent.isEnchantable(stack);
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return super.supportsEnchantment(stack, enchantment) && AscendantContent.isUseful(enchantment);
    }

    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Charge.barWidth(stack); }
    @Override public int getBarColor(ItemStack stack) { return Charge.barColour(stack); }
}
