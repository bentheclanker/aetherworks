package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class PowerTests {
    /** Burner, three conduits, battery: aether must arrive, and none may appear from nowhere. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void burnerChargesBatteryThroughConduit(GameTestHelper helper) {
        BlockPos burner = new BlockPos(1, 2, 4), battery = new BlockPos(5, 2, 4);
        helper.setBlock(burner, ModBlocks.MACHINES.get(MachineType.AETHER_BURNER).get());
        for (int x = 2; x <= 4; x++) helper.setBlock(new BlockPos(x, 2, 4), ModBlocks.CONDUIT.get());
        helper.setBlock(battery, ModBlocks.MACHINES.get(MachineType.BATTERY).get().defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        MachineBlockEntity source = helper.getBlockEntity(burner);
        source.items.setStackInSlot(0, new ItemStack(Items.COAL));
        helper.runAfterDelay(100, () -> {
            MachineBlockEntity target = helper.getBlockEntity(battery);
            helper.assertTrue(target.energy.stored() > 3000, "battery only holds " + target.energy.stored());
            helper.assertTrue(target.energy.stored() + source.energy.stored() <= 40 * 101, "aether was duplicated");
            helper.succeed();
        });
    }
}
