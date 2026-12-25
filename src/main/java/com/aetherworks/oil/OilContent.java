package com.aetherworks.oil;

import com.aetherworks.Aetherworks;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.oil.refinery.FlareBlock;
import com.aetherworks.oil.refinery.RefineryBlockEntity;
import com.aetherworks.oil.refinery.RefineryMenu;
import com.aetherworks.oil.refinery.RefiningRecipe;
import com.aetherworks.oil.refinery.TrayBlock;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.StructureBlock;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Oil fields, the Ley Sounder, tar sand, the pumpjack and the refinery. */
public final class OilContent {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Aetherworks.MODID);

    /** Biomes that can have oil at all, and those that have it more often. */
    public static final TagKey<Biome> HAS_OIL = TagKey.create(Registries.BIOME, Aetherworks.id("has_oil")), OIL_RICH = TagKey.create(Registries.BIOME, Aetherworks.id("oil_rich"));

    public static final DeferredBlock<TarSandBlock> TAR_SAND = ModBlocks.withItem("tar_sand", TarSandBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BLACK).strength(0.8f).sound(SoundType.SOUL_SAND).speedFactor(0.6f).ignitedByLava());
    public static final Supplier<SeepFeature> SEEP = FEATURES.register("oil_seep", SeepFeature::new);
    public static final DeferredItem<LeySounderItem> LEY_SOUNDER = ModItems.ITEMS.registerItem("ley_sounder", LeySounderItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredBlock<PlantControllerBlock> PUMPJACK = ModBlocks.withItem("pumpjack",
            p -> new PlantControllerBlock(() -> OilContent.PUMPJACK_BE.get(), p), StructureContent.litPlating());
    public static final Supplier<BlockEntityType<PumpjackBlockEntity>> PUMPJACK_BE = ModContent.BLOCK_ENTITIES.register("pumpjack",
            () -> BlockEntityType.Builder.of(PumpjackBlockEntity::new, PUMPJACK.get()).build(null));
    public static final DeferredItem<Item> WELL_PIPE = ModItems.ITEMS.registerSimpleItem("well_pipe");
    public static final Supplier<MenuType<PumpjackMenu>> PUMPJACK_MENU = ModContent.MENUS.register("pumpjack", () -> IMenuTypeExtension.create(PumpjackMenu::fromNetwork));

    public static final DeferredBlock<PlantControllerBlock> REFINERY = ModBlocks.withItem("refinery",
            p -> new PlantControllerBlock(() -> OilContent.REFINERY_BE.get(), p), StructureContent.litPlating());
    public static final DeferredBlock<StructureBlock> EMBER_COIL = ModBlocks.withItem("ember_coil", StructureBlock::new, StructureContent.plating().lightLevel(s -> 7));
    public static final DeferredBlock<TrayBlock> FRACTION_TRAY = tray("fraction_tray"), WASHING_TRAY = tray("washing_tray"), CRACKING_TRAY = tray("cracking_tray");
    public static final DeferredBlock<FlareBlock> FLARE_STACK = ModBlocks.withItem("flare_stack", FlareBlock::new,
            StructureContent.plating().noOcclusion().lightLevel(s -> s.getValue(FlareBlock.LIT) ? 15 : 0));
    public static final Supplier<BlockEntityType<RefineryBlockEntity>> REFINERY_BE = ModContent.BLOCK_ENTITIES.register("refinery",
            () -> BlockEntityType.Builder.of(RefineryBlockEntity::new, REFINERY.get()).build(null));
    public static final Supplier<MenuType<RefineryMenu>> REFINERY_MENU = ModContent.MENUS.register("refinery", () -> IMenuTypeExtension.create(RefineryMenu::fromNetwork));
    public static final DeferredHolder<RecipeType<?>, RecipeType<RefiningRecipe>> REFINING = ModContent.RECIPE_TYPES.register("refining", () -> RecipeType.simple(Aetherworks.id("refining")));
    public static final Supplier<RecipeSerializer<RefiningRecipe>> REFINING_SERIALIZER = ModContent.RECIPE_SERIALIZERS.register("refining", RefiningRecipe.Serializer::new);

    private static DeferredBlock<TrayBlock> tray(String id) {
        return ModBlocks.withItem(id, TrayBlock::new, StructureContent.plating().noOcclusion());
    }

    /** Called once, before the registers are attached. Capabilities, payloads and everything else that needs the bus is added here. */
    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        modBus.addListener(OilContent::capabilities);
        modBus.addListener(OilContent::payloads);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> new ComponentEnergyStorage(stack, EquipmentContent.STORED_AETHER.get(),
                LeySounderItem.CAPACITY, LeySounderItem.CHARGE_RATE, LeySounderItem.CAPACITY), LEY_SOUNDER.get());
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(SurveyPayload.TYPE, SurveyPayload.CODEC, SurveyPayload::handle);
    }

    private OilContent() {}
}
