package com.aetherworks.archive.menu;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.JobBoard.JobState;
import com.aetherworks.archive.JobBoard.PlanState;
import com.aetherworks.archive.JobBoard.Step;
import com.aetherworks.archive.menu.DeskSettings.Show;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.tags.TagKey;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a client knows about the archive in the open window: the list with its search and order, the plan and the jobs. Uses no
 * client classes. The list is kept in order all the time, so that an update of a few kinds costs little even among tens of
 * thousands.
 */
public final class DeskView {
    /** Milliseconds for which a message is shown. */
    private static final int MESSAGE_TIME = 6000;
    /** Tooltips that are worked out in one tick for a search, because they take much longer than names. */
    private static final int TOOLTIPS_PER_TICK = 250;

    public static final class Entry {
        public final int number;
        public final ArchiveKey key;
        private final String name, mod;
        private long amount;
        private boolean craftable, gone;
        @Nullable private String tooltip;

        private Entry(int number, ArchiveKey key) {
            this.number = number;
            this.key = key;
            name = key.name().getString().toLowerCase(Locale.ROOT);
            mod = key.id().getNamespace();
        }

        public long amount() {
            return amount;
        }

        public boolean craftable() {
            return craftable;
        }
    }

    /** What the server has worked out about an order. The first group is missing, the second made and the third from storage. */
    public record PlanView(PlanState state, boolean changed, List<List<Amount>> groups, long aether) {}

    /** A job with the name of who asked for it, or an empty name. */
    public record JobEntry(UUID id, String owner, ArchiveKey key, long amount, long done, JobState state, List<Step> steps) {
        static void encode(RegistryFriendlyByteBuf buffer, JobBoard.Job job, String owner, int maxSteps) {
            buffer.writeUUID(job.id());
            buffer.writeUtf(owner);
            ArchiveKey.STREAM_CODEC.encode(buffer, job.key());
            buffer.writeVarLong(job.amount());
            buffer.writeVarLong(job.done());
            buffer.writeEnum(job.state());
            List<Step> steps = job.steps().subList(0, Math.min(maxSteps, job.steps().size()));
            buffer.writeVarInt(steps.size());
            for (Step step : steps) {
                ArchiveKey.STREAM_CODEC.encode(buffer, step.result());
                buffer.writeVarLong(step.left());
                buffer.writeVarLong(step.running());
                buffer.writeBoolean(step.waiting() != null);
                if (step.waiting() != null) ComponentSerialization.STREAM_CODEC.encode(buffer, step.waiting());
            }
        }

        private static JobEntry decode(RegistryFriendlyByteBuf buffer) {
            UUID id = buffer.readUUID();
            String owner = buffer.readUtf();
            ArchiveKey key = ArchiveKey.STREAM_CODEC.decode(buffer);
            long amount = buffer.readVarLong(), done = buffer.readVarLong();
            JobState state = buffer.readEnum(JobState.class);
            List<Step> steps = new ArrayList<>();
            for (int i = buffer.readVarInt(); i > 0; i--)
                steps.add(new Step(ArchiveKey.STREAM_CODEC.decode(buffer), buffer.readVarLong(), buffer.readVarLong(), buffer.readBoolean() ? ComponentSerialization.STREAM_CODEC.decode(buffer) : null));
            return new JobEntry(id, owner, key, amount, done, state, steps);
        }
    }

    // ---- State ----

    private DeskSettings settings;
    private final Int2ObjectOpenHashMap<Entry> entries = new Int2ObjectOpenHashMap<>();
    private final Map<ArchiveKey, Entry> byKey = new HashMap<>();
    /** All entries in the chosen order, and those of them that the search leaves. */
    private final List<Entry> order = new ArrayList<>();
    private List<Entry> shown = List.of();
    private boolean online, loading = true;
    /** What has to be done before the list is right again. */
    private boolean removed, unsorted, unfiltered;

    private List<Term> terms = List.of();
    private Function<ArchiveKey, String> tooltips = key -> "";
    private int nextTooltip;
    private final Map<String, String> modNames = new HashMap<>();
    private final Map<Object, String> tagNames = new HashMap<>();

    /** Null while there is none, or while it is being worked out. */
    @Nullable public PlanView plan;
    /** The order has begun, or its plan was lost. The screen sets them back. */
    public boolean started, lost;
    public List<JobEntry> jobs = List.of();
    /** How many jobs there are, which can be more than are sent. */
    public int jobCount;
    /** Kinds that are kept in stock, by the number that the server gave them. */
    public Map<Integer, Amount> stock = Map.of();
    @Nullable private Component message;
    private long messageAt;

