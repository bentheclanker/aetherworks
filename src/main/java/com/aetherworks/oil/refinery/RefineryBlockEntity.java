package com.aetherworks.oil.refinery;

import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.OilPlantBlockEntity;
import com.aetherworks.oil.OilTank;
import com.aetherworks.oil.PortFluids;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.Plant;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A tower that splits crude oil. The more fraction trays it has, the faster and the more thoroughly it works. */
public class RefineryBlockEntity extends OilPlantBlockEntity {
    public static final int ENERGY = 200_000, MIN_TRAYS = 3, MAX_TRAYS = 12;
    /** Crude oil for each fraction tray and aether for each tray of any kind, in a tick. */
    public static final int SPEED = 5, TRAY_ENERGY = 20;
    private static final int BATCHES_PER_TICK = 4;
    /** A cracking tray splits this much residue of a batch into as much naphtha and diesel as given next. */
    public static final int CRACKED = 5, CRACKED_INTO = 2;
    /** More washing trays than this do nothing. */
    public static final int MAX_WASHING = 2;
    /** Corruption for a bucket of gas burnt off. */
    public static final float FLARE_CORRUPTION = 0.2f;
    private static final int GAS = 0, NAPHTHA = 1, DIESEL = 2, RESIDUE = 4;
    /** Slots. */
    public static final int SODA = 0, COKE = 1, SULFUR = 2;

    static final int TRAYS = 0, FRACTION = 1, RATE = 2, BLOCKED = 3;

    public static final PortMode INPUT = new PortMode("oil_input", true, true, true), ITEMS = new PortMode("oil_items", true, false, false);
    /** One for each product, in their order. */
    public static final List<PortMode> PRODUCT_MODES = List.of(new PortMode("oil_gas", false, true, false), new PortMode("oil_naphtha", false, true, false),
            new PortMode("oil_diesel", false, true, false), new PortMode("oil_lubricant", false, true, false), new PortMode("oil_residue", false, true, false));
    private static final List<PortMode> MODES;

    static {
        List<PortMode> modes = new ArrayList<>(List.of(PortMode.ALL, INPUT));
        modes.addAll(PRODUCT_MODES);
        modes.add(ITEMS);
        MODES = List.copyOf(modes);
    }

    public static final FixedPattern PATTERN = FixedPattern.builder('R')
            .layer("CCC", "CEC", "CRC")
            .repeat(MIN_TRAYS, MAX_TRAYS, 'T', "GGG", "GTG", "GGG")
            .layer("CCC", "CFC", "CCC")
            .key('C', s -> s.is(StructureContent.PLANT_CASING.get()) || s.is(StructureContent.PLANT_PORT.get()), StructureContent.PLANT_CASING)
            .key('G', s -> s.is(StructureContent.PLANT_CASING.get()) || s.is(StructureContent.PLANT_PORT.get()) || s.is(StructureContent.AETHERGLASS.get()), StructureContent.PLANT_CASING)
            .key('E', OilContent.EMBER_COIL)
            .key('T', s -> s.getBlock() instanceof TrayBlock, OilContent.FRACTION_TRAY)
            .key('F', s -> s.is(OilContent.FLARE_STACK.get()) || s.is(StructureContent.PLANT_CASING.get()), OilContent.FLARE_STACK)
            .limit(s -> s.is(StructureContent.PLANT_PORT.get()), trays -> trays + 2)
            .build();

    public final OilTank crude = new OilTank(crudeCapacity(MIN_TRAYS), this::isRefined, this::setChanged);
    /** One for each of {@link RefiningRecipe#PRODUCTS}. */
    public final List<OilTank> products;
    private final List<FluidTank> tanks;

    /** Trays of each kind, counted while the blocks are looked at. */
    private int fraction, cracking, washing;
    @Nullable private BlockPos flare;
    private long burnedAt = Long.MIN_VALUE / 2;

    /** Thousandths of a mB that may be worked up next. */
    private int work;
    /** Tenths of a coke and of a sulphur made, and of a caustic soda taken out of its slot but not yet used up. */
    private int cokeTenths, sulfurTenths, sodaTenths;
    private double rate;
    /** The product that has no room, or -1. */
    private int blocked = -1;

    public RefineryBlockEntity(BlockPos pos, BlockState state) {
        super(OilContent.REFINERY_BE.get(), pos, state, Plant.REFINERY, ENERGY, 3);
        products = RefiningRecipe.PRODUCTS.stream().map(fluid -> new OilTank(productCapacity(MIN_TRAYS), fluid, this::setChanged)).toList();
        List<FluidTank> all = new ArrayList<>(List.of(crude));
        all.addAll(products);
        tanks = List.copyOf(all);
    }

