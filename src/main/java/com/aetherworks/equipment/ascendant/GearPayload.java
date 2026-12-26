package com.aetherworks.equipment.ascendant;

import com.aetherworks.Aetherworks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The player wants a power switched, given by its order, or the thing in hand to work the other way, which is {@link #MODE}. */
public record GearPayload(int what) implements CustomPacketPayload {
    public static final int MODE = -1;
    public static final Type<GearPayload> TYPE = new Type<>(Aetherworks.id("ascendant_gear"));
    public static final StreamCodec<ByteBuf, GearPayload> CODEC = ByteBufCodecs.VAR_INT.map(GearPayload::new, GearPayload::what);

    static void handle(GearPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) perform(player, payload.what);
    }

    /** Anything that does not fit is ignored. */
    public static void perform(ServerPlayer player, int what) {
        if (what == MODE) {
            for (InteractionHand hand : InteractionHand.values()) if (switchMode(player, player.getItemInHand(hand))) return;
        } else if (what >= 0 && what < Power.values().length) {
            Power power = Power.values()[what];
            ItemStack piece = player.getItemBySlot(power.slot);
            if (!power.isOn(piece)) return;
            power.toggle(piece);
            player.displayClientMessage(AscendantContent.message(power.isSwitchedOff(piece) ? "off" : "on", power.label()), true);
        }
    }

    private static boolean switchMode(ServerPlayer player, ItemStack held) {
        String key = held.getItem() instanceof AscendantStaffItem ? "staff" : held.getItem() instanceof AscendantToolItem ? "tool" : held.getItem() instanceof AetherRingItem ? "ring" : null;
        if (key == null) return false;
        player.stopUsingItem();
        AscendantContent.alternate(held);
        boolean other = AscendantContent.isAlternate(held);
        player.displayClientMessage(AscendantContent.message(switch (key) {
            case "staff" -> other ? "staff.beam" : "staff.bolt";
            case "tool" -> other ? "tool.single" : "tool.wide";
            default -> other ? "ring.off" : "ring.on";
        }), true);
        return true;
    }

    @Override
    public Type<GearPayload> type() {
        return TYPE;
    }
}
