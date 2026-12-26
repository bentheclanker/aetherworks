package com.aetherworks.archive.craft;

import com.aetherworks.api.ConduitLinks;
import com.aetherworks.api.ConduitLinks.Link;
import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveDevice;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.ArchiveNet;
import com.aetherworks.archive.craft.BlueprintData.Processing;
import com.aetherworks.archive.craft.Blueprints.Work;
import com.aetherworks.config.Knob;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.network.Conduit;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.PipeNetworks.Endpoint;
import com.aetherworks.network.PipeNetworks.Network;
import com.aetherworks.network.PipeNetworks.Spot;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.structure.StructureController;
import com.aetherworks.vault.VaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ObjLongConsumer;
import java.util.function.ToLongBiFunction;

/** A machine that a Foreman can work with, and the ways to it. Found anew every few ticks, so it is never kept. */
final class Target {
    /** Slots and tanks beyond these numbers are ignored, so that a huge inventory cannot slow down the game. */
    private static final int MAX_SLOTS = 256, MAX_TANKS = 32;

    /**
     * One side of the machine that the Foreman touches or a conduit leads to.
     *
     * @param side  the side of the Foreman where the conduit starts
     * @param speed how fast the slowest conduit is, or 0 where the blocks touch
     * @param kind  what the conduit carries, or null where the blocks touch
     */
    record Way(Place place, Direction side, int speed, @Nullable PipeKind kind) {
        static final int MAX_DELAY = 6000;

        boolean carries(ArchiveKey key) {
            return kind == null || (key instanceof FluidKey fluid ? kind.isFluid() && (kind != PipeKind.AETHER || fluid.fluid().value() == ModFluids.LIQUID_AETHER.source().get()) : kind == PipeKind.ITEM);
        }

        /** Ticks that the conduit needs for that much. */
        int delay(long amount, boolean fluid) {
            if (speed == 0) return 0;
            int rate = Knob.PIPE_RATE.scale((fluid ? Conduit.FLUID_PER_MOVE : Conduit.ITEMS_PER_MOVE) * speed);
            return (int) Math.min(MAX_DELAY, Math.ceilDiv(amount, (long) rate) * Conduit.INTERVAL);
        }
    }

    /** Why a machine cannot take a set. The later ones say more about what to do. */
    enum Refusal { NO_MACHINE, UNLOADED, BUSY, LEFTOVER, CLOSED, UNFINISHED, NO_CATALYST }

    final ServerLevel level;
    final BlockPos pos;
    private final List<Way> ways = new ArrayList<>();

    private Target(ServerLevel level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
    }

    GlobalPos place() {
        return GlobalPos.of(level.dimension(), pos);
    }

    List<Way> ways() {
        return ways;
    }

    /** The same machine with the ways of all of them. */
    static Target merge(List<Target> targets) {
        Target all = new Target(targets.getFirst().level, targets.getFirst().pos);
        for (Target target : targets) all.ways.addAll(target.ways);
        return all;
    }

    // ---- Finding ----

    /** Every block that a Foreman at pos touches, directly or over conduits of items or fluids that touch it with the same colour. */
    static Map<GlobalPos, Target> around(ServerLevel level, BlockPos pos) {
        Map<GlobalPos, Target> found = new LinkedHashMap<>();
        for (Direction side : Direction.values()) {
            Link link = ConduitLinks.find(level, pos, side);
            Place next = link == null ? new Place(level, pos.relative(side), side.getOpposite()) : link.far();
            if (next == null || !PipeNetworks.isReady(next)) continue;
            if (!(next.level().getBlockEntity(next.pos()) instanceof PipeBlockEntity bundle)) {
                add(found, new Way(next, side, 0, null));
                continue;
            }
            for (PipeKind kind : List.of(PipeKind.ITEM, PipeKind.FLUID, PipeKind.AETHER)) {
                Conduit conduit = bundle.conduit(kind);
                if (conduit == null || !conduit.joins(next.face()) || !conduit.active(next.face())) continue;
                Network network = PipeNetworks.get(conduit);
                int colour = conduit.channel(next.face());
                for (Endpoint end : network.endpoints)
                    if (end.colour() == colour && end.node().active(end.side())) add(found, new Way(end.target(), side, network.tier.speed, kind));
            }
        }
        return found;
    }

    private static void add(Map<GlobalPos, Target> found, Way way) {
        Spot owner = PipeNetworks.owner(way.place);
        found.computeIfAbsent(GlobalPos.of(owner.level().dimension(), owner.pos()), at -> new Target((ServerLevel) owner.level(), owner.pos())).ways.add(way);
    }

