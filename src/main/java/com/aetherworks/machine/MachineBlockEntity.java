package com.aetherworks.machine;

import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.multiblock.ForgePattern;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The one block entity behind every machine. {@link MachineType} decides what it does. */
public class MachineBlockEntity extends BlockEntity implements MenuProvider {
    public static final int TAP_RANGE = 4;
    /** A tap leaves this share of a node alone unless it has a redstone signal. */
    public static final float SAFE_LEVEL = 0.10f;
    private static final int BURNER_OUTPUT = 40;
    private static final int TAP_AETHER = 2;
    private static final int TAP_ENERGY_PER_AETHER = 60;

    public final MachineType type;
    public final MachineEnergy energy;
    public final ItemStackHandler items;
    public final FluidTank[] tanks;
    private final SideMode[] sides = new SideMode[6];

    int progress;
    int maxProgress;
    boolean formed;
    private int stalled;
    @Nullable private RecipeHolder<MachineRecipe> current;
    private boolean recheck = true;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MACHINE_BE.get(), pos, state);
        this.type = ((MachineBlock) state.getBlock()).type;
        this.energy = new MachineEnergy(type.energy, this::setChanged);
        this.items = new ItemStackHandler(type.slots()) {
            @Override protected void onContentsChanged(int slot) { contentsChanged(); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return acceptsItem(slot, stack); }
        };
        this.tanks = new FluidTank[type.tanks()];
        for (int i = 0; i < tanks.length; i++)
            tanks[i] = new FluidTank(MachineType.TANK_CAPACITY) {
                @Override protected void onContentsChanged() { contentsChanged(); }
            };
        Arrays.fill(sides, SideMode.BOTH);
    }

    private void contentsChanged() {
        recheck = true;
        setChanged();
    }

    // ---- Ticking ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity be) {
        boolean active = switch (be.type.kind) {
            case RECIPE -> be.tickRecipe((ServerLevel) level);
            case GENERATOR -> be.tickBurner((ServerLevel) level);
            case BATTERY -> be.tickBattery();
            case TAP -> be.tickTap((ServerLevel) level);
            case PURIFIER -> be.tickPurifier((ServerLevel) level);
        };
        // Short pauses, such as waiting one tick for power, should not make the front flicker.
        be.stalled = active ? 0 : Math.min(be.stalled + 1, 20);
        boolean lit = active || (state.getValue(MachineBlock.LIT) && be.stalled < 20);
        if (state.getValue(MachineBlock.LIT) != lit) level.setBlock(pos, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_CLIENTS);
        if (level.getGameTime() % 20 == 0) level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    private boolean tickRecipe(ServerLevel level) {
        if (type.isMultiblock() && (level.getGameTime() + worldPosition.asLong()) % 20 == 0 || (type.isMultiblock() && !formed && recheck)) {
            boolean now = ForgePattern.matches(level, worldPosition, getBlockState().getValue(MachineBlock.FACING));
            if (now != formed) {
                formed = now;
                recheck = true;
                setChanged();
            }
        }
        if (type.isMultiblock() && !formed) return false;

        if (recheck || level.getGameTime() % 100 == 0) {
            recheck = false;
            RecipeHolder<MachineRecipe> found = findRecipe(level);
            if (found == null || current == null || !found.id().equals(current.id())) progress = 0;
            current = found;
            maxProgress = found == null ? 0 : duration(found.value());
        }
        if (current == null) return false;
        MachineRecipe recipe = current.value();
        if (!fitsOutputs(recipe)) return false;
        int cost = energyCost(recipe);
        if (energy.stored() < cost) return false;
        energy.take(cost, false);
        if (++progress >= maxProgress) {
            progress = 0;
            finish(recipe);
            if (recipe.corruption() > 0) Corruption.add(level, worldPosition, recipe.corruption());
        }
        setChanged();
        return true;
    }

    private boolean tickBurner(ServerLevel level) {
        if (progress <= 0 && energy.stored() < energy.capacity) {
            ItemStack fuel = items.getStackInSlot(0);
            int burn = fuel.getBurnTime(null);
            if (burn > 0) {
                maxProgress = progress = Math.max(1, burn / 2);
                ItemStack remainder = fuel.getCraftingRemainingItem();
                fuel.shrink(1);
                if (fuel.isEmpty()) items.setStackInSlot(0, remainder);
                contentsChanged();
            }
        }
        boolean burning = progress > 0;
        if (burning) {
            progress--;
            energy.add(Knob.GENERATOR_OUTPUT.scale(BURNER_OUTPUT), false);
            if (level.getGameTime() % 200 == 0) Corruption.add(level, worldPosition, 0.5f);
            setChanged();
        }
        pushEnergy(400);
        return burning;
    }

    private boolean tickBattery() {
        IEnergyStorage item = items.getStackInSlot(0).getCapability(Capabilities.EnergyStorage.ITEM);
        if (item != null && item.canReceive()) energy.take(item.receiveEnergy(Math.min(1000, energy.stored()), false), false);
        // The face of the battery is its output; every other side charges it.
        pushEnergyTo(getBlockState().getValue(MachineBlock.FACING), 2000);
        return energy.stored() > 0;
    }

    private boolean tickTap(ServerLevel level) {
        pushEnergy(2000);
        if (level.getGameTime() % 5 != 0) return stalled == 0;
        NodeBlockEntity node = NodeIndex.nearest(level, worldPosition, TAP_RANGE);
        if (node == null) return false;
        boolean overdraw = level.hasNeighborSignal(worldPosition);
        int produced = Knob.GENERATOR_OUTPUT.scale(TAP_ENERGY_PER_AETHER);
        boolean energyRoom = energy.capacity - energy.stored() >= produced;
        boolean fluidRoom = tanks[0].fill(ModFluids.LIQUID_AETHER.stack(10), IFluidHandler.FluidAction.SIMULATE) == 10;
        if (!energyRoom && !fluidRoom) return false;
        int floor = overdraw ? 0 : Math.round(node.capacity() * SAFE_LEVEL);
        int want = Math.min(TAP_AETHER, node.aether() - floor);
        if (want <= 0) return false;
        int drawn = node.drain(want);
        if (energyRoom) energy.add(produced * drawn / TAP_AETHER, false);
        if (fluidRoom) tanks[0].fill(ModFluids.LIQUID_AETHER.stack(5 * drawn), IFluidHandler.FluidAction.EXECUTE);
        if (level.random.nextInt(60) == 0) {
            ItemStack shard = new ItemStack(ModItems.essenceShard(node.pickEssence(level.random)));
            insertOutput(shard, false);
        }
        return drawn > 0;
    }

    private boolean tickPurifier(ServerLevel level) {
        if (level.getGameTime() % 20 != 0) return stalled == 0;
        int cost = Knob.ENERGY_USE.scale(400);
        if (energy.stored() < cost) return false;
        boolean worked = false;
        if (tanks[0].getFluidAmount() >= 100 && tanks[1].fill(new FluidStack(Fluids.WATER, 90), IFluidHandler.FluidAction.SIMULATE) == 90) {
            tanks[0].drain(100, IFluidHandler.FluidAction.EXECUTE);
            tanks[1].fill(new FluidStack(Fluids.WATER, 90), IFluidHandler.FluidAction.EXECUTE);
            if (level.random.nextInt(10) == 0) insertOutput(new ItemStack(MaterialItems.item(AetherMaterial.AETHERIUM, Form.DUST)), false);
            worked = true;
        }
        if (Corruption.get(level, worldPosition) > 0) {
            Corruption.cleanse(level, worldPosition, 1, 2f);
            worked = true;
        }
        if (worked) energy.take(cost, false);
        return worked;
    }

    // ---- Recipes ----

    @Nullable
    private RecipeHolder<MachineRecipe> findRecipe(ServerLevel level) {
        for (var holder : level.getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get()))
            if (holder.value().machine().equals(type.id) && inputsMatch(holder.value())) return holder;
        return null;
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
        boolean[] used = new boolean[free];
        for (int i = 0; i < chosen.length; i++) {
            SizedIngredient wanted = recipe.inputs().get(i);
            chosen[i] = -1;
            for (int slot = 0; slot < free; slot++) {
                if (!used[slot] && wanted.test(items.getStackInSlot(slot))) {
                    used[slot] = true;
                    chosen[i] = slot;
                    break;
                }
            }
            if (chosen[i] < 0) return null;
        }
        return chosen;
    }

    private boolean inputsMatch(MachineRecipe recipe) {
        if (matchItems(recipe) == null || recipe.fluidInputs().size() > type.tanksIn) return false;
        for (int i = 0; i < recipe.fluidInputs().size(); i++)
            if (!recipe.fluidInputs().get(i).test(tanks[i].getFluid())) return false;
        return true;
    }

    private List<FluidStack> scaledFluids(MachineRecipe recipe) {
        List<FluidStack> out = new ArrayList<>();
        for (FluidStack fluid : recipe.fluidOutputs()) {
            int amount = fluid.getAmount();
            if (type == MachineType.SLURRY_WASHER)
                amount = (fluid.is(ModFluids.SLUDGE.source().get()) ? Knob.SLUDGE_AMOUNT : Knob.SLURRY_YIELD).scale(amount);
            out.add(fluid.copyWithAmount(amount));
        }
        return out;
    }

    private boolean fitsOutputs(MachineRecipe recipe) {
        ItemStack[] slots = new ItemStack[type.itemsOut];
        for (int i = 0; i < slots.length; i++) slots[i] = items.getStackInSlot(type.itemsIn + i).copy();
        for (ItemStack output : recipe.outputs()) if (!mergeInto(slots, output.copy())) return false;
        List<FluidStack> fluids = scaledFluids(recipe);
        for (int i = 0; i < fluids.size(); i++)
            if (tanks[type.tanksIn + i].fill(fluids.get(i), IFluidHandler.FluidAction.SIMULATE) < fluids.get(i).getAmount()) return false;
        return true;
    }

    private static boolean mergeInto(ItemStack[] slots, ItemStack stack) {
        for (int i = 0; i < slots.length && !stack.isEmpty(); i++) {
            if (slots[i].isEmpty()) {
                slots[i] = stack.copy();
                return true;
            }
            if (ItemStack.isSameItemSameComponents(slots[i], stack)) {
                int moved = Math.min(stack.getCount(), slots[i].getMaxStackSize() - slots[i].getCount());
                slots[i].grow(moved);
                stack.shrink(moved);
            }
        }
        return stack.isEmpty();
    }

    private void finish(MachineRecipe recipe) {
        int[] chosen = matchItems(recipe);
        if (chosen == null) return;
        for (int i = 0; i < chosen.length; i++) items.extractItem(chosen[i], recipe.inputs().get(i).count(), false);
        for (int i = 0; i < recipe.fluidInputs().size(); i++)
            tanks[i].drain(recipe.fluidInputs().get(i).amount(), IFluidHandler.FluidAction.EXECUTE);
        for (ItemStack output : recipe.outputs()) insertOutput(output.copy(), false);
        List<FluidStack> fluids = scaledFluids(recipe);
        for (int i = 0; i < fluids.size(); i++) tanks[type.tanksIn + i].fill(fluids.get(i), IFluidHandler.FluidAction.EXECUTE);
        recheck = true;
    }

    private boolean insertOutput(ItemStack stack, boolean simulate) {
        ItemStack[] slots = new ItemStack[type.itemsOut];
        for (int i = 0; i < slots.length; i++) slots[i] = items.getStackInSlot(type.itemsIn + i).copy();
        if (!mergeInto(slots, stack.copy())) return false;
        if (!simulate) for (int i = 0; i < slots.length; i++) items.setStackInSlot(type.itemsIn + i, slots[i]);
        return true;
    }

    private int upgrades(net.minecraft.world.item.Item item) {
        int count = 0;
        for (int i = 0; i < MachineType.UPGRADES; i++) {
            ItemStack stack = items.getStackInSlot(type.firstUpgrade() + i);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    private int duration(MachineRecipe recipe) {
        double speed = Knob.MACHINE_SPEED.get() * (1 + 0.5 * upgrades(ModItems.SPEED_UPGRADE.get()));
        return Math.max(1, (int) Math.round(recipe.time() / speed));
    }

    private int energyCost(MachineRecipe recipe) {
        double factor = Knob.ENERGY_USE.get() * (1 + 0.7 * upgrades(ModItems.SPEED_UPGRADE.get()))
                * Math.pow(0.8, upgrades(ModItems.EFFICIENCY_UPGRADE.get()));
        return recipe.energy() == 0 ? 0 : Math.max(1, (int) Math.round(recipe.energy() * factor));
    }

    // ---- Energy output ----

    private void pushEnergy(int max) {
        for (Direction side : Direction.values()) pushEnergyTo(side, max);
    }

    private void pushEnergyTo(Direction side, int max) {
        if (energy.stored() <= 0 || !sides[side.ordinal()].output) return;
        IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(side), side.getOpposite());
        if (target != null && target.canReceive()) energy.take(target.receiveEnergy(Math.min(max, energy.stored()), false), false);
    }

    // ---- What goes where ----

    public boolean acceptsItem(int slot, ItemStack stack) {
        if (slot >= type.firstUpgrade()) return stack.is(ModItems.SPEED_UPGRADE.get()) || stack.is(ModItems.EFFICIENCY_UPGRADE.get());
        if (slot >= type.itemsIn) return false;
        return switch (type.kind) {
            case GENERATOR -> stack.getBurnTime(null) > 0;
            case BATTERY -> stack.getCapability(Capabilities.EnergyStorage.ITEM) != null;
            case RECIPE -> level == null || isIngredient(slot, stack);
            default -> false;
        };
    }

    private boolean isIngredient(int slot, ItemStack stack) {
        boolean hasCatalystSlot = type == MachineType.PRESS;
        boolean last = slot == type.itemsIn - 1;
        for (var holder : level.getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get())) {
            MachineRecipe recipe = holder.value();
            if (!recipe.machine().equals(type.id)) continue;
            if (hasCatalystSlot && last) {
                if (recipe.catalyst().isPresent() && recipe.catalyst().get().test(stack)) return true;
            } else {
                for (SizedIngredient in : recipe.inputs()) if (in.ingredient().test(stack)) return true;
            }
        }
        return false;
    }

    private boolean acceptsFluid(int tank, FluidStack stack) {
        if (type.kind == MachineType.Kind.PURIFIER) return stack.is(ModFluids.SLUDGE.source().get());
        for (var holder : level.getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get())) {
            MachineRecipe recipe = holder.value();
            if (recipe.machine().equals(type.id) && tank < recipe.fluidInputs().size()
                    && recipe.fluidInputs().get(tank).ingredient().test(stack)) return true;
        }
        return false;
    }

    public SideMode side(Direction side) {
        return sides[side.ordinal()];
    }

    public SideMode cycleSide(Direction side) {
        sides[side.ordinal()] = sides[side.ordinal()].next();
        setChanged();
        level.invalidateCapabilities(worldPosition);
        return sides[side.ordinal()];
    }

    // ---- Capabilities. A null side means unrestricted access. ----

    @Nullable
    public IEnergyStorage energyView(@Nullable Direction side) {
        SideMode mode = side == null ? SideMode.BOTH : sides[side.ordinal()];
        if (mode == SideMode.OFF) return null;
        if (type.kind == MachineType.Kind.BATTERY) {
            boolean front = side == getBlockState().getValue(MachineBlock.FACING);
            return energy.view(mode.input && !front, mode.output && (side == null || front));
        }
        return energy.view(!type.isSource() && mode.input, type.isSource() && mode.output);
    }

    @Nullable
    public IItemHandler itemView(@Nullable Direction side) {
        SideMode mode = side == null ? SideMode.BOTH : sides[side.ordinal()];
        if (mode == SideMode.OFF || type.itemsIn + type.itemsOut == 0) return null;
        return new IItemHandler() {
            @Override public int getSlots() { return type.itemsIn + type.itemsOut; }
            @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
            @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return mode.input && slot < type.itemsIn && items.isItemValid(slot, stack); }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!isItemValid(slot, stack)) return stack;
                // Keep automation from filling every input slot with the same ingredient.
                if (items.getStackInSlot(slot).isEmpty())
                    for (int i = 0; i < type.itemsIn; i++)
                        if (i != slot && ItemStack.isSameItemSameComponents(items.getStackInSlot(i), stack)) return stack;
                return items.insertItem(slot, stack, simulate);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                boolean spent = type.kind == MachineType.Kind.BATTERY && isFull(items.getStackInSlot(slot));
                return mode.output && (slot >= type.itemsIn || spent) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }
        };
    }

    private static boolean isFull(ItemStack stack) {
        IEnergyStorage e = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return e == null || e.getEnergyStored() >= e.getMaxEnergyStored();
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
                if (resource.isEmpty()) return 0;
                for (int i = 0; i < type.tanksIn; i++) if (isFluidValid(i, resource)) return tanks[i].fill(resource, action);
                return 0;
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                if (mode.output) for (int i = type.tanksIn; i < tanks.length; i++) {
                    FluidStack out = tanks[i].drain(resource, action);
                    if (!out.isEmpty()) return out;
                }
                return FluidStack.EMPTY;
            }

            @Override
            public FluidStack drain(int max, FluidAction action) {
                if (mode.output) for (int i = type.tanksIn; i < tanks.length; i++) {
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
        return ItemHandlerHelper.calcRedstoneFromInventory(items);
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
        // Breaking a machine full of sludge spills it.
        if (level instanceof ServerLevel server)
            for (FluidTank tank : tanks)
                if (tank.getFluid().is(ModFluids.SLUDGE.source().get()))
                    Corruption.add(server, worldPosition, Corruption.PER_SLUDGE_BUCKET * tank.getFluidAmount() / 1000f);
    }

    void open(Player player) {
        if (player instanceof ServerPlayer sp) sp.openMenu(this, worldPosition);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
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
        if (current != null) tag.putString("Recipe", current.id().toString());
        byte[] modes = new byte[6];
        for (int i = 0; i < 6; i++) modes[i] = (byte) sides[i].ordinal();
        tag.putByteArray("Sides", modes);
    }

    @Override
    @SuppressWarnings("unchecked")
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("Items"));
        ListTag list = tag.getList("Tanks", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(tanks.length, list.size()); i++) tanks[i].readFromNBT(registries, list.getCompound(i));
        energy.set(tag.getInt("Energy"));
        progress = tag.getInt("Progress");
        maxProgress = tag.getInt("MaxProgress");
        savedRecipe = tag.getString("Recipe");
        byte[] modes = tag.getByteArray("Sides");
        for (int i = 0; i < Math.min(6, modes.length); i++) sides[i] = SideMode.values()[Math.floorMod(modes[i], SideMode.values().length)];
        recheck = true;
    }

    private String savedRecipe = "";

    /** Restores the recipe in progress, so reloading a world does not restart it. */
    @Override
    @SuppressWarnings("unchecked")
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server && !savedRecipe.isEmpty()) {
            var id = net.minecraft.resources.ResourceLocation.tryParse(savedRecipe);
            if (id != null) server.getRecipeManager().byKey(id)
                    .filter(h -> h.value() instanceof MachineRecipe)
                    .ifPresent(h -> current = (RecipeHolder<MachineRecipe>) h);
            savedRecipe = "";
        }
    }
}
