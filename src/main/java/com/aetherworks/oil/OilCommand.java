package com.aetherworks.oil;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /aetherworks oil here, and /aetherworks oil set (buckets). Both act on the field under the chunk the command runs in. */
@EventBusSubscriber(modid = Aetherworks.MODID)
final class OilCommand {
    private static final int MOST = 1_000_000;

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Aetherworks.MODID).then(Commands.literal("oil")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("here").executes(c -> here(c.getSource())))
                .then(Commands.literal("set").then(Commands.argument("buckets", IntegerArgumentType.integer(0, MOST))
                        .executes(c -> set(c.getSource(), IntegerArgumentType.getInteger(c, "buckets")))))));
    }

    private static int here(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        ChunkPos chunk = new ChunkPos(BlockPos.containing(source.getPosition()));
        OilField field = OilFields.at(level, chunk);
        if (field == null) {
            source.sendFailure(Component.translatable("message.aetherworks.oil.none"));
            return 0;
        }
        // Looking is free: only the sounder and drilling write a field down.
        OilFieldData.Stock kept = OilFieldData.of(level).at(chunk);
        long reserve = Math.round(field.reserve() * Knob.OIL_RESERVE.get()), left = kept == null ? reserve : kept.left();
        source.sendSuccess(() -> Component.translatable("message.aetherworks.oil.here", field.kind().text(), left / 1000, reserve / 1000,
                String.valueOf(field.flow()), field.depth(), field.chunks().count()), false);
        return (int) (left / 1000);
    }

    /** Changes how much is left. Where there is no oil, a small field is made. */
    private static int set(CommandSourceStack source, int buckets) {
        ServerLevel level = source.getLevel();
        ChunkPos chunk = new ChunkPos(BlockPos.containing(source.getPosition()));
        OilField field = OilFields.at(level, chunk);
        if (field == null) field = new OilField(chunk.x, chunk.z, 0, OilField.Kind.PLAIN,
                Math.round(Math.max(1, buckets) * 1000L / Knob.OIL_RESERVE.get()), 5, 40);
        OilFieldData.Stock stock = OilFieldData.of(level).keep(field);
        stock.setLeft(buckets * 1000L);
        source.sendSuccess(() -> Component.translatable("message.aetherworks.oil.set", stock.left() / 1000), true);
        return 1;
    }

    private OilCommand() {}
}
