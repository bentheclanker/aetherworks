package com.aetherworks.compat.fe;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.energy.CoreEnergy;
import com.coreenergy.EnergyPort;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Lets mods that use FE trade with everything that holds aether, one for one. This package is the only one that knows FE:
 * all other code asks for {@link CoreEnergy}, and finds the machines of those mods there too.
 */
public final class FeBridge {
    /** Last of all, because only then is it known what has just one of the two. */
    public static void register(IEventBus modBus) {
        modBus.addListener(EventPriority.LOWEST, FeBridge::capabilities);
    }

    /** Clients ask before they are in a world too, when there are no server settings yet. */
    static boolean on() {
        return !AetherConfig.SERVER_SPEC.isLoaded() || AetherConfig.FE_BRIDGE.get();
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        var feBlock = Capabilities.EnergyStorage.BLOCK;
        var feItem = Capabilities.EnergyStorage.ITEM;
        // All four lists first, because registering changes the answers.
        Block[] ceBlocks = blocks(b -> event.isBlockRegistered(CoreEnergy.BLOCK, b) && (isOurs(BuiltInRegistries.BLOCK.getKey(b)) || !event.isBlockRegistered(feBlock, b)));
        Block[] feBlocks = blocks(b -> event.isBlockRegistered(feBlock, b) && !event.isBlockRegistered(CoreEnergy.BLOCK, b));
        Item[] ceItems = items(i -> event.isItemRegistered(CoreEnergy.ITEM, i) && (isOurs(BuiltInRegistries.ITEM.getKey(i)) || !event.isItemRegistered(feItem, i)));
        Item[] feItems = items(i -> event.isItemRegistered(feItem, i) && !event.isItemRegistered(CoreEnergy.ITEM, i));
        // An empty list is an error for NeoForge.
        if (ceBlocks.length > 0) event.registerBlock(feBlock, (level, pos, state, be, side) -> on() ? toFe(level.getCapability(CoreEnergy.BLOCK, pos, state, be, side)) : null, ceBlocks);
        if (feBlocks.length > 0) event.registerBlock(CoreEnergy.BLOCK, (level, pos, state, be, side) -> on() ? toCe(level.getCapability(feBlock, pos, state, be, side)) : null, feBlocks);
        if (ceItems.length > 0) event.registerItem(feItem, (stack, context) -> on() ? toFe(stack.getCapability(CoreEnergy.ITEM)) : null, ceItems);
        if (feItems.length > 0) event.registerItem(CoreEnergy.ITEM, (stack, context) -> on() ? toCe(stack.getCapability(feItem)) : null, feItems);
    }

    /** Our own things never register FE. Where another mod did it for them, it may give no answer, and NeoForge then asks the next. */
    private static boolean isOurs(ResourceLocation id) {
        return id.getNamespace().equals(Aetherworks.MODID);
    }

    private static Block[] blocks(Predicate<Block> which) {
        return BuiltInRegistries.BLOCK.stream().filter(which).toArray(Block[]::new);
    }

    private static Item[] items(Predicate<Item> which) {
        return BuiltInRegistries.ITEM.stream().filter(which).toArray(Item[]::new);
    }

    /** Takes a wrapper off again instead of putting another around it, as happens with blocks that stand for another block. */
    @Nullable
    static IEnergyStorage toFe(@Nullable EnergyPort port) {
        return port == null ? null : port instanceof CeFromFe(var storage) ? storage : new FeFromCe(port);
    }

    @Nullable
    static EnergyPort toCe(@Nullable IEnergyStorage storage) {
        return storage == null ? null : storage instanceof FeFromCe(var port) ? port : new CeFromFe(storage);
    }

    private FeBridge() {}
}
