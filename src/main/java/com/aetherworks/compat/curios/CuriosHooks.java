package com.aetherworks.compat.curios;

import com.aetherworks.Aetherworks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Lets the Aether Ring work in a slot of Curios. Without that mod it works in the hotbar only. The mod is not needed to build this one:
 * its slots are asked for by name, and if they ever look different, the ring goes back to the hotbar and the log says so.
 * Data gives players a ring slot (data/aetherworks/curios) and lets the ring go into it (tag curios:ring).
 */
public final class CuriosHooks {
    public static final String CURIOS = "curios";

    /** CuriosApi.getCuriosInventory(LivingEntity), or null when it cannot be used. */
    private static Method inventory;
    private static Method equipped;

    /** Called by the AscendantContent class. */
    public static void register(IEventBus modBus) {
        if (!isLoaded()) return;
        try {
            Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            equipped = handler.getMethod("getEquippedCurios");
            inventory = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosInventory", LivingEntity.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            stop(e);
        }
    }

    public static boolean isLoaded() {
        return ModList.get().isLoaded(CURIOS);
    }

    /** Whether something that fits lies in one of the wearer's Curios slots. */
    public static boolean wears(LivingEntity wearer, Predicate<ItemStack> wanted) {
        if (inventory == null) return false;
        try {
            if (!(inventory.invoke(null, wearer) instanceof Optional<?> found) || found.isEmpty() || !(equipped.invoke(found.get()) instanceof IItemHandler slots)) return false;
            for (int slot = 0; slot < slots.getSlots(); slot++) if (wanted.test(slots.getStackInSlot(slot))) return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            stop(e);
        }
        return false;
    }

    private static void stop(Throwable e) {
        inventory = null;
        Aetherworks.LOGGER.warn("Curios is installed, but its slots cannot be read. The Aether Ring works in the hotbar only.", e);
    }

    private CuriosHooks() {}
}
