package com.aetherworks.machine;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Vanilla skips the block when a sneaking player holds an item. The wrench needs it, to reach a machine's far side. */
@EventBusSubscriber(modid = Aetherworks.MODID)
final class WrenchHandler {
    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getItemStack().is(ModItems.WRENCH.get())) return;
        var block = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Aetherworks.MODID)) event.setUseBlock(TriState.TRUE);
    }

    private WrenchHandler() {}
}
