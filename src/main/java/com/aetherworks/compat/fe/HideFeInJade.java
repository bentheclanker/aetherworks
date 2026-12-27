package com.aetherworks.compat.fe;

import com.aetherworks.Aetherworks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

import java.util.List;

/**
 * Jade writes "FE" on every block that offers it, and through the {@link FeBridge} all of ours that hold aether do.
 * Players know it as aether, so Jade shows no power on them. Only Jade loads this class.
 */
@WailaPlugin
public final class HideFeInJade implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEnergyStorage(new Hide(), Block.class);
    }

    private static final class Hide implements IServerExtensionProvider<CompoundTag> {
        private static final ResourceLocation ID = Aetherworks.id("hide_fe");

        /** An empty list means there is nothing to show. With null, Jade asks the next one, as it must for other mods. */
        @Nullable
        @Override
        public List<ViewGroup<CompoundTag>> getGroups(Accessor<?> accessor) {
            return accessor instanceof BlockAccessor at && BuiltInRegistries.BLOCK.getKey(at.getBlock()).getNamespace().equals(Aetherworks.MODID) ? List.of() : null;
        }

        @Override
        public ResourceLocation getUid() {
            return ID;
        }

        /** Before Jade's own, which answers for every block. */
        @Override
        public int getDefaultPriority() {
            return -1000;
        }
    }
}
