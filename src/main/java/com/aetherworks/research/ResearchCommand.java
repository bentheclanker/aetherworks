package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** /aetherworks research list, grant and reset. They also work for players who are offline. */
@EventBusSubscriber(modid = Aetherworks.MODID)
final class ResearchCommand {
    private static final String ALL = "all";
    private static final SimpleCommandExceptionType NO_ENTRY = new SimpleCommandExceptionType(text("no_entry"));

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Aetherworks.MODID).then(Commands.literal("research")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("list").then(Commands.argument("player", GameProfileArgument.gameProfile())
                        .executes(c -> list(c.getSource(), GameProfileArgument.getGameProfiles(c, "player")))))
                .then(Commands.literal("grant").then(Commands.argument("players", GameProfileArgument.gameProfile())
                        .then(Commands.argument("entry", StringArgumentType.word())
                                .suggests((c, builder) -> SharedSuggestionProvider.suggest(Stream.concat(Stream.of(ALL), Journal.entries().stream().map(Entry::id)), builder))
                                .executes(c -> grant(c.getSource(), GameProfileArgument.getGameProfiles(c, "players"), StringArgumentType.getString(c, "entry"))))))
                .then(Commands.literal("reset").then(Commands.argument("players", GameProfileArgument.gameProfile())
                        .executes(c -> reset(c.getSource(), GameProfileArgument.getGameProfiles(c, "players")))))));
    }

    /** What is finished, and what could be next. */
    private static int list(CommandSourceStack source, Collection<GameProfile> players) {
        int finished = 0;
        for (GameProfile player : players) {
            PlayerBook found = ResearchData.of(source.getServer()).get(player.getId());
            Book book = found == null ? Book.EMPTY : found.view();
            List<Entry> done = Journal.entries().stream().filter(e -> book.done().contains(e.id())).toList();
            List<Entry> open = Journal.entries().stream().filter(e -> !book.done().contains(e.id()) && book.isOpen(e)).toList();
            source.sendSuccess(() -> text("list", player.getName(), done.size(), Journal.entries().size()), false);
            if (!done.isEmpty()) source.sendSuccess(() -> text("done", titles(done)), false);
            if (!open.isEmpty()) source.sendSuccess(() -> text("open", titles(open)), false);
            finished += done.size();
        }
        return finished;
    }

    private static Component titles(List<Entry> entries) {
        return ComponentUtils.formatList(entries, Entry::title);
    }

    private static int grant(CommandSourceStack source, Collection<GameProfile> players, String entry) throws CommandSyntaxException {
        boolean all = entry.equals(ALL);
        Entry one = Journal.get(entry);
        if (!all && one == null) throw NO_ENTRY.create();
        Set<String> entries = all ? Set.copyOf(Journal.entries().stream().map(Entry::id).toList()) : Journal.withParents(entry);
        for (GameProfile player : players) Research.grant(source.getServer(), player.getId(), entries);
        source.sendSuccess(() -> all ? text("granted_all", players.size()) : text("granted", one.title(), players.size()), true);
        return players.size();
    }

    private static int reset(CommandSourceStack source, Collection<GameProfile> players) {
        for (GameProfile player : players) Research.reset(source.getServer(), player.getId());
        source.sendSuccess(() -> text("reset", players.size()), true);
        return players.size();
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("message.aetherworks.research." + key, args);
    }

    private ResearchCommand() {}
}
