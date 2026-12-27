package com.aetherworks.machine;

import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.equipment.EquipmentContent;
import net.minecraft.core.component.DataComponentMap;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.aetherworks.config.Knob;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.Hazards;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.multiblock.ForgePattern;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.network.NetworkNode;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.coreenergy.EnergyPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.EmptyItemHandler;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** The one block entity behind every machine. {@link MachineType} decides what it does. */
public class MachineBlockEntity extends BlockEntity implements MenuProvider, NetworkNode, Clearable {
    public static final int TAP_RANGE = 4;
    /** A tap leaves this share of a node alone unless it has a redstone signal. */
    public static final float SAFE_LEVEL = 0.10f;
    private static final int BURNER_OUTPUT = 40;
    /** Most a tap draws from its node at once. */
    private static final int TAP_AETHER = 2;
    private static final int TAP_ENERGY_PER_AETHER = 60;
    /** With less than this to spare, a node only gives what it regains, and drawing faster gains nothing. */
    private static final int DEEP_DRAW_RESERVE = 20;
    /** What a battery gains each tick from Lumen. */
    private static final int ESSENCE_CHARGE = 20;

    public final MachineType type;
    public final MachineEnergy energy;
    public final ItemStackHandler items;
    public final FluidTank[] tanks;
    /** The input and output slots, without the upgrades. */
    private final IItemHandler contents;
    private final SideMode[] sides = new SideMode[6];
    private final int[] upgradeSlots;

