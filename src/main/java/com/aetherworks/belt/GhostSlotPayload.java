package com.aetherworks.belt;

import com.aetherworks.Aetherworks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** A sample that the player dragged out of JEI into the open menu. */
public record GhostSlotPayload(int menu, int slot, ItemStack stack) implements CustomPacketPayload {
    static final Type<GhostSlotPayload> TYPE = new Type<>(Aetherworks.id("ghost_slot"));
    static final StreamCodec<RegistryFriendlyByteBuf, GhostSlotPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, GhostSlotPayload::menu,
            ByteBufCodecs.VAR_INT, GhostSlotPayload::slot, ItemStack.OPTIONAL_STREAM_CODEC, GhostSlotPayload::stack, GhostSlotPayload::new);

    @Override
    public Type<GhostSlotPayload> type() {
        return TYPE;
    }
}
