package com.aetherworks.equipment;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** A metal's five tools and four pieces of armour. */
public enum GearSet implements Tier {
    /** Between iron and diamond. Mines what iron mines, so obsidian still needs something better. */
    STEEL(AetherMaterial.STEEL, BlockTags.INCORRECT_FOR_IRON_TOOL, 750, 7f, 2.5f, 12, -3.1f, -1f, 22, 2, 7, 5, 3, 1f, 0f),
    /** Slightly above diamond and below netherite. Mines what diamond mines. */
    VOIDSTEEL(AetherMaterial.VOIDSTEEL, BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1800, 8.5f, 3.5f, 14, -3f, 0f, 35, 3, 8, 6, 3, 2.5f, 0.05f),
    /** A little better than netherite. Mines what netherite mines. */
    MURKSTEEL(AetherMaterial.MURKSTEEL, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2400, 9.5f, 4f, 15, -3f, 0f, 40, 4, 9, 7, 4, 3.5f, 0.1f);

    static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Aetherworks.MODID);

    public final AetherMaterial material;
    private final TagKey<Block> incorrectBlocks;
    private final int uses, enchantmentValue;
    private final float speed, damage;
    private final int armorDurability;
    private final Map<ArmorItem.Type, Integer> defense;
    private final float toughness, knockbackResistance, axeSpeed, hoeSpeed;

    private DeferredHolder<ArmorMaterial, ArmorMaterial> armorMaterial;
    public DeferredItem<Item> sword, pickaxe, axe, shovel, hoe, helmet, chestplate, leggings, boots;

    GearSet(AetherMaterial material, TagKey<Block> incorrectBlocks, int uses, float speed, float damage, int enchantmentValue, float axeSpeed, float hoeSpeed,
            int armorDurability, int head, int chest, int legs, int feet, float toughness, float knockbackResistance) {
        this.material = material;
        this.incorrectBlocks = incorrectBlocks;
        this.uses = uses;
        this.speed = speed;
        this.damage = damage;
        this.enchantmentValue = enchantmentValue;
        this.axeSpeed = axeSpeed;
        this.hoeSpeed = hoeSpeed;
        this.armorDurability = armorDurability;
        this.defense = Map.of(ArmorItem.Type.HELMET, head, ArmorItem.Type.CHESTPLATE, chest, ArmorItem.Type.LEGGINGS, legs, ArmorItem.Type.BOOTS, feet, ArmorItem.Type.BODY, chest);
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
    }

    static void registerAll() {
        for (GearSet set : values()) set.registerItems();
    }

    private void registerItems() {
        String id = material.id;
        armorMaterial = ARMOR_MATERIALS.register(id, () -> new ArmorMaterial(defense, enchantmentValue, SoundEvents.ARMOR_EQUIP_IRON,
                this::getRepairIngredient, List.of(new ArmorMaterial.Layer(Aetherworks.id(id))), toughness, knockbackResistance));
        sword = item("sword", p -> new SwordItem(this, p.attributes(SwordItem.createAttributes(this, 3, -2.4f))));
        pickaxe = item("pickaxe", p -> new PickaxeItem(this, p.attributes(DiggerItem.createAttributes(this, 1f, -2.8f))));
        axe = item("axe", p -> new AxeItem(this, p.attributes(DiggerItem.createAttributes(this, 5.5f, axeSpeed))));
        shovel = item("shovel", p -> new ShovelItem(this, p.attributes(DiggerItem.createAttributes(this, 1.5f, -3f))));
        hoe = item("hoe", p -> new HoeItem(this, p.attributes(DiggerItem.createAttributes(this, -damage, hoeSpeed))));
        helmet = armor("helmet", ArmorItem.Type.HELMET);
        chestplate = armor("chestplate", ArmorItem.Type.CHESTPLATE);
        leggings = armor("leggings", ArmorItem.Type.LEGGINGS);
        boots = armor("boots", ArmorItem.Type.BOOTS);
    }

    private DeferredItem<Item> item(String suffix, java.util.function.Function<Item.Properties, Item> factory) {
        return ModItems.ITEMS.registerItem(material.id + "_" + suffix, factory);
    }

    private DeferredItem<Item> armor(String suffix, ArmorItem.Type type) {
        return item(suffix, p -> new ArmorItem(armorMaterial, type, p.durability(type.getDurability(armorDurability))));
    }

    public Stream<DeferredItem<Item>> tools() {
        return Stream.of(sword, pickaxe, axe, shovel, hoe);
    }

    public Stream<DeferredItem<Item>> armor() {
        return Stream.of(helmet, chestplate, leggings, boots);
    }

    /** Whether the stack is a tool or weapon of this metal. */
    public boolean isTool(ItemStack stack) {
        return stack != null && stack.getItem() instanceof TieredItem tiered && tiered.getTier() == this;
    }

    public boolean isArmor(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem armor && armor.getMaterial().is(armorMaterial.getId());
    }

    public boolean isFullyWornBy(LivingEntity entity) {
        int worn = 0;
        for (ItemStack stack : entity.getArmorSlots()) if (isArmor(stack)) worn++;
        return worn == 4;
    }

    @Override public int getUses() { return uses; }
    @Override public float getSpeed() { return speed; }
    @Override public float getAttackDamageBonus() { return damage; }
    @Override public TagKey<Block> getIncorrectBlocksForDrops() { return incorrectBlocks; }
    @Override public int getEnchantmentValue() { return enchantmentValue; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(Form.INGOT.itemTag(material)); }
}
