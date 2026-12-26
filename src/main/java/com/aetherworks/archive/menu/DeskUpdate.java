package com.aetherworks.archive.menu;

import com.aetherworks.Aetherworks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * News for the window of a terminal. What flags, value and data mean depends on the kind; {@link TerminalMenu} writes them
 * and {@link DeskView} reads them.
 */
public record DeskUpdate(int menu, Kind kind, int flags, long value, byte[] data) implements CustomPacketPayload {
    /** Sent by position. */
    public enum Kind { LIST, PLAN, JOBS, STOCK, MESSAGE }

    public static final Type<DeskUpdate> TYPE = new Type<>(Aetherworks.id("desk_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeskUpdate> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DeskUpdate::menu,
            ByteBufCodecs.idMapper(ByIdMap.continuous(Kind::ordinal, Kind.values(), ByIdMap.OutOfBoundsStrategy.ZERO), Kind::ordinal), DeskUpdate::kind,
            ByteBufCodecs.VAR_INT, DeskUpdate::flags, ByteBufCodecs.VAR_LONG, DeskUpdate::value,
            ByteBufCodecs.byteArray(Packer.LARGEST), DeskUpdate::data, DeskUpdate::new);

    static void handle(DeskUpdate update, IPayloadContext context) {
        if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == update.menu && menu.view != null)
            menu.view.read(update, context.player().registryAccess());
    }

    @Override
    public Type<DeskUpdate> type() {
        return TYPE;
    }
}
