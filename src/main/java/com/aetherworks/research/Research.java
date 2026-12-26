package com.aetherworks.research;

import com.aetherworks.config.AetherConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What players know, and the only way to change it. Server thread only. */
public final class Research {
    public static Book book(ServerPlayer player) {
        PlayerBook book = ResearchData.of(player.server).get(player.getUUID());
        return book == null ? Book.EMPTY : book.view();
    }

    /** The player has learned these. Facts that no entry asks for are ignored, so anything may be passed. */
    public static void note(ServerPlayer player, Collection<String> facts) {
        if (player instanceof FakePlayer) return;
        List<String> wanted = facts.stream().filter(Journal::wants).toList();
        if (wanted.isEmpty()) return;
        PlayerBook own = ResearchData.of(player.server).getOrCreate(player.getUUID());
        // Members of a team are united, so what one knows is known to all of them.
        if (own.facts.containsAll(wanted)) return;
        for (PlayerBook book : sharing(player.server, own))
            if (book.facts.addAll(wanted)) changed(player.server, book, book.complete());
    }

    /** As above, for every player within range blocks who is alive and no spectator. */
    public static void noteNear(ServerLevel level, BlockPos pos, double range, String fact) {
        for (ServerPlayer player : List.copyOf(level.players()))
            if (player.isAlive() && !player.isSpectator() && player.blockPosition().closerThan(pos, range)) note(player, List.of(fact));
    }

    /** Finishes the entry and everything before it. The player may be offline. */
    public static void grant(MinecraftServer server, UUID player, String entry) {
        grant(server, player, Journal.withParents(entry));
    }

    static void grant(MinecraftServer server, UUID player, Collection<String> entries) {
        PlayerBook book = ResearchData.of(server).getOrCreate(player);
        List<Entry> finished = entries.stream().filter(book.done::add).map(Journal::get).toList();
        if (finished.isEmpty()) return;
        changed(server, book, finished);
        changed(server, book, book.complete());
        unite(server, sharing(server, book), false);
    }

    /**
     * Empties the book, and those of everyone in the player's team, because members always know the same and would give it all
     * back. What they did before there was a journal is not read again.
     */
    public static void reset(MinecraftServer server, UUID player) {
        PlayerBook own = ResearchData.of(server).get(player);
        if (own == null) return;
        for (PlayerBook book : sharing(server, own)) {
            book.clear();
            book.unlocked = true;
            changed(server, book, List.of());
        }
    }

    /** Gives the reward. Returns false if the entry is not finished or the reward was taken before. */
    public static boolean claim(ServerPlayer player, String entry) {
        PlayerBook book = ResearchData.of(player.server).get(player.getUUID());
        Entry known = Journal.get(entry);
        if (known == null || book == null || !book.done.contains(entry) || !book.claimed.add(entry)) return false;
        changed(player.server, book, List.of());
        Reward reward = known.reward();
        if (!reward.item().isEmpty()) ItemHandlerHelper.giveItemToPlayer(player, reward.item().copy());
        if (reward.experience() > 0) player.giveExperiencePoints(reward.experience());
        return true;
    }

    /** Whether any player of this world has finished the entry. */
    public static boolean anyoneFinished(MinecraftServer server, String entry) {
        for (PlayerBook book : ResearchData.of(server).all()) if (book.done.contains(entry)) return true;
        return false;
    }

    public static boolean hasPerk(ServerPlayer player, Perk perk) {
        return book(player).has(perk);
    }

    // ---- Coming, staying and teams ----

