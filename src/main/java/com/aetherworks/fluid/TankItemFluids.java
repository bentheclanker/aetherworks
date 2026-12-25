package com.aetherworks.fluid;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

/** Lets a portable tank be filled and emptied as an item. The handler refuses stacks of more than one. */
@EventBusSubscriber(modid = Aetherworks.MODID)
final class TankItemFluids {
    @SubscribeEvent
    static void register(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.FluidHandler.ITEM,
                (stack, context) -> new FluidHandlerItemStack(ModContent.FLUID, stack, TankBlockEntity.CAPACITY), ModBlocks.TANK);
    }

    private TankItemFluids() {}
}