    public static int crudeCapacity(int trays) {
        return 16_000 + 2_000 * trays;
    }

    public static int productCapacity(int trays) {
        return 8_000 + 2_000 * trays;
    }

    @Override
    protected FixedPattern pattern() {
        return PATTERN;
    }

    @Override
    public List<FluidTank> tanks() {
        return tanks;
    }

    @Override
    protected boolean acceptsOwn(int slot, ItemStack stack) {
        return slot == SODA && stack.is(Form.DUST.itemTag(AetherMaterial.CAUSTIC_SODA));
    }

    @Override
    protected boolean isOutput(int slot) {
        return slot != SODA;
    }

    private boolean isRefined(FluidStack fluid) {
        return level != null && level.getRecipeManager().getAllRecipesFor(OilContent.REFINING.get()).stream().anyMatch(h -> h.value().input().ingredient().test(fluid));
    }

    // ---- Shape ----

    @Override
    protected void shapeChecked(ServerLevel level, boolean before) {
        fraction = cracking = washing = 0;
        for (BlockPos pos : PATTERN.positions(worldPosition, facing(), repeats(), 'T')) {
            BlockState tray = level.getBlockState(pos);
            if (tray.is(OilContent.FRACTION_TRAY.get())) fraction++;
            else if (tray.is(OilContent.CRACKING_TRAY.get())) cracking++;
            else washing++;
        }
        BlockPos top = PATTERN.positions(worldPosition, facing(), repeats(), 'F').getFirst();
        if (flare != null && !flare.equals(top)) FlareBlock.light(level, flare, false);
        flare = level.getBlockState(top).getBlock() instanceof FlareBlock ? top : null;
        resize();
    }

    /** A tower that lost trays keeps what its tanks hold, but they take no more until they fit again. */
    private void resize() {
        int trays = Math.max(MIN_TRAYS, repeats());
        crude.setCapacity(crudeCapacity(trays));
        products.forEach(tank -> tank.setCapacity(productCapacity(trays)));
    }

    @Override
    protected void broken() {
        putOut();
    }

    /** The controller is going, and nothing else would put the flame out. */
    @Override
    protected void dropMore() {
        putOut();
    }

    private void putOut() {
        if (flare != null && level != null) FlareBlock.light(level, flare, false);
        flare = null;
    }

    public int fractionTrays() {
        return fraction;
    }

    // ---- Work ----

    @Override
    public boolean work(ServerLevel level) {
        rate = 0;
        blocked = -1;
        Status status = refine(level);
        if (flare != null) FlareBlock.light(level, flare, level.getGameTime() - burnedAt < 20);
        if (status == Status.REFINING && level.getGameTime() % 40 == 0)
            level.playSound(null, worldPosition, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.7f, 0.6f);
        return status(status);
    }

    private Status refine(ServerLevel level) {
        if (crude.isEmpty()) return Status.NO_CRUDE;
        RefiningRecipe recipe = recipe(level);
        if (recipe == null) return Status.TOO_FEW_TRAYS;
        if (crude.getFluidAmount() < recipe.input().amount()) return Status.NO_CRUDE;
        if (!batch(level, recipe, true)) return Status.FULL;
        int cost = (int) Math.ceil(TRAY_ENERGY * repeats() * energyFactor());
        if (energy.stored() < cost) return Status.NO_AETHER;
        energy.take(cost, false);
        rate = SPEED * fraction * speedFactor();
        int size = recipe.input().amount() * 1000;
        work += (int) Math.round(rate * 1000);
        for (int done = 0; done < BATCHES_PER_TICK && work >= size && batch(level, recipe, false); done++) work -= size;
        // Nothing is saved up while the tower is held back, or it would rush through several batches later.
        work = Math.min(work, size);
        useEssence(effect -> effect == Effect.FAST || effect == Effect.CLEAN && recipe.corruption() > 0);
        setChanged();
        return Status.REFINING;
    }

    /** The recipe for what is in the tank that makes use of the most trays. */
    @Nullable
    private RefiningRecipe recipe(ServerLevel level) {
        RefiningRecipe best = null;
        for (var holder : level.getRecipeManager().getAllRecipesFor(OilContent.REFINING.get())) {
            RefiningRecipe recipe = holder.value();
            if (recipe.minTrays() <= fraction && (best == null || recipe.minTrays() > best.minTrays()) && recipe.input().ingredient().test(crude.getFluid())) best = recipe;
        }
        return best;
    }

