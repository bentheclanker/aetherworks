package com.aetherworks.compat.farwritten;

import com.aetherworks.Aetherworks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Gives a waybook to the Tarnish after the rift ritual, if Farwritten is installed. Uses none of its classes: the book's
 * target is read by Farwritten's own codec, so a change there can only make the book fail, and never the ritual.
 */
public final class RiftBook {
    public static final String FARWRITTEN = "farwritten";
    private static boolean complained;

    public static boolean isLoaded() {
        return ModList.get().isLoaded(FARWRITTEN);
    }

    /** Drops a book beside the rift. It leads to the place given. */
    public static void give(ServerLevel level, BlockPos rift, GlobalPos arrival) {
        if (!isLoaded()) return;
        ItemStack book = create(level, arrival);
        if (book.isEmpty()) return;
        ItemEntity item = new ItemEntity(level, rift.getX() + 0.5, rift.getY() + 1, rift.getZ() + 0.5, book, 0.15, 0.2, 0);
        // The rift would take it along before anyone could pick it up.
        item.setPortalCooldown(6000);
        level.addFreshEntity(item);
    }

    /** Empty if Farwritten has no such book, or no longer understands the target. */
    public static ItemStack create(ServerLevel level, GlobalPos arrival) {
        ItemStack book = new ItemStack(BuiltInRegistries.ITEM.get(id("waybook")));
        CompoundTag target = new CompoundTag();
        target.putString("level", arrival.dimension().location().toString());
        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(arrival.pos().getX() + 0.5));
        pos.add(DoubleTag.valueOf(arrival.pos().getY()));
        pos.add(DoubleTag.valueOf(arrival.pos().getZ() + 0.5));
        target.put("pos", pos);
        target.putFloat("yaw", 0);
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        if (book.is(Items.AIR) || !put(book, "target", target, ops)) {
            if (!complained) Aetherworks.LOGGER.warn("Farwritten has no waybook that can lead to the Tarnish, so none is given");
            complained = true;
            return ItemStack.EMPTY;
        }
        put(book, "title", StringTag.valueOf("The Tarnish"), ops);
        return book;
    }

    private static boolean put(ItemStack stack, String component, Tag value, DynamicOps<Tag> ops) {
        return put(stack, BuiltInRegistries.DATA_COMPONENT_TYPE.get(id(component)), value, ops);
    }

    private static <T> boolean put(ItemStack stack, @Nullable DataComponentType<T> type, Tag value, DynamicOps<Tag> ops) {
        Codec<T> codec = type == null ? null : type.codec();
        T read = codec == null ? null : codec.parse(ops, value).result().orElse(null);
        if (read != null) stack.set(type, read);
        return read != null;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(FARWRITTEN, path);
    }

    private RiftBook() {}
}
