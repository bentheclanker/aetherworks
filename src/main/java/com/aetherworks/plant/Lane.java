package com.aetherworks.plant;

import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.machine.Upgrades;
import com.corecrafting.Batch;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One row of drums in an ore plant, with the batch in it. A batch takes the whole stack out of its slot and settles at once
 * what it needs and gives. The ore stays here unchanged until the last tick turns it into the results, so a batch that is
 * cut short gives all of it back.
 */
public final class Lane {
    /** Ticks without new ore after which a lane no longer waits for a full stack. */
    public static final int PATIENCE = 200;
    /** Short pauses, such as waiting one tick for aether, should not stop the drums. */
    private static final int COASTING = 20;
    private static final int LUBRICANT = 0, WATER = 1, ACID = 2, SLUDGE = 3, AETHER = 4;

    /** Why a lane does or does not work. Sent by number. */
    public enum Status {
        NO_DRUM, NO_ORE, NOT_FULL, NO_LUBRICANT, NO_WATER, NO_ACID, NO_AETHER, SLUDGE_FULL, RESULTS_FULL, WORKING;

        public Component text() {
            return Component.translatable("gui.aetherworks.ore_plant.status." + name().toLowerCase(Locale.ROOT));
        }

        /** Whether the player should do something about it. */
        public boolean isTrouble() {
            return this != WORKING && this != NO_ORE && this != NOT_FULL && this != NO_DRUM;
        }
    }

    private final OrePlantBlockEntity plant;
    private final int index;
    /** How many parts stand in the lane, without a gap from the front. */
    private int parts;
    private Status status = Status.NO_ORE;
    private int waited, lastCount;
    private int stalled = COASTING;

    // The batch. Nothing here means anything while held is empty.
    private ItemStack held = ItemStack.EMPTY;
    @Nullable private ResourceLocation recipe;
    private Stage stage = Stage.CRUSH;
    /** What it needs and makes evenly, in the order of the numbers below. */
    private Batch batch = new Batch(1, 0, 0, 0, 0, 0);
    private FluidStack acid = FluidStack.EMPTY;
    private float corruption;
    private List<ItemStack> results = List.of();

    Lane(OrePlantBlockEntity plant, int index) {
        this.plant = plant;
        this.index = index;
    }

    public boolean running() {
        return !held.isEmpty();
    }

    public ItemStack held() {
        return held;
    }

    public Stage stage() {
        return stage;
    }

    public int tick() {
        return running() ? (int) batch.tick() : 0;
    }

    public int time() {
        return running() ? (int) batch.time() : 0;
    }

    public Status status() {
        return status;
    }

    public int parts() {
        return parts;
    }

    List<ItemStack> results() {
        return results;
    }

    /** Parts that move now, for the drawing. */
    int moving() {
        return running() && stalled < COASTING ? stage.parts() : 0;
    }

    /** On clients. */
    void show(int parts) {
        this.parts = parts;
    }

    /** The blocks were looked at. A batch that needs a part which is gone is given back. */
    void setParts(int count) {
        parts = count;
        if (running() && parts < stage.parts()) giveBack();
    }

    // ---- Work ----

    boolean work(ServerLevel level) {
        status = advance(level);
        boolean worked = status == Status.WORKING;
        stalled = worked ? 0 : Math.min(stalled + 1, COASTING);
        return worked;
    }

    private Status advance(ServerLevel level) {
        if (parts == 0) return Status.NO_DRUM;
        // A data pack may take the recipe away.
        if (running() && (recipe == null || level.getRecipeManager().byKey(recipe).isEmpty())) giveBack();
        if (!running()) {
            Status reason = start(level);
            if (reason != null) return reason;
        }
        return step(level);
    }

    /** Takes in a batch, or returns why it does not. */
    @Nullable
    private Status start(ServerLevel level) {
        ItemStack ore = plant.items.getStackInSlot(index);
        if (ore.getCount() != lastCount) {
            lastCount = ore.getCount();
            waited = 0;
        } else waited++;
        PlantRecipes recipes = PlantRecipes.of(level);
        if (ore.isEmpty() || !recipes.uses(ore)) return Status.NO_ORE;
        if (plant.waitsForFull() && ore.getCount() < ore.getMaxStackSize() && waited < PATIENCE) return Status.NOT_FULL;

        Stage chosen = plant.chosenStage();
        Status reason = Status.NO_ORE;
        for (int s = Math.min(parts, chosen == null ? Stage.values().length : chosen.parts()) - 1; s >= 0; s--) {
            var found = recipes.find(ore, Stage.values()[s]);
            if (found == null) continue;
            // Left to itself, a lane only starts what the tanks hold enough for. It keeps nothing back for other lanes, or one of them would always stand still. If the player chose the stage, it starts and waits for more.
            reason = missing(found.value(), chosen == null ? ore.getCount() : 1);
            if (reason == null) return begin(found, ore);
            if (chosen != null) break;
        }
        return reason;
    }

