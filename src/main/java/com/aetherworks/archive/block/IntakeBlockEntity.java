package com.aetherworks.archive.block;

import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** Takes items and fluids out of the block in front and stores them. */
public class IntakeBlockEntity extends ConnectorBlockEntity {
    /** Slots of a large inventory that are looked at in one move. */
    private static final int LOOK = 128;

    /** Where it goes on in an inventory with more slots. */
    private int next;

    public IntakeBlockEntity(BlockPos pos, BlockState state) {
        super(ArchiveContent.INTAKE_BE.get(), pos, state);
    }

    @Override
    boolean move(Archive archive, @Nullable IItemHandler items, @Nullable IFluidHandler fluids) {
        long moved = 0;
        if (items != null) moved += items(archive, items);
        if (fluids != null) moved += fluids(archive, fluids);
        return moved > 0;
    }

    private long items(Archive archive, IItemHandler items) {
        int slots = Transfer.slots(items), looks = Math.min(LOOK, slots), first = slots > LOOK ? next % slots : 0;
        long most = batch(false), left = most;
        for (int i = 0; i < looks && left > 0; i++) {
            int slot = (first + i) % slots;
            while (left > 0) {
                ItemStack offered = items.extractItem(slot, (int) left, true);
                if (offered.isEmpty()) break;
                ItemKey key = ArchiveKey.of(offered);
                if (!filter().allows(key)) break;
                long room = archive.insert(key, offered.getCount(), true);
                if (room <= 0) {
                    status = Status.FULL;
                    break;
                }
                ItemStack taken = items.extractItem(slot, (int) room, false);
                if (taken.isEmpty()) break;
                long stored = archive.insert(ArchiveKey.of(taken), taken.getCount(), false);
                left -= stored;
                if (stored == taken.getCount()) continue;
                ItemStack back = items.insertItem(slot, taken.copyWithCount(taken.getCount() - (int) stored), false);
                if (!back.isEmpty()) keepRest(ArchiveKey.of(back), back.getCount());
                break;
            }
        }
        next = slots > LOOK ? first + looks : 0;
        return most - left;
    }

    private long fluids(Archive archive, IFluidHandler fluids) {
        long most = batch(true), left = most;
        for (int tank = 0; tank < Transfer.tanks(fluids) && left > 0; tank++) {
            FluidStack held = fluids.getFluidInTank(tank);
            FluidKey key = ArchiveKey.of(held);
            if (key == null || !filter().allows(key)) continue;
            FluidStack offered = fluids.drain(key.stack((int) left), FluidAction.SIMULATE);
            if (offered.isEmpty()) continue;
            long room = archive.insert(key, offered.getAmount(), true);
            if (room <= 0) {
                status = Status.FULL;
                continue;
            }
            // Some, such as a cauldron, refuse to give a part. Then they give nothing here either.
            FluidStack taken = fluids.drain(key.stack((int) room), FluidAction.EXECUTE);
            if (taken.isEmpty()) continue;
            long stored = archive.insert(ArchiveKey.of(taken), taken.getAmount(), false);
            left -= stored;
            int back = taken.getAmount() - (int) stored;
            if (back > 0) keepRest(ArchiveKey.of(taken), back - fluids.fill(taken.copyWithAmount(back), FluidAction.EXECUTE));
        }
        return most - left;
    }
}
