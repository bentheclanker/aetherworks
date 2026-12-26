package com.aetherworks.archive;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * One kind of thing that an archive can hold: an item or a fluid with its components, without an amount. Immutable, with a
 * hash worked out once, so it can be the key of large maps. Two stacks that merge have equal keys.
 */
public sealed interface ArchiveKey permits ArchiveKey.ItemKey, ArchiveKey.FluidKey {
    /** Items that take more bytes than this when saved are refused. */
    int MAX_BYTES = 65_536;

    /** Told apart by the field "item" or "fluid". */
    Codec<ArchiveKey> CODEC = Codec.either(ItemKey.CODEC, FluidKey.CODEC)
            .xmap(either -> either.map(item -> item, fluid -> fluid), key -> key instanceof ItemKey item ? Either.left(item) : Either.right((FluidKey) key));

    StreamCodec<RegistryFriendlyByteBuf, ArchiveKey> STREAM_CODEC = StreamCodec.of((buffer, key) -> {
        buffer.writeBoolean(key instanceof FluidKey);
        if (key instanceof ItemKey item) ItemKey.STREAM_CODEC.encode(buffer, item);
        else FluidKey.STREAM_CODEC.encode(buffer, (FluidKey) key);
    }, buffer -> buffer.readBoolean() ? FluidKey.STREAM_CODEC.decode(buffer) : ItemKey.STREAM_CODEC.decode(buffer));

    /** Null for an empty stack. The stack is not kept. */
    @Nullable
    static ItemKey of(ItemStack stack) {
        // The copy owns its components, so a later change of the stack cannot reach the key.
        return stack.isEmpty() ? null : new ItemKey(stack.getItemHolder(), stack.copyWithCount(1).getComponentsPatch());
    }

    /** Null for an empty stack. The stack is not kept. */
    @Nullable
    static FluidKey of(FluidStack stack) {
        return stack.isEmpty() ? null : new FluidKey(stack.getFluidHolder(), stack.copyWithAmount(1).getComponentsPatch());
    }

    DataComponentPatch components();

    /** Id of the item or fluid. */
    ResourceLocation id();

    Component name();

    default boolean isFluid() {
        return this instanceof FluidKey;
    }

    /**
     * Whether it is small enough to store. This saves it to count the bytes, so ask only for a key that the archive does not
     * hold yet. Keys without components are always small enough and cost nothing.
     */
    default boolean isStorable(HolderLookup.Provider registries) {
        if (components().isEmpty()) return true;
        var saved = CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this).result();
        return saved.isPresent() && bytes(saved.get()) <= MAX_BYTES;
    }

    private static long bytes(Tag tag) {
        long[] count = {0};
        try (DataOutputStream out = new DataOutputStream(new OutputStream() {
            @Override public void write(int b) { count[0]++; }
            @Override public void write(byte[] b, int from, int length) { count[0] += length; }
        })) {
            NbtIo.writeAnyTag(tag, out);
        } catch (IOException e) {
            return Long.MAX_VALUE;
        }
        return count[0];
    }

    final class ItemKey implements ArchiveKey {
        public static final Codec<ItemKey> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.ITEM_NON_AIR_CODEC.fieldOf("item").forGetter(ItemKey::item),
                DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY).forGetter(ItemKey::components)
        ).apply(i, ItemKey::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, ItemKey> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.holderRegistry(Registries.ITEM), ItemKey::item, DataComponentPatch.STREAM_CODEC, ItemKey::components, ItemKey::new);

        private final Holder<Item> item;
        private final DataComponentPatch components;
        private final int hash;

        private ItemKey(Holder<Item> item, DataComponentPatch components) {
            this.item = item;
            this.components = components;
            hash = 31 * item.value().hashCode() + components.hashCode();
        }

        public Holder<Item> item() {
            return item;
        }

        @Override
        public DataComponentPatch components() {
            return components;
        }

        /** A new stack. Mind {@link #maxStackSize}. */
        public ItemStack stack(int count) {
            return new ItemStack(item, count, components);
        }

        public int maxStackSize() {
            return stack(1).getMaxStackSize();
        }

        public boolean matches(ItemStack stack) {
            return stack.is(item.value()) && stack.getComponentsPatch().equals(components);
        }

        @Override
        public ResourceLocation id() {
            return BuiltInRegistries.ITEM.getKey(item.value());
        }

        @Override
        public Component name() {
            return stack(1).getHoverName();
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof ItemKey key && hash == key.hash && item.value() == key.item.value() && components.equals(key.components);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public String toString() {
            return "item " + id() + (components.isEmpty() ? "" : components.toString());
        }
    }

    final class FluidKey implements ArchiveKey {
        public static final Codec<FluidKey> CODEC = RecordCodecBuilder.create(i -> i.group(
                FluidStack.FLUID_NON_EMPTY_CODEC.fieldOf("fluid").forGetter(FluidKey::fluid),
                DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY).forGetter(FluidKey::components)
        ).apply(i, FluidKey::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, FluidKey> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.holderRegistry(Registries.FLUID), FluidKey::fluid, DataComponentPatch.STREAM_CODEC, FluidKey::components, FluidKey::new);

        private final Holder<Fluid> fluid;
        private final DataComponentPatch components;
        private final int hash;

        private FluidKey(Holder<Fluid> fluid, DataComponentPatch components) {
            this.fluid = fluid;
            this.components = components;
            hash = 31 * fluid.value().hashCode() + components.hashCode();
        }

        public Holder<Fluid> fluid() {
            return fluid;
        }

        @Override
        public DataComponentPatch components() {
            return components;
        }

        /** A new stack of that many mB. */
        public FluidStack stack(int amount) {
            return new FluidStack(fluid, amount, components);
        }

        public boolean matches(FluidStack stack) {
            return stack.is(fluid.value()) && stack.getComponentsPatch().equals(components);
        }

        @Override
        public ResourceLocation id() {
            return BuiltInRegistries.FLUID.getKey(fluid.value());
        }

        @Override
        public Component name() {
            return stack(1).getHoverName();
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof FluidKey key && hash == key.hash && fluid.value() == key.fluid.value() && components.equals(key.components);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public String toString() {
            return "fluid " + id() + (components.isEmpty() ? "" : components.toString());
        }
    }
}
