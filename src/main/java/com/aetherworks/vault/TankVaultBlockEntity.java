package com.aetherworks.vault;

import com.aetherworks.fluid.Hazards;
import com.aetherworks.registry.ModContent;
import com.aetherworks.structure.Cuboid;
import com.aetherworks.structure.StructureIndex;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureAccess;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Controller of a giant tank. It holds one fluid. */
public class TankVaultBlockEntity extends VaultBlockEntity {
    /** For each block of room inside. The largest tank then still fits an int, which is all that fluids can count to. */
    public static final int PER_BLOCK = 64_000;
    private static final Cuboid SHAPE = new Cuboid(s -> s.is(VaultContent.VAULT_CASING), (s, outward) -> s.is(VaultContent.VAULT_CASING) || s.is(StructureContent.AETHERGLASS)
            || s.is(VaultContent.VAULT_VALVE) || s.is(VaultContent.TANK_CONTROLLER) && s.getValue(VaultControllerBlock.FACING) == outward, BlockBehaviour.BlockStateBase::isAir, VaultContent.VAULT_CASING);

    private FluidStack fluid = FluidStack.EMPTY;
    /** On clients, the share that is drawn now. It glides towards the real one. Below 0 before it was first drawn. */
    public float drawnShare = -1;
    public double drawnAt;

    public TankVaultBlockEntity(BlockPos pos, BlockState state) {
        super(VaultContent.TANK_BE.get(), pos, state);
    }

    @Override
    protected Cuboid shape() {
        return SHAPE;
    }

    @Override
    protected long capacity(BoundingBox inside, Parts parts) {
        return (long) PER_BLOCK * inside.getXSpan() * inside.getYSpan() * inside.getZSpan();
    }

    @Override
    public long stored() {
        return fluid.getAmount();
    }

    /** Do not change it. */
    public FluidStack fluid() {
        return fluid;
    }

    @Nullable
    @Override
    protected Refusal takeOver(List<VaultBlockEntity> others) {
        FluidStack kind = fluid;
        long sum = fluid.getAmount();
        for (VaultBlockEntity vault : others) {
            FluidStack more = ((TankVaultBlockEntity) vault).fluid;
            if (more.isEmpty()) continue;
            if (kind.isEmpty()) kind = more;
            else if (!FluidStack.isSameFluidSameComponents(kind, more)) return new Refusal(Status.TWO_FLUIDS, Component.translatable("message.aetherworks.vault_two_fluids", kind.getHoverName(), more.getHoverName()));
            sum += more.getAmount();
        }
        if (sum > Integer.MAX_VALUE) return new Refusal(Status.TOO_MUCH, Component.translatable("message.aetherworks.vault_too_much"));
        if (sum == fluid.getAmount()) return null;
        fluid = kind.copyWithAmount((int) sum);
        setChanged();
        for (VaultBlockEntity vault : others) {
            ((TankVaultBlockEntity) vault).fluid = FluidStack.EMPTY;
            vault.setChanged();
        }
        return null;
    }

    /** Throws the fluid away, which may harm the land. */
    void empty() {
        FluidStack lost = fluid;
        fluid = FluidStack.EMPTY;
        setChanged();
        if (level instanceof ServerLevel server) Hazards.spill(server, worldPosition, lost);
        // Two fluids in one box may have been all that was wrong.
        if (!formed()) StructureIndex.changed(level, worldPosition);
    }

    @Nullable
    @Override
    public IFluidHandler fluids(PortMode mode, @Nullable Direction side) {
        return new Access(mode != OUT, mode != IN);
    }

    private final class Access implements IFluidHandler {
        private final boolean fills, drains;

        private Access(boolean fills, boolean drains) {
            this.fills = fills;
            this.drains = drains;
        }

        @Override
        public int fill(FluidStack offered, FluidAction action) {
            if (!fills || offered.isEmpty() || !fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, offered)) return 0;
            // It may hold more than there is room for.
            int moved = (int) Math.min(offered.getAmount(), Math.max(0, capacity() - fluid.getAmount()));
            if (moved > 0 && action.execute()) {
                fluid = offered.copyWithAmount(fluid.getAmount() + moved);
                moved(moved);
            }
            return moved;
        }

        @Override
        public FluidStack drain(FluidStack wanted, FluidAction action) {
            return FluidStack.isSameFluidSameComponents(fluid, wanted) ? drain(wanted.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int max, FluidAction action) {
            int moved = Math.min(max, fluid.getAmount());
            if (!drains || moved <= 0) return FluidStack.EMPTY;
            FluidStack taken = fluid.copyWithAmount(moved);
            if (action.execute()) {
                fluid = moved == fluid.getAmount() ? FluidStack.EMPTY : fluid.copyWithAmount(fluid.getAmount() - moved);
                moved(-moved);
            }
            return taken;
        }

        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return fluid.copy(); }
        // Others may work out the room themselves, which must not come out below 0.
        @Override public int getTankCapacity(int tank) { return (int) Math.max(capacity(), fluid.getAmount()); }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return fills && (fluid.isEmpty() || FluidStack.isSameFluidSameComponents(fluid, stack)); }
    }

    /** Everything, for a player with a bucket. Null while the walls are open. */
    @Nullable
    IFluidHandler access() {
        return formed() ? StructureAccess.fluids(this, fluids(PortMode.ALL, null)) : null;
    }

    /** Another fluid at the same level looks different too. */
    @Override
    protected int step() {
        return super.step() * 100_000 + BuiltInRegistries.FLUID.getId(fluid.getFluid());
    }

    // ---- Saving ----

    @Override
    protected void saveContents(CompoundTag tag, HolderLookup.Provider registries) {
        if (!fluid.isEmpty()) tag.put("Fluid", fluid.save(registries));
    }

    @Override
    protected void loadContents(CompoundTag tag, HolderLookup.Provider registries) {
        fluid = FluidStack.parseOptional(registries, tag.getCompound("Fluid"));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        fluid = input.getOrDefault(ModContent.FLUID.get(), SimpleFluidContent.EMPTY).copy();
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (!fluid.isEmpty()) builder.set(ModContent.FLUID.get(), SimpleFluidContent.copyOf(fluid));
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Fluid");
    }
}