    @Nullable
    private Status missing(PlantRecipe r, int count) {
        if (plant.lubricant.getFluidAmount() < (long) r.lubricant() * count) return Status.NO_LUBRICANT;
        if (plant.water.getFluidAmount() < (long) r.water() * count) return Status.NO_WATER;
        FluidTank tank = r.acid().isEmpty() ? null : plant.acidTank(r.acid());
        if (!r.acid().isEmpty() && (tank == null || tank.getFluidAmount() < (long) r.acid().getAmount() * count)) return Status.NO_ACID;
        return r.energy() > 0 && plant.energy.stored() == 0 ? Status.NO_AETHER : null;
    }

    @Nullable
    private Status begin(RecipeHolder<PlantRecipe> holder, ItemStack ore) {
        PlantRecipe r = holder.value();
        int count = ore.getCount();
        Effect bonus = plant.essence.next();
        // With extreme settings, a full stack could give more than there are slots for.
        while (count > 1 && !plant.couldEverHold(resultsOf(r, count, bonus == Effect.RICH_LOAD))) count /= 2;
        int all = count;
        boolean richer = bonus == Effect.RICH_LOAD && extra(r, count) > 0;
        List<ItemStack> made = resultsOf(r, count, richer);
        if (!plant.hasRoom(made)) return Status.RESULTS_FULL;

        // If Terra would add nothing here, Lumen from the slot may take its place. That changes no result, so the room is still right.
        if (plant.essence.next(effect -> effect == Effect.THRIFTY || effect == Effect.RICH_LOAD && extra(r, all) > 0) != null) plant.essence.use();
        var rates = plant.rates();
        // Each lane has a batch of its own, so the bonus is settled here and not kept.
        plant.essence.endJob();

        held = plant.items.extractItem(index, count, false);
        lastCount = 0;
        recipe = holder.id();
        stage = r.stage();
        acid = r.acid().isEmpty() ? FluidStack.EMPTY : r.acid().copyWithAmount(r.acid().getAmount() * count);
        // Faster work takes more aether in a tick, but for fewer ticks.
        long energy = Math.round((double) r.energy() * count * Upgrades.use(rates) / Upgrades.speed(rates));
        batch = new Batch(rates.time(r.time()), r.lubricant() * count, r.water() * count, acid.getAmount(), floor(r.sludge() * count * Knob.SLUDGE_AMOUNT.get()), energy);
        corruption = plant.cleaned(r.corruption() * count);
        results = made;
        plant.setChanged();
        return null;
    }

    /** Dust from a batch. Crushing alone makes no slurry, so the setting for its yield does not apply. */
    private static int main(PlantRecipe r, int count) {
        int plain = r.result().getCount() * count;
        return r.stage() == Stage.CRUSH ? plain : Math.max(1, floor(plain * Knob.SLURRY_YIELD.get()));
    }

    /** What Terra adds. */
    private static int extra(PlantRecipe r, int count) {
        return r.stage() == Stage.CRUSH ? 0 : main(r, count) / 10;
    }

    private static List<ItemStack> resultsOf(PlantRecipe r, int count, boolean richer) {
        List<ItemStack> made = new ArrayList<>();
        split(made, r.result(), main(r, count) + (richer ? extra(r, count) : 0));
        for (ItemStack more : r.byproducts()) split(made, more, more.getCount() * count / 2);
        return List.copyOf(made);
    }

    /** As stacks of at most the usual size, because larger ones cannot be saved. */
    private static void split(List<ItemStack> to, ItemStack kind, int count) {
        for (int left = count; left > 0; left -= kind.getMaxStackSize()) to.add(kind.copyWithCount(Math.min(left, kind.getMaxStackSize())));
    }

    /** The settings are decimal numbers, so 3 can turn up as 2.9999999. */
    private static int floor(double value) {
        return (int) Math.floor(value + 1e-6);
    }