    public DeskView(DeskSettings settings) {
        this.settings = settings;
    }

    /** Shows a message in the window for a moment, because the line above the hotbar is behind it. Null takes it away. */
    public void say(@Nullable Component message) {
        this.message = message;
        messageAt = Util.getMillis();
    }

    /** What has to be shown now, or null. */
    @Nullable
    public Component message() {
        return Util.getMillis() - messageAt < MESSAGE_TIME ? message : null;
    }

    /** Whether the archive runs. */
    public boolean online() {
        return online;
    }

    /** Whether the first list is still on its way. */
    public boolean loading() {
        return loading;
    }

    public int kinds() {
        return entries.size();
    }

    @Nullable
    public Entry find(ArchiveKey key) {
        return byKey.get(key);
    }

    public DeskSettings settings() {
        return settings;
    }

    public void setSettings(DeskSettings settings) {
        unsorted |= settings.sort() != this.settings.sort() || settings.descending() != this.settings.descending();
        unfiltered = true;
        this.settings = settings;
    }

    // ---- From the server ----

    public void read(DeskUpdate update, RegistryAccess registries) {
        RegistryFriendlyByteBuf buffer = Packer.open(update.data(), registries);
        switch (update.kind()) {
            case LIST -> readList(update.flags(), buffer);
            case PLAN -> {
                int state = update.flags() >> TerminalMenu.STATE_SHIFT;
                plan = null;
                started = state == TerminalMenu.STARTED;
                lost = state == TerminalMenu.GONE;
                if (started || lost) return;
                List<List<Amount>> groups = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
                while (buffer.isReadable()) groups.get(buffer.readByte()).add(Amount.STREAM_CODEC.decode(buffer));
                plan = new PlanView(PlanState.values()[state], (update.flags() & TerminalMenu.CHANGED) != 0, groups, update.value());
            }
            case JOBS -> {
                List<JobEntry> read = new ArrayList<>();
                while (buffer.isReadable()) read.add(JobEntry.decode(buffer));
                jobs = read;
                jobCount = (int) update.value();
            }
            case STOCK -> {
                Map<Integer, Amount> read = new TreeMap<>();
                while (buffer.isReadable()) read.put(buffer.readVarInt(), Amount.STREAM_CODEC.decode(buffer));
                stock = read;
            }
            case MESSAGE -> say(ComponentSerialization.STREAM_CODEC.decode(buffer));
        }
    }

    private void readList(int flags, RegistryFriendlyByteBuf buffer) {
        online = (flags & TerminalMenu.ONLINE) != 0;
        loading = (flags & TerminalMenu.MORE) != 0;
        if ((flags & TerminalMenu.RESET) != 0) {
            entries.clear();
            byKey.clear();
            order.clear();
            nextTooltip = 0;
            unfiltered = true;
        }
        while (buffer.isReadable()) {
            int number = buffer.readVarInt();
            ArchiveKey key = buffer.readBoolean() ? ArchiveKey.STREAM_CODEC.decode(buffer) : null;
            long amount = buffer.readVarLong();
            boolean craftable = buffer.readBoolean();
            Entry entry = entries.get(number);
            if (key != null) {
                entry = new Entry(number, key);
                entries.put(number, entry);
                byKey.put(key, entry);
                order.add(entry);
                unsorted = unfiltered = true;
            }
            if (entry == null) continue;
            if (settings.sort() == DeskSettings.Sort.AMOUNT && entry.amount != amount) unsorted = true;
            if (entry.craftable != craftable) unfiltered = true;
            entry.amount = amount;
            entry.craftable = craftable;
            if (amount == 0 && !craftable) {
                entry.gone = removed = unfiltered = true;
                entries.remove(number);
                byKey.remove(entry.key, entry);
            }
        }
    }

    // ---- Order and search ----

    /** Amounts are shown in buckets, so fluids are ordered by those too. */
    private static long size(Entry entry) {
        return entry.key.isFluid() ? entry.amount / 1000 : entry.amount;
    }

    private Comparator<Entry> comparator() {
        Comparator<Entry> name = Comparator.<Entry, String>comparing(e -> e.name).thenComparingInt(e -> e.number);
        Comparator<Entry> chosen = switch (settings.sort()) {
            case NAME -> name;
            case AMOUNT -> Comparator.comparingLong(DeskView::size).thenComparing(name);
            case MOD -> Comparator.<Entry, String>comparing(e -> e.mod).thenComparing(name);
        };
        return settings.descending() ? chosen.reversed() : chosen;
    }

