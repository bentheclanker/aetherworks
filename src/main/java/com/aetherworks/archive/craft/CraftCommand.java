package com.aetherworks.archive.craft;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.HeartData;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** /aetherworks jobs list (page), and /aetherworks jobs restore (id) to get back a lost Archive Heart with its jobs. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class CraftCommand {
    private static final int PER_PAGE = 8;

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Aetherworks.MODID).then(Commands.literal("jobs")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("list").executes(c -> list(c.getSource(), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(c -> list(c.getSource(), IntegerArgumentType.getInteger(c, "page")))))
                .then(Commands.literal("restore").then(Commands.argument("id", UuidArgument.uuid())
                        .executes(c -> restore(c.getSource(), UuidArgument.getUuid(c, "id")))))));
    }

    private static int list(CommandSourceStack source, int page) {
        List<UUID> all = JobData.all(source.getServer());
        int pages = Math.max(1, Math.ceilDiv(all.size(), PER_PAGE)), shown = Math.min(page, pages);
        source.sendSuccess(() -> text("list", all.size(), shown, pages), false);
        for (UUID id : all.subList((shown - 1) * PER_PAGE, Math.min(all.size(), shown * PER_PAGE))) {
            GlobalPos at = HeartData.of(source.getServer()).place(id);
            Component place = at == null ? text("no_place") : text("place", at.pos().toShortString(), at.dimension().location().toString());
            Component name = Component.literal(id.toString()).withStyle(s -> s.withColor(ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/" + Aetherworks.MODID + " jobs restore " + id)));
            source.sendSuccess(() -> text("entry", name, place), false);
        }
        return all.size();
    }

    private static int restore(CommandSourceStack source, UUID id) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        ItemStack stack = restored(JobData.all(source.getServer()), id);
        if (stack == null) {
            source.sendFailure(text("none", id.toString()));
            return 0;
        }
        ItemHandlerHelper.giveItemToPlayer(player, stack);
        source.sendSuccess(() -> text("restored", id.toString()), true);
        return 1;
    }

    /** A Heart with that id, or null if it never had a job. While the old one stands, the new one becomes a Heart of its own. */
    @Nullable
    public static ItemStack restored(List<UUID> known, UUID id) {
        if (!known.contains(id)) return null;
        ItemStack stack = new ItemStack(ArchiveContent.HEART.get());
        stack.set(ArchiveContent.HEART_ID.get(), id);
        return stack;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("message.aetherworks.jobs." + key, args);
    }

    private CraftCommand() {}
}
