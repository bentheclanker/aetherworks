package com.aetherworks.energy;

import com.coreenergy.EnergyPort;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;

/** How blocks and items offer their aether. Other mods that make the same two capabilities get the same objects, because the name and the class are the same. */
public final class CoreEnergy {
    private static final ResourceLocation ID = ResourceLocation.parse(EnergyPort.ID);
    public static final BlockCapability<EnergyPort, @Nullable Direction> BLOCK = BlockCapability.createSided(ID, EnergyPort.class);
    public static final ItemCapability<EnergyPort, @Nullable Void> ITEM = ItemCapability.createVoid(ID, EnergyPort.class);

    /** Blocks that stand for another block may pass on requests for power, as they may for FE. */
    public static void register(IEventBus modBus) {
        modBus.addListener(EventPriority.HIGH, (RegisterCapabilitiesEvent event) -> event.setProxyable(BLOCK));
    }

    private CoreEnergy() {}
}
