package com.aetherworks.archive.craft;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.craft.BlueprintData.Crafting;
import com.aetherworks.archive.craft.BlueprintData.Processing;
import com.aetherworks.config.Knob;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Finds the recipe behind a blueprint, and what one run of it really takes and gives. */
public final class Blueprints {
    /** What an Assembler uses for one craft before upgrades and settings, and how long it takes. */
    public static final int CRAFT_TIME = 20, CRAFT_POWER = 40;
    /** Answers that are remembered. */
    private static final int REMEMBERED = 4096;

    /**
     * One run of a blueprint in this world.
     *
     * @param inputs  what goes in, in the order in which a machine needs it
     * @param outputs what comes out, the main thing first, with what a crafting recipe leaves behind
     * @param aether  about how much it uses
     * @param recipe  what a machine of this mod makes of the inputs, all of them at once, or null for any other work
     * @param single  the same for one job of the machine, when the inputs are enough for several
     * @param run     inputs, outputs and aether once more, for the rules of Core Crafting
     */
    public record Work(BlueprintData data, List<Amount> inputs, List<Amount> outputs, long aether, @Nullable MachineRecipe recipe, @Nullable MachineRecipe single, com.corecrafting.Work<ArchiveKey> run) {
        Work(BlueprintData data, List<Amount> inputs, List<Amount> outputs, long aether, @Nullable MachineRecipe recipe, @Nullable MachineRecipe single) {
            this(data, inputs, outputs, aether, recipe, single, new com.corecrafting.Work<>(plain(inputs), plain(outputs), aether));
        }

        private static List<com.corecrafting.Amount<ArchiveKey>> plain(List<Amount> list) {
            return list.stream().map(a -> new com.corecrafting.Amount<>(a.key(), a.amount())).toList();
        }

        public long in(ArchiveKey key) {
            return run.in(key);
        }

        public long out(ArchiveKey key) {
            return run.out(key);
        }

        public Amount main() {
            return outputs.getFirst();
        }

        /** How many jobs of a machine of this mod one run is. */
        public int jobs() {
            if (recipe == null || single == null) return 1;
            return recipe.inputs().isEmpty() ? recipe.fluidInputs().isEmpty() ? 1 : recipe.fluidInputs().getFirst().amount() / single.fluidInputs().getFirst().amount()
                    : recipe.inputs().getFirst().count() / single.inputs().getFirst().count();
        }

        /** What that many runs need of a kind, one after the other. What comes back, such as a bucket or a tool, is used again. */
        public long need(ArchiveKey key, long runs) {
            return run.need(key, runs);
        }
    }

    private record Question(BlueprintData data, @Nullable MachineType type) {}

    // Only touched by the server thread. A data reload always makes a new RecipeManager.
    private static RecipeManager cachedFrom;
    private static double cachedYield, cachedSludge;
    /** Goes up whenever an answer may have changed. */
    private static int edition;
    private static final Map<Question, Optional<Work>> CACHE = new HashMap<>();
    private static Map<String, List<MachineRecipe>> recipes = Map.of();

    /** What the blueprint tells, or null for a blank one and for anything else. */
    @Nullable
    public static BlueprintData data(ItemStack stack) {
        return stack.get(CraftContent.BLUEPRINT_DATA.get());
    }

    public static ItemStack written(BlueprintData data) {
        ItemStack stack = new ItemStack(CraftContent.BLUEPRINT.get());
        stack.set(CraftContent.BLUEPRINT_DATA.get(), data);
        return stack;
    }

    /** What one run does, or null if its recipe is gone or does something else now. On the server only. */
    @Nullable
    public static Work work(Level level, BlueprintData data) {
        return ask(level, data, data instanceof Processing p ? type(p) : null);
    }

    /** The same for work in a machine of that type, for blueprints that leave the machine open. */
    @Nullable
    static Work work(Level level, Processing data, MachineType type) {
        return ask(level, data, type);
    }

    /** As long as this number stays the same, so does every answer. */
    static int edition(Level level) {
        RecipeManager manager = level.getRecipeManager();
        double yield = Knob.SLURRY_YIELD.get(), sludge = Knob.SLUDGE_AMOUNT.get();
        if (manager != cachedFrom || yield != cachedYield || sludge != cachedSludge) {
            if (manager != cachedFrom) recipes = manager.getAllRecipesFor(ModContent.MACHINE_RECIPE.get()).stream().sorted(java.util.Comparator.comparing((RecipeHolder<MachineRecipe> h) -> h.id()))
                    .map(RecipeHolder::value).collect(Collectors.groupingBy(MachineRecipe::machine));
            CACHE.clear();
            cachedFrom = manager;
            cachedYield = yield;
            cachedSludge = sludge;
            edition++;
        }
        return edition;
    }