    // ---- Looking at it ----

    boolean isLoaded() {
        return PipeNetworks.isReady(level, pos);
    }

    static ResourceLocation id(ServerLevel level, BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
    }

    /** Things that only store are no machines. Whatever went in there would never come out as something else. */
    boolean isMachine() {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && !(be instanceof ArchiveDevice) && !(be instanceof RandomizableContainerBlockEntity) && !(be instanceof TankBlockEntity) && !(be instanceof VaultBlockEntity)
                && !(be instanceof PipeBlockEntity) && !ArchiveNet.isAnnexed(new Spot(level, pos));
    }

    @Nullable
    MachineBlockEntity machine() {
        return level.getBlockEntity(pos) instanceof MachineBlockEntity machine ? machine : null;
    }

    /** What a run means for this machine, or null if it cannot do it. */
    @Nullable
    Work work(Processing data) {
        MachineBlockEntity machine = machine();
        return machine == null ? Blueprints.work(level, data) : Blueprints.work(level, data, machine.type);
    }

    @Nullable
    private static IItemHandler items(Way way) {
        return PipeNetworks.isWhole(way.place) ? way.place.level().getCapability(Capabilities.ItemHandler.BLOCK, way.place.pos(), way.place.face()) : null;
    }

    @Nullable
    private static IFluidHandler fluids(Way way) {
        return PipeNetworks.isWhole(way.place) ? way.place.level().getCapability(Capabilities.FluidHandler.BLOCK, way.place.pos(), way.place.face()) : null;
    }

    /**
     * Whether one more set would go in and be worked on, or why not.
     *
     * @param ours whether only sets of the same blueprint are in it now
     */
    @Nullable
    Refusal check(Processing data, boolean ours) {
        if (!isLoaded()) return Refusal.UNLOADED;
        if (data.machine().isPresent() && !data.machine().get().equals(id(level, pos)) || !isMachine()) return Refusal.NO_MACHINE;
        Work work = work(data);
        if (work == null) return Refusal.NO_MACHINE;
        MachineBlockEntity machine = machine();
        if (machine == null) {
            if (data.catalyst().isPresent() && !holds(data.catalyst().get())) return Refusal.NO_CATALYST;
            if (!ours && hasInput(work)) return Refusal.BUSY;
        } else {
            MachineType type = machine.type;
            if (type.isMultiblock() && !machine.isFormed()) return Refusal.UNFINISHED;
            if (work.recipe().catalyst().isPresent() && !work.recipe().catalyst().get().test(machine.items.getStackInSlot(type.itemsIn - 1))) return Refusal.NO_CATALYST;
            if (!ours) for (int slot = 0; slot < inputs(type); slot++) if (!machine.items.getStackInSlot(slot).isEmpty()) return Refusal.BUSY;
            for (int tank = 0; tank < type.tanksIn; tank++) if (excess(machine, work.recipe(), tank) > 0) {
                if (ours || machine.hasWork()) return Refusal.BUSY;
                for (Amount input : work.inputs()) if (!canEnter(input.key())) return Refusal.CLOSED;
                return Refusal.LEFTOVER;
            }
            if (!machine.canAccept(work.recipe())) return Refusal.BUSY;
        }
        // A side may be closed, or only a conduit for items leads here.
        for (Amount input : work.inputs()) {
            long most = input.key() instanceof ItemKey item ? Math.min(input.amount(), item.maxStackSize()) : input.amount(), fits = insert(input.key(), most, true, null);
            if (machine == null ? fits <= 0 : fits < most) return canEnter(input.key()) ? Refusal.BUSY : Refusal.CLOSED;
        }
        return null;
    }

    /** Fluid may be left over from an essence. More of the same is no harm while there is room. Returns how much of it is in the way. */
    private static int excess(MachineBlockEntity machine, MachineRecipe recipe, int tank) {
        FluidStack held = machine.tanks[tank].getFluid();
        if (held.isEmpty() || tank >= recipe.fluidInputs().size() || !recipe.fluidInputs().get(tank).ingredient().test(held)) return held.getAmount();
        return Math.max(0, held.getAmount() + recipe.fluidInputs().get(tank).amount() - machine.tanks[tank].getCapacity());
    }

