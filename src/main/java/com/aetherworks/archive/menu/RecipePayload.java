package com.aetherworks.archive.menu;

import com.aetherworks.Aetherworks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The player wants the grid filled for a recipe that JEI shows: once, or with as much as fits. */
public record RecipePayload(int menu, ResourceLocation recipe, boolean most) implements CustomPacketPayload {
    public static final Type<RecipePayload> TYPE = new Type<>(Aetherworks.id("desk_recipe"));
    public static final StreamCodec<ByteBuf, RecipePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, RecipePayload::menu,
            ResourceLocation.STREAM_CODEC, RecipePayload::recipe, ByteBufCodecs.BOOL, RecipePayload::most, RecipePayload::new);

    static void handle(RecipePayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof CraftingDeskMenu menu && menu.containerId == payload.menu) menu.fillGrid(payload.recipe, payload.most);
    }

    @Override
    public Type<RecipePayload> type() {
        return TYPE;
    }
}
