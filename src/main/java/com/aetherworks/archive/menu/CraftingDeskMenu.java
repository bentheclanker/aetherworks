package com.aetherworks.archive.menu;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.craft.BlueprintData;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.research.Entry;
import com.aetherworks.research.ResearchLocks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The window of a Crafting Archive Desk: the list, a grid that the archive fills up again, and a place to write blueprints. */
public class CraftingDeskMenu extends TerminalMenu {
    public static final int RESULT = 0, GRID = 1, BLANK = 10, WRITTEN = 11, OWN_SLOTS = 12;
    /** Rows of the list that the window always has, and where its parts are. */
    public static final int ROWS = 3, GRID_X = 8, GRID_Y = 82, RESULT_X = 102, RESULT_Y = GRID_Y + 18, BLUEPRINT_X = 170, INVENTORY_Y = 150;
    /** How often a shift-click may craft in one tick, however many clicks there are. */
    private static final int CRAFTS_PER_TICK = 256;
    /** Looking for ingredients can mean to look through the whole archive. */
    private static final int FILL_INTERVAL = 4;

    /** Null on the client. */
    @Nullable private final CraftingDeskBlockEntity desk;
    private final DeskGrid grid;
    private final Container blueprints;
    private final ResultContainer result = new ResultContainer();
    private final DataSlot substitutes;
    /** State of the grid that the result belongs to. */
    private int seen = -1;
    /** Tried first, because the next craft is mostly the same. */
    @Nullable private ResourceLocation lastRecipe;
    private int crafts, fillWait;
    /** Hides the slots of the grid while the screen shows a blueprint. Client only. */
    public boolean gridHidden;

    public CraftingDeskMenu(int id, Inventory inventory, CraftingDeskBlockEntity desk) {
        this(id, inventory, desk, null, desk.grid(), desk.blueprints(), new DataSlot() {
            @Override public int get() { return desk.substitutes() ? 1 : 0; }
            @Override public void set(int value) {}
        });
    }

    private CraftingDeskMenu(int id, Inventory inventory, @Nullable CraftingDeskBlockEntity desk, @Nullable DeskView view, DeskGrid grid, Container blueprints, DataSlot substitutes) {
        super(DeskContent.CRAFTING_DESK_MENU.get(), id, inventory, desk, view, -1);
        this.desk = desk;
        this.grid = grid;
        this.blueprints = blueprints;
        this.substitutes = substitutes;
        addSlot(new Result(inventory.player));
        for (int i = 0; i < DeskGrid.SIZE; i++) addSlot(new Slot(grid, i, GRID_X + i % 3 * 18, GRID_Y + i / 3 * 18) {
            @Override public boolean isActive() { return !gridHidden; }
        });
        addSlot(new Slot(blueprints, CraftingDeskBlockEntity.BLANK, BLUEPRINT_X, GRID_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return isBlank(stack); }
        });
        addSlot(new Slot(blueprints, CraftingDeskBlockEntity.WRITTEN, BLUEPRINT_X, GRID_Y + 36) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(CraftContent.BLUEPRINT.get()) && !isBlank(stack); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addInventory(inventory, INVENTORY_Y);
        addDataSlot(substitutes);
    }