    /** Reads what the player has done so far, unites the team and sends the book. */
    static void login(ServerPlayer player) {
        if (player instanceof FakePlayer) return;
        ResearchData data = ResearchData.of(player.server);
        PlayerBook book = data.getOrCreate(player.getUUID());
        String name = player.getScoreboardName();
        for (PlayerBook other : data.all()) if (other != book && other.name.equals(name)) other.name = "";
        book.name = name;
        boolean first = !book.credited;
        if (first) {
            Crediting.credit(player, book);
            book.credited = true;
        }
        // A new player has nothing old, not even something that finishes no entry alone.
        boolean old = first && !book.facts.isEmpty();
        int known = book.old.size();
        book.team = team(player);
        changed(player.server, book, book.complete());
        // The others first. What they finish together is new, even if one of them was away until now.
        Set<PlayerBook> all = sharing(player.server, book), others = new LinkedHashSet<>(all);
        others.remove(book);
        unite(player.server, others, false);
        unite(player.server, all, old);
        note(player, Crediting.advancements(player));
        ResearchTicker.look(player);
        send(player, book);
        if (first && known > 0) player.sendSystemMessage(Component.translatable("message.aetherworks.research.credited", known));
    }

    /** Once a second. There is no event for joining a team. */
    static void check(ServerPlayer player, PlayerBook book) {
        String team = team(player);
        if (!team.equals(book.team)) {
            book.team = team;
            ResearchData.of(player.server).setDirty();
            if (!team.isEmpty()) unite(player.server, sharing(player.server, book), false);
        }
        Perks.update(player);
        if (book.unsent) send(player, book);
    }

    private static void send(ServerPlayer player, PlayerBook book) {
        book.unsent = false;
        if (player.connection.hasChannel(ResearchPayload.TYPE)) PacketDistributor.sendToPlayer(player, new ResearchPayload(book.view()));
    }

    /** The name of the player's team. Empty without one, and while sharing is off, so that switching it on counts as joining. */
    private static String team(ServerPlayer player) {
        PlayerTeam team = AetherConfig.SHARED_RESEARCH.get() ? player.server.getScoreboard().getPlayersTeam(player.getScoreboardName()) : null;
        return team == null ? "" : team.getName();
    }

    /** This book and those of all members of the owner's team, online or not. Members who were never here have none. */
    private static Set<PlayerBook> sharing(MinecraftServer server, PlayerBook own) {
        Set<PlayerBook> sharing = new LinkedHashSet<>(Set.of(own));
        PlayerTeam team = AetherConfig.SHARED_RESEARCH.get() && !own.name.isEmpty() ? server.getScoreboard().getPlayersTeam(own.name) : null;
        if (team == null) return sharing;
        ResearchData data = ResearchData.of(server);
        Map<String, PlayerBook> names = new HashMap<>();
        for (PlayerBook book : data.all()) names.put(book.name, book);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerBook book = data.get(player.getUUID());
            if (book != null) names.put(player.getScoreboardName(), book);
        }
        for (String member : team.getPlayers()) {
            PlayerBook book = names.get(member);
            if (book != null) sharing.add(book);
        }
        return sharing;
    }

    /** @param credit whether to give no rewards for what can only be finished with the books together, because one of them is from an old world */
    private static void unite(MinecraftServer server, Collection<PlayerBook> books, boolean credit) {
        if (books.size() < 2) return;
        Map<PlayerBook, Set<String>> before = new HashMap<>();
        for (PlayerBook book : books) before.put(book, Set.copyOf(book.done));
        for (PlayerBook book : PlayerBook.unite(books)) {
            List<Entry> finished = book.complete();
            if (credit) book.credit(finished.stream().map(Entry::id).toList());
            changed(server, book, Journal.entries().stream().filter(e -> book.done.contains(e.id()) && !before.get(book).contains(e.id())).toList());
        }
    }

    /** Must follow every change of a book. */
    private static void changed(MinecraftServer server, PlayerBook book, List<Entry> finished) {
        ResearchData.of(server).setDirty();
        book.changed();
        // Left to the next tick, because this may be in the middle of a click on the very result that would be worked out again.
        book.unlocked |= finished.stream().anyMatch(entry -> !entry.unlocks().isEmpty());
        ServerPlayer player = server.getPlayerList().getPlayer(book.id);
        if (player != null) Perks.update(player);
    }

    private Research() {}
}
