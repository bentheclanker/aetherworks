package com.aetherworks.equipment.ascendant;

import com.aetherworks.Aetherworks;
import com.aetherworks.compat.curios.CuriosHooks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Armour, staff, tool and ring of the last tier. */
public final class AscendantContent {
    public static final int ENCHANTABILITY = 18;
    /** An Aether Battery gives less than this anyway. */
    private static final int CHARGE_RATE = 20_000;
    /** Advancement for the first flight. */
    public static final String OFF_THE_GROUND = "off_the_ground";

    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Aetherworks.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Aetherworks.MODID);

    private static final DeferredHolder<ArmorMaterial, ArmorMaterial> ARMOR = ARMOR_MATERIALS.register("ascendant", () -> new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET, 4, ArmorItem.Type.CHESTPLATE, 9, ArmorItem.Type.LEGGINGS, 7, ArmorItem.Type.BOOTS, 4, ArmorItem.Type.BODY, 9), ENCHANTABILITY,
            SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(Form.INGOT.itemTag(AetherMaterial.ASCENDIUM)), List.of(new ArmorMaterial.Layer(Aetherworks.id("ascendant"))), 4, 0.15f));

    public static final DeferredItem<AscendantArmorItem> CROWN = armour("crown", ArmorItem.Type.HELMET), PLATE = armour("plate", ArmorItem.Type.CHESTPLATE),
            GREAVES = armour("greaves", ArmorItem.Type.LEGGINGS), BOOTS = armour("boots", ArmorItem.Type.BOOTS);
    public static final DeferredItem<AscendantStaffItem> STAFF = ModItems.ITEMS.registerItem("ascendant_staff", AscendantStaffItem::new, properties());
    public static final DeferredItem<AscendantToolItem> TOOL = ModItems.ITEMS.registerItem("ascendant_tool", AscendantToolItem::new, properties());
    public static final DeferredItem<AetherRingItem> RING = ModItems.ITEMS.registerItem("aether_ring", AetherRingItem::new, properties());

    /** On gear that was made with axiomite. */
    public static final Supplier<DataComponentType<Boolean>> EVERFULL = ModContent.COMPONENTS.registerComponentType("everfull",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    /** Powers that are switched off, one bit for each {@link Power}. */
    static final Supplier<DataComponentType<Integer>> POWERS_OFF = ModContent.COMPONENTS.registerComponentType("powers_off",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** Set while a staff fires its beam, a tool digs single blocks or a ring is off. */
    private static final Supplier<DataComponentType<Boolean>> ALTERNATE = ModContent.COMPONENTS.registerComponentType("alternate_mode",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    static final Supplier<AttachmentType<WearerState>> STATE = ATTACHMENTS.register("ascendant_wearer",
            () -> AttachmentType.builder(() -> new WearerState()).serialize(WearerState.CODEC, state -> state.landing || state.heartReady > 0).build());

    public static final Supplier<RecipeSerializer<EverfullRecipe>> EVERFULL_RECIPE = ModContent.RECIPE_SERIALIZERS.register("everfull", () -> new SimpleCraftingRecipeSerializer<>(EverfullRecipe::new));
    static final Supplier<RecipeSerializer<StaffRecipe>> STAFF_RECIPE = ModContent.RECIPE_SERIALIZERS.register("ascendant_staff", StaffRecipe.Serializer::new);

    private static Item.Properties properties() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant();
    }

    private static DeferredItem<AscendantArmorItem> armour(String id, ArmorItem.Type type) {
        return ModItems.ITEMS.registerItem("ascendant_" + id, p -> new AscendantArmorItem(ARMOR, type, p), properties());
    }

    /** Called from the mod constructor, before the shared registers are attached. */
    public static void register(IEventBus modBus) {
        ARMOR_MATERIALS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(AscendantContent::capabilities);
        modBus.addListener(AscendantContent::payloads);
        CuriosHooks.register(modBus);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> new Charge.Storage(stack, CHARGE_RATE), CROWN, PLATE, GREAVES, BOOTS, STAFF, TOOL);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(GearPayload.TYPE, GearPayload.CODEC, GearPayload::handle);
    }

    public static List<DeferredItem<AscendantArmorItem>> armour() {
        return List.of(CROWN, PLATE, GREAVES, BOOTS);
    }

    // ---- Shared by the items ----

    static boolean isAlternate(ItemStack stack) {
        return stack.getOrDefault(ALTERNATE.get(), false);
    }

    static void alternate(ItemStack stack) {
        if (isAlternate(stack)) stack.remove(ALTERNATE.get());
        else stack.set(ALTERNATE.get(), true);
    }

    static boolean isEnchantable(ItemStack stack) {
        return !stack.isEnchanted();
    }

    /** What never wears out needs no mending. */
    static boolean isUseful(Holder<Enchantment> enchantment) {
        return !enchantment.is(Enchantments.UNBREAKING) && !enchantment.is(Enchantments.MENDING);
    }

    static ResourceLocation modifier(Power power) {
        return Aetherworks.id("ascendant_" + power.id());
    }

    public static MutableComponent tooltip(String key, Object... args) {
        return Component.translatable("tooltip.aetherworks.ascendant." + key, args);
    }

    static MutableComponent message(String key, Object... args) {
        return Component.translatable("message.aetherworks.ascendant." + key, args);
    }

    /** Gives an advancement that no other event can notice. Costs nothing once it is there. */
    static void award(ServerPlayer player, String name) {
        var advancement = player.server.getAdvancements().get(Aetherworks.id("progress/" + name));
        if (advancement != null && !player.getAdvancements().getOrStartProgress(advancement).isDone()) player.getAdvancements().award(advancement, name);
    }

    private AscendantContent() {}
}
