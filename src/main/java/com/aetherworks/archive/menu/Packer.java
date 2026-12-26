package com.aetherworks.archive.menu;

import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.function.Consumer;

/** Writes entries one after the other until a packet is full. Something that cannot be written is left out, and the rest still arrives. */
final class Packer {
    enum Result { ADDED, FULL, FAILED }

    /** Bytes of one packet. Only a single entry may be larger. */
    static final int LIMIT = 256 * 1024, LARGEST = 1 << 20;

    private final RegistryFriendlyByteBuf buffer;

    Packer(RegistryAccess registries) {
        buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
    }

    Result add(Consumer<RegistryFriendlyByteBuf> entry) {
        int start = buffer.writerIndex();
        Result result = Result.ADDED;
        try {
            entry.accept(buffer);
            if (start > 0 && buffer.writerIndex() > LIMIT) result = Result.FULL;
            else if (buffer.writerIndex() > LARGEST) result = Result.FAILED;
        } catch (RuntimeException e) {
            result = Result.FAILED;
        }
        if (result != Result.ADDED) buffer.writerIndex(start);
        return result;
    }

    boolean isEmpty() {
        return buffer.writerIndex() == 0;
    }

    byte[] bytes() {
        return ByteBufUtil.getBytes(buffer);
    }

    static RegistryFriendlyByteBuf open(byte[] data, RegistryAccess registries) {
        return new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data), registries, ConnectionType.NEOFORGE);
    }
}