    /** Moves old fluid out of the way after {@link Refusal#LEFTOVER}. Store returns how much it has taken, and the rest stays in the machine. */
    void clearTanks(Processing data, ToLongBiFunction<ArchiveKey, Long> store) {
        MachineBlockEntity machine = machine();
        Work work = work(data);
        if (machine == null || work == null || work.recipe() == null) return;
        for (int tank = 0; tank < machine.type.tanksIn; tank++) {
            int excess = excess(machine, work.recipe(), tank);
            if (excess > 0) machine.tanks[tank].drain((int) store.applyAsLong(ArchiveKey.of(machine.tanks[tank].getFluid()), (long) excess), FluidAction.EXECUTE);
        }
    }

    private boolean canEnter(ArchiveKey key) {
        for (Way way : ways) if (way.carries(key) && (key.isFluid() ? fluids(way) != null : items(way) != null)) return true;
        return false;
    }

    /** Input slots of a machine of this mod, without the one for a catalyst. */
    private static int inputs(MachineType type) {
        return type.catalyst ? type.itemsIn - 1 : type.itemsIn;
    }

    private static int slots(IItemHandler handler) {
        return Math.min(MAX_SLOTS, handler.getSlots());
    }

    private boolean holds(ItemKey key) {
        for (Way way : ways) {
            IItemHandler handler = way.kind == null || way.kind == PipeKind.ITEM ? items(way) : null;
            if (handler != null) for (int slot = slots(handler) - 1; slot >= 0; slot--) if (key.matches(handler.getStackInSlot(slot))) return true;
        }
        return false;
    }

    /** Whether a slot or tank that one of the inputs could use already has something that will not come out again. */
    private boolean hasInput(Work work) {
        for (Way way : ways) {
            IItemHandler items = way.kind == null || way.kind == PipeKind.ITEM ? items(way) : null;
            if (items != null) for (int slot = slots(items) - 1; slot >= 0; slot--) {
                if (items.getStackInSlot(slot).isEmpty() || !items.extractItem(slot, 1, true).isEmpty()) continue;
                for (Amount input : work.inputs()) if (input.key() instanceof ItemKey item && items.isItemValid(slot, item.stack(1))) return true;
            }
            IFluidHandler fluids = way.kind == null || way.kind.isFluid() ? fluids(way) : null;
            if (fluids != null) for (int tank = Math.min(MAX_TANKS, fluids.getTanks()) - 1; tank >= 0; tank--) {
                FluidStack held = fluids.getFluidInTank(tank);
                if (held.isEmpty() || !fluids.drain(held.copyWithAmount(1), FluidAction.SIMULATE).isEmpty()) continue;
                for (Amount input : work.inputs()) if (input.key() instanceof FluidKey fluid && !fluid.matches(held) && fluids.isFluidValid(tank, fluid.stack(1))) return true;
            }
        }
        return false;
    }

    /** Whether everything for one more job is still in the machine. */
    boolean holdsSet(Work work) {
        MachineBlockEntity machine = machine();
        if (machine != null) {
            MachineRecipe recipe = work.single();
            if (recipe == null) return false;
            for (SizedIngredient input : recipe.inputs()) {
                int count = 0;
                for (int slot = 0; slot < inputs(machine.type); slot++) if (input.ingredient().test(machine.items.getStackInSlot(slot))) count += machine.items.getStackInSlot(slot).getCount();
                if (count < input.count()) return false;
            }
            for (int tank = 0; tank < recipe.fluidInputs().size(); tank++) if (!recipe.fluidInputs().get(tank).test(machine.tanks[tank].getFluid())) return false;
            return true;
        }
        for (Amount input : work.inputs()) if (count(input.key()) <= 0) return false;
        return true;
    }

    /** What is in slots and tanks that give nothing back. */
    private long count(ArchiveKey key) {
        long most = 0;
        for (Way way : ways) {
            if (!way.carries(key)) continue;
            long sum = 0;
            if (key instanceof ItemKey item) {
                IItemHandler handler = items(way);
                if (handler != null) for (int slot = slots(handler) - 1; slot >= 0; slot--) if (item.matches(handler.getStackInSlot(slot)) && handler.extractItem(slot, 1, true).isEmpty()) sum += handler.getStackInSlot(slot).getCount();
            } else {
                IFluidHandler handler = fluids(way);
                if (handler != null) for (int tank = Math.min(MAX_TANKS, handler.getTanks()) - 1; tank >= 0; tank--) if (((FluidKey) key).matches(handler.getFluidInTank(tank))) sum += handler.getFluidInTank(tank).getAmount();
            }
            most = Math.max(most, sum);
        }
        return most;
    }

    // ---- Moving ----

