package com.aetherworks.client.jei;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.ConduitScreen;
import com.aetherworks.client.GuiParts;
import com.aetherworks.client.MachineScreen;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualContent;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Shows machine recipes and rituals in JEI. JEI finds this class by its annotation; nothing else may refer to this package. */
@JeiPlugin
public final class AetherJeiPlugin implements IModPlugin {
    static final List<JeiFeature> FEATURES = List.of(new EngineJei(), new OilJei(), new PlantJei(), new BeltJei(),
            new ArchiveTransfer(), new ChamberJei(), new TarnishJei(), new WellmawJei(),
            new ReactorJei(), new FinaleJei(), new AscendantJei(), new EverwellJei());
    /** Every machine that runs recipes. */
    static final Map<MachineType, RecipeType<RecipeHolder<MachineRecipe>>> MACHINES = new EnumMap<>(MachineType.class);
    static final RecipeType<RecipeHolder<RitualRecipe>> RITUAL = RecipeType.createRecipeHolderType(Aetherworks.id("ritual"));

    static {
        for (MachineType type : MachineType.values())
            if (type.kind == MachineType.Kind.RECIPE && !type.smelts()) MACHINES.put(type, RecipeType.createRecipeHolderType(Aetherworks.id(type.id)));
    }

    @Override
    public ResourceLocation getPluginUid() {
        return Aetherworks.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var helper = registration.getJeiHelpers().getGuiHelper();
        for (MachineType type : MACHINES.keySet()) registration.addRecipeCategories(new MachineCategory(type, helper));
        registration.addRecipeCategories(new RitualCategory(helper));
        FEATURES.forEach(f -> f.categories(registration));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var recipes = Minecraft.getInstance().level.getRecipeManager();
        MACHINES.forEach((type, jeiType) -> registration.addRecipes(jeiType, GuideBook.machineRecipes(recipes, type)));
        registration.addRecipes(RITUAL, GuideBook.rituals(recipes));

        // Things that no recipe shows.
        for (Essence essence : Essence.values())
            registration.addIngredientInfo(ModItems.essenceShard(essence), Component.translatable("jei.aetherworks.shard", Component.translatable("essence.aetherworks." + essence.id)));
        registration.addIngredientInfo(MaterialItems.item(AetherMaterial.AETHERIUM, Form.DUST), Component.translatable("jei.aetherworks.aetherium_dust"));
        registration.addIngredientInfo(ModItems.HOLLOW_CORE, Component.translatable("jei.aetherworks.hollow_core"));
        registration.addIngredientInfo(RitualContent.ALTAR, Component.translatable("jei.aetherworks.altar"));
        FEATURES.forEach(f -> f.recipes(registration, recipes));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        MACHINES.forEach((type, jeiType) -> registration.addRecipeCatalyst(ModBlocks.MACHINES.get(type), jeiType));
        registration.addRecipeCatalyst(ModBlocks.MACHINES.get(MachineType.AETHER_FURNACE), RecipeTypes.SMELTING);
        registration.addRecipeCatalyst(RitualContent.ALTAR, RITUAL);
        registration.addRecipeCatalyst(RitualContent.PEDESTAL, RITUAL);
        FEATURES.forEach(f -> f.catalysts(registration));
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        FEATURES.forEach(f -> f.transfers(registration));
    }

    /** Opens the machine's recipes. The screen has its own tooltip there, so JEI must not draw a second one over it. */
    private record ArrowArea(RecipeType<?> type) implements IGuiClickableArea {
        @Override
        public Rect2i getArea() {
            return new Rect2i(MachineScreen.ARROW_X, MachineScreen.ARROW_Y, GuiParts.ARROW_WIDTH, GuiParts.ARROW_HEIGHT);
        }

        @Override
        public boolean isTooltipEnabled() {
            return false;
        }

        @Override
        public void onClick(IFocusFactory focusFactory, IRecipesGui recipesGui) {
            recipesGui.showTypes(List.of(type));
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        MachineScreen.arrowShowsRecipes = true;
        FEATURES.forEach(f -> f.gui(registration));
        registration.addGuiContainerHandler(ConduitScreen.class, new IGuiContainerHandler<ConduitScreen>() {
            /** Keeps JEI's bookmarks off the tabs. */
            @Override
            public List<Rect2i> getGuiExtraAreas(ConduitScreen screen) {
                return List.of(screen.tabArea());
            }
        });
        registration.addGuiContainerHandler(MachineScreen.class, new IGuiContainerHandler<MachineScreen>() {
            /** Keeps JEI's item list off the upgrade tab. */
            @Override
            public List<Rect2i> getGuiExtraAreas(MachineScreen screen) {
                return List.of(new Rect2i(screen.getGuiLeft() + screen.getXSize(), screen.getGuiTop() + 10, 28, 72));
            }

            /** The progress arrow, as in vanilla's furnace. */
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(MachineScreen screen, double mouseX, double mouseY) {
                RecipeType<?> type = screen.getMenu().type.smelts() ? RecipeTypes.SMELTING : MACHINES.get(screen.getMenu().type);
                return type == null ? List.of() : List.of(new ArrowArea(type));
            }
        });
    }
}