    private static Work ask(Level level, BlueprintData data, @Nullable MachineType type) {
        edition(level);
        if (CACHE.size() > REMEMBERED) CACHE.clear();
        Question question = new Question(data, type);
        Optional<Work> known = CACHE.get(question);
        if (known == null) CACHE.put(question, known = Optional.ofNullable(data instanceof Crafting c ? crafting(level, c) : processing(level, (Processing) data, type)));
        return known.orElse(null);
    }

    /** The machine of this mod that has to do it, or null. */
    @Nullable
    private static MachineType type(Processing data) {
        return data.machine().map(BuiltInRegistries.BLOCK::get).orElse(null) instanceof MachineBlock block ? block.type : null;
    }

    // ---- Crafting ----

    /** The recipe that a blueprint names, or null. Works on clients too. */
    @Nullable
    public static CraftingRecipe recipe(Level level, Crafting data) {
        return level.getRecipeManager().byKey(data.recipe()).map(RecipeHolder::value).orElse(null) instanceof CraftingRecipe recipe ? recipe : null;
    }

    static CraftingInput input(List<Optional<ItemKey>> grid) {
        return CraftingInput.of(3, 3, grid.stream().map(key -> key.map(k -> k.stack(1)).orElse(ItemStack.EMPTY)).toList());
    }

    @Nullable
    private static Work crafting(Level level, Crafting data) {
        CraftingRecipe recipe = recipe(level, data);
        if (recipe == null) return null;
        CraftingInput input = input(data.grid());
        if (!recipe.matches(input, level)) return null;
        ItemStack result = recipe.assemble(input, level.registryAccess());
        if (result.isEmpty() || result.getCount() != data.result().amount() || !((ItemKey) data.result().key()).matches(result)) return null;
        Map<ArchiveKey, Long> out = new LinkedHashMap<>();
        out.put(data.result().key(), data.result().amount());
        for (ItemStack left : recipe.getRemainingItems(input)) if (!left.isEmpty()) out.merge(ArchiveKey.of(left), (long) left.getCount(), Long::sum);
        return new Work(data, data.inputs(), list(out), Knob.ARCHIVE_POWER.scale(CRAFT_POWER) * (long) CRAFT_TIME, null, null);
    }

    private static List<Amount> list(Map<ArchiveKey, Long> amounts) {
        return amounts.entrySet().stream().map(e -> new Amount(e.getKey(), e.getValue())).toList();
    }

