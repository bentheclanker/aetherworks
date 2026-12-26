package com.aetherworks.client.jei;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.menu.CraftingDeskMenu;
import com.aetherworks.archive.menu.DeskContent;
import com.aetherworks.archive.menu.DeskView.Entry;
import com.aetherworks.archive.menu.RecipePayload;
import com.aetherworks.client.archive.CraftingDeskScreen;
import com.aetherworks.client.archive.TerminalScreen;
import com.aetherworks.machine.MachineType;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.ModBlocks;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Fills the grid of the Crafting Archive Desk and lays out blueprints from what JEI shows. */
final class ArchiveTransfer implements JeiFeature {
    /** Orange over what is missing. The rest is still laid out. */
    private static final int HIGHLIGHT = 0x66FF8000;

    @Override
    public void transfers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new Grid(), RecipeTypes.CRAFTING);
        registration.addUniversalRecipeTransferHandler(new Sheet(registration.getTransferHelper()));
    }

    @Override
    public void gui(IGuiHandlerRegistration registration) {
        IIngredientManager ingredients = registration.getJeiHelpers().getIngredientManager();
        // One handler for all desks, which JEI also asks for the Crafting Archive Desk.
        registration.addGuiContainerHandler((Class<TerminalScreen<?>>) (Class<?>) TerminalScreen.class, new IGuiContainerHandler<TerminalScreen<?>>() {
            /** So that the keys for recipes and uses work on the list. */
            @Override
            public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(TerminalScreen<?> screen, double x, double y) {
                Entry entry = screen.entryAt(x, y);
                if (entry == null) return Optional.empty();
                Rect2i area = screen.areaAt(x, y);
                return entry.key instanceof ItemKey item ? ingredients.createClickableIngredient(VanillaTypes.ITEM_STACK, item.stack(1), area, true).map(i -> i)
                        : ingredients.createClickableIngredient(NeoForgeTypes.FLUID_STACK, ((FluidKey) entry.key).stack(1000), area, true).map(i -> i);
            }
        });
        registration.addGhostIngredientHandler(CraftingDeskScreen.class, new Ghosts());
    }

    /** With the amount that the recipe shows, or null if it is neither an item nor a fluid. */
    @Nullable
    private static Amount shown(IRecipeSlotView slot) {
        ItemStack stack = slot.getDisplayedItemStack().orElse(ItemStack.EMPTY);
        if (!stack.isEmpty()) return new Amount(ArchiveKey.of(stack), stack.getCount());
        return slot.getDisplayedIngredient(NeoForgeTypes.FLUID_STACK).filter(fluid -> !fluid.isEmpty()).map(fluid -> new Amount(ArchiveKey.of(fluid), fluid.getAmount())).orElse(null);
    }

    private static List<Amount> shown(IRecipeSlotsView slots, RecipeIngredientRole role) {
        List<Amount> amounts = new ArrayList<>();
        for (IRecipeSlotView slot : slots.getSlotViews(role)) {
            Amount amount = shown(slot);
            if (amount != null) amounts.add(amount);
        }
        return amounts;
    }

    /** Recipes of the crafting table, for the grid or the sheet, whichever is open. */
    private static final class Grid implements IRecipeTransferHandler<CraftingDeskMenu, RecipeHolder<CraftingRecipe>> {
        @Override public Class<CraftingDeskMenu> getContainerClass() { return CraftingDeskMenu.class; }
        @Override public Optional<MenuType<CraftingDeskMenu>> getMenuType() { return Optional.of(DeskContent.CRAFTING_DESK_MENU.get()); }
        @Override public RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() { return RecipeTypes.CRAFTING; }

        @Nullable
        @Override
        public IRecipeTransferError transferRecipe(CraftingDeskMenu menu, RecipeHolder<CraftingRecipe> recipe, IRecipeSlotsView slots, Player player, boolean most, boolean act) {
            CraftingDeskScreen screen = CraftingDeskScreen.of(menu);
            List<IRecipeSlotView> inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
            if (screen != null && screen.hasSheet()) {
                if (act) screen.lay(inputs.stream().map(slot -> slot.getDisplayedItemStack().map(ArchiveKey::of)).toList());
                return null;
            }
            if (act) PacketDistributor.sendToServer(new RecipePayload(menu.containerId, recipe.id(), most));
            List<IRecipeSlotView> missing = inputs.stream().filter(slot -> !slot.isEmpty() && slot.getItemStacks().noneMatch(stack -> isThere(menu, player, stack))).toList();
            return missing.isEmpty() ? null : new Missing(missing);
        }

        private static boolean isThere(CraftingDeskMenu menu, Player player, ItemStack stack) {
            Entry entry = menu.view.find(ArchiveKey.of(stack));
            return entry != null && entry.amount() > 0 || player.getInventory().items.stream().anyMatch(held -> held.is(stack.getItem()));
        }
    }

    /** Only a hint, because something with a name or damage may do as well. The server looks for that. */
    private record Missing(List<IRecipeSlotView> slots) implements IRecipeTransferError {
        @Override
        public Type getType() {
            return Type.COSMETIC;
        }

        @Override
        public void showError(GuiGraphics g, int mouseX, int mouseY, IRecipeSlotsView view, int x, int y) {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            slots.forEach(slot -> slot.drawHighlight(g, HIGHLIGHT));
            g.pose().popPose();
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip) {
            tooltip.add(Component.translatable("jei.aetherworks.desk.missing"));
        }

        @Override
        public int getMissingCountHint() {
            return slots.size();
        }
    }

    /** Recipes of any machine, for the sheet. */
    private record Sheet(IRecipeTransferHandlerHelper helper) implements IUniversalRecipeTransferHandler<CraftingDeskMenu> {
        @Override public Class<CraftingDeskMenu> getContainerClass() { return CraftingDeskMenu.class; }
        @Override public Optional<MenuType<CraftingDeskMenu>> getMenuType() { return Optional.of(DeskContent.CRAFTING_DESK_MENU.get()); }

        @Nullable
        @Override
        public IRecipeTransferError transferRecipe(CraftingDeskMenu menu, Object recipe, IRecipeSlotsView slots, Player player, boolean most, boolean act) {
            CraftingDeskScreen screen = CraftingDeskScreen.of(menu);
            if (screen == null || !screen.hasSheet()) return helper.createUserErrorWithTooltip(Component.translatable("jei.aetherworks.desk.no_sheet"));
            List<Amount> inputs = shown(slots, RecipeIngredientRole.INPUT), outputs = shown(slots, RecipeIngredientRole.OUTPUT);
            if (inputs.isEmpty() || outputs.isEmpty()) return helper.createUserErrorWithTooltip(Component.translatable("jei.aetherworks.desk.not_a_recipe"));
            if (!act) return null;
            ItemKey machine = null, catalyst = null;
            if (recipe instanceof RecipeHolder<?> holder && holder.value() instanceof MachineRecipe work) {
                for (MachineType type : MachineType.values()) if (type.id.equals(work.machine())) machine = ArchiveKey.of(new ItemStack(ModBlocks.MACHINES.get(type)));
                if (work.catalyst().isPresent()) for (Amount amount : shown(slots, RecipeIngredientRole.CATALYST)) if (amount.key() instanceof ItemKey item) catalyst = item;
            }
            screen.lay(inputs, outputs, catalyst, machine);
            return null;
        }
    }

    /** Things dragged out of JEI onto the sheet. */
    private static final class Ghosts implements IGhostIngredientHandler<CraftingDeskScreen> {
        private record Place<I>(CraftingDeskScreen screen, int place, ArchiveKey key) implements Target<I> {
            @Override
            public Rect2i getArea() {
                return screen.area(place);
            }

            @Override
            public void accept(I ingredient) {
                screen.set(place, key, key.isFluid() ? 1000 : 1);
            }
        }

        @Override
        public <I> List<Target<I>> getTargetsTyped(CraftingDeskScreen screen, ITypedIngredient<I> ingredient, boolean start) {
            ArchiveKey item = ingredient.getIngredient(VanillaTypes.ITEM_STACK).map(ArchiveKey::of).orElse(null);
            ArchiveKey key = item != null ? item : ingredient.getIngredient(NeoForgeTypes.FLUID_STACK).map(ArchiveKey::of).orElse(null);
            List<Target<I>> targets = new ArrayList<>();
            if (key != null) for (int place = 0; place < CraftingDeskScreen.PLACES; place++) if (screen.takes(place, key)) targets.add(new Place<>(screen, place, key));
            return targets;
        }

        @Override
        public void onComplete() {}
    }
}