    /** Works up one batch. Does nothing and returns false if any product except gas has no room, or gas with no flare to burn it. */
    private boolean batch(ServerLevel level, RefiningRecipe recipe, boolean simulate) {
        if (crude.getFluidAmount() < recipe.input().amount()) return false;
        int[] made = new int[products.size()];
        for (FluidStack fluid : recipe.outputs()) made[RefiningRecipe.product(fluid)] += fluid.getAmount();
        int cracked = Math.min(cracking, made[RESIDUE] / CRACKED);
        made[RESIDUE] -= cracked * CRACKED;
        made[NAPHTHA] += cracked * CRACKED_INTO;
        made[DIESEL] += cracked * CRACKED_INTO;
        int washed = Math.min(Math.min(washing, MAX_WASHING), sodaTenths + 10 * items.getStackInSlot(SODA).getCount());

        for (int i = 0; i < made.length; i++) if (products.get(i).getSpace() < made[i] && (i != GAS || flare == null)) {
            blocked = i;
            return false;
        }
        if (!store(COKE, PartItems.COKE.get(), (cokeTenths + cracked) / 10, true)
                || !store(SULFUR, MaterialItems.item(AetherMaterial.SULFUR, Form.DUST), (sulfurTenths + washed) / 10, true)) return false;
        if (simulate) return true;

        crude.drain(recipe.input().amount(), FluidAction.EXECUTE);
        int burnt = 0;
        for (int i = 0; i < made.length; i++) {
            int left = made[i] - products.get(i).fill(RefiningRecipe.PRODUCTS.get(i).stack(made[i]), FluidAction.EXECUTE);
            if (i == GAS) burnt = left;
        }
        cokeTenths += cracked;
        store(COKE, PartItems.COKE.get(), cokeTenths / 10, false);
        cokeTenths %= 10;
        if (washed > sodaTenths) {
            items.extractItem(SODA, 1, false);
            sodaTenths += 10;
        }
        sodaTenths -= washed;
        sulfurTenths += washed;
        store(SULFUR, MaterialItems.item(AetherMaterial.SULFUR, Form.DUST), sulfurTenths / 10, false);
        sulfurTenths %= 10;

        if (burnt > 0) burnedAt = level.getGameTime();
        pollute(level, (washed > 0 ? recipe.corruption() / 2 : recipe.corruption()) + FLARE_CORRUPTION * burnt / 1000);
        return true;
    }

    /** Puts items in an output slot. Returns whether they fit. */
    private boolean store(int slot, Item item, int count, boolean simulate) {
        if (count == 0) return true;
        ItemStack there = items.getStackInSlot(slot), more = new ItemStack(item, there.getCount() + count);
        if (!there.isEmpty() && !ItemStack.isSameItemSameComponents(there, more) || more.getCount() > more.getMaxStackSize()) return false;
        if (!simulate) items.setStackInSlot(slot, more);
        return true;
    }

    /** The fullest product tank, because that is what stops the tower. */
    @Override
    public int comparatorLevel() {
        double fullest = products.stream().mapToDouble(t -> (double) t.getFluidAmount() / t.getCapacity()).max().orElse(0);
        return fullest <= 0 ? 0 : 1 + (int) (14 * Math.min(1, fullest));
    }

    // ---- Ports ----

    @Override
    public List<PortMode> portModes() {
        return MODES;
    }

    /** An input port takes caustic soda and gives nothing back. */
    @Override
    public IItemHandler items(PortMode mode, @Nullable Direction side) {
        IItemHandler all = super.items(mode, side);
        return mode != INPUT ? all : new IItemHandler() {
            @Override public int getSlots() { return 1; }
            @Override public ItemStack getStackInSlot(int slot) { return all.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return all.insertItem(slot, stack, simulate); }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return all.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return all.isItemValid(slot, stack); }
        };
    }

    @Override
    public IFluidHandler fluids(PortMode mode, @Nullable Direction side) {
        int product = PRODUCT_MODES.indexOf(mode);
        return new PortFluids(mode == PortMode.ALL || mode == INPUT ? List.of(crude) : List.of(),
                mode == PortMode.ALL ? products : product < 0 ? List.of() : Collections.singletonList(products.get(product)));
    }

    // ---- Screen and saving ----

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new RefineryMenu(id, inventory, this);
    }

    @Override
    public int menuDataCount() {
        return 4;
    }

    @Override
    public int menuData(int index) {
        return switch (index) {
            case TRAYS -> formed() ? repeats() : 0;
            case FRACTION -> fraction;
            case RATE -> (int) Math.min(65535, Math.round(rate * 100));
            default -> blocked + 1;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Work", work);
        tag.putIntArray("Tenths", new int[]{cokeTenths, sulfurTenths, sodaTenths});
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        resize();
        work = tag.getInt("Work");
        int[] tenths = tag.getIntArray("Tenths");
        if (tenths.length != 3) return;
        cokeTenths = tenths[0];
        sulfurTenths = tenths[1];
        sodaTenths = tenths[2];
    }
}