    /** Other items that would do in place of one in the grid, without itself. */
    static List<ItemKey> substitutes(Level level, Crafting data, ItemKey key) {
        CraftingRecipe recipe = recipe(level, data);
        if (recipe == null) return List.of();
        Map<ItemKey, Boolean> found = new LinkedHashMap<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty() || !ingredient.test(key.stack(1))) continue;
            for (ItemStack other : ingredient.getItems()) if (!other.isEmpty() && !key.matches(other)) found.computeIfAbsent(ArchiveKey.of(other), k -> work(level, replaced(data, key, k)) != null);
        }
        return found.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).toList();
    }

    private static Crafting replaced(Crafting data, ItemKey from, ItemKey to) {
        return new Crafting(data.recipe(), data.grid().stream().map(k -> k.map(own -> own.equals(from) ? to : own)).toList(), data.result(), data.substitutes());
    }

    // ---- Machines ----

    /** A blueprint for a recipe of a machine, with the first item that fits each place. Null if the recipe cannot be written down. */
    @Nullable
    public static Processing of(MachineRecipe recipe) {
        Map<ArchiveKey, Long> in = new LinkedHashMap<>(), out = new LinkedHashMap<>();
        for (SizedIngredient input : recipe.inputs()) {
            ItemStack[] items = input.getItems();
            if (items.length == 0) return null;
            in.merge(ArchiveKey.of(items[0]), (long) input.count(), Long::sum);
        }
        for (SizedFluidIngredient input : recipe.fluidInputs()) {
            FluidStack[] fluids = input.getFluids();
            if (fluids.length == 0) return null;
            in.merge(ArchiveKey.of(fluids[0]), (long) input.amount(), Long::sum);
        }
        for (ItemStack stack : recipe.outputs()) out.merge(ArchiveKey.of(stack), (long) stack.getCount(), Long::sum);
        for (FluidStack stack : recipe.fluidOutputs()) out.merge(ArchiveKey.of(stack), (long) stack.getAmount(), Long::sum);
        ItemStack[] catalyst = recipe.catalyst().map(Ingredient::getItems).orElse(new ItemStack[0]);
        Processing data = new Processing(list(in), list(out), Optional.of(com.aetherworks.Aetherworks.id(recipe.machine())), catalyst.length == 0 ? Optional.empty() : Optional.of(ArchiveKey.of(catalyst[0])));
        return data.problem() == null ? data : null;
    }

    @Nullable
    private static Work processing(Level level, Processing data, @Nullable MachineType type) {
        if (type == null) return data.machine().isPresent() && !BuiltInRegistries.BLOCK.containsKey(data.machine().get()) ? null : new Work(data, data.inputs(), data.outputs(), 0, null, null);
        if (type.smelts()) return smelting(level, data, type);
        for (MachineRecipe recipe : recipes.getOrDefault(type.id, List.of())) {
            Work work = match(data, type, recipe);
            if (work != null) return work;
        }
        return null;
    }

    @Nullable
    private static Work smelting(Level level, Processing data, MachineType type) {
        if (data.inputs().size() != 1 || !(data.inputs().getFirst().key() instanceof ItemKey key)) return null;
        var input = new SingleRecipeInput(key.stack(1));
        var found = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level).orElse(null);
        if (found == null) return null;
        ItemStack result = found.value().assemble(input, level.registryAccess());
        return result.isEmpty() ? null : match(data, type, new MachineRecipe(type.id, List.of(new SizedIngredient(Ingredient.of(key.stack(1).getItem()), 1)), Optional.empty(), List.of(),
                List.of(result), List.of(), Math.max(1, found.value().getCookingTime() / 2), 20, 0));
    }

    /** Whether a blueprint asks for this recipe, once or several times over. */
    @Nullable
    private static Work match(Processing data, MachineType type, MachineRecipe recipe) {
        List<Amount> items = data.inputs().stream().filter(a -> !a.key().isFluid()).toList(), fluids = data.inputs().stream().filter(a -> a.key().isFluid()).toList();
        if (items.size() != recipe.inputs().size() || fluids.size() != recipe.fluidInputs().size()) return null;
        if (data.catalyst().isPresent() && !recipe.catalyst().map(c -> c.test(data.catalyst().get().stack(1))).orElse(false)) return null;
        Amount[] ordered = new Amount[items.size() + fluids.size()];
        long times = order(recipe, items, fluids, 0, 0, ordered);
        if (times <= 0) return null;
        // More than a slot or a tank holds would never go in.
        for (Amount a : ordered) if (a.amount() > (a.key() instanceof ItemKey item ? item.maxStackSize() : MachineType.TANK_CAPACITY)) return null;
        Map<ArchiveKey, Long> named = new HashMap<>(), real = new LinkedHashMap<>();
        for (ItemStack out : recipe.outputs()) {
            named.merge(ArchiveKey.of(out), out.getCount() * times, Long::sum);
            real.merge(ArchiveKey.of(out), out.getCount() * times, Long::sum);
        }
        for (FluidStack out : recipe.fluidOutputs()) {
            named.merge(ArchiveKey.of(out), out.getAmount() * times, Long::sum);
            real.merge(ArchiveKey.of(out), MachineBlockEntity.realAmount(type, out) * times, Long::sum);
        }
        List<Amount> outputs = new ArrayList<>();
        for (Amount out : data.outputs()) {
            if (named.getOrDefault(out.key(), 0L) < out.amount()) return null;
            outputs.add(new Amount(out.key(), named.get(out.key()) == out.amount() ? Math.max(1, real.get(out.key())) : Math.max(1, Math.min(out.amount(), real.get(out.key())))));
        }
        MachineRecipe all = times == 1 ? recipe : new MachineRecipe(recipe.machine(), recipe.inputs().stream().map(i -> new SizedIngredient(i.ingredient(), (int) (i.count() * times))).toList(), recipe.catalyst(),
                recipe.fluidInputs().stream().map(f -> new SizedFluidIngredient(f.ingredient(), (int) (f.amount() * times))).toList(), recipe.outputs(), recipe.fluidOutputs(), recipe.time(), recipe.energy(), recipe.corruption());
        return new Work(data, List.of(ordered), outputs, Math.round(recipe.time() * (double) recipe.energy() * times * Knob.ENERGY_USE.get()), all, recipe);
    }

    /** Finds which input is which, because a blueprint may list them in another order. Returns how often the recipe is asked for, or 0. */
    private static long order(MachineRecipe recipe, List<Amount> items, List<Amount> fluids, int at, long times, Amount[] ordered) {
        if (at == ordered.length) return Math.max(1, times);
        boolean isItem = at < items.size();
        for (Amount a : isItem ? items : fluids) {
            boolean used = false;
            for (int i = 0; i < at; i++) used |= ordered[i] == a;
            if (used) continue;
            int count;
            if (isItem) {
                SizedIngredient wanted = recipe.inputs().get(at);
                if (!wanted.ingredient().test(((ItemKey) a.key()).stack(1))) continue;
                count = wanted.count();
            } else {
                SizedFluidIngredient wanted = recipe.fluidInputs().get(at - items.size());
                if (!wanted.ingredient().test(((FluidKey) a.key()).stack(1))) continue;
                count = wanted.amount();
            }
            if (a.amount() % count != 0 || times != 0 && a.amount() / count != times) continue;
            ordered[at] = a;
            long found = order(recipe, items, fluids, at + 1, a.amount() / count, ordered);
            if (found > 0) return found;
        }
        return 0;
    }

    private Blueprints() {}
}
