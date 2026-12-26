package com.aetherworks.reactor;

import com.aetherworks.Aetherworks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** How a reactor in trouble makes itself noticed: siren, messages, and a bar with the countdown. Server thread only. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class ReactorAlarm {
    /** In blocks. The siren is heard as far as {@link #SIREN}. */
    public static final int SIREN = 48, MESSAGE = 64, COUNTDOWN = 96;
    static final int SIREN_TICKS = 10;
    private static final int BAR_TICKS = 5;

    /** A countdown that players nearby should see. Held means that it stands still. */
    record Countdown(BlockPos pos, int ticks, boolean held) {}

    private static final Map<ServerLevel, Map<BlockPos, ServerBossEvent>> BARS = new IdentityHashMap<>();

    static void siren(ServerLevel level, BlockPos pos) {
        boolean high = level.getGameTime() / SIREN_TICKS % 2 == 0;
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, SIREN / 16f, high ? 1.19f : 0.84f);
    }

    static List<ServerPlayer> near(ServerLevel level, BlockPos pos, int radius) {
        return level.players().stream().filter(p -> p.distanceToSqr(pos.getCenter()) <= (double) radius * radius).toList();
    }

    static void tell(ServerLevel level, BlockPos pos, int radius, Component text) {
        near(level, pos, radius).forEach(player -> player.displayClientMessage(text, false));
    }

    static void award(ServerLevel level, BlockPos pos, int radius, String name) {
        var advancement = level.getServer().getAdvancements().get(Aetherworks.id("progress/" + name));
        if (advancement != null) near(level, pos, radius).stream().filter(p -> !p.isSpectator()).forEach(p -> p.getAdvancements().award(advancement, name));
    }

    // ---- The bar ----

    /** Those who see a countdown at pos. For tests. */
    public static List<ServerPlayer> watchers(ServerLevel level, BlockPos pos) {
        ServerBossEvent bar = BARS.getOrDefault(level, Map.of()).get(pos);
        return bar == null ? List.of() : List.copyOf(bar.getPlayers());
    }

    @SubscribeEvent
    static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % BAR_TICKS != 0) return;
        Map<BlockPos, Countdown> running = new HashMap<>();
        for (Countdown c : Meltdowns.of(level).countdowns()) running.put(c.pos, c);
        for (ReactorAccess reactor : ReactorIndex.all(level)) if (reactor instanceof ReactorBlockEntity r && r.model.countdown() > 0)
            running.put(r.position(), new Countdown(r.position(), r.model.countdown(), r.formed() && r.model.rod() == 0));
        Map<BlockPos, ServerBossEvent> bars = BARS.get(level);
        if (bars == null && running.isEmpty()) return;
        if (bars == null) BARS.put(level, bars = new HashMap<>());
        bars.entrySet().removeIf(bar -> {
            if (running.containsKey(bar.getKey())) return false;
            bar.getValue().removeAllPlayers();
            return true;
        });
        for (Countdown c : running.values()) show(level, c, bars.computeIfAbsent(c.pos, p -> new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6)));
    }

    private static void show(ServerLevel level, Countdown c, ServerBossEvent bar) {
        bar.setName(c.held ? Component.translatable("message.aetherworks.reactor.bar_held") : Component.translatable("message.aetherworks.reactor.bar", (c.ticks + 19) / 20));
        bar.setColor(c.held ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);
        bar.setProgress(Math.clamp((float) c.ticks / ReactorModel.COUNTDOWN, 0, 1));
        List<ServerPlayer> near = near(level, c.pos, COUNTDOWN);
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) if (!near.contains(player)) bar.removePlayer(player);
        near.forEach(bar::addPlayer);
    }

    @SubscribeEvent
    static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && BARS.containsKey(level)) BARS.remove(level).values().forEach(ServerBossEvent::removeAllPlayers);
    }

    private ReactorAlarm() {}
}
