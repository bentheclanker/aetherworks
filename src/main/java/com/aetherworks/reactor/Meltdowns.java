package com.aetherworks.reactor;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.structure.StructureIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The meltdowns of one level. They are kept apart from the reactor, which may be gone after the first blast, and saved with
 * what is left to do, so a restart in the middle neither forgets nor repeats a blast. One happens at a time, and only while
 * all land that a blast can reach is loaded. Server thread only.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class Meltdowns extends SavedData {
    private static final String NAME = "aetherworks_meltdowns";
    /** One blast at the core, then a ring of them. */
    public static final int BLASTS = 13;
    public static final int BLAST_TICKS = 4;
    public static final double POWER = 8;
    /** However high the setting: a blast must stay within the chunks that are always loaded around a working reactor. */
    private static final double MAX_POWER = 12;
    /** Distance of the ring from the core, in turn. */
    private static final int[] RING = {6, 10};
    /** Creatures at the core lose this much, and none at this distance. */
    public static final float DAMAGE = 60, DAMAGE_RANGE = 32;
    /** Corruption by distance in chunks, before the world's settings. */
    private static final float[] CORRUPTION = {1000, 700, 450, 300, 150};
    public static final int MIN_CRYSTALS = 4, MAX_CRYSTALS = 8;
    /** After a restart, or when the land was not loaded, players are warned this long before the next blast. */
    private static final int RESUME_TICKS = 100;
    /** Half the width of a reactor. */
    private static final int HALF = 3;

    private static final class Entry {
        final BlockPos core;
        /** Ticks until the first blast. Above 0 only for a hot reactor whose controller is gone. A running one counts for itself. */
        int countdown;
        /** Fuel cells of such a reactor. They come back as spent aetherium, whether it is stopped or not. */
        int cells;
        /** Whether a blast blew up the ruined core, which leaves crystals. One that a player took away in time does not count. */
        boolean blown;
        /** The next blast, from 0. */
        int next;
        int delay;
        /** Not saved. True at first, so that players are warned after a restart. */
        boolean waited = true;

        Entry(BlockPos core) {
            this.core = core;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    /** Whether the explosion that goes off right now is one of these, and whether it may break blocks. */
    private static boolean blasting, breaking;

    public static Meltdowns of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(Meltdowns::new, Meltdowns::load), NAME);
    }

    /** Begins at once, or as soon as the others in this level are over. */
    void begin(BlockPos core) {
        Entry entry = new Entry(core.immutable());
        entry.waited = false;
        entries.add(entry);
        setDirty();
    }

    /** A hot reactor lost its controller, and with it all control. There is still time to quench it. */
    void lose(BlockPos core, int cells) {
        Entry entry = new Entry(core.immutable());
        entry.countdown = ReactorModel.COUNTDOWN;
        entry.cells = cells;
        entry.waited = false;
        entries.add(entry);
        setDirty();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    /** How many blasts of the first meltdown are over. */
    public int blasts() {
        return entries.isEmpty() ? 0 : entries.getFirst().next;
    }

    /** Forgets everything. For tests. */
    public void clear() {
        entries.clear();
        setDirty();
    }

    List<ReactorAlarm.Countdown> countdowns() {
        if (entries.isEmpty()) return List.of();
        return entries.stream().filter(e -> e.countdown > 0).map(e -> new ReactorAlarm.Countdown(e.core, e.countdown, false)).toList();
    }

    /** Stops the countdown of a reactor without a controller. Returns false if there is none at pos. */
    boolean quench(ServerLevel level, BlockPos pos) {
        for (Entry entry : entries) {
            if (entry.countdown <= 0 || !new BoundingBox(entry.core).inflatedBy(HALF).isInside(pos)) continue;
            entries.remove(entry);
            setDirty();
            dropSpent(level, pos.getCenter(), entry.cells);
            ReactorBlockEntity.saved(level, entry.core);
            return true;
        }
        return false;
    }

    static void dropSpent(ServerLevel level, Vec3 at, int cells) {
        int left = cells * ReactorBlockEntity.SPENT_PER_CELL;
        while (left > 0) {
            ItemStack stack = ReactorBlockEntity.spent(Math.min(left, 64));
            left -= stack.getCount();
            drop(level, at, stack);
        }
    }

    /** Lies there until someone takes it, whatever burns around it. */
    private static void drop(ServerLevel level, Vec3 at, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack);
        item.setInvulnerable(true);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    // ---- Ticking ----

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.tickRateManager().runsNormally()) of(level).tick(level);
    }

    public void tick(ServerLevel level) {
        if (entries.isEmpty()) return;
        for (Entry entry : List.copyOf(entries)) if (entry.countdown > 0) countDown(level, entry);
        boolean busy = false;
        for (Entry entry : List.copyOf(entries)) {
            if (entry.countdown > 0) continue;
            // Whoever has to wait for another one is warned again before it goes on.
            if (busy) entry.waited = true;
            else busy = goOn(level, entry);
        }
    }

    private void countDown(ServerLevel level, Entry entry) {
        if (!StructureIndex.isReady(level, new BoundingBox(entry.core).inflatedBy(HALF))) return;
        if (level.getGameTime() % ReactorAlarm.SIREN_TICKS == 0) ReactorAlarm.siren(level, entry.core);
        entry.countdown--;
        setDirty();
        if (entry.countdown > 0) return;
        entry.waited = false;
        ReactorBlockEntity.ruinCore(level, entry.core);
        if (AetherConfig.REACTOR_MELTDOWN.get()) {
            ReactorAlarm.award(level, entry.core, ReactorAlarm.COUNTDOWN, ReactorContent.LOAD_BEARING);
            return;
        }
        entries.remove(entry);
        dropSpent(level, entry.core.above().getCenter(), entry.cells);
    }

    /** Returns false if it has to wait for its land, so that another one may go on meanwhile. */
    private boolean goOn(ServerLevel level, Entry entry) {
        double power = power();
        if (!StructureIndex.isReady(level, new BoundingBox(entry.core).inflatedBy(Math.max(reach(power) + RING[1], (int) DAMAGE_RANGE)))) {
            entry.waited = true;
            return false;
        }
        // Switched off since it began. The core is left as it is, because it may have been mended by now.
        if (!AetherConfig.REACTOR_MELTDOWN.get()) {
            entries.remove(entry);
            setDirty();
            finish(level, entry);
            return true;
        }
        if (entry.waited) {
            entry.waited = false;
            entry.delay = RESUME_TICKS;
            setDirty();
            ReactorAlarm.tell(level, entry.core, ReactorAlarm.COUNTDOWN, ReactorBlockEntity.message("resumes", entry.core, RESUME_TICKS / 20));
        }
        if (entry.delay > 0) {
            entry.delay--;
            setDirty();
            if (entry.delay > 0) return true;
        }
        // Written down first: if anything goes wrong in the middle of a blast, it is not repeated.
        int blast = entry.next++;
        entry.delay = BLAST_TICKS;
        if (entry.next >= BLASTS) entries.remove(entry);
        setDirty();
        if (blast == 0) {
            hurt(level, entry.core.getCenter());
            corrupt(level, entry.core);
        }
        boolean stood = level.getBlockState(entry.core).is(ReactorContent.RUINED_CORE);
        explode(level, place(entry.core, blast), (float) power);
        if (stood && !level.getBlockState(entry.core).is(ReactorContent.RUINED_CORE)) entry.blown = true;
        if (entry.next >= BLASTS) finish(level, entry);
        return true;
    }

    /** The core, then around it, near and far in turn and at changing heights. */
    static Vec3 place(BlockPos core, int blast) {
        if (blast == 0) return core.getCenter();
        double angle = Math.PI / 6 * (blast - 1), distance = RING[blast % RING.length];
        return core.getCenter().add(Math.cos(angle) * distance, blast % 3 * 3 - 3, Math.sin(angle) * distance);
    }

    private static double power() {
        return Math.min(MAX_POWER, POWER * Knob.MELTDOWN_POWER.get());
    }

    /** Roughly how far from the core soft ground is torn up. For the guide. */
    public static int blastRadius() {
        return RING[1] + (int) Math.round(power() * 1.2);
    }

    /** How far from its middle a blast can look at a block, in air, and one more for the blocks beside it. */
    private static int reach(double power) {
        return (int) Math.ceil(power * 1.3 / 0.225 * 0.3) + 1;
    }

    /** Blocks that no player can break are never broken either, even if they would not resist a blast. */
    private static final ExplosionDamageCalculator BREAKABLE = new ExplosionDamageCalculator() {
        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power) {
            return state.getDestroySpeed(level, pos) >= 0;
        }
    };

    private static void explode(ServerLevel level, Vec3 at, float power) {
        blasting = true;
        breaking = AetherConfig.REACTOR_BLOCK_DAMAGE.get();
        try {
            level.explode(null, source(level, ReactorContent.MELTDOWN_DAMAGE), BREAKABLE, at.x, at.y, at.z, power, false,
                    breaking ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
        } finally {
            blasting = false;
        }
    }

    /** {@link #hurt} sees to creatures. The blasts leave everything else alone: items on the ground, pictures, armour stands, carts and boats. */
    @SubscribeEvent
    static void detonate(ExplosionEvent.Detonate event) {
        if (!blasting) return;
        event.getAffectedEntities().clear();
        if (!breaking) event.getAffectedBlocks().clear();
    }

    static DamageSource source(ServerLevel level, ResourceKey<DamageType> type) {
        return level.damageSources().source(type);
    }

    /** Once, with the first blast. Whoever stands behind a wall is spared as with any explosion, but the shell of the reactor protects nobody. */
    private static void hurt(ServerLevel level, Vec3 core) {
        AABB shell = AABB.ofSize(core, 2 * HALF + 1, 2 * HALF + 1, 2 * HALF + 1);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(core, 2 * DAMAGE_RANGE, 2 * DAMAGE_RANGE, 2 * DAMAGE_RANGE))) {
            if (victim instanceof ArmorStand) continue;
            Vec3 way = victim.getBoundingBox().getCenter().subtract(core);
            double distance = way.length();
            if (distance >= DAMAGE_RANGE) continue;
            double outside = shell.intersects(victim.getBoundingBox()) ? 0 : (HALF + 0.6) / Math.max(Math.abs(way.x), Math.max(Math.abs(way.y), Math.abs(way.z)));
            double seen = outside == 0 ? 1 : outside >= 1 ? 1 : Explosion.getSeenPercent(core.add(way.scale(outside)), victim);
            float damage = (float) (DAMAGE * Knob.MELTDOWN_POWER.get() * (1 - distance / DAMAGE_RANGE) * seen);
            if (damage > 0) victim.hurt(source(level, ReactorContent.MELTDOWN_DAMAGE), damage);
        }
    }

    private static void corrupt(ServerLevel level, BlockPos core) {
        int range = CORRUPTION.length - 1;
        for (int x = -range; x <= range; x++) for (int z = -range; z <= range; z++)
            Corruption.add(level, core.offset(x * 16, 0, z * 16), CORRUPTION[Math.max(Math.abs(x), Math.abs(z))]);
    }

    /** Crystals are only left where a core was blown to pieces. One that still stands is mended for less than they are worth. */
    private static void finish(ServerLevel level, Entry entry) {
        Vec3 at = entry.core.getCenter();
        if (entry.blown)
            drop(level, at, new ItemStack(MaterialItems.item(AetherMaterial.NULLITE, Form.CRYSTAL), level.random.nextIntBetweenInclusive(MIN_CRYSTALS, MAX_CRYSTALS)));
        dropSpent(level, at, entry.cells);
        ReactorAlarm.tell(level, entry.core, ReactorAlarm.COUNTDOWN, Component.translatable("message.aetherworks.reactor.over"));
    }

    // ---- Saving ----

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry entry : entries) {
            CompoundTag saved = new CompoundTag();
            saved.put("Core", NbtUtils.writeBlockPos(entry.core));
            saved.putInt("Countdown", entry.countdown);
            saved.putInt("Cells", entry.cells);
            saved.putBoolean("Blown", entry.blown);
            saved.putInt("Next", entry.next);
            list.add(saved);
        }
        tag.put("Meltdowns", list);
        return tag;
    }

    public static Meltdowns load(CompoundTag tag, HolderLookup.Provider registries) {
        Meltdowns data = new Meltdowns();
        for (Tag t : tag.getList("Meltdowns", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) t;
            NbtUtils.readBlockPos(saved, "Core").ifPresent(core -> {
                Entry entry = new Entry(core);
                entry.countdown = Math.clamp(saved.getInt("Countdown"), 0, ReactorModel.COUNTDOWN);
                entry.cells = Math.clamp(saved.getInt("Cells"), 0, ReactorModel.CELLS);
                entry.blown = saved.getBoolean("Blown");
                entry.next = Math.clamp(saved.getInt("Next"), 0, BLASTS - 1);
                data.entries.add(entry);
            });
        }
        return data;
    }
}
