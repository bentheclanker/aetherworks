package com.aetherworks.archive.craft;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.Amount;
import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.Provider;
import com.aetherworks.archive.SafeSave;
import com.aetherworks.archive.craft.BlueprintData.Crafting;
import com.aetherworks.archive.craft.BlueprintData.Processing;
import com.aetherworks.archive.craft.Blueprints.Work;
import com.aetherworks.archive.craft.CraftJob.Run;
import com.aetherworks.archive.craft.CraftJob.Stage;
import com.aetherworks.archive.craft.Target.Refusal;
import com.aetherworks.archive.craft.Target.Way;
import com.aetherworks.config.Knob;
import com.aetherworks.network.PipeNetworks;
import com.corecrafting.Planner;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The jobs of one archive, in a file of their own that belongs to the id of its Heart. A thing that a job uses is always in
 * exactly one place: in storage, with the job, or in a machine. Each step here moves it from one to the next in one go.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class JobData extends SavedData implements JobBoard {
    private static final String PREFIX = "aetherworks_jobs_", SUFFIX = ".dat";
    private static final int VERSION = 1;
    /** Jobs at once, without and with Planning Cores. */
    public static final int BASE_JOBS = 1, MAX_JOBS = 8;
    /** Ticks between looks at a machine, and between tries to begin something. */
    public static final int INTERVAL = 10;
    /** A machine that gives nothing for so long may be given up. */
    public static final int SILENCE = 1200;
    /** After this it is worth telling the player that a machine stands still. */
    private static final int STILL = 60;
    /** Machines of other mods may give their results one after the other. */
    private static final int LATE_RESULTS = 100;
    /** Steps of all planners together in one tick. */
    private static final int STEPS_PER_TICK = 2000;
    /** Each plan gets at least these, so that a huge one does not hold up all small ones. */
    private static final int LEAST_STEPS = 50;
    private static final int FORGET_PLAN = 1200, MAX_PLANS = 64, STOCK_INTERVAL = 20, STOCK_AGAIN = 200;
    /** Longest wait between tries of a job that is stuck, which saves much work when there are hundreds of them. */
    private static final int STUCK_WAIT = 100;
    /** The game saves every few minutes. Crystals are saved earlier than that, so jobs are too. */
    private static final int SAVE_AFTER = 200;

    /** Machines that a job has something in, so that no other job takes its results or adds to its things. */
    private static final Map<GlobalPos, JobData> CLAIMS = new HashMap<>();
    private static int plannedAt = -1, planned;

    private static final class Draft {
        final UUID id = UUID.randomUUID();
        @Nullable final UUID owner;
        final ArchiveKey key;
        final long amount;
        final Planner<ArchiveKey, BlueprintData> planner;
        int asked;

        Draft(@Nullable UUID owner, ArchiveKey key, long amount, Planner<ArchiveKey, BlueprintData> planner, int asked) {
            this.owner = owner;
            this.key = key;
            this.amount = amount;
            this.planner = planner;
            this.asked = asked;
        }

        PlanState state() {
            return switch (planner.state()) {
                case WORKING -> PlanState.WORKING;
                case READY -> PlanState.READY;
                case MISSING -> PlanState.MISSING;
                case TOO_COMPLICATED -> PlanState.TOO_COMPLICATED;
            };
        }
    }

    private static final class Stock {
        final long amount;
        /** Most to ask for at once. Halved whenever there is not enough for it. */
        long most = Long.MAX_VALUE;
        @Nullable UUID plan, job;
        int again;

        Stock(long amount) {
            this.amount = amount;
        }
    }

    private final MinecraftServer server;
    private final UUID id;
    private Archive archive;
    private final List<CraftJob> jobs = new ArrayList<>();
    private final Map<ArchiveKey, Stock> stock = new LinkedHashMap<>();
    /** What belongs to no job any more, and waits for room in storage. */
    private final Map<ArchiveKey, Long> strays = new LinkedHashMap<>();
    /** What belongs to mods that are not installed now. It is kept as it was saved. */
    private final List<Tag> unknown = new ArrayList<>();
    private final Map<UUID, Draft> drafts = new LinkedHashMap<>();

    private Map<ArchiveKey, List<BlueprintData>> ways = Map.of();
    private int waysAt = Integer.MIN_VALUE / 2;
    private int lastTick = Integer.MIN_VALUE / 2, savedAt, stockTurn;
    /** While it gives things back, no job may take them again. */
    private boolean returning;

    private JobData(MinecraftServer server, UUID id) {
        this.server = server;
        this.id = id;
    }

    private static Path file(MinecraftServer server, UUID id) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(PREFIX + id + SUFFIX);
    }

    static JobData of(Archive archive) {
        MinecraftServer server = archive.level().getServer();
        UUID id = archive.id();
        JobData data = server.overworld().getDataStorage().computeIfAbsent(new Factory<>(() -> fresh(server, id), (tag, registries) -> load(server, id, tag, registries)), PREFIX + id);
        data.archive = archive;
        return data;
    }

    /** Asked only when there is no file, or when it cannot be read. Then it is put aside instead of written over. */
    private static JobData fresh(MinecraftServer server, UUID id) {
        Path file = file(server, id);
        if (Files.exists(file)) try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".damaged_" + System.currentTimeMillis()));
            Aetherworks.LOGGER.error("The jobs of archive {} cannot be read. Their file is kept beside the new one.", id);
        } catch (IOException e) {
            Aetherworks.LOGGER.error("Cannot put the damaged file {} aside", file, e);
        }
        return new JobData(server, id);
    }

    // ---- What machines and storage are for a job ----

    private int now() {
        return server.getTickCount();
    }

    private boolean isClaimed(GlobalPos place) {
        JobData other = CLAIMS.get(place);
        // Those of a Heart that is gone do not count for ever.
        return other != null && (other == this || now() - other.lastTick < SILENCE);
    }

    private static void release(Run run, JobData of) {
        if (run.machine != null) CLAIMS.remove(run.place, of);
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        CLAIMS.clear();
        plannedAt = -1;
    }

    /** Puts things into storage, past the jobs. Returns how many. */
    private long store(ArchiveKey key, long amount) {
        returning = true;
        try {
            return amount <= 0 ? 0 : archive.insert(key, amount, false);
        } finally {
            returning = false;
        }
    }

    // ---- Each tick ----

    @Override
    public void tick() {
        int now = now();
        lastTick = now;
        // While saving is switched off, a backup may be copying the world.
        if (isDirty() && now - savedAt >= SAVE_AFTER && !server.overworld().noSave) {
            savedAt = now;
            save(file(server, id).toFile(), archive.level().registryAccess());
        }
        if (!archive.online()) return;
        if (!drafts.isEmpty()) plan(now);
        if (!stock.isEmpty() && now % STOCK_INTERVAL == 0) checkStock(now);
        if (!strays.isEmpty() && now % STOCK_INTERVAL == 0) for (var entry : List.copyOf(strays.entrySet())) {
            long moved = store(entry.getKey(), entry.getValue());
            if (moved <= 0) continue;
            CraftJob.add(strays, entry.getKey(), -moved);
            setDirty();
        }
        if (jobs.isEmpty()) return;
        List<Provider> providers = archive.providers();
        int free = slots(providers);
        for (CraftJob job : List.copyOf(jobs)) {
            job.queued = !job.cancelled && free <= 0;
            tick(job, providers, now);
            // One that cannot go on does not hold up the others. Perhaps they make what it waits for.
            if (!job.cancelled && job.runs.stream().anyMatch(run -> run.waiting == null)) free--;
        }
    }

    private static int slots(List<Provider> providers) {
        int cores = 0;
        for (Provider provider : providers) if (provider instanceof PlanningCoreBlockEntity && provider.available()) cores++;
        return Math.min(MAX_JOBS, BASE_JOBS + cores);
    }

    private void tick(CraftJob job, List<Provider> providers, int now) {
        boolean look = Math.floorMod(now + job.id.hashCode(), INTERVAL) == 0;
        for (Run run : List.copyOf(job.runs)) {
            if (run.machine == null) craft(job, run, providers, now);
            else if (look) watch(job, run, providers, now);
        }
        boolean act = --job.wait < 0 || look && job.wait < INTERVAL;
        if (act) {
            job.wait = INTERVAL;
            boolean tries = !job.cancelled && !job.queued;
            if (tries) for (Stage step : job.steps) if (step.left > 0) begin(job, step, providers, now);
            giveBack(job);
            // The longer nothing works, the less often it tries. A change to the job itself makes it look at once.
            if (tries && job.wait == INTERVAL && job.runs.isEmpty() && !job.blocked) {
                job.wait = Math.clamp(job.stuck / 4, INTERVAL, STUCK_WAIT);
                job.stuck += job.wait;
            } else job.stuck = 0;
        }
        if (job.isWorkDone() && job.buffer.isEmpty()) finish(job);
    }

    private void changed(CraftJob job) {
        job.wait = job.stuck = 0;
        setDirty();
    }

    private void finish(CraftJob job) {
        jobs.remove(job);
        setDirty();
        var player = job.owner == null || job.cancelled || job.done <= 0 ? null : server.getPlayerList().getPlayer(job.owner);
        if (player == null) return;
        player.displayClientMessage(Component.translatable("message.aetherworks.craft.finished", amount(job.key, Math.min(job.done, job.amount))), false);
        var advancement = server.getAdvancements().get(Aetherworks.id("progress/" + CraftContent.DELEGATION));
        if (advancement != null) player.getAdvancements().award(advancement, CraftContent.DELEGATION);
    }

    /** What a job still needs of a kind for everything that has not begun. */
    private long needed(CraftJob job, ArchiveKey key) {
        long sum = 0;
        if (!job.cancelled) for (Stage step : job.steps) {
            if (step.left <= 0) continue;
            Work work = step.work(archive.level());
            if (work != null) sum += work.need(key, step.left);
        }
        return sum;
    }

    /** Stores what the job does not need any more: results, leftovers, and everything after it was cancelled. */
    private void giveBack(CraftJob job) {
        job.blocked = false;
        // A blueprint that is broken for now does not say what it needs.
        if (!job.cancelled) for (Stage step : job.steps) if (step.left > 0 && step.work(archive.level()) == null) return;
        for (var entry : List.copyOf(job.buffer.entrySet())) {
            ArchiveKey key = entry.getKey();
            long surplus = entry.getValue() - needed(job, key);
            if (surplus <= 0) continue;
            long stored = store(key, surplus);
            if (stored < surplus) job.blocked = true;
            if (stored <= 0) continue;
            CraftJob.add(job.buffer, key, -stored);
            if (key.equals(job.key) && !job.cancelled) job.done += stored;
            setDirty();
        }
    }

    // ---- Beginning ----

    private void begin(CraftJob job, Stage step, List<Provider> providers, int now) {
        while (step.left > 0) {
            Work work = step.work(archive.level());
            step.waiting = work == null ? text("broken") : lack(job, step, work);
            if (step.waiting != null) return;
            step.waiting = step.actual instanceof Crafting ? toAssembler(job, step, work, providers) : toMachine(job, step, providers, now);
            if (step.waiting != null) return;
            step.left--;
            changed(job);
        }
    }

    /** Null if the job has everything for one set. What nothing else will bring is looked for in storage, for example after a machine broke. */
    @Nullable
    private Component lack(CraftJob job, Stage step, Work work) {
        for (Amount input : work.inputs()) {
            ArchiveKey key = input.key();
            long lack = input.amount() - job.buffer.getOrDefault(key, 0L);
            if (lack <= 0) continue;
            long coming = 0;
            for (Run run : job.runs) coming += run.expected.getOrDefault(key, 0L);
            for (Stage other : job.steps) if (other != step && other.left > 0) {
                Work makes = other.work(archive.level());
                if (makes != null) coming += Math.max(0, makes.out(key) - makes.in(key)) * other.left;
            }
            long wanted = needed(job, key) - job.buffer.getOrDefault(key, 0L) - coming;
            if (coming < lack) wanted = Math.max(wanted, lack - coming);
            if (wanted > 0) {
                long found = archive.extract(key, wanted, false);
                if (found > 0) {
                    CraftJob.add(job.buffer, key, found);
                    setDirty();
                }
                lack -= found;
                wanted -= found;
            }
            if (lack > 0) return wanted > 0 ? text("missing", amount(key, wanted)) : text("earlier", key.name());
        }
        return null;
    }

    private static void take(CraftJob job, Work work, Run run) {
        for (Amount input : work.inputs()) {
            CraftJob.add(job.buffer, input.key(), -input.amount());
            CraftJob.add(run.held, input.key(), input.amount());
        }
    }

    @Nullable
    private Component toAssembler(CraftJob job, Stage step, Work work, List<Provider> providers) {
        boolean known = false;
        for (Provider provider : providers) {
            if (!(provider instanceof AssemblerBlockEntity assembler) || !assembler.available() || !assembler.blueprints().contains(step.source)) continue;
            known = true;
            GlobalPos place = assembler.position();
            if (jobs.stream().anyMatch(j -> j.runs.stream().anyMatch(run -> run.machine == null && run.place.equals(place)))) continue;
            Run run = new Run(step, place, null);
            run.sets = 1;
            take(job, work, run);
            for (Amount output : work.outputs()) CraftJob.add(run.expected, output.key(), output.amount());
            job.runs.add(run);
            return null;
        }
        return text(known ? "busy" : "no_assembler");
    }

    @Nullable
    private Component toMachine(CraftJob job, Stage step, List<Provider> providers, int now) {
        Processing data = (Processing) step.actual;
        boolean known = false;
        Refusal most = Refusal.NO_MACHINE;
        for (Provider provider : providers) {
            if (!(provider instanceof ForemanBlockEntity foreman) || !foreman.available() || !foreman.blueprints().contains(step.source)) continue;
            known = true;
            for (Target target : foreman.targets()) {
                GlobalPos place = target.place();
                Run ours = null;
                for (Run run : job.runs) if (run.step == step && run.place.equals(place)) ours = run;
                Refusal refusal = target.check(data, ours != null);
                if (refusal == Refusal.LEFTOVER) {
                    if (isClaimed(place) || !foreman.isFree(target, now)) refusal = Refusal.BUSY;
                    else {
                        target.clearTanks(data, this::store);
                        refusal = target.check(data, false);
                    }
                }
                if (refusal == null && (ours == null ? isClaimed(place) : ours.sets >= foreman.sets() || !ours.held.isEmpty()) || refusal == null && !foreman.isFree(target, now)) refusal = Refusal.BUSY;
                if (refusal == null) {
                    send(job, step, foreman, target, ours, now);
                    return null;
                }
                if (refusal.compareTo(most) > 0) most = refusal;
            }
        }
        if (!known) return text("no_foreman");
        Component machine = data.machine().map(Target::name).orElse(text("any_machine"));
        return switch (most) {
            case NO_MACHINE -> text("no_machine", machine);
            case UNLOADED -> text("unloaded");
            case BUSY -> text("busy");
            case LEFTOVER -> text("leftover", machine);
            case CLOSED -> text("closed", machine);
            case UNFINISHED -> text("unfinished", machine);
            case NO_CATALYST -> text("no_catalyst", machine, Target.catalyst(archive.level(), data));
        };
    }

    private void send(CraftJob job, Stage step, ForemanBlockEntity foreman, Target target, @Nullable Run ours, int now) {
        Work work = target.work((Processing) step.actual);
        Run run = ours;
        if (run == null) {
            run = new Run(step, target.place(), Target.id(target.level, target.pos));
            job.runs.add(run);
            CLAIMS.put(run.place, this);
            if (target.machine() != null) {
                run.counted = true;
                run.finishedBefore = target.machine().finishedJobs();
            }
        }
        run.jobs += work.jobs();
        run.sets++;
        run.quiet = 0;
        take(job, work, run);
        for (Amount output : work.outputs()) CraftJob.add(run.expected, output.key(), output.amount());
        fill(run, work, target, way -> foreman, now);
        foreman.show(now);
    }

    /** Puts what the job still holds for a machine into it, as much as fits. In the order of the recipe, because each fluid takes the next free tank. */
    private boolean fill(Run run, Work work, Target target, Function<Way, ForemanBlockEntity> foremen, int now) {
        boolean moved = false;
        for (Amount input : work.inputs()) {
            ArchiveKey key = input.key();
            long held = run.held.getOrDefault(key, 0L);
            if (held <= 0) continue;
            long put = target.insert(key, held, false, (way, amount) -> foremen.apply(way).sent(way, amount, key.isFluid(), now));
            if (put <= 0) continue;
            CraftJob.add(run.held, key, -put);
            moved = true;
        }
        if (moved) setDirty();
        return moved;
    }

    // ---- Working ----

    private void craft(CraftJob job, Run run, List<Provider> providers, int now) {
        AssemblerBlockEntity assembler = null;
        for (Provider provider : providers) if (provider instanceof AssemblerBlockEntity a && a.position().equals(run.place)) assembler = a;
        Work work = run.step.work(archive.level());
        if (assembler == null || !assembler.available() || work == null || !assembler.blueprints().contains(run.step.source)) {
            // Its things never left the job.
            takeBack(job, run);
            return;
        }
        if (!archive.usePower(Knob.ARCHIVE_POWER.scale(Blueprints.CRAFT_POWER))) {
            run.waiting = text("no_power");
            return;
        }
        run.waiting = null;
        assembler.show(now);
        setDirty();
        if (++run.progress < assembler.time()) return;
        Crafting data = (Crafting) run.step.actual;
        CraftingRecipe recipe = Blueprints.recipe(archive.level(), data);
        CraftingInput input = Blueprints.input(data.grid());
        ItemStack result = recipe.assemble(input, archive.level().registryAccess());
        List<ItemStack> all = new ArrayList<>(recipe.getRemainingItems(input));
        all.add(result);
        job.runs.remove(run);
        for (ItemStack stack : all) if (!stack.isEmpty()) CraftJob.add(job.buffer, ArchiveKey.of(stack), stack.getCount());
        changed(job);
    }

    private void takeBack(CraftJob job, Run run) {
        CraftJob.addAll(job.buffer, run.held);
        run.held.clear();
        if (!job.cancelled) run.step.left += run.sets;
        job.runs.remove(run);
        release(run, this);
        changed(job);
    }

    private Component where(Run run) {
        return text("where", Target.name(run.machine), run.place.pos().toShortString());
    }

    /** Takes results out of a machine, puts in what is still missing, and notices when it is gone or done. */
    private void watch(CraftJob job, Run run, List<Provider> providers, int now) {
        ServerLevel level = server.getLevel(run.place.dimension());
        if (level == null || !PipeNetworks.isReady(level, run.place.pos())) {
            run.waiting = text("far", where(run));
            return;
        }
        if (!run.machine.equals(Target.id(level, run.place.pos()))) {
            // It has dropped what was in it. The job needs those things again, and never makes them up.
            run.sets = (int) run.unfinished(level);
            takeBack(job, run);
            return;
        }
        // Not only the one that sent the things. One may reach the machine with items only, and another with fluids.
        List<Target> targets = new ArrayList<>();
        Map<Way, ForemanBlockEntity> foremen = new IdentityHashMap<>();
        for (Provider provider : providers) if (provider instanceof ForemanBlockEntity foreman && foreman.available()) {
            Target found = foreman.target(run.place);
            if (found == null) continue;
            targets.add(found);
            for (Way way : found.ways()) foremen.put(way, foreman);
        }
        run.quiet += INTERVAL;
        setDirty();
        if (targets.isEmpty()) {
            run.waiting = text("unreachable", where(run));
            return;
        }
        Target target = Target.merge(targets);
        Work work = target.work((Processing) run.step.actual);
        boolean[] came = {false};
        target.collect(new Target.Taker() {
            @Override
            public long wants(ArchiveKey key, long amount) {
                long ours = Math.min(amount, run.expected.getOrDefault(key, 0L));
                // What nobody expects only leaves the machine when there is room for it.
                return amount == ours ? ours : Math.clamp(archive.insert(key, amount, true), ours, amount);
            }

            @Override
            public void take(ArchiveKey key, long amount) {
                came[0] = true;
                long ours = Math.min(amount, run.expected.getOrDefault(key, 0L)), more = amount - ours;
                CraftJob.add(run.expected, key, -ours);
                CraftJob.add(job.buffer, key, amount);
                if (more > 0) CraftJob.add(job.buffer, key, -archive.insert(key, more, false));
            }
        }, run.step.actual.outputs());
        boolean moved = came[0];
        if (work != null && !run.held.isEmpty()) moved |= fill(run, work, target, foremen::get, now);
        var machine = target.machine();
        if (machine != null) {
            moved |= machine.progress() != run.seen && run.seen >= 0;
            run.seen = machine.progress();
        }
        if (moved) {
            run.quiet = 0;
            foremen.values().forEach(foreman -> foreman.show(now));
        }
        if (came[0]) changed(job);
        run.sets = Math.max(1, (int) run.unfinished(level));
        boolean complete = run.expected.isEmpty() || run.expected.getOrDefault(run.step.result(), 0L) == 0 && (machine != null || run.quiet >= LATE_RESULTS);
        // Results can also come through storage. Then the machine may still be at work on ours.
        if (complete && run.held.isEmpty() && (work == null || !target.holdsSet(work) || run.quiet >= 2 * LATE_RESULTS)) {
            job.runs.remove(run);
            release(run, this);
            changed(job);
            return;
        }
        if (machine != null && work != null && !complete && run.held.isEmpty() && run.quiet >= LATE_RESULTS && !target.holdsSet(work)) {
            // Finished work whose results went somewhere else is not done again, or it would use up everything there is.
            if (!job.cancelled && isCarriedOff(job, run, work, machine.finishedJobs())) {
                run.waiting = text("elsewhere", where(run));
                return;
            }
            // Somebody took the things out. A set that gave a part of its results is not done again, or a machine that gives less would never end.
            run.sets = (int) Math.min(run.sets, run.expected.getOrDefault(run.step.result(), 0L) / work.main().amount());
            takeBack(job, run);
            return;
        }
        if (machine != null && work == null && !complete && run.quiet >= LATE_RESULTS && !machine.hasWork()) {
            // The recipe gives less than when the blueprint was written, or is gone. What has not come by now never will.
            run.sets = (int) unsent(run);
            takeBack(job, run);
            return;
        }
        run.waiting = run.quiet >= SILENCE ? text("silent", where(run)) : run.quiet < STILL || machine == null ? null : text("still", where(run));
    }

    /** Sets of which something never went into the machine. */
    private static long unsent(Run run) {
        long sets = 0;
        for (Amount input : run.step.actual.inputs()) sets = Math.max(sets, Math.ceilDiv(run.held.getOrDefault(input.key(), 0L), input.amount()));
        return Math.min(run.sets, sets);
    }

    /**
     * Whether results of a machine that is empty now are missing. They count when they come to storage on another way.
     * Sets whose ingredients were taken out before they were used begin anew.
     */
    private boolean isCarriedOff(CraftJob job, Run run, Work work, int finished) {
        int unused = run.counted ? run.jobs - Math.clamp(finished - run.finishedBefore, 0, run.jobs) : 0, again = unused / work.jobs();
        if (run.expected.getOrDefault(run.step.result(), 0L) * work.jobs() <= unused * work.main().amount()) return false;
        if (again == 0) return true;
        run.jobs -= again * work.jobs();
        run.step.left += again;
        for (Amount output : work.outputs()) if (run.expected.containsKey(output.key())) CraftJob.add(run.expected, output.key(), -output.amount() * again);
        run.sets = Math.max(1, (int) run.unfinished(archive.level()));
        changed(job);
        return true;
    }

    // ---- Plans ----

    /** Every thing that some blueprint makes, with those blueprints, best first. */
    private Map<ArchiveKey, List<BlueprintData>> ways() {
        int now = now();
        if (now - waysAt < STOCK_INTERVAL && now >= waysAt) return ways;
        waysAt = now;
        if (!archive.online()) return ways = Map.of();
        Map<ArchiveKey, List<BlueprintData>> found = new LinkedHashMap<>();
        for (Provider provider : archive.providers()) if (provider.available()) for (BlueprintData data : provider.blueprints()) {
            Work work = Blueprints.work(archive.level(), data);
            if (work != null) for (Amount output : work.outputs()) if (output.amount() > work.in(output.key())) {
                List<BlueprintData> list = found.computeIfAbsent(output.key(), k -> new ArrayList<>());
                if (!list.contains(data)) list.add(data);
            }
        }
        return ways = Collections.unmodifiableMap(found);
    }

    /** Call after blueprints were changed, so that they count at once. */
    void waysChanged() {
        waysAt = Integer.MIN_VALUE / 2;
    }

    @Override
    public Set<ArchiveKey> craftable() {
        return ways().keySet();
    }

    @Override
    public UUID plan(@Nullable UUID owner, ArchiveKey key, long amount) {
        var book = new PlanBook(archive.level(), ways(), archive::amount);
        Draft draft = new Draft(owner, key, Math.max(1, amount), new Planner<>(book, key, Math.max(1, amount)), now());
        if (drafts.size() >= MAX_PLANS) drafts.remove(drafts.keySet().iterator().next());
        drafts.put(draft.id, draft);
        return draft.id;
    }

    private void plan(int now) {
        drafts.values().removeIf(draft -> now - draft.asked > FORGET_PLAN);
        if (plannedAt != now) {
            plannedAt = now;
            planned = 0;
        }
        for (Draft draft : drafts.values()) if (draft.state() == PlanState.WORKING) planned += draft.planner.run(Math.max(LEAST_STEPS, STEPS_PER_TICK - planned));
    }

    @Nullable
    @Override
    public Plan plan(UUID plan) {
        Draft draft = drafts.get(plan);
        if (draft == null) return null;
        draft.asked = now();
        var p = draft.planner;
        PlanState state = draft.state();
        return state == PlanState.WORKING || state == PlanState.TOO_COMPLICATED ? new Plan(plan, draft.key, draft.amount, state, Map.of(), Map.of(), Map.of(), 0)
                : new Plan(plan, draft.key, draft.amount, state, Map.copyOf(p.stored()), p.made(), Map.copyOf(p.missing()), p.cost());
    }

    @Nullable
    @Override
    public UUID start(UUID plan) {
        Draft draft = drafts.get(plan);
        if (draft == null || draft.state() != PlanState.READY || !archive.online()) return null;
        Map<ArchiveKey, Long> wanted = draft.planner.stored();
        for (var entry : wanted.entrySet()) if (archive.extract(entry.getKey(), entry.getValue(), true) < entry.getValue()) return null;
        CraftJob job = new CraftJob(UUID.randomUUID(), draft.owner, draft.key, draft.amount);
        for (var entry : wanted.entrySet()) {
            long taken = archive.extract(entry.getKey(), entry.getValue(), false);
            CraftJob.add(job.buffer, entry.getKey(), taken);
            if (taken == entry.getValue()) continue;
            // An inventory behind an Annex did not keep its word.
            job.buffer.forEach((key, amount) -> CraftJob.add(strays, key, amount - store(key, amount)));
            setDirty();
            return null;
        }
        draft.planner.tasks().forEach((task, runs) -> job.steps.add(new Stage(task.source(), task.actual(), runs)));
        drafts.remove(plan);
        jobs.add(job);
        setDirty();
        return job.id;
    }

    @Override
    public void discard(UUID plan) {
        drafts.remove(plan);
    }

    // ---- Jobs ----

    @Override
    public List<Job> jobs() {
        Component offline = archive.online() ? null : text("offline");
        return jobs.stream().map(job -> job.view(offline != null ? offline : job.queued ? text("queued") : null)).toList();
    }

    @Nullable
    private CraftJob job(UUID id) {
        for (CraftJob job : jobs) if (job.id.equals(id)) return job;
        return null;
    }

    @Override
    public boolean cancel(UUID id) {
        CraftJob job = job(id);
        if (job == null) return false;
        job.cancelled = true;
        for (Run run : List.copyOf(job.runs)) {
            if (run.machine == null) takeBack(job, run);
            CraftJob.addAll(job.buffer, run.held);
            run.held.clear();
        }
        changed(job);
        return true;
    }

    @Override
    public boolean abandon(UUID id) {
        CraftJob job = job(id);
        if (job == null || !job.cancelled) return false;
        boolean any = false;
        for (Run run : List.copyOf(job.runs)) {
            ServerLevel level = server.getLevel(run.place.dimension());
            // Where nothing is loaded the things stay in the machine, and somebody can fetch them.
            if (run.quiet < SILENCE && level != null && PipeNetworks.isReady(level, run.place.pos())) continue;
            takeBack(job, run);
            any = true;
        }
        return any;
    }

    @Override
    public long claim(ArchiveKey key, long amount, boolean simulate) {
        if (returning) return 0;
        long left = amount;
        for (CraftJob job : jobs) for (Run run : job.runs) {
            // What an Assembler makes never goes through storage.
            long ours = left <= 0 || run.machine == null ? 0 : Math.min(left, run.expected.getOrDefault(key, 0L));
            if (ours <= 0) continue;
            left -= ours;
            if (simulate) continue;
            CraftJob.add(run.expected, key, -ours);
            CraftJob.add(job.buffer, key, ours);
            run.quiet = 0;
            changed(job);
        }
        return amount - left;
    }

    @Override
    public boolean isEmpty() {
        return jobs.isEmpty() && stock.isEmpty() && strays.isEmpty() && unknown.isEmpty();
    }

    // ---- Keeping in stock ----

    @Override
    public Map<ArchiveKey, Long> stock() {
        Map<ArchiveKey, Long> all = new LinkedHashMap<>();
        stock.forEach((key, entry) -> all.put(key, entry.amount));
        return all;
    }

    @Override
    public boolean keep(ArchiveKey key, long amount) {
        if (amount > 0 && !stock.containsKey(key) && stock.size() >= MAX_STOCK) return false;
        Stock before = amount > 0 ? stock.get(key) : stock.remove(key);
        if (before != null && before.plan != null) drafts.remove(before.plan);
        if (amount > 0) {
            Stock next = new Stock(amount);
            if (before != null) next.job = before.job;
            stock.put(key, next);
        }
        setDirty();
        return true;
    }

    /** Looks at one kind each time. */
    private void checkStock(int now) {
        stockTurn = (stockTurn + 1) % stock.size();
        var turn = List.copyOf(stock.entrySet()).get(stockTurn);
        ArchiveKey key = turn.getKey();
        Stock entry = turn.getValue();
        if (entry.job != null) {
            if (job(entry.job) != null) return;
            entry.job = null;
            setDirty();
        }
        Draft draft = entry.plan == null ? null : drafts.get(entry.plan);
        if (draft == null) {
            entry.plan = null;
            long missing = Math.min(entry.most, entry.amount - archive.amount(key));
            if (missing > 0 && (now >= entry.again || entry.again - now > STOCK_AGAIN) && craftable().contains(key)) entry.plan = plan(null, key, missing);
            return;
        }
        draft.asked = now;
        PlanState state = draft.state();
        if (state == PlanState.WORKING) return;
        entry.job = start(draft.id);
        if (entry.job != null) entry.most = Long.MAX_VALUE;
        else if (state != PlanState.READY && draft.amount > 1) entry.most = draft.amount / 2;
        else entry.again = now + STOCK_AGAIN;
        drafts.remove(draft.id);
        entry.plan = null;
        setDirty();
    }

    // ---- Words ----

    static Component text(String key, Object... args) {
        return Component.translatable("gui.aetherworks.craft.wait." + key, args);
    }

    /** "12 Iron Plate" or "500 mB of Water". */
    public static Component amount(ArchiveKey key, long amount) {
        return Component.translatable("gui.aetherworks.craft." + (key instanceof ItemKey ? "items" : "fluid"), "%,d".formatted(amount), key.name());
    }

    // ---- Saving ----

    private static JobData load(MinecraftServer server, UUID id, CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.getInt("Version") > VERSION) throw new IllegalArgumentException("The jobs of archive " + id + " are from a later version");
        JobData data = new JobData(server, id);
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        List<Tag> loose = new ArrayList<>(tag.getList("Loose", Tag.TAG_COMPOUND));
        for (Tag each : tag.getList("Jobs", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) each;
            try {
                data.jobs.add(CraftJob.load(saved, ops));
            } catch (RuntimeException e) {
                Aetherworks.LOGGER.warn("A job of archive {} cannot go on, perhaps because a mod is gone. What it had goes back to storage: {}", id, e.getMessage());
                loose.addAll(CraftJob.belongings(saved));
            }
        }
        for (Tag each : loose) Amount.CODEC.parse(ops, each).result().ifPresentOrElse(a -> CraftJob.add(data.strays, a.key(), a.amount()), () -> data.unknown.add(each));
        for (Tag each : tag.getList("Stock", Tag.TAG_COMPOUND)) Amount.CODEC.parse(ops, each).ifSuccess(a -> {
            Stock entry = new Stock(a.amount());
            if (((CompoundTag) each).hasUUID("Job")) entry.job = ((CompoundTag) each).getUUID("Job");
            data.stock.put(a.key(), entry);
        });
        for (CraftJob job : data.jobs) for (Run run : job.runs) if (run.machine != null) CLAIMS.putIfAbsent(run.place, data);
        return data;
    }

    /** An old file that stays because writing failed would bring back things that are in storage by now. */
    @Override
    public void save(File file, HolderLookup.Provider registries) {
        SafeSave.write(this, file.toPath(), registries, server, this::setDirty);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        tag.putInt("Version", VERSION);
        ListTag list = new ListTag(), kept = new ListTag();
        for (CraftJob job : jobs) list.add(job.save(ops));
        tag.put("Jobs", list);
        ListTag loose = CraftJob.save(strays, ops);
        loose.addAll(unknown);
        tag.put("Loose", loose);
        stock.forEach((key, entry) -> {
            CompoundTag saved = (CompoundTag) Amount.CODEC.encodeStart(ops, new Amount(key, entry.amount)).getOrThrow();
            if (entry.job != null) saved.putUUID("Job", entry.job);
            kept.add(saved);
        });
        tag.put("Stock", kept);
        return tag;
    }

    @Override
    public String toString() {
        return "jobs of archive " + id;
    }

    /** Ids of all archives with a file of jobs, in order. */
    static List<UUID> all(MinecraftServer server) {
        List<UUID> ids = new ArrayList<>();
        Path folder = server.getWorldPath(LevelResource.ROOT).resolve("data");
        if (Files.isDirectory(folder)) try (var files = Files.newDirectoryStream(folder, PREFIX + "*" + SUFFIX)) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                try {
                    ids.add(UUID.fromString(name.substring(PREFIX.length(), name.length() - SUFFIX.length())));
                } catch (IllegalArgumentException ignored) {
                    // Not one of ours.
                }
            }
        } catch (IOException e) {
            Aetherworks.LOGGER.error("Cannot list the jobs in {}", folder, e);
        }
        ids.sort(null);
        return ids;
    }

    /** For tests: what the jobs hold, with what waits for room, but without what is in machines. */
    public Map<ArchiveKey, Long> held() {
        Map<ArchiveKey, Long> all = new HashMap<>(strays);
        for (CraftJob job : jobs) {
            CraftJob.addAll(all, job.buffer);
            for (Run run : job.runs) CraftJob.addAll(all, run.held);
        }
        return all;
    }

    /** For tests: writes everything to a file and reads it again, as a restart does. Change may do something to the file. The old one must not be used any more. */
    public static JobData reload(Archive archive, Consumer<CompoundTag> change) {
        JobData old = of(archive);
        MinecraftServer server = archive.level().getServer();
        old.setDirty();
        old.save(file(server, old.id).toFile(), archive.level().registryAccess());
        IOUtilities.waitUntilIOWorkerComplete();
        CLAIMS.values().removeIf(data -> data == old);
        old.jobs.clear();
        old.strays.clear();
        old.stock.clear();
        // Taken out of the game's memory, so that the file is all that is left.
        CompoundTag tag;
        try {
            tag = NbtIo.readCompressed(file(server, old.id), NbtAccounter.unlimitedHeap()).getCompound("data");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        change.accept(tag);
        JobData next = load(server, old.id, tag, archive.level().registryAccess());
        next.archive = archive;
        server.overworld().getDataStorage().set(PREFIX + old.id, next);
        return next;
    }
}