    int progress;
    int maxProgress;
    boolean formed;
    private int formedCheck;
    private int stalled;
    private int lastSignal = -1;
    @Nullable private RecipeHolder<MachineRecipe> current;
    /** The recipe that progress belongs to. Saved, so reloading a world does not restart it. */
    @Nullable private ResourceLocation recipeId;
    private boolean recheck = true;
    /** Hundredths of a tick that a raised machine is ahead. */
    private int ahead;
    /** The time of the step that runs now. A raised machine has more steps than the world has ticks. */
    private long time;
    /** Whether it has a Conduit Upgrade. Kept, so that the network hears when it changes. */
    private boolean conducting;
    /** Aether for each tick of the unit that the Fuel Engine is burning. Its tank may hold another fuel by now. */
    private int engineOutput;
    /** Corruption the engine has caused but not yet released. Small amounts are not worth changing a chunk for. */
    private float engineCorruption;
    /** The essence taken from the last shard, and how often it can still be used. */
    @Nullable private Essence essence;
    private int essenceUses;
    /** Jobs that a recipe machine has ever finished. Whoever sent the things can tell by it whether they were used or taken out. */
    private int finishedJobs;
    /** The bonus of the current job, or of this moment for machines without jobs. */
    @Nullable private Effect bonus;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MACHINE_BE.get(), pos, state);
        this.type = ((MachineBlock) state.getBlock()).type;
        this.upgradeSlots = type.upgradeSlots();
        this.energy = new MachineEnergy(type.energy * MachineType.storage(raised()), this::setChanged);
        this.items = new ItemStackHandler(type.slots()) {
            @Override protected void onContentsChanged(int slot) { contentsChanged(); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return acceptsItem(slot, stack); }
        };
        // A wrapper may not cover zero slots, and some machines only handle fluids.
        this.contents = type.firstUpgrade() == 0 ? EmptyItemHandler.INSTANCE : new RangedWrapper(items, 0, type.firstUpgrade());
        this.tanks = new FluidTank[type.tanks()];
        for (int i = 0; i < tanks.length; i++)
            tanks[i] = new FluidTank(tankCapacity()) {
                @Override protected void onContentsChanged() { contentsChanged(); }
            };
        Arrays.fill(sides, SideMode.BOTH);
    }

    /** How often it was raised: 0 for a new machine. */
    public int raised() {
        return getBlockState().getValue(MachineBlock.LEVEL);
    }

    public int tankCapacity() {
        return MachineType.TANK_CAPACITY * MachineType.storage(raised());
    }

    /** The game calls this when a kit has raised the machine. Everything in it stays. */
    @Override
    public void setBlockState(BlockState state) {
        int before = raised();
        super.setBlockState(state);
        if (raised() == before) return;
        energy.resize(type.energy * MachineType.storage(raised()));
        for (FluidTank tank : tanks) tank.setCapacity(tankCapacity());
        recheck = true;
    }

    /** Whether the machine has that upgrade slot at its level. */
    boolean hasSlot(int slot) {
        return type.levelOf(slot) <= raised();
    }

    void contentsChanged() {
        recheck = true;
        setChanged();
        updateConducting();
    }

    /** Working machines change every tick, so comparators are told separately and only when their signal changes. */
    @Override
    public void setChanged() {
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    // ---- Ticking ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity be) {
        be.siphon((ServerLevel) level);
        int raised = be.raised();
        be.time = raised == 0 || be.time == 0 ? level.getGameTime() : be.time + 1;
        boolean active = be.step((ServerLevel) level);
        // The jobs of recipe machines are shorter instead, so that the screen can tell how long they take.
        if (raised > 0 && be.type.kind != MachineType.Kind.RECIPE && (be.ahead += MachineType.SPEED_PER_LEVEL * raised) >= 100) {
            be.ahead -= 100;
            be.time++;
            be.step((ServerLevel) level);
        }
        // Short pauses, such as waiting one tick for power, should not make the front flicker.
        be.stalled = active ? 0 : Math.min(be.stalled + 1, 20);
        boolean lit = active || (state.getValue(MachineBlock.LIT) && be.stalled < 20);
        if (state.getValue(MachineBlock.LIT) != lit) level.setBlock(pos, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_CLIENTS);
        int signal = be.comparatorLevel();
        if (signal != be.lastSignal) {
            be.lastSignal = signal;
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
    }

    private boolean step(ServerLevel level) {
        return switch (type.kind) {
            case RECIPE -> tickRecipe(level);
            case GENERATOR -> tickBurner(level);
            case BATTERY -> tickBattery(level);
            case TAP -> tickTap(level);
            case PURIFIER -> tickPurifier(level);
            case ENGINE -> tickEngine(level);
        };
    }

    private boolean tickRecipe(ServerLevel level) {
        if (type.isMultiblock() && !checkFormed(level)) return false;

        if (recheck || level.getGameTime() % 100 == 0) {
            recheck = false;
            current = findRecipe(level);
            ResourceLocation id = current == null ? null : current.id();
            if (!Objects.equals(id, recipeId)) progress = 0;
            if (bonus != null && progress == 0 && current != null && !helps(bonus, current.value())) {
                // Paid for a job that was swapped for another.
                bonus = null;
                essenceUses++;
            }
            recipeId = id;
            maxProgress = current == null ? 0 : duration(current.value());
        }
        if (current == null) return false;
        MachineRecipe recipe = current.value();
        if (energy.stored() < energyCost(recipe) || !fitsOutputs(recipe)) return false;
        if (progress == 0 && bonus == null && helps(nextEffect(), recipe) && useEssence()) {
            maxProgress = duration(recipe);
            // More output needs more room.
            if (!fitsOutputs(recipe)) return false;
        }
        energy.take(energyCost(recipe), false);
        if (++progress >= maxProgress) {
            progress = 0;
            finish(recipe);
            if (recipe.corruption() > 0) Corruption.add(level, worldPosition, cleaned(recipe.corruption()));
            bonus = null;
        }
        setChanged();
        return true;
    }

    /** The structure is large, so it is only looked at once a second. */
    private boolean checkFormed(ServerLevel level) {
        if (--formedCheck <= 0) {
            formedCheck = 20;
            formed = ForgePattern.matches(level, worldPosition, getBlockState().getValue(MachineBlock.FACING));
        }
        return formed;
    }

    private boolean tickBurner(ServerLevel level) {
        // A full burner holds its fire, so no fuel is wasted.
        boolean room = energy.stored() < energy.capacity;
        if (progress <= 0 && room) {
            ItemStack fuel = items.getStackInSlot(0);
            int burn = fuel.getBurnTime(null);
            if (burn > 0) {
                bonus = null;
                if (nextEffect() != Effect.CLEAN || Corruption.enabled()) useEssence();
                if (bonus == Effect.LONG_BURN) burn = burn * 3 / 2;
                maxProgress = progress = Math.max(1, burn / 2);
                ItemStack remainder = fuel.getCraftingRemainingItem();
                fuel.shrink(1);
                if (fuel.isEmpty()) items.setStackInSlot(0, remainder);
                else if (!remainder.isEmpty()) Block.popResource(level, worldPosition, remainder);
                contentsChanged();
            }
        }
        boolean burning = progress > 0 && room;
        if (burning) {
            progress--;
            energy.add(Knob.GENERATOR_OUTPUT.scale(BURNER_OUTPUT), false);
            if (time % 200 == 0) Corruption.add(level, worldPosition, cleaned(0.5f));
            setChanged();
        }
        pushEnergy(400);
        return burning;
    }

    /** Burns fluid fuel in units. A unit that has begun is saved, so nothing is lost to a full buffer or a reload. */
    private boolean tickEngine(ServerLevel level) {
        if (progress <= 0 && tanks[0].getFluidAmount() >= EngineFuel.UNIT) {
            EngineFuel fuel = EngineFuel.of(tanks[0].getFluid());
            if (fuel != null && energy.capacity - energy.stored() >= Knob.GENERATOR_OUTPUT.scale(fuel.output())) {
                bonus = null;
                if (nextEffect() != Effect.CLEAN || fuel.corruption() > 0 && Corruption.enabled()) useEssence();
                tanks[0].drain(EngineFuel.UNIT, IFluidHandler.FluidAction.EXECUTE);
                engineOutput = fuel.output();
                // Half ticks are given in turns, so that short units gain their full half as well.
                maxProgress = progress = bonus == Effect.LONG_BURN ? (3 * fuel.ticks() + (essenceUses & 1)) / 2 : fuel.ticks();
                engineCorruption += cleaned(fuel.corruption() * EngineFuel.UNIT / 1000f);
                if (engineCorruption >= 0.5f) {
                    Corruption.add(level, worldPosition, engineCorruption);
                    engineCorruption = 0;
                }
            }
        }
        int made = progress > 0 ? Knob.GENERATOR_OUTPUT.scale(engineOutput) : 0;
        boolean burning = made > 0 && energy.capacity - energy.stored() >= made;
        if (burning) {
            progress--;
            energy.add(made, false);
        }
        pushEnergy(2000);
        return burning;
    }

    private boolean tickBattery(ServerLevel level) {
        bonus = null;
        Effect next = nextEffect();
        int gain = next == null ? 0 : Knob.GENERATOR_OUTPUT.scale(next == Effect.DARK_CHARGE ? 3 * ESSENCE_CHARGE : ESSENCE_CHARGE);
        if (gain > 0 && energy.capacity - energy.stored() >= gain && useEssence()) {
            energy.add(gain, false);
            if (bonus == Effect.DARK_CHARGE && time % 200 == 0) Corruption.add(level, worldPosition, 1);
        }
        EnergyPort item = items.getStackInSlot(0).getCapability(CoreEnergy.ITEM);
        if (item != null) energy.give(item, 1000);
        // The face of the battery is its output; every other side charges it.
        pushEnergyTo(getBlockState().getValue(MachineBlock.FACING), 2000);
        return energy.stored() > 0;
    }

    private boolean tickTap(ServerLevel level) {
        pushEnergy(2000);
        if (time % 5 != 0) return stalled == 0;
        NodeBlockEntity node = NodeIndex.nearest(level, worldPosition, TAP_RANGE);
        if (node == null) return false;
        boolean overdraw = level.hasNeighborSignal(worldPosition);
        int perAether = Knob.GENERATOR_OUTPUT.scale(TAP_ENERGY_PER_AETHER);
        boolean energyRoom = energy.capacity - energy.stored() >= perAether * TAP_AETHER;
        boolean fluidRoom = tanks[0].getSpace() >= 5 * TAP_AETHER;
        if (!energyRoom && !fluidRoom) return false;
        boolean gentle = upgrades(ModItems.PRESERVATION_UPGRADE.get()) > 0;
        int spare = node.aether() - node.safeLevel();
        // A careful tap slows down where others start to do harm.
        if (gentle && overdraw && spare <= 0 && time % 10 != 0) return stalled == 0;
        int left = !overdraw || gentle && spare > 0 ? spare : node.aether();
        if (left <= 0) return false;
        bonus = null;
        // Only with something to gain: more aether to draw and room for all of it, or room for more liquid.
        Effect next = nextEffect();
        int space = tanks[0].getSpace(), charge = energy.capacity - energy.stored();
        if (next == Effect.DEEP_DRAW ? left >= DEEP_DRAW_RESERVE && (!energyRoom || charge >= 2 * perAether * TAP_AETHER) && (!fluidRoom || space >= 10 * TAP_AETHER)
                : space >= 15 * TAP_AETHER / 2) useEssence();
        int want = Math.min(bonus == Effect.DEEP_DRAW ? 2 * TAP_AETHER : TAP_AETHER, left);
        int drawn = gentle ? node.drainGently(want) : node.drain(want);
        if (energyRoom) energy.add(perAether * drawn, false);
        if (fluidRoom) tanks[0].fill(ModFluids.LIQUID_AETHER.stack(bonus == Effect.MORE_LIQUID ? 15 * drawn / 2 : 5 * drawn), IFluidHandler.FluidAction.EXECUTE);
        if (level.random.nextInt(60) == 0) {
            insertOutput(new ItemStack(ModItems.essenceShard(node.strongestEssence())));
        }
        return drawn > 0;
    }

    /** With Siphon Upgrades a machine fills its own buffer from a node, but never takes so much that it does harm. */
    private void siphon(ServerLevel level) {
        if (level.getGameTime() % 5 != 0) return;
        int count = Upgrades.siphons(items, upgradeSlots);
        if (count == 0 || type.isSource()) return;
        int perAether = Knob.GENERATOR_OUTPUT.scale(TAP_ENERGY_PER_AETHER);
        int room = (energy.capacity - energy.stored()) / perAether;
        if (room <= 0) return;
        NodeBlockEntity node = NodeIndex.nearest(level, worldPosition, TAP_RANGE);
        if (node == null) return;
        int want = Math.min(Math.min(room, TAP_AETHER * count), node.aether() - node.safeLevel());
        if (want > 0) energy.add(perAether * node.drain(want), false);
    }

    private boolean tickPurifier(ServerLevel level) {
        if (time % 20 != 0) return stalled == 0;
        int cost = Knob.ENERGY_USE.scale(400);
        if (energy.stored() < cost) return false;
        boolean worked = false, sludge = tanks[0].getFluidAmount() >= 100 && tanks[1].fill(new FluidStack(Fluids.WATER, 90), IFluidHandler.FluidAction.SIMULATE) == 90;
        boolean dirty = Corruption.canCleanse(level, worldPosition);
        bonus = null;
        if (nextEffect() == Effect.PANNING ? sludge : dirty) useEssence();
        if (sludge) {
            tanks[0].drain(100, IFluidHandler.FluidAction.EXECUTE);
            tanks[1].fill(new FluidStack(Fluids.WATER, 90), IFluidHandler.FluidAction.EXECUTE);
            if (level.random.nextInt(bonus == Effect.PANNING ? 5 : 10) == 0) insertOutput(new ItemStack(MaterialItems.item(AetherMaterial.AETHERIUM, Form.DUST)));
            worked = true;
        }
        if (dirty) {
            Corruption.cleanse(level, worldPosition, 1, bonus == Effect.CLEANSING ? 4f : 2f);
            worked = true;
        }
        if (worked) energy.take(cost, false);
        return worked;
    }

    // ---- Essences ----

    /** What the essence in use does, or the next shard if there is none. Null without either. */
    @Nullable
    private Effect nextEffect() {
        return EssenceBonus.effect(type, essenceUses > 0 ? essence : EssenceBonus.shard(items.getStackInSlot(type.essenceSlot())));
    }

    /** Spends one use and sets the bonus. Returns false if there is no essence. */
    private boolean useEssence() {
        Effect next = nextEffect();
        if (next == null) return false;
        if (essenceUses <= 0) {
            essence = EssenceBonus.shard(items.extractItem(type.essenceSlot(), 1, false));
            essenceUses = EssenceBonus.uses(type);
        }
        essenceUses--;
        bonus = next;
        setChanged();
        return true;
    }

    /** Saves essence for jobs where it makes a difference. */
    private static boolean helps(@Nullable Effect effect, MachineRecipe recipe) {
        if (effect == null) return false;
        return switch (effect) {
            // Not for ingots: ground up and smelted again and again, they would grow without end.
            case RICH_ORE -> recipe.outputs().stream().mapToInt(ItemStack::getCount).sum() > recipe.inputs().stream().mapToInt(SizedIngredient::count).sum();
            case THRIFTY -> recipe.energy() > 0;
            case RICH_SPIN -> !recipe.outputs().isEmpty();
            case MORE_SLURRY -> recipe.fluidOutputs().stream().anyMatch(f -> ModFluids.isSlurry(f.getFluid()));
            case SPARING -> recipe.fluidInputs().stream().anyMatch(f -> f.ingredient().test(ModFluids.LIQUID_AETHER.stack(1)));
            case CLEAN -> recipe.corruption() > 0 && Corruption.enabled();
            default -> true;
        };
    }

    /** What is left of that much corruption after essence and Ward Upgrades. */
    private float cleaned(float corruption) {
        return (bonus == Effect.CLEAN ? corruption / 4 : corruption) * Upgrades.corruptionFactor(items, upgradeSlots);
    }

    @Nullable
    public Essence essence() {
        return essenceUses > 0 || bonus != null ? essence : null;
    }

    public int essenceUses() {
        return essenceUses;
    }

    // ---- Recipes ----

    /** The matching recipe that uses the most inputs, so a simple one never eats part of a bigger one. Ties go to the one in progress. */
    @Nullable
    private RecipeHolder<MachineRecipe> findRecipe(ServerLevel level) {
        if (type.smelts()) return MachineRecipes.smelt(level, items.getStackInSlot(0));
        RecipeHolder<MachineRecipe> best = null;
        int bestSize = -1;
        for (var holder : MachineRecipes.of(level, type).recipes) {
            int size = holder.value().inputs().size() + holder.value().fluidInputs().size() + (holder.value().catalyst().isPresent() ? 1 : 0);
            if (size < bestSize || size == bestSize && !holder.id().equals(recipeId) || !inputsMatch(holder.value())) continue;
            best = holder;
            bestSize = size;
        }
        return best;
    }

    /** Whether what is in it now is enough for a job, even if it cannot begin yet. */
    public boolean hasWork() {
        return type.kind == MachineType.Kind.RECIPE && findRecipe((ServerLevel) level) != null;
    }

    public int finishedJobs() {
        return finishedJobs;
    }

    /** Finds which slot feeds each ingredient, or null if something is missing. */
    @Nullable
    private int[] matchItems(MachineRecipe recipe) {
        int free = type.itemsIn;
        if (recipe.catalyst().isPresent()) {
            free--;
            if (!recipe.catalyst().get().test(items.getStackInSlot(free))) return null;
        }
        int[] chosen = new int[recipe.inputs().size()];
        return chosen.length <= free && assign(recipe.inputs(), 0, chosen, new boolean[free]) ? chosen : null;
    }

    /** Tries every slot for ingredient i, because one stack may suit several ingredients. */
    private boolean assign(List<SizedIngredient> wanted, int i, int[] chosen, boolean[] used) {
        if (i == chosen.length) return true;
        for (int slot = 0; slot < used.length; slot++) {
            if (used[slot] || !wanted.get(i).test(items.getStackInSlot(slot))) continue;
            used[slot] = true;
            chosen[i] = slot;
            if (assign(wanted, i + 1, chosen, used)) return true;
            used[slot] = false;
        }
        return false;
    }

    private boolean inputsMatch(MachineRecipe recipe) {
        if (recipe.fluidInputs().size() > type.tanksIn || recipe.fluidOutputs().size() > type.tanksOut || matchItems(recipe) == null) return false;
        for (int i = 0; i < recipe.fluidInputs().size(); i++)
            if (!recipe.fluidInputs().get(i).test(tanks[i].getFluid())) return false;
        return true;
    }

    /**
     * Whether everything that one job uses up would fit in the input slots and tanks now, each thing in a place of its own.
     * What is there already counts, so the same job fits again until the slots are full. A catalyst is not looked at.
     */
    public boolean canAccept(MachineRecipe recipe) {
        if (isRemoved() || !recipe.machine().equals(type.id) || recipe.fluidInputs().size() > type.tanksIn) return false;
        int free = type.catalyst ? type.itemsIn - 1 : type.itemsIn;
        if (recipe.inputs().size() > free || !room(recipe.inputs(), 0, new boolean[free])) return false;
        for (int i = 0; i < recipe.fluidInputs().size(); i++) {
            var wanted = recipe.fluidInputs().get(i);
            FluidStack held = tanks[i].getFluid();
            if (!held.isEmpty() && !wanted.ingredient().test(held) || held.getAmount() + wanted.amount() > tanks[i].getCapacity()) return false;
        }
        return true;
    }

    /** Tries every slot for ingredient i, as {@link #assign} does. A slot that holds the ingredient must take it, because pipes never use a second one. */
    private boolean room(List<SizedIngredient> wanted, int i, boolean[] used) {
        if (i == wanted.size()) return true;
        SizedIngredient next = wanted.get(i);
        for (int slot = 0; slot < used.length; slot++) {
            ItemStack held = items.getStackInSlot(slot);
            if (used[slot] || !held.isEmpty() && !next.ingredient().test(held)) continue;
            int most = held.isEmpty() ? Arrays.stream(next.ingredient().getItems()).mapToInt(ItemStack::getMaxStackSize).max().orElse(0) : held.getMaxStackSize();
            if (held.getCount() + next.count() > Math.min(most, items.getSlotLimit(slot))) continue;
            used[slot] = true;
            if (room(wanted, i + 1, used)) return true;
            used[slot] = false;
        }
        return false;
    }

    /** How much of a fluid that a recipe names really comes out, with the settings of the world. */
    public static int realAmount(MachineType type, FluidStack fluid) {
        int amount = fluid.getAmount();
        if (type == MachineType.SLURRY_WASHER && fluid.is(ModFluids.SLUDGE.source().get())) amount = Knob.SLUDGE_AMOUNT.scale(amount);
        if ((type == MachineType.SLURRY_WASHER || type == MachineType.LEACHING_VAT) && ModFluids.isCleanSlurry(fluid.getFluid())) amount = Knob.SLURRY_YIELD.scale(amount);
        return amount;
    }

    private List<FluidStack> scaledFluids(MachineRecipe recipe) {
        List<FluidStack> out = new ArrayList<>();
        for (FluidStack fluid : recipe.fluidOutputs()) {
            int amount = realAmount(type, fluid);
            boolean sludge = fluid.is(ModFluids.SLUDGE.source().get());
            if (bonus == Effect.LESS_SLUDGE && sludge) amount /= 2;
            if (bonus == Effect.MORE_SLURRY && ModFluids.isSlurry(fluid.getFluid())) amount = amount * 23 / 20;
            out.add(fluid.copyWithAmount(amount));
        }
        return out;
    }

    private boolean fitsOutputs(MachineRecipe recipe) {
        ItemStack[] slots = outputSlots();
        for (ItemStack output : recipe.outputs()) if (!mergeInto(slots, output.copy())) return false;
        if (mayGiveMore() && !mergeInto(slots, recipe.outputs().getFirst().copyWithCount(1))) return false;
        List<FluidStack> fluids = scaledFluids(recipe);
        for (int i = 0; i < fluids.size(); i++)
            if (tanks[type.tanksIn + i].fill(fluids.get(i), IFluidHandler.FluidAction.SIMULATE) < fluids.get(i).getAmount()) return false;
        return true;
    }

    private boolean mayGiveMore() {
        return bonus == Effect.RICH_ORE || bonus == Effect.RICH_CRYSTAL || bonus == Effect.RICH_SPIN;
    }

    private ItemStack[] outputSlots() {
        ItemStack[] slots = new ItemStack[type.itemsOut];
        for (int i = 0; i < slots.length; i++) slots[i] = items.getStackInSlot(type.itemsIn + i).copy();
        return slots;
    }

    /** Tops up matching stacks first, then uses an empty slot. */
    private static boolean mergeInto(ItemStack[] slots, ItemStack stack) {
        for (ItemStack slot : slots) {
            if (slot.isEmpty() || !ItemStack.isSameItemSameComponents(slot, stack)) continue;
            int moved = Math.min(stack.getCount(), slot.getMaxStackSize() - slot.getCount());
            slot.grow(moved);
            stack.shrink(moved);
        }
        for (int i = 0; i < slots.length && !stack.isEmpty(); i++) {
            if (!slots[i].isEmpty()) continue;
            slots[i] = stack.copyAndClear();
        }
        return stack.isEmpty();
    }

    private void finish(MachineRecipe recipe) {
        int[] chosen = matchItems(recipe);
        if (chosen == null) return;
        finishedJobs++;
        for (int i = 0; i < chosen.length; i++) items.extractItem(chosen[i], recipe.inputs().get(i).count(), false);
        boolean spared = bonus == Effect.SPARING && level.random.nextInt(4) == 0;
        if (!spared) for (int i = 0; i < recipe.fluidInputs().size(); i++)
            tanks[i].drain(recipe.fluidInputs().get(i).amount(), IFluidHandler.FluidAction.EXECUTE);
        for (ItemStack output : recipe.outputs()) insertOutput(output);
        if (mayGiveMore() && level.random.nextInt(4) == 0) insertOutput(recipe.outputs().getFirst().copyWithCount(1));
        List<FluidStack> fluids = scaledFluids(recipe);
        for (int i = 0; i < fluids.size(); i++) tanks[type.tanksIn + i].fill(fluids.get(i), IFluidHandler.FluidAction.EXECUTE);
        recheck = true;
    }

    /** Adds a copy of the stack to the output slots, or does nothing if it does not fit. */
    private void insertOutput(ItemStack stack) {
        ItemStack[] slots = outputSlots();
        if (mergeInto(slots, stack.copy()))
            for (int i = 0; i < slots.length; i++) items.setStackInSlot(type.itemsIn + i, slots[i]);
    }

    private int upgrades(Item item) {
        return Upgrades.count(items, upgradeSlots, item);
    }

    /** The speed that comes from its level alone. */
    private double levelSpeed() {
        return 1 + MachineType.SPEED_PER_LEVEL * raised() / 100.0;
    }

    private int duration(MachineRecipe recipe) {
        return Math.max(1, (int) Math.round(recipe.time() / (levelSpeed() * Upgrades.speedFactor(items, upgradeSlots, bonus == Effect.FAST))));
    }

    private int energyCost(MachineRecipe recipe) {
        // Faster, but no dearer: a job of a raised machine uses its aether in less time.
        double factor = levelSpeed() * Upgrades.energyFactor(items, upgradeSlots, bonus == Effect.THRIFTY);
        return recipe.energy() == 0 ? 0 : Math.max(1, (int) Math.round(recipe.energy() * factor));
    }

    // ---- Energy output ----

    private void pushEnergy(int max) {
        for (Direction side : Direction.values()) pushEnergyTo(side, max);
    }

    private void pushEnergyTo(Direction side, int max) {
        if (energy.stored() <= 0 || !sides[side.ordinal()].output) return;
        EnergyPort target;
        if (conducting) {
            // With a Conduit Upgrade it reaches through links, as conduits do.
            Place next = PipeNetworks.neighbour(this, side);
            target = next == null || !PipeNetworks.isReady(next) ? null : next.level().getCapability(CoreEnergy.BLOCK, next.pos(), next.face());
        } else target = level.getCapability(CoreEnergy.BLOCK, worldPosition.relative(side), side.getOpposite());
        if (target != null) energy.give(target, max);
    }

    // ---- What goes where ----

    public boolean acceptsItem(int slot, ItemStack stack) {
        if (slot == type.essenceSlot()) return EssenceBonus.effect(type, EssenceBonus.shard(stack)) != null;
        if (slot >= type.firstUpgrade()) {
            if (!hasSlot(slot)) return false;
            if (stack.is(ModItems.CONDUIT_UPGRADE.get())) return true;
            if (stack.is(ModItems.PRESERVATION_UPGRADE.get())) return type.kind == MachineType.Kind.TAP;
            if (Upgrades.isChronal(stack)) return type.kind == MachineType.Kind.RECIPE && Upgrades.chronalFits(items, upgradeSlots, slot);
            Upgrades.Module module = Upgrades.module(stack);
            // The better ones need a machine of a higher level.
            if (module == null || module.step() > raised()) return false;
            return switch (module.kind()) {
                case SIPHON -> !type.isSource();
                case WARD -> type.kind == MachineType.Kind.RECIPE || type.kind == MachineType.Kind.GENERATOR || type.kind == MachineType.Kind.ENGINE;
                case SPEED, EFFICIENCY -> type.kind != MachineType.Kind.ENGINE;
            };
        }
        if (slot >= type.itemsIn) return false;
        return switch (type.kind) {
            case GENERATOR -> stack.getBurnTime(null) > 0;
            case BATTERY -> stack.getCapability(CoreEnergy.ITEM) != null;
            case RECIPE -> level == null || MachineRecipes.of(level, type).uses(stack, type.catalyst && slot == type.itemsIn - 1);
            default -> false;
        };
    }

    private boolean acceptsFluid(int tank, FluidStack stack) {
        if (type.kind == MachineType.Kind.PURIFIER) return stack.is(ModFluids.SLUDGE.source().get());
        if (type.kind == MachineType.Kind.ENGINE) return EngineFuel.of(stack) != null;
        return MachineRecipes.of(level, type).uses(stack, tank);
    }

    public SideMode side(Direction side) {
        return sides[side.ordinal()];
    }

    public SideMode cycleSide(Direction side) {
        sides[side.ordinal()] = sides[side.ordinal()].next();
        setChanged();
        PipeNetworks.invalidate(level, worldPosition);
        level.invalidateCapabilities(worldPosition);
        // Lets pipes redraw their connection to this side.
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        return sides[side.ordinal()];
    }

    // ---- With a Conduit Upgrade a machine is part of the conduit network it touches ----

    private void updateConducting() {
        boolean now = upgrades(ModItems.CONDUIT_UPGRADE.get()) > 0;
        if (now == conducting) return;
        conducting = now;
        if (level == null) return;
        PipeNetworks.invalidate(level, worldPosition);
        level.invalidateCapabilities(worldPosition);
    }

    @Nullable
    @Override
    public PipeKind carries() {
        return conducting ? PipeKind.POWER : null;
    }

    /** Networks work both ways, so a side set to input or output only is treated as a neighbour instead. */
    @Override
    public boolean joins(Direction side) {
        return conducting && sides[side.ordinal()] == SideMode.BOTH;
    }

    @Override
    public boolean accepts(Direction side) {
        return conducting && sides[side.ordinal()].input;
    }

    @Override
    public boolean delivers(Direction side) {
        return conducting && sides[side.ordinal()].output;
    }

    /** A machine that uses aether, or a battery, takes its share of what passes through. */
    @Nullable
    @Override
    public EnergyPort wants() {
        return type.isSource() ? null : energy.view(true, false);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (conducting) PipeNetworks.invalidate(level, worldPosition);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (conducting && level != null) PipeNetworks.invalidate(level, worldPosition);
    }

    /** Shares aether out to the whole network, this machine included. Taking aether out still uses its own buffer. */
    private EnergyPort conductingView(@Nullable Direction side, SideMode mode) {
        boolean gives = type.isSource() || type.kind == MachineType.Kind.BATTERY && (side == null || side == getBlockState().getValue(MachineBlock.FACING));
        EnergyPort own = energy.view(false, gives && mode.output);
        return new EnergyPort() {
            @Override
            public long insert(long amount, boolean simulate) {
                if (!conducting || !mode.input) return 0;
                return PipeNetworks.insertEnergy(MachineBlockEntity.this, amount, PipeNetworks.neighbour(MachineBlockEntity.this, side), 0, simulate);
            }

            @Override public long extract(long amount, boolean simulate) { return own.extract(amount, simulate); }
            @Override public long stored() { return own.stored(); }
            // Always shows some room, or other mods would stop sending when its own buffer is full.
            @Override public long capacity() { return own.capacity() + PipeNetworks.CONDUIT_LIMIT; }
            @Override public boolean canExtract() { return own.canExtract(); }
            @Override public boolean canInsert() { return conducting && mode.input; }
        };
    }

    // ---- Capabilities. A null side means unrestricted access. ----

    @Nullable
    public EnergyPort energyView(@Nullable Direction side) {
        SideMode mode = side == null ? SideMode.BOTH : sides[side.ordinal()];
        if (mode == SideMode.OFF) return null;
        if (conducting) return conductingView(side, mode);
        if (type.kind == MachineType.Kind.BATTERY) {
            boolean front = side == getBlockState().getValue(MachineBlock.FACING);
            return energy.view(mode.input && !front, mode.output && (side == null || front));
        }
        return energy.view(!type.isSource() && mode.input, type.isSource() && mode.output);
    }

    @Nullable
    public IItemHandler itemView(@Nullable Direction side) {
        SideMode mode = side == null ? SideMode.BOTH : sides[side.ordinal()];
        if (mode == SideMode.OFF) return null;
        // The essence slot comes last, after the inputs and outputs. Upgrades cannot be reached from outside.
        int last = type.firstUpgrade();
        return new IItemHandler() {
            private int real(int slot) { return slot == last ? type.essenceSlot() : slot; }
            @Override public int getSlots() { return last + 1; }
            @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(real(slot)); }
            @Override public int getSlotLimit(int slot) { return items.getSlotLimit(real(slot)); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return !isRemoved() && mode.input && (slot < type.itemsIn || slot == last) && items.isItemValid(real(slot), stack); }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!isItemValid(slot, stack)) return stack;
                // Keep automation from filling every input slot with the same ingredient.
                if (slot != last && items.getStackInSlot(slot).isEmpty())
                    for (int i = 0; i < type.itemsIn; i++)
                        if (i != slot && ItemStack.isSameItemSameComponents(items.getStackInSlot(i), stack)) return stack;
                if (slot == last && isAlsoInput(stack)) {
                    // Recipes come first: only one at a time is kept as an essence, and the rest goes to the inputs.
                    if (!items.getStackInSlot(real(slot)).isEmpty()) return stack;
                    ItemStack rest = items.insertItem(real(slot), stack.copyWithCount(1), simulate);
                    return rest.isEmpty() ? stack.copyWithCount(stack.getCount() - 1) : stack;
                }
                return items.insertItem(real(slot), stack, simulate);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return !isRemoved() && mode.output && slot != last && (slot >= type.itemsIn || isSpent(items.getStackInSlot(slot))) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }
        };
    }

    private boolean isAlsoInput(ItemStack stack) {
        for (int i = 0; i < type.itemsIn; i++) if (items.isItemValid(i, stack)) return true;
        return false;
    }

    /** Whether an input slot is done with its item: a charged item, or the empty bucket left by burnt lava. */
    private boolean isSpent(ItemStack stack) {
        return switch (type.kind) {
            case BATTERY -> isFull(stack);
            case GENERATOR -> stack.getBurnTime(null) <= 0;
            default -> false;
        };
    }

    private static boolean isFull(ItemStack stack) {
        EnergyPort e = stack.getCapability(CoreEnergy.ITEM);
        return e == null || e.stored() >= e.capacity();
    }

    @Nullable
    public IFluidHandler fluidView(@Nullable Direction side) {
        SideMode mode = side == null ? SideMode.BOTH : sides[side.ordinal()];
        if (mode == SideMode.OFF || tanks.length == 0) return null;
        return new IFluidHandler() {
            @Override public int getTanks() { return tanks.length; }
            @Override public FluidStack getFluidInTank(int tank) { return tanks[tank].getFluid(); }
            @Override public int getTankCapacity(int tank) { return tanks[tank].getCapacity(); }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return mode.input && tank < type.tanksIn && acceptsFluid(tank, stack); }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                // Ports and other mods may hold on to this for a moment after the machine is gone.
                if (resource.isEmpty() || isRemoved()) return 0;
                // Two input tanks must never hold the same fluid, or the machine could never get its other one.
                for (int i = 0; i < type.tanksIn; i++)
                    if (FluidStack.isSameFluidSameComponents(tanks[i].getFluid(), resource)) return mode.input ? tanks[i].fill(resource, action) : 0;
                for (int i = 0; i < type.tanksIn; i++) if (tanks[i].isEmpty() && isFluidValid(i, resource)) return tanks[i].fill(resource, action);
                return 0;
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                if (mode.output && !isRemoved()) for (int i = type.tanksIn; i < tanks.length; i++) {
                    FluidStack out = tanks[i].drain(resource, action);
                    if (!out.isEmpty()) return out;
                }
                return FluidStack.EMPTY;
            }

            @Override
            public FluidStack drain(int max, FluidAction action) {
                if (mode.output && !isRemoved()) for (int i = type.tanksIn; i < tanks.length; i++) {
                    FluidStack out = tanks[i].drain(max, action);
                    if (!out.isEmpty()) return out;
                }
                return FluidStack.EMPTY;
            }
        };
    }

    // ---- Everything else ----

    public int comparatorLevel() {
        if (type.kind == MachineType.Kind.BATTERY) return Math.round(15f * energy.stored() / energy.capacity);
        if (tanks.length > 0) {
            FluidTank tank = tanks[type.tanksOut > 0 ? type.tanksIn : 0];
            return tank.isEmpty() ? 0 : 1 + 14 * tank.getFluidAmount() / tank.getCapacity();
        }
        return ItemHandlerHelper.calcRedstoneFromInventory(contents);
    }

    public boolean isFormed() {
        return formed;
    }

    public int progress() {
        return progress;
    }

    void dropContents() {
        for (int i = 0; i < items.getSlots(); i++)
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(i));
        for (int i = 0; i < tanks.length; i++) emptyTank(i);
    }

    /** Commands that move or replace blocks call this first, so that nothing drops or spills as well. */
    @Override
    public void clearContent() {
        for (int i = 0; i < items.getSlots(); i++) items.setStackInSlot(i, ItemStack.EMPTY);
        for (FluidTank tank : tanks) tank.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
    }

    /** Throws away a tank's fluid. Some fluids harm the land. */
    void emptyTank(int index) {
        FluidStack lost = tanks[index].drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
        if (level instanceof ServerLevel server) Hazards.spill(server, worldPosition, lost);
    }

    void open(Player player) {
        if (player instanceof ServerPlayer sp) sp.openMenu(this);
    }

    /** Written here rather than in open, because the game opens the menu itself for spectators. */
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
    }

    /** Fills the held container from the first output tank that suits it, or else empties it into the machine. */
    public boolean useContainer(Player player, InteractionHand hand) {
        IItemHandler inventory = player.getCapability(Capabilities.ItemHandler.ENTITY);
        if (inventory != null) for (int i = type.tanksIn; i < tanks.length; i++) {
            var result = FluidUtil.tryFillContainerAndStow(player.getItemInHand(hand), tanks[i], inventory, Integer.MAX_VALUE, player, true);
            if (!result.isSuccess()) continue;
            player.setItemInHand(hand, result.getResult());
            return true;
        }
        return FluidUtil.interactWithFluidHandler(player, hand, fluidView(null));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        if (type.kind == MachineType.Kind.BATTERY) energy.set(Math.clamp(input.getOrDefault(EquipmentContent.STORED_AETHER.get(), 0), 0, energy.capacity));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (type.kind == MachineType.Kind.BATTERY && energy.stored() > 0) builder.set(EquipmentContent.STORED_AETHER.get(), energy.stored());
    }

    @Override
    public Component getDisplayName() {
        var name = getBlockState().getBlock().getName();
        return raised() == 0 ? name : Component.translatable("gui.aetherworks.machine_level", name, raised() + 1);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachineMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Items", items.serializeNBT(registries));
        ListTag list = new ListTag();
        for (FluidTank tank : tanks) list.add(tank.writeToNBT(registries, new CompoundTag()));
        tag.put("Tanks", list);
        tag.putInt("Energy", energy.stored());
        tag.putInt("Progress", progress);
        tag.putInt("MaxProgress", maxProgress);
        if (finishedJobs != 0) tag.putInt("Finished", finishedJobs);
        if (essence != null) tag.putString("Essence", essence.id);
        tag.putInt("EssenceUses", essenceUses);
        if (bonus != null) tag.putString("Bonus", bonus.name());
        if (type.kind == MachineType.Kind.ENGINE) {
            tag.putInt("EngineOutput", engineOutput);
            tag.putFloat("EngineCorruption", engineCorruption);
        }
        if (recipeId != null) tag.putString("Recipe", recipeId.toString());
        byte[] modes = new byte[6];
        for (int i = 0; i < 6; i++) modes[i] = (byte) sides[i].ordinal();
        tag.putByteArray("Sides", modes);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // The handler takes its size from what was saved, which had fewer slots in older versions.
        CompoundTag saved = tag.getCompound("Items").copy();
        saved.putInt("Size", type.slots());
        items.deserializeNBT(registries, saved);
        essence = Arrays.stream(Essence.values()).filter(e -> e.id.equals(tag.getString("Essence"))).findFirst().orElse(null);
        essenceUses = essence == null ? 0 : tag.getInt("EssenceUses");
        bonus = Arrays.stream(Effect.values()).filter(e -> e.name().equals(tag.getString("Bonus"))).findFirst().orElse(null);
        ListTag list = tag.getList("Tanks", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(tanks.length, list.size()); i++) tanks[i].readFromNBT(registries, list.getCompound(i));
        energy.set(tag.getInt("Energy"));
        engineOutput = tag.getInt("EngineOutput");
        engineCorruption = tag.getFloat("EngineCorruption");
        progress = tag.getInt("Progress");
        maxProgress = tag.getInt("MaxProgress");
        finishedJobs = tag.getInt("Finished");
        recipeId = tag.contains("Recipe") ? ResourceLocation.tryParse(tag.getString("Recipe")) : null;
        byte[] modes = tag.getByteArray("Sides");
        for (int i = 0; i < Math.min(6, modes.length); i++) sides[i] = SideMode.values()[Math.floorMod(modes[i], SideMode.values().length)];
        recheck = true;
        updateConducting();
    }
}
