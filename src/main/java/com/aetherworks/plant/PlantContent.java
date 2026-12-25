package com.aetherworks.plant;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.StructureContent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.function.Supplier;

/** The large ore plant and its parts. The refinery is in {@link com.aetherworks.oil.OilContent}. */
public final class PlantContent {
    public static final DeferredBlock<PlantControllerBlock> ORE_PLANT = ModBlocks.withItem("ore_plant",
            p -> new PlantControllerBlock(() -> PlantContent.ORE_PLANT_BE.get(), p), StructureContent.litPlating());
    public static final DeferredBlock<DrumBlock> ORE_DRUM = ModBlocks.withItem("ore_drum", DrumBlock::new, StructureContent.plating().noOcclusion());
    public static final DeferredBlock<DrumBlock> SLURRY_DRUM = ModBlocks.withItem("slurry_drum", DrumBlock::new, StructureContent.plating().noOcclusion());
    public static final DeferredBlock<RackBlock> LEACHING_RACK = ModBlocks.withItem("leaching_rack", RackBlock::new, StructureContent.plating().noOcclusion());

    public static final Supplier<BlockEntityType<OrePlantBlockEntity>> ORE_PLANT_BE = ModContent.BLOCK_ENTITIES.register("ore_plant",
            () -> BlockEntityType.Builder.of(OrePlantBlockEntity::new, ORE_PLANT.get()).build(null));
    public static final Supplier<MenuType<OrePlantMenu>> ORE_PLANT_MENU = ModContent.MENUS.register("ore_plant", () -> IMenuTypeExtension.create(OrePlantMenu::fromNetwork));
    public static final DeferredHolder<RecipeType<?>, RecipeType<PlantRecipe>> ORE_PLANT_RECIPE = ModContent.RECIPE_TYPES.register("ore_plant", () -> RecipeType.simple(Aetherworks.id("ore_plant")));
    public static final Supplier<RecipeSerializer<PlantRecipe>> ORE_PLANT_SERIALIZER = ModContent.RECIPE_SERIALIZERS.register("ore_plant", PlantRecipe.Serializer::new);

    /** Called once, before the registers are attached. The ports of the plant are {@link StructureContent#PLANT_PORT}, so it has no capabilities of its own. */
    public static void register(IEventBus modBus) {}

    private PlantContent() {}
}