    /** One tick of the batch: everything it needs goes in evenly, or nothing does. */
    private Status step(ServerLevel level) {
        int oil = due(LUBRICANT), wash = due(WATER), etch = due(ACID), mud = due(SLUDGE), power = due(AETHER);
        FluidTank acidTank = etch > 0 ? plant.acidTank(acid) : null;
        if (plant.lubricant.getFluidAmount() < oil) return Status.NO_LUBRICANT;
        if (plant.water.getFluidAmount() < wash) return Status.NO_WATER;
        if (etch > 0 && (acidTank == null || acidTank.getFluidAmount() < etch)) return Status.NO_ACID;
        if (plant.energy.stored() < power) return Status.NO_AETHER;
        if (plant.sludge.getSpace() < mud) return Status.SLUDGE_FULL;
        boolean last = batch.isLast();
        // Their slots were kept free, but a command may have filled them.
        if (last && !plant.store(results, true)) return Status.RESULTS_FULL;

        if (oil > 0) plant.lubricant.drain(oil, FluidAction.EXECUTE);
        if (wash > 0) plant.water.drain(wash, FluidAction.EXECUTE);
        if (etch > 0) acidTank.drain(etch, FluidAction.EXECUTE);
        if (mud > 0) plant.addSludge(mud);
        plant.energy.take(power, false);
        batch.advance();
        if (last) {
            List<ItemStack> made = results;
            clear();
            plant.store(made, false);
            if (corruption > 0) Corruption.add(level, plant.getBlockPos(), corruption);
        }
        plant.setChanged();
        return Status.WORKING;
    }

    private int due(int thing) {
        return (int) batch.due(thing);
    }

    /** Forgets the batch and its ore. */
    void clear() {
        held = ItemStack.EMPTY;
        results = List.of();
        recipe = null;
    }

    /** Ends the batch and puts its ore back into the slot. What does not fit there falls out at the front. */
    void giveBack() {
        ItemStack ore = held;
        clear();
        if (ore.isEmpty()) return;
        ItemStack there = plant.items.getStackInSlot(index);
        if (there.isEmpty() || ItemStack.isSameItemSameComponents(there, ore)) {
            int moved = Math.min(ore.getCount(), ore.getMaxStackSize() - there.getCount());
            if (moved > 0) plant.items.setStackInSlot(index, ore.copyWithCount(there.getCount() + moved));
            ore = ore.copyWithCount(ore.getCount() - Math.max(0, moved));
        }
        if (!ore.isEmpty()) {
            Vec3 front = Vec3.atCenterOf(plant.getBlockPos().relative(plant.facing()));
            Containers.dropItemStack(plant.getLevel(), front.x, front.y, front.z, ore);
        }
        plant.setChanged();
    }

    /** The controller is gone. */
    void drop() {
        ItemStack ore = held;
        clear();
        var pos = plant.getBlockPos();
        Containers.dropItemStack(plant.getLevel(), pos.getX(), pos.getY(), pos.getZ(), ore);
    }

    // ---- Saving ----

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Parts", parts);
        if (!running()) return tag;
        tag.put("Held", held.save(registries));
        if (recipe != null) tag.putString("Recipe", recipe.toString());
        tag.putString("Stage", stage.id);
        tag.putInt("Tick", (int) batch.tick());
        tag.putInt("Time", (int) batch.time());
        tag.putInt("Water", (int) batch.total(WATER));
        tag.putInt("Lubricant", (int) batch.total(LUBRICANT));
        tag.putInt("Sludge", (int) batch.total(SLUDGE));
        if (!acid.isEmpty()) tag.put("Acid", acid.save(registries));
        tag.putLong("Energy", batch.total(AETHER));
        tag.putFloat("Corruption", corruption);
        ListTag list = new ListTag();
        results.forEach(stack -> list.add(stack.save(registries)));
        tag.put("Results", list);
        return tag;
    }

    void load(HolderLookup.Provider registries, CompoundTag tag) {
        clear();
        parts = tag.getInt("Parts");
        if (!tag.contains("Held")) return;
        held = ItemStack.parseOptional(registries, tag.getCompound("Held"));
        recipe = ResourceLocation.tryParse(tag.getString("Recipe"));
        stage = Stage.CRUSH;
        for (Stage s : Stage.values()) if (s.id.equals(tag.getString("Stage"))) stage = s;
        acid = FluidStack.parseOptional(registries, tag.getCompound("Acid"));
        batch = new Batch(Math.max(1, tag.getInt("Time")), Math.max(0, tag.getInt("Lubricant")), Math.max(0, tag.getInt("Water")), acid.getAmount(), Math.max(0, tag.getInt("Sludge")), Math.max(0, tag.getLong("Energy")));
        batch.load(tag.getInt("Tick"));
        corruption = tag.getFloat("Corruption");
        List<ItemStack> made = new ArrayList<>();
        for (Tag stack : tag.getList("Results", Tag.TAG_COMPOUND)) made.add(ItemStack.parseOptional(registries, (CompoundTag) stack));
        // An item of a mod that is gone. Without it the batch would be short, so the ore is given back at the next tick.
        if (made.isEmpty() || made.stream().anyMatch(ItemStack::isEmpty) || tag.contains("Acid") && acid.isEmpty()) recipe = null;
        results = List.copyOf(made);
    }
}