    /** Puts in as much as fits, and returns how much that was. Used is told how much took each way, if it is not null. */
    long insert(ArchiveKey key, long amount, boolean simulate, @Nullable ObjLongConsumer<Way> used) {
        long left = amount;
        for (Way way : ways) {
            if (left <= 0) break;
            if (!way.carries(key)) continue;
            long moved = 0;
            if (key instanceof ItemKey item) {
                IItemHandler handler = items(way);
                if (handler != null) moved = insert(handler, item, left, simulate);
            } else {
                IFluidHandler handler = fluids(way);
                int given = (int) Math.min(Integer.MAX_VALUE, left);
                if (handler != null) moved = Math.clamp(handler.fill(((FluidKey) key).stack(given), simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE), 0, given);
            }
            if (moved > 0 && used != null) used.accept(way, moved);
            left -= moved;
            // Another way leads to the same slots. A simulation would count them twice.
            if (simulate && moved > 0) break;
        }
        return amount - left;
    }

    /** Fills started stacks first. A machine of this mod has slots for upgrades, essences and dies as well, which are not for this. */
    private long insert(IItemHandler handler, ItemKey key, long amount, boolean simulate) {
        MachineBlockEntity machine = machine();
        int slots = machine == null ? slots(handler) : Math.min(handler.getSlots(), inputs(machine.type)), most = key.maxStackSize();
        long left = amount;
        for (int pass = 0; pass < 2 && left > 0; pass++) for (int slot = 0; slot < slots && left > 0; slot++) {
            if (key.matches(handler.getStackInSlot(slot)) != (pass == 0)) continue;
            int given = (int) Math.min(left, most);
            left -= given - handler.insertItem(slot, key.stack(given), simulate).getCount();
        }
        return amount - left;
    }

    /** Hears what can be taken out, and answers how much of it to take. Then it is given exactly that, or less if the machine does not keep its word. */
    interface Taker {
        long wants(ArchiveKey key, long amount);

        void take(ArchiveKey key, long amount);
    }

    /** Takes out finished things. Machines and structures of this mod only ever give those, so there every slot is emptied. */
    void collect(Taker taker, List<Amount> listed) {
        boolean all = machine() != null || level.getBlockEntity(pos) instanceof StructureController;
        for (Way way : ways) {
            IItemHandler items = way.kind == null || way.kind == PipeKind.ITEM ? items(way) : null;
            if (items != null) for (int slot = 0, slots = slots(items); slot < slots; slot++) {
                ItemStack there = items.getStackInSlot(slot);
                ItemKey key = ArchiveKey.of(there);
                if (key == null || !all && !isListed(key, listed)) continue;
                int offered = items.extractItem(slot, there.getCount(), true).getCount();
                long wanted = offered == 0 ? 0 : taker.wants(key, offered);
                if (wanted <= 0) continue;
                ItemStack taken = items.extractItem(slot, (int) wanted, false);
                if (!taken.isEmpty()) taker.take(ArchiveKey.of(taken), taken.getCount());
            }
            IFluidHandler fluids = way.kind == null || way.kind.isFluid() ? fluids(way) : null;
            if (fluids != null) for (int tank = 0, tanks = Math.min(MAX_TANKS, fluids.getTanks()); tank < tanks; tank++) {
                FluidStack there = fluids.getFluidInTank(tank);
                FluidKey key = ArchiveKey.of(there);
                if (key == null || !way.carries(key) || !all && !isListed(key, listed)) continue;
                int offered = fluids.drain(there.copy(), FluidAction.SIMULATE).getAmount();
                long wanted = offered == 0 ? 0 : taker.wants(key, offered);
                if (wanted <= 0) continue;
                FluidStack taken = fluids.drain(there.copyWithAmount((int) wanted), FluidAction.EXECUTE);
                if (!taken.isEmpty()) taker.take(ArchiveKey.of(taken), taken.getAmount());
            }
        }
    }

    private static boolean isListed(ArchiveKey key, List<Amount> listed) {
        return listed.stream().anyMatch(a -> a.key().equals(key));
    }

    // ---- Words ----

    static Component name(ResourceLocation machine) {
        return BuiltInRegistries.BLOCK.get(machine).getName();
    }

    /** What has to lie in the machine, for the text about it. */
    static Component catalyst(ServerLevel level, Processing data) {
        if (data.catalyst().isPresent()) return data.catalyst().get().name();
        Work work = Blueprints.work(level, data);
        ItemStack[] items = work == null || work.recipe() == null || work.recipe().catalyst().isEmpty() ? new ItemStack[0] : work.recipe().catalyst().get().getItems();
        return items.length == 0 ? Component.empty() : items[0].getHoverName();
    }
}