    static CraftingDeskMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        return new CraftingDeskMenu(id, inventory, null, new DeskView(DeskSettings.STREAM_CODEC.decode(buffer)), new DeskGrid(() -> {}), new SimpleContainer(2), DataSlot.standalone());
    }

    public static boolean isBlank(ItemStack stack) {
        return stack.is(CraftContent.BLUEPRINT.get()) && !stack.has(CraftContent.BLUEPRINT_DATA.get());
    }

    public boolean substitutes() {
        return substitutes.get() != 0;
    }

    /** What the grid holds, for the screen. */
    public List<Optional<ItemKey>> gridKeys() {
        return grid.getItems().stream().map(stack -> Optional.ofNullable(ArchiveKey.of(stack))).toList();
    }

    // ---- Result ----

    @Override
    public void tick() {
        super.tick();
        crafts = 0;
        if (fillWait > 0) fillWait--;
        refresh();
    }

    /** Another player may have changed the grid in this very tick, so the result is checked before it can be taken. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        refresh();
        super.clicked(slot, button, type, player);
        refresh();
    }

    private void refresh() {
        if (!isServer() || seen == grid.changes()) return;
        seen = grid.changes();
        Level level = player.level();
        CraftingInput input = grid.asCraftInput();
        var found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level, lastRecipe).orElse(null);
        if (found != null) lastRecipe = found.id();
        ItemStack made = ItemStack.EMPTY;
        if (found == null) result.setRecipeUsed(null);
        else if (!(player instanceof ServerPlayer server) || result.setRecipeUsed(level, server, found)) {
            result.setRecipeUsed(found);
            ItemStack assembled = found.value().assemble(input, level.registryAccess());
            if (assembled.isItemEnabled(level.enabledFeatures())) made = assembled;
        }
        result.setItem(0, made);
    }

    /** Works out the result again although the grid is the same, because the player has learned something. */
    public void recheck() {
        seen = -1;
        refresh();
    }

    /** The grid is filled again after each craft. The client leaves all of this to the server. */
    private final class Result extends ResultSlot {
        Result(Player player) {
            super(player, grid, result, 0, RESULT_X, RESULT_Y);
        }

        @Override
        public boolean isActive() {
            return !gridHidden;
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            if (!isServer()) return;
            RecipeHolder<?> recipe = result.getRecipeUsed();
            List<ItemStack> before = grid.getItems().stream().map(ItemStack::copy).toList();
            super.onTake(player, stack);
            Archive archive = archive();
            if (archive != null) refill(archive, before, recipe != null && recipe.value() instanceof CraftingRecipe crafting ? crafting : null, stack);
            refresh();
        }
    }

    /** Puts back what one craft has used up. */
    private void refill(Archive archive, List<ItemStack> before, @Nullable CraftingRecipe recipe, ItemStack made) {
        for (int i = 0; i < before.size(); i++) {
            ItemKey key = ArchiveKey.of(before.get(i));
            if (key == null) continue;
            ItemStack now = grid.getItem(i);
            boolean same = key.matches(now);
            if (same && now.getCount() >= before.get(i).getCount()) continue;
            if (!same && archive.extract(key, 1, true) < 1) {
                // Only for an empty place. A stack that got smaller must not be mixed.
                key = now.isEmpty() && desk.substitutes() && recipe != null ? substitute(archive, before, i, recipe, made) : null;
                if (key == null) continue;
            }
            if (archive.extract(key, 1, false) < 1) continue;
            if (same) grid.setItem(i, key.stack(now.getCount() + 1));
            else {
                // An empty bucket, for example, which makes room for the next full one.
                grid.setItem(i, key.stack(1));
                if (!now.isEmpty()) {
                    store(archive, now, now.getCount());
                    if (!now.isEmpty()) give(null, now);
                }
            }
        }
    }

    /** Something else that the recipe takes at this place and that makes the same. */
    @Nullable
    private ItemKey substitute(Archive archive, List<ItemStack> before, int place, CraftingRecipe recipe, ItemStack made) {
        Level level = player.level();
        Set<ItemKey> tried = new HashSet<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (!ingredient.test(before.get(place))) continue;
            for (ItemStack candidate : ingredient.getItems()) {
                ItemKey key = ArchiveKey.of(candidate);
                if (key == null || !tried.add(key) || archive.extract(key, 1, true) < 1) continue;
                List<ItemStack> items = new ArrayList<>(before);
                items.set(place, key.stack(1));
                CraftingInput input = CraftingInput.of(DeskGrid.SIDE, DeskGrid.SIDE, items);
                if (recipe.matches(input, level) && ItemStack.isSameItem(recipe.assemble(input, level.registryAccess()), made)) return key;
            }
        }
        return null;
    }

    /** Shift-click: at most one stack, into the inventory. */
    private void craftStack() {
        refresh();
        Slot slot = slots.get(RESULT);
        ItemStack first = slot.getItem().copy();
        for (int made = 0; !first.isEmpty() && crafts < CRAFTS_PER_TICK; crafts++) {
            ItemStack next = slot.getItem();
            if (!ItemStack.isSameItemSameComponents(next, first) || made > 0 && made + next.getCount() > first.getMaxStackSize()) return;
            int count = next.getCount();
            if (room(ArchiveKey.of(next)) < count) return;
            ItemStack taken = slot.remove(count);
            slot.onTake(player, taken);
            give(archive(), taken);
            made += count;
        }
    }

    // ---- Slots ----

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!isServer()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (index == RESULT) {
            craftStack();
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        boolean ours = index < OWN_SLOTS;
        // Blueprints go where they are needed, and things of the grid to storage before the inventory.
        if (!ours && isBlank(stack)) moveItemStackTo(stack, BLANK, BLANK + 1, false);
        if (index < BLANK || !ours) super.quickMoveStack(player, index);
        if (ours && slot.hasItem()) moveItemStackTo(slot.getItem(), firstPlayerSlot, slots.size(), true);
        if (slot.getItem().isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return ItemStack.EMPTY;
    }

    /** A double click must not collect the result. */
    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != result && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public void act(DeskAction action) {
        // These two also work without an archive.
        if (action.op() == DeskAction.Op.CLEAR_GRID) {
            if (mayAct()) clearGrid();
        } else if (action.op() == DeskAction.Op.SUBSTITUTES) {
            if (mayAct()) desk.setSubstitutes(!desk.substitutes());
        } else super.act(action);
    }

    // ---- Filling the grid ----

    /** To the archive, then to the inventory. False if something had to stay. */
    private boolean clearGrid() {
        Archive archive = archive();
        for (int i = 0; i < DeskGrid.SIZE; i++) {
            ItemStack stack = grid.getItem(i);
            if (stack.isEmpty()) continue;
            if (archive != null) store(archive, stack, stack.getCount());
            if (!stack.isEmpty()) moveItemStackTo(stack, firstPlayerSlot, slots.size(), false);
            grid.setItem(i, stack.isEmpty() ? ItemStack.EMPTY : stack);
        }
        return grid.isEmpty();
    }

    private long available(@Nullable Archive archive, ItemKey key) {
        long count = archive == null ? 0 : archive.amount(key);
        for (ItemStack stack : player.getInventory().items) if (key.matches(stack)) count += stack.getCount();
        return count;
    }

    /** Clears the grid and lays out a recipe with what is in the archive and the inventory. */
    public void fillGrid(ResourceLocation id, boolean most) {
        if (!mayAct() || fillWait > 0) return;
        fillWait = FILL_INTERVAL;
        if (!(player.level().getRecipeManager().byKey(id).map(RecipeHolder::value).orElse(null) instanceof CraftingRecipe recipe) || recipe.isSpecial()) return;
        List<Ingredient> ingredients = recipe.getIngredients();
        int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : DeskGrid.SIDE;
        if (ingredients.size() > DeskGrid.SIZE || width > DeskGrid.SIDE || Math.ceilDiv(ingredients.size(), width) > DeskGrid.SIDE) return;
        if (!clearGrid()) {
            tell("no_room");
            return;
        }
        Archive archive = archive();
        ItemKey[] chosen = choose(archive, ingredients);
        Map<ItemKey, Integer> cells = new HashMap<>();
        for (ItemKey key : chosen) if (key != null) cells.merge(key, 1, Integer::sum);
        long sets = most ? Item.ABSOLUTE_MAX_STACK_SIZE : 1;
        for (var entry : cells.entrySet()) sets = Math.min(sets, Math.min(entry.getKey().maxStackSize(), available(archive, entry.getKey()) / entry.getValue()));
        for (int i = 0; i < chosen.length; i++) if (chosen[i] != null) {
            int taken = collect(archive, chosen[i], (int) Math.max(1, sets));
            if (taken > 0) grid.setItem(i / width * DeskGrid.SIDE + i % width, chosen[i].stack(taken));
        }
        refresh();
    }

    /** From the archive first, then from the inventory. */
    private int collect(@Nullable Archive archive, ItemKey key, int count) {
        int taken = archive == null ? 0 : (int) archive.extract(key, count, false);
        for (ItemStack stack : player.getInventory().items) {
            if (taken >= count) break;
            if (!key.matches(stack)) continue;
            int more = Math.min(count - taken, stack.getCount());
            stack.shrink(more);
            taken += more;
        }
        player.getInventory().setChanged();
        return taken;
    }

    /** For each ingredient the thing of which there is most, or null if there is none. */
    private ItemKey[] choose(@Nullable Archive archive, List<Ingredient> ingredients) {
        ItemKey[] chosen = new ItemKey[ingredients.size()];
        Map<ItemKey, Long> left = new HashMap<>();
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < chosen.length; i++) {
            Ingredient ingredient = ingredients.get(i);
            if (ingredient.isEmpty()) continue;
            Set<ItemKey> candidates = new LinkedHashSet<>();
            for (ItemStack stack : ingredient.getItems()) if (!stack.isEmpty() && ingredient.test(stack)) candidates.add(ArchiveKey.of(stack));
            for (ItemStack stack : player.getInventory().items) if (!stack.isEmpty() && ingredient.test(stack)) candidates.add(ArchiveKey.of(stack));
            for (ItemKey key : candidates) left.computeIfAbsent(key, k -> available(archive, k));
            chosen[i] = pick(candidates, left);
            if (chosen[i] == null) missing.add(i);
        }
        if (missing.isEmpty() || archive == null) return chosen;
        // Things with a name or damage, for example, are only found by looking at everything. Once for all places.
        Map<Integer, Set<ItemKey>> found = new HashMap<>();
        archive.forEach((key, amount) -> {
            if (!(key instanceof ItemKey item) || item.components().isEmpty()) return;
            ItemStack stack = null;
            for (int i : missing) {
                if (ingredients.get(i).isSimple() && Arrays.stream(ingredients.get(i).getItems()).noneMatch(s -> s.is(item.item()))) continue;
                if (stack == null) stack = item.stack(1);
                if (ingredients.get(i).test(stack)) found.computeIfAbsent(i, n -> new LinkedHashSet<>()).add(item);
            }
        });
        found.forEach((i, candidates) -> {
            for (ItemKey key : candidates) left.computeIfAbsent(key, k -> available(archive, k));
            chosen[i] = pick(candidates, left);
        });
        return chosen;
    }

    @Nullable
    private static ItemKey pick(Set<ItemKey> candidates, Map<ItemKey, Long> left) {
        ItemKey best = null;
        for (ItemKey key : candidates) if (left.get(key) > 0 && (best == null || left.get(key) > left.get(best))) best = key;
        if (best != null) left.merge(best, -1L, Long::sum);
        return best;
    }

    // ---- Blueprints ----

    /** Writes on a blank blueprint, or anew on the written one that lies here. */
    public void write(BlueprintData wish) {
        if (!mayAct()) return;
        BlueprintData data = wish instanceof BlueprintData.Crafting crafting ? recipe(player.level(), crafting.grid(), crafting.substitutes()) : wish;
        if (data == null || data.problem() != null) {
            tell("no_recipe");
            return;
        }
        Entry missing = data instanceof BlueprintData.Crafting crafting && player instanceof ServerPlayer server ? ResearchLocks.missing(server, crafting.recipe()) : null;
        if (missing != null) {
            tell("needs_research", missing.title());
            return;
        }
        ItemStack old = blueprints.getItem(CraftingDeskBlockEntity.WRITTEN), blank = blueprints.getItem(CraftingDeskBlockEntity.BLANK);
        if (old.isEmpty() && blank.isEmpty()) {
            tell("no_blueprint");
            return;
        }
        ItemStack written = new ItemStack(CraftContent.BLUEPRINT.get());
        written.set(CraftContent.BLUEPRINT_DATA.get(), data);
        // Otherwise no archive would take it, and no client could be told about it.
        if (!ArchiveKey.of(written).isStorable(player.registryAccess())) {
            tell("too_much_detail");
            return;
        }
        if (old.isEmpty()) blueprints.removeItem(CraftingDeskBlockEntity.BLANK, 1);
        blueprints.setItem(CraftingDeskBlockEntity.WRITTEN, written);
    }

    /** What the crafting table makes from such a grid, or null. The screen uses it to show the result. */
    @Nullable
    public static BlueprintData.Crafting recipe(Level level, List<Optional<ItemKey>> keys, boolean substitutes) {
        if (keys.size() != DeskGrid.SIZE) return null;
        CraftingInput input = CraftingInput.of(DeskGrid.SIDE, DeskGrid.SIDE, keys.stream().map(key -> key.map(k -> k.stack(1)).orElse(ItemStack.EMPTY)).toList());
        var found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElse(null);
        if (found == null) return null;
        ItemStack made = found.value().assemble(input, level.registryAccess());
        return made.isEmpty() || !made.isItemEnabled(level.enabledFeatures()) ? null : new BlueprintData.Crafting(found.id(), keys, new Amount(ArchiveKey.of(made), made.getCount()), substitutes);
    }
}
