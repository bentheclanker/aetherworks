package com.aetherworks.corruption;

import com.aetherworks.Aetherworks;
import com.mojang.brigadier.arguments.FloatArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /aetherworks corruption get, and /aetherworks corruption set (value). Both act on the chunk the command runs in. */
@EventBusSubscriber(modid = Aetherworks.MODID)
final class CorruptionCommand {
    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        // The permission check is on this branch, because other features may share the /aetherworks root.
        event.getDispatcher().register(Commands.literal(Aetherworks.MODID).then(Commands.literal("corruption")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("get").executes(c -> get(c.getSource())))
                .then(Commands.literal("set").then(Commands.argument("value", FloatArgumentType.floatArg(0, Corruption.MAX))
                        .executes(c -> set(c.getSource(), FloatArgumentType.getFloat(c, "value")))))));
    }

    private static int get(CommandSourceStack source) {
        BlockPos pos = BlockPos.containing(source.getPosition());
        source.sendSuccess(() -> CorruptionGaugeItem.report(source.getLevel(), pos), false);
        return (int) Corruption.get(source.getLevel(), pos);
    }

    private static int set(CommandSourceStack source, float value) {
        BlockPos pos = BlockPos.containing(source.getPosition());
        if (!Corruption.enabled()) {
            source.sendFailure(Component.translatable("corruption.aetherworks.off"));
            return 0;
        }
        if (!Corruption.set(source.getLevel(), pos, value)) {
            source.sendFailure(Component.translatable("corruption.aetherworks.unloaded"));
            return 0;
        }
        source.sendSuccess(() -> CorruptionGaugeItem.report(source.getLevel(), pos), true);
        return 1;
    }

    private CorruptionCommand() {}
}