    /**
     * Brings the list up to date. Call it once a tick. While it is held, nothing moves or vanishes, so that the player can
     * click the same place again and again.
     *
     * @return whether {@link #shown} may be another list now
     */
    public boolean update(boolean held) {
        if (held && !shown.isEmpty()) return false;
        if (removed) order.removeIf(e -> e.gone);
        removed = false;
        // Almost in order already, which makes this quick.
        if (unsorted) order.sort(comparator());
        unfiltered |= unsorted | readTooltips();
        unsorted = false;
        if (!unfiltered) return false;
        unfiltered = false;
        shown = order.stream().filter(this::fits).toList();
        return true;
    }

    /** What the search leaves, in order. */
    public List<Entry> shown() {
        return shown;
    }

    /** One word of the search: part of a name, @mod, #tag or $tooltip. */
    private record Term(char kind, String text) {}

    /** All words have to fit. */
    public void search(String text) {
        List<Term> parsed = new ArrayList<>();
        for (String word : text.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
            boolean special = !word.isEmpty() && "@#$".indexOf(word.charAt(0)) >= 0;
            String rest = special ? word.substring(1) : word;
            if (!rest.isEmpty()) parsed.add(new Term(special ? word.charAt(0) : ' ', rest));
        }
        if (parsed.equals(terms)) return;
        terms = parsed;
        nextTooltip = 0;
        unfiltered = true;
    }

    /** Where the text of a tooltip comes from, which only the screen knows. */
    public void setTooltips(Function<ArchiveKey, String> tooltips) {
        this.tooltips = tooltips;
    }

    /** Reads some more tooltips if the search needs them. True if there were any. */
    private boolean readTooltips() {
        if (terms.stream().noneMatch(t -> t.kind == '$')) return false;
        boolean any = false;
        // New entries can come before the place that was reached, so it starts again after the end.
        if (nextTooltip >= order.size()) nextTooltip = 0;
        for (int read = 0, looked = 0; read < TOOLTIPS_PER_TICK && looked < order.size(); looked++) {
            Entry entry = order.get(nextTooltip);
            nextTooltip = (nextTooltip + 1) % order.size();
            if (entry.tooltip != null) continue;
            entry.tooltip = tooltips.apply(entry.key).toLowerCase(Locale.ROOT);
            any = true;
            read++;
        }
        return any;
    }

    private boolean fits(Entry entry) {
        Show show = settings.show();
        if (show == Show.ITEMS && entry.key.isFluid() || show == Show.FLUIDS && !entry.key.isFluid() || show == Show.CRAFTABLE && !entry.craftable) return false;
        for (Term term : terms) if (!switch (term.kind) {
            case '@' -> entry.mod.contains(term.text) || modName(entry.mod).contains(term.text);
            case '#' -> tags(entry.key).contains(term.text);
            case '$' -> entry.tooltip != null && entry.tooltip.contains(term.text);
            default -> entry.name.contains(term.text);
        }) return false;
        return true;
    }

    private String modName(String id) {
        return modNames.computeIfAbsent(id, i -> ModList.get().getModContainerById(i).map(mod -> mod.getModInfo().getDisplayName().toLowerCase(Locale.ROOT)).orElse(""));
    }

    private String tags(ArchiveKey key) {
        Holder<?> holder = key instanceof ItemKey item ? item.item() : ((FluidKey) key).fluid();
        return tagNames.computeIfAbsent(holder.value(), v -> ((Stream<? extends TagKey<?>>) holder.tags()).map(tag -> tag.location().toString()).collect(Collectors.joining(" ")));
    }

    // ---- Numbers ----

    /** A number with at most four digits, such as 9999, 12.3k or 4.1M. Always rounded down. */
    public static String shorten(long number) {
        if (number < 10_000) return Long.toString(number);
        String units = "kMGTPE";
        int unit = 0;
        long whole = number, rest = 0;
        while (whole >= 1000) {
            rest = whole % 1000;
            whole /= 1000;
            unit++;
        }
        return (whole < 100 && rest >= 100 ? whole + "." + rest / 100 : Long.toString(whole)) + units.charAt(unit - 1);
    }

    /** What stands on an entry. Fluids are counted in buckets. */
    public static String label(ArchiveKey key, long amount) {
        if (!key.isFluid()) return shorten(amount);
        if (amount < 1000) return amount + "mB";
        return amount < 10_000 && amount % 1000 >= 100 ? amount / 1000 + "." + amount % 1000 / 100 + "B" : shorten(amount / 1000) + "B";
    }
}
