package com.aetherworks.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.finale.FallingPlate;
import com.aetherworks.entity.finale.FinaleMobContent;
import com.aetherworks.entity.finale.FinaleSounds;
import com.aetherworks.entity.finale.Unfinished;
import com.aetherworks.entity.finale.UnfinishedHand;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.RitualEffects;
import com.aetherworks.tarnish.RiftGround;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Leads every fight from the question at the altar to the last item that goes home. Each has an arena of its own, whose
 * chunks are held only while it is in use. Nobody is ever kept: whoever is in there without a fight is sent back.
 */
public final class Crucible {
    /** How long people can decide, and how close to the altar they must be. */
    public static final int ASK_TICKS = 400, ASK_RANGE = 12;
    /** A fight without anybody ends after this long. */
    public static final int EMPTY_TICKS = 200;
    /** After a restart people need longer to come back. */
    public static final int RESUME_TICKS = 6000;
    public static final float FALL_DAMAGE = 10;
    public static final ResourceKey<DamageType> FALL = ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, Aetherworks.id("crucible_fall"));
    private static final int WATCH = 5, SECOND = 20, BOSS_MISSING = 100;
    private static final int CHESTS_IN_RING = 12;

    /** The dimension, or null where it is missing. */
    @Nullable
    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(CrucibleKeys.LEVEL);
    }

    /** The fight at a place in the Crucible, or null. */
    @Nullable
    public static Fight at(ServerLevel level, Vec3 at) {
        return CrucibleArena.isHere(level) ? CrucibleData.of(level.getServer()).inSlot(CrucibleArena.slot(at)) : null;
    }

    // ---- The question ----

    static List<ServerPlayer> near(ServerLevel level, BlockPos altar) {
        return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && !(p instanceof FakePlayer) && p.distanceToSqr(Vec3.atCenterOf(altar)) <= ASK_RANGE * ASK_RANGE);
    }

    /** Asks everyone near the altar. Until somebody has gone, the key belongs to this fight and comes back when nobody does. */
    public static Fight ask(ServerLevel level, BlockPos altar, ItemStack key) {
        CrucibleData data = CrucibleData.of(level.getServer());
        Fight fight = data.create(GlobalPos.of(level.dimension(), altar.immutable()), key.copyWithCount(1));
        fight.open = ASK_TICKS;
        for (ServerPlayer player : near(level, altar)) {
            fight.asked.add(player.getUUID());
            send(player, fight);
        }
        return fight;
    }

    static void send(ServerPlayer player, Fight fight) {
        PacketDistributor.sendToPlayer(player, new CruciblePayloads.Ask(fight.id, fight.open));
    }

    /** What a player said. Whoever was not asked, is too late or too far away changes nothing. */
    public static void answer(ServerPlayer player, int id, boolean yes) {
        CrucibleData data = CrucibleData.of(player.server);
        Fight fight = data.get(id);
        if (fight == null || fight.open <= 0 || !fight.asked.contains(player.getUUID()) || fight.party.contains(player.getUUID())) return;
        if (!yes) {
            fight.asked.remove(player.getUUID());
            fight.going.remove(player.getUUID());
        } else if (mayGo(player, fight)) {
            fight.going.add(player.getUUID());
            player.displayClientMessage(RitualEffects.message("crucible_opens"), true);
        } else player.displayClientMessage(RitualEffects.message("crucible_too_far"), true);
        data.setDirty();
    }

    private static boolean mayGo(ServerPlayer player, Fight fight) {
        return player.isAlive() && !player.isSpectator() && player.level().dimension() == fight.altar.dimension()
                && player.distanceToSqr(Vec3.atCenterOf(fight.altar.pos())) <= ASK_RANGE * ASK_RANGE;
    }

    // ---- Each tick ----

    static void tick(MinecraftServer server) {
        CrucibleData data = CrucibleData.of(server);
        ServerLevel level = level(server);
        if (level != null) {
            if (!data.fights.isEmpty()) {
                for (Fight fight : data.all()) tick(level, data, fight);
                data.setDirty();
            }
            if ((!level.players().isEmpty() || !data.fights.isEmpty()) && server.getTickCount() % WATCH == 0) watch(level, data);
        }
        if (server.getTickCount() % SECOND == 0 && !data.hasNothingToGive()) {
            for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) give(player);
            for (GlobalPos altar : List.copyOf(data.parcels.keySet())) deliver(server, data, altar);
        }
    }

    private static void tick(ServerLevel level, CrucibleData data, Fight fight) {
        if (fight.open > 0) fight.open--;
        switch (fight.state) {
            case ASKING -> {
                admit(level, data, fight);
                boolean declined = fight.asked.isEmpty();
                if (!fight.party.isEmpty()) {
                    fight.state = Fight.State.FIGHTING;
                    fight.empty = fight.lost = 0;
                } else if (declined || fight.open == 0 && fight.going.isEmpty()) {
                    giveBackKey(level, data, fight, "crucible_nobody");
                    if (fight.step > 0) finish(level, data, fight);
                    else remove(level, data, fight);
                }
            }
            case FIGHTING -> {
                CrucibleArena.hold(level, fight);
                admit(level, data, fight);
                boolean nobody = here(level, fight).isEmpty();
                fight.empty = nobody ? fight.empty + 1 : 0;
                fight.resumed &= nobody;
                // The dead cannot come back, so nothing waits for them.
                boolean waits = fight.resumed && fight.party.stream().anyMatch(fight::has);
                if (level.getDifficulty() == Difficulty.PEACEFUL) {
                    giveBackKey(level, data, fight, "crucible_called_off");
                    finish(level, data, fight);
                } else if (fight.empty >= (waits ? RESUME_TICKS : EMPTY_TICKS)) {
                    if (waits) giveBackKey(level, data, fight, "crucible_called_off");
                    finish(level, data, fight);
                }
                else watchBoss(level, data, fight);
            }
            case WON -> {
                CrucibleArena.hold(level, fight);
                fight.empty = here(level, fight).isEmpty() ? fight.empty + 1 : 0;
                if (fight.empty >= EMPTY_TICKS) finish(level, data, fight);
            }
            case CLEARING -> {
                CrucibleArena.hold(level, fight);
                if (!CrucibleArena.isReady(level, fight.centre()) || !CrucibleArena.hasEntities(level, fight.centre())) return;
                // First everything that lies or stands there, while there is a floor, and at the end what other blocks dropped.
                if (fight.step == 0) empty(level, data, fight);
                if (CrucibleArena.clear(level, fight)) {
                    empty(level, data, fight);
                    remove(level, data, fight);
                }
            }
        }
    }

    /** Builds the arena as soon as somebody wants to go, and brings them there when it stands. */
    private static void admit(ServerLevel level, CrucibleData data, Fight fight) {
        if (fight.going.isEmpty()) return;
        CrucibleArena.hold(level, fight);
        if (!CrucibleArena.build(level, fight) || !CrucibleArena.isReady(level, fight.centre()) || !CrucibleArena.hasEntities(level, fight.centre())) return;
        List<UUID> going = List.copyOf(fight.going);
        fight.going.clear();
        for (UUID id : going) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player == null) continue;
            if (!mayGo(player, fight)) player.displayClientMessage(RitualEffects.message("crucible_too_far"), true);
            else enter(level, data, fight, player);
        }
    }

    private static void enter(ServerLevel level, CrucibleData data, Fight fight, ServerPlayer player) {
        UUID id = player.getUUID();
        Vec3 at = CrucibleArena.arrival(fight.centre(), fight.party.size()), middle = Vec3.atBottomCenterOf(fight.centre());
        float yaw = (float) Math.toDegrees(Math.atan2(middle.z - at.z, middle.x - at.x)) - 90;
        player.stopRiding();
        player.ejectPassengers();
        data.returns.put(id, fight.altar);
        if (player.changeDimension(new DimensionTransition(level, at, Vec3.ZERO, yaw, 0, DimensionTransition.PLAY_PORTAL_SOUND.then(Entity::resetFallDistance))) == null) {
            // Another mod would not let them go.
            data.returns.remove(id);
            return;
        }
        fight.party.add(id);
        Unfinished boss = boss(level, fight);
        if (boss == null && fight.boss == null) {
            boss = Unfinished.assemble(level, fight.centre());
            fight.boss = boss.getUUID();
        }
        if (boss != null) boss.joined(player);
        player.displayClientMessage(RitualEffects.message("crucible_enter"), true);
    }

    /** The boss of a fight while it is loaded. */
    @Nullable
    public static Unfinished boss(ServerLevel level, Fight fight) {
        return fight.boss != null && level.getEntity(fight.boss) instanceof Unfinished boss ? boss : null;
    }

    /** Something may take the boss away without killing it. Then nobody loses the key. */
    private static void watchBoss(ServerLevel level, CrucibleData data, Fight fight) {
        boolean known = boss(level, fight) != null || !CrucibleArena.hasEntities(level, fight.centre()) || !level.isPositionEntityTicking(fight.centre());
        fight.lost = known ? 0 : fight.lost + 1;
        if (fight.lost < BOSS_MISSING) return;
        giveBackKey(level, data, fight, "crucible_called_off");
        finish(level, data, fight);
    }

    /** Those of a fight who are there and alive. */
    public static List<ServerPlayer> here(ServerLevel level, Fight fight) {
        return level.getPlayers(p -> fight.has(p.getUUID()) && p.isAlive() && !p.isSpectator());
    }

    // ---- The end ----

    private static void giveBackKey(ServerLevel level, CrucibleData data, Fight fight, String message) {
        data.send(fight.altar, List.of(fight.key));
        fight.key.setCount(0);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers())
            if (fight.has(player.getUUID()) || fight.asked.contains(player.getUUID())) player.displayClientMessage(RitualEffects.message(message), false);
    }

    /** Sends everyone home, keeps what is still in the chests for its owners, and begins to clear the arena. */
    private static void finish(ServerLevel level, CrucibleData data, Fight fight) {
        fight.state = Fight.State.CLEARING;
        fight.step = 0;
        fight.open = 0;
        fight.shares.forEach(data::owe);
        fight.shares.clear();
        fight.chests.clear();
        CrucibleArena.hold(level, fight);
        for (ServerPlayer player : List.copyOf(level.players()))
            if (player.isAlive() && CrucibleArena.slot(player.position()) == fight.slot && !isLeftAlone(data, player)) sendHome(player);
        for (Entity e : level.getEntities((Entity) null, CrucibleArena.area(fight.centre()), Crucible::isOurs)) e.discard();
    }

    private static boolean isOurs(Entity e) {
        return e instanceof Unfinished || e instanceof UnfinishedHand || e instanceof FallingPlate;
    }

    /** Everything that somebody brought goes back to the altar. */
    private static void empty(ServerLevel level, CrucibleData data, Fight fight) {
        List<ItemStack> found = new ArrayList<>();
        for (Entity e : level.getEntities((Entity) null, CrucibleArena.area(fight.centre()).inflate(CrucibleArena.OUTSIDE, 60, CrucibleArena.OUTSIDE), e -> !(e instanceof Player))) {
            if (e instanceof ItemEntity item) found.add(item.getItem());
            else if (e instanceof AbstractArrow arrow) {
                if (arrow.pickup == AbstractArrow.Pickup.ALLOWED) found.add(arrow.getPickupItemStackOrigin());
            } else if (e.isPassenger()) continue;
            else if (!isOurs(e) && !(e instanceof Projectile) && !(e instanceof ExperienceOrb) && e.isAlive() && follow(e, fight)) continue;
            e.discard();
        }
        data.send(fight.altar, found);
    }

    /** Pets, boats and the like go back to the altar themselves, with whoever rides them. */
    private static boolean follow(Entity e, Fight fight) {
        ServerLevel level = e.getServer().getLevel(fight.altar.dimension());
        if (level == null || !e.canChangeDimensions(e.level(), level)) return false;
        BlockPos at = beside(level, fight.altar.pos());
        if (at == null) at = fight.altar.pos().above();
        return e.changeDimension(new DimensionTransition(level, Vec3.atBottomCenterOf(at), Vec3.ZERO, e.getYRot(), e.getXRot(),
                DimensionTransition.PLACE_PORTAL_TICKET.then(arrived -> arrived.getSelfAndPassengers().forEach(Entity::resetFallDistance)))) != null;
    }

    private static void remove(ServerLevel level, CrucibleData data, Fight fight) {
        CrucibleArena.release(level, fight);
        data.fights.remove(fight.id);
        data.setDirty();
    }

    /**
     * The boss has fallen. Everyone who is there gets a chest, and a share waits at home for those who died before.
     * Returns false if the boss belongs to no fight.
     */
    public static boolean won(ServerLevel level, Unfinished boss, java.util.function.Function<UUID, List<ItemStack>> share) {
        CrucibleData data = CrucibleData.of(level.getServer());
        Fight fight = at(level, boss.position());
        if (fight == null || fight.state != Fight.State.FIGHTING || !boss.getUUID().equals(fight.boss)) return false;
        fight.state = Fight.State.WON;
        fight.empty = fight.open = 0;
        fight.going.clear();
        List<ServerPlayer> here = here(level, fight);
        int count = 0;
        for (UUID id : fight.party) {
            if (!fight.earns(id)) continue;
            List<ItemStack> items = share.apply(id);
            if (here.stream().noneMatch(p -> p.getUUID().equals(id))) {
                data.owe(id, items);
                continue;
            }
            float angle = (count % CHESTS_IN_RING) * 360f / CHESTS_IN_RING;
            Vec3 way = Vec3.directionFromRotation(0, angle).scale(5 + count / CHESTS_IN_RING * 2);
            count++;
            BlockPos at = fight.centre().offset((int) Math.round(way.x), 1, (int) Math.round(way.z));
            level.setBlockAndUpdate(at, FinaleContent.SPOILS_CHEST.get().defaultBlockState().setValue(SpoilsChestBlock.FACING, net.minecraft.core.Direction.fromYRot(angle)));
            fight.chests.put(at, id);
            fight.shares.put(id, Fight.copy(items));
        }
        BlockPos gate = fight.centre().offset(CrucibleArena.GATE);
        if (level.getBlockState(gate).getBlock() instanceof CrucibleGateBlock) level.setBlockAndUpdate(gate, level.getBlockState(gate).setValue(CrucibleGateBlock.OPEN, true));
        for (ServerPlayer player : here) player.displayClientMessage(RitualEffects.message("crucible_won"), false);
        data.setDirty();
        return true;
    }

    /** Hands a chest over to its owner, once. */
    static void openChest(ServerLevel level, BlockPos pos, ServerPlayer player) {
        CrucibleData data = CrucibleData.of(level.getServer());
        Fight fight = at(level, Vec3.atCenterOf(pos));
        UUID owner = fight == null ? null : fight.chests.get(pos);
        if (owner == null) return;
        if (!owner.equals(player.getUUID())) {
            player.displayClientMessage(RitualEffects.message("spoils_other"), true);
            return;
        }
        List<ItemStack> items = fight.shares.remove(owner);
        if (items == null) return;
        data.setDirty();
        level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(SpoilsChestBlock.OPEN, true));
        level.playSound(null, pos, FinaleSounds.SPOILS.get(), SoundSource.BLOCKS, 1, 1);
        items.forEach(stack -> hand(player, stack));
    }

    /** Somebody holds on to a coolant valve. The game calls this every four ticks while they do. */
    static void turnValve(ServerLevel level, BlockPos pos, ServerPlayer player) {
        Fight fight = at(level, Vec3.atCenterOf(pos));
        Unfinished boss = fight == null || !fight.has(player.getUUID()) ? null : boss(level, fight);
        int valve = fight == null ? -1 : CrucibleArena.VALVES.indexOf(pos.subtract(fight.centre()));
        if (boss != null && valve >= 0) boss.turnValve(valve, player);
    }

    // ---- Players ----

    private static boolean onlyLooks(ServerPlayer player) {
        return player.isCreative() || player.isSpectator();
    }

    /** Those who only look, unless they came through an altar. */
    private static boolean isLeftAlone(CrucibleData data, ServerPlayer player) {
        return onlyLooks(player) && !data.returns.containsKey(player.getUUID());
    }

    private static void watch(ServerLevel level, CrucibleData data) {
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (!player.isAlive() || isLeftAlone(data, player)) continue;
            Fight fight = data.inSlot(CrucibleArena.slot(player.position()));
            boolean looks = onlyLooks(player);
            if (fight == null || !(looks ? fight.isLive() : fight.has(player.getUUID()))) {
                sendHome(player);
                continue;
            }
            if (!looks && CrucibleArena.isOutside(fight.centre(), player.position())) rescue(level, fight, player);
        }
        for (Fight fight : data.fights.values()) {
            if (!fight.isLive()) continue;
            // Somebody who found another way out has left.
            for (UUID id : fight.party) if (fight.has(id)) {
                ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
                if (player != null && player.isAlive() && player.level() != level) {
                    fight.gone.add(id);
                    data.returns.remove(id);
                }
            }
            for (Entity e : level.getEntities((Entity) null, CrucibleArena.area(fight.centre()).inflate(CrucibleArena.OUTSIDE, 0, CrucibleArena.OUTSIDE).setMinY(-60).setMaxY(CrucibleArena.DEPTH), e -> !(e instanceof Player) && !isOurs(e))) {
                Vec3 at = CrucibleArena.edge(level, fight.centre(), e.position());
                e.teleportTo(at.x, at.y + 0.3, at.z);
                e.setDeltaMovement(Vec3.ZERO);
                e.resetFallDistance();
            }
        }
    }

    /** Brings somebody who fell off back to the edge. It hurts while the boss lives. */
    private static void rescue(ServerLevel level, Fight fight, ServerPlayer player) {
        Vec3 at = CrucibleArena.edge(level, fight.centre(), player.position());
        player.stopRiding();
        player.stopFallFlying();
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        if (fight.state != Fight.State.FIGHTING) return;
        player.invulnerableTime = 0;
        player.hurt(level.damageSources().source(FALL), FALL_DAMAGE);
    }

    /** Leaves for good. Whoever does so before the end gets no share. */
    static void leave(ServerPlayer player) {
        CrucibleData data = CrucibleData.of(player.server);
        Fight fight = at(player.serverLevel(), player.position());
        if (sendHome(player) && fight != null && fight.party.contains(player.getUUID())) {
            // What is still in the chest comes along.
            List<ItemStack> share = fight.shares.remove(player.getUUID());
            if (share != null) data.owe(player.getUUID(), share);
            fight.gone.add(player.getUUID());
            data.setDirty();
            give(player);
        }
    }

    /** Back to the altar, or to where the player would wake up. */
    static boolean sendHome(ServerPlayer player) {
        CrucibleData data = CrucibleData.of(player.server);
        GlobalPos altar = data.returns.get(player.getUUID());
        ServerLevel level = altar == null ? null : player.server.getLevel(altar.dimension());
        BlockPos at = level == null || level.dimension() == CrucibleKeys.LEVEL ? null : beside(level, altar.pos());
        var arrive = DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET).then(Entity::resetFallDistance);
        DimensionTransition way = at == null ? player.findRespawnPositionAndUseSpawnBlock(true, arrive)
                : new DimensionTransition(level, Vec3.atBottomCenterOf(at), Vec3.ZERO, player.getYRot(), player.getXRot(), arrive);
        if (CrucibleArena.isHere(way.newLevel())) way = new DimensionTransition(player.server.overworld(), player, arrive);
        player.stopRiding();
        if (player.changeDimension(way) == null) return false;
        data.returns.remove(player.getUUID());
        data.setDirty();
        return true;
    }

    /** The nearest place to stand by an altar. */
    @Nullable
    private static BlockPos beside(ServerLevel level, BlockPos altar) {
        return BlockPos.findClosestMatch(altar, 5, 4, at -> !(at.getX() == altar.getX() && at.getZ() == altar.getZ()) && level.isInWorldBounds(at) && RiftGround.canStand(level, at)).map(BlockPos::immutable).orElse(null);
    }

    static void died(ServerPlayer player) {
        CrucibleData data = CrucibleData.of(player.server);
        Fight fight = at(player.serverLevel(), player.position());
        if (fight != null && fight.has(player.getUUID())) fight.fallen.add(player.getUUID());
        data.returns.remove(player.getUUID());
        data.setDirty();
    }

    // ---- What is owed ----

    private static void hand(ServerPlayer player, ItemStack stack) {
        ItemStack rest = stack.copy();
        if (player.getInventory().add(rest) && rest.isEmpty()) return;
        ItemEntity item = player.drop(rest, false);
        if (item == null) return;
        item.setNoPickUpDelay();
        item.setTarget(player.getUUID());
        item.setUnlimitedLifetime();
    }

    /** Gives a player what waits, as soon as they are alive and out of the Crucible. */
    static void give(ServerPlayer player) {
        CrucibleData data = CrucibleData.of(player.server);
        if (!player.isAlive() || player.isSpectator() || CrucibleArena.isHere(player.level()) || !data.owed.containsKey(player.getUUID()) && !data.experience.containsKey(player.getUUID())) return;
        // Forgotten first, so that nothing can come twice.
        List<ItemStack> items = data.owed.remove(player.getUUID());
        Integer points = data.experience.remove(player.getUUID());
        data.setDirty();
        if (items != null) items.forEach(stack -> hand(player, stack));
        if (points != null) player.giveExperiencePoints(points);
        player.displayClientMessage(RitualEffects.message("crucible_given"), false);
        player.level().playSound(null, player.blockPosition(), FinaleSounds.SPOILS.get(), SoundSource.PLAYERS, 0.7f, 1.2f);
    }

    /** A key lies down on its altar if there is room, everything else beside it. */
    private static void deliver(MinecraftServer server, CrucibleData data, GlobalPos altar) {
        ServerLevel level = server.getLevel(altar.dimension());
        if (level == null || level.getChunkSource().getChunkNow(altar.pos().getX() >> 4, altar.pos().getZ() >> 4) == null || !level.isPositionEntityTicking(altar.pos())) return;
        List<ItemStack> items = data.parcels.remove(altar);
        data.setDirty();
        for (ItemStack stack : items) {
            if (stack.is(FinaleContent.CRUCIBLE_KEY) && stack.getCount() == 1 && level.getBlockEntity(altar.pos()) instanceof AltarBlockEntity block && block.item().isEmpty() && !block.isActive()) {
                block.setItem(stack);
                continue;
            }
            ItemEntity item = new ItemEntity(level, altar.pos().getX() + 0.5, altar.pos().getY() + 1.2, altar.pos().getZ() + 0.5, stack);
            item.setDeltaMovement(level.random.nextGaussian() * 0.05, 0.2, level.random.nextGaussian() * 0.05);
            item.setDefaultPickUpDelay();
            item.setUnlimitedLifetime();
            level.addFreshEntity(item);
        }
        level.sendParticles(ParticleTypes.END_ROD, altar.pos().getX() + 0.5, altar.pos().getY() + 1.2, altar.pos().getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.03);
    }

    /** Lets a test see a restart: the hold on the chunks is not saved. */
    public static Map<Integer, Fight> fights(MinecraftServer server) {
        return CrucibleData.of(server).fights;
    }

    private Crucible() {}
}
