package com.aetherworks.archive.menu;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.JobBoard.Plan;
import com.aetherworks.archive.JobBoard.PlanState;
import com.aetherworks.archive.Listener;
import com.aetherworks.archive.craft.BlueprintData;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The window of a desk or a Pocket Archive. The server sends the whole list piece by piece, then only what changes. Each kind
 * has a number in this window, and the client asks for things by that number, so it can never name anything that is not there.
 */
public class TerminalMenu extends AbstractContainerMenu implements Listener {
    /** Most kinds in one packet, and ticks between packets once the whole list was sent. */
    public static final int KINDS_PER_PACKET = 1000, INTERVAL = 5;
    /** Most that can be ordered or kept in stock at once: items or mB. */
    public static final long MOST = BlueprintData.MAX_AMOUNT;
    /** Actions of one player that are done in one tick. Nobody clicks as fast, so more are dropped. */
    public static final int ACTIONS_PER_TICK = 40;
    private static final int CRAFTABLE_INTERVAL = 20, JOBS_INTERVAL = 10, PLAN_INTERVAL = 10;
    /** Ticks between signs that a plan is still being looked at. Without them it is dropped after a while. */
    private static final int KEEP_PLAN_INTERVAL = 100;
    /** Jobs, steps of a job and kinds of a plan that a screen shows. */
    private static final int MAX_JOBS = 64, MAX_STEPS = 64, MAX_PLANNED = 600;
    /** Rows of the list that a window always has. A high screen shows more. */
    public static final int ROWS = 6, INVENTORY_Y = 144;

    /** Flags of {@link DeskUpdate}. For a list: begins anew, the archive runs, and more is on its way. */
    static final int RESET = 1, ONLINE = 2, MORE = 4;
    /** For a plan: it was made again because storage had changed. The bits above are its state. */
    static final int CHANGED = 1, STATE_SHIFT = 1;
    /** States of a plan beyond those of {@link PlanState}: the job has begun, or the plan is gone. */
    static final int STARTED = PlanState.values().length, GONE = STARTED + 1;

    /** Null on the client. */
    @Nullable private final TerminalHost host;
    /** What the screen shows. Null on the server. */
    @Nullable public final DeskView view;
    protected final Player player;
    /** Where packets go. Tests listen here. */
    private Consumer<CustomPacketPayload> output;
    private int lastTick = -1, ticks, actions;

    // The list
    @Nullable private Archive archive;
    private boolean restart = true;
    private int nextNumber = 1, wait;
    private final Object2IntOpenHashMap<ArchiveKey> numbers = new Object2IntOpenHashMap<>();
    private final Int2ObjectOpenHashMap<ArchiveKey> kinds = new Int2ObjectOpenHashMap<>();
    /** Kinds to send, in order. */
    private final Set<ArchiveKey> pending = new LinkedHashSet<>();
    private boolean loading;
    private Set<ArchiveKey> craftable = Set.of();

    // Ordering
    @Nullable private Amount wanted, planned;
    @Nullable private UUID plan;
    @Nullable private PlanState answered;
    private boolean planChanged;
    private int planWait;
    private boolean watching;
    /** Whether the whole lists were sent in this tick, and whether they have to be sent again in the next one. */
    private boolean jobsSent, jobsWanted;
    @Nullable private List<JobBoard.Job> sentJobs;
    /** What the client knows of the stock. Null if it has to be told anew. */
    @Nullable private List<Amount> stock;
    /** Like those of the list, these are never used twice, so a second click cannot reach the next entry. */
    private final Map<ArchiveKey, Integer> stockNumbers = new HashMap<>();
    private int nextStock;

    protected int firstPlayerSlot;

    public TerminalMenu(MenuType<?> type, int id, Inventory inventory, TerminalHost host) {
        this(type, id, inventory, host, null, INVENTORY_Y);
    }

    protected TerminalMenu(MenuType<?> type, int id, Inventory inventory, @Nullable TerminalHost host, @Nullable DeskView view, int inventoryY) {
        super(type, id);
        this.host = host;
        this.view = view;
        player = inventory.player;
        output = player instanceof ServerPlayer receiver ? payload -> PacketDistributor.sendToPlayer(receiver, payload) : payload -> {};
        if (inventoryY >= 0) addInventory(inventory, inventoryY);
    }

    static TerminalMenu fromNetwork(MenuType<?> type, int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        return new TerminalMenu(type, id, inventory, null, new DeskView(DeskSettings.STREAM_CODEC.decode(buffer)), INVENTORY_Y);
    }

    /** Sends the settings of the player along, so that the list is right from the start. */
    static void open(Player player, Component title, MenuFactory factory) {
        MenuConstructor constructor = (id, inventory, p) -> factory.create(id, inventory);
        player.openMenu(new SimpleMenuProvider(constructor, title), buffer -> DeskSettings.STREAM_CODEC.encode(buffer, player.getData(DeskContent.SETTINGS.get())));
    }

    interface MenuFactory {
        TerminalMenu create(int id, Inventory inventory);
    }

    /** Call after the slots of the desk were added. */
    protected void addInventory(Inventory inventory, int y) {
        firstPlayerSlot = slots.size();
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(playerSlot(inventory, col + row * 9 + 9, 8 + col * 18, y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(playerSlot(inventory, col, 8 + col * 18, y + 58));
    }

    /** The Pocket Archive that the window belongs to stays where it is. */
    private Slot playerSlot(Inventory inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y) {
            @Override
            public boolean mayPickup(Player p) {
                return !(host instanceof PocketHost pocket) || pocket.slot() != getContainerSlot();
            }
        };
    }

    /** For tests: packets go there instead of to the player, from the beginning of the list. */
    public void sendTo(Consumer<CustomPacketPayload> output) {
        this.output = output;
        restart = true;
    }

    protected final boolean isServer() {
        return host != null;
    }

    /** The archive if it runs, asked anew each time because it may have stopped since the last tick. */
    @Nullable
    protected final Archive archive() {
        return host == null ? null : host.archive();
    }

    // ---- Every tick ----

    /** Vanilla calls this once a tick, and also after clicks. */
    @Override
    public void broadcastChanges() {
        if (isServer()) {
            MinecraftServer server = player.getServer();
            if (server != null && server.getTickCount() != lastTick) {
                lastTick = server.getTickCount();
                tick();
            }
        }
        super.broadcastChanges();
    }

    /** One tick of work on the server. */
    public void tick() {
        actions = 0;
        ticks++;
        host.tick();
        Archive now = archive();
        jobsSent = false;
        if (now != archive) {
            // The screen may still wait for a plan of the old one.
            if (plan != null || wanted != null) sendPlan(GONE);
            leave();
            archive = now;
            if (now != null) now.listen(this);
            restart = true;
        }
        if (restart) restart();
        if (archive == null) return;
        giveBack();
        if (ticks % CRAFTABLE_INTERVAL == 0) updateCraftable();
        if (!pending.isEmpty() && (loading || --wait <= 0)) sendList();
        tickPlan();
        if (watching && (jobsWanted || ticks % JOBS_INTERVAL == 0)) sendJobs(jobsWanted);
    }

    private void leave() {
        if (archive == null) return;
        if (plan != null) archive.jobs().discard(plan);
        plan = null;
        wanted = planned = null;
        sentJobs = null;
        stock = null;
        stockNumbers.clear();
        archive.forget(this);
        archive = null;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (isServer()) leave();
    }

    // ---- The list ----

    @Override
    public void changed(ArchiveKey key, long total) {
        pending.add(key);
    }

    @Override
    public void reset() {
        restart = true;
    }

    /** Numbers are never used twice in a window, so an old click cannot reach another kind. */
    private void restart() {
        restart = false;
        numbers.clear();
        kinds.clear();
        pending.clear();
        craftable = archive == null ? Set.of() : Set.copyOf(archive.jobs().craftable());
        if (archive != null) {
            archive.forEach((key, amount) -> pending.add(key));
            pending.addAll(craftable);
        }
        loading = !pending.isEmpty();
        output.accept(new DeskUpdate(containerId, DeskUpdate.Kind.LIST, RESET | (archive == null ? 0 : ONLINE) | (loading ? MORE : 0), 0, new byte[0]));
    }

    private void updateCraftable() {
        Set<ArchiveKey> now = archive.jobs().craftable();
        if (now.equals(craftable)) return;
        for (ArchiveKey key : now) if (!craftable.contains(key)) pending.add(key);
        for (ArchiveKey key : craftable) if (!now.contains(key)) pending.add(key);
        craftable = Set.copyOf(now);
    }

    private void sendList() {
        wait = INTERVAL;
        Packer packer = new Packer(player.registryAccess());
        int count = 0;
        for (var i = pending.iterator(); i.hasNext() && count < KINDS_PER_PACKET; ) {
            ArchiveKey key = i.next();
            long amount = archive.amount(key);
            boolean makes = craftable.contains(key), gone = amount <= 0 && !makes;
            int known = numbers.getInt(key), number = known == 0 ? nextNumber : known;
            // It came and went before the client heard of it.
            if (gone && known == 0) {
                i.remove();
                continue;
            }
            Packer.Result result = packer.add(buffer -> {
                buffer.writeVarInt(number);
                buffer.writeBoolean(known == 0);
                if (known == 0) ArchiveKey.STREAM_CODEC.encode(buffer, key);
                buffer.writeVarLong(Math.max(0, amount));
                buffer.writeBoolean(makes);
            });
            if (result == Packer.Result.FULL) break;
            i.remove();
            if (result == Packer.Result.FAILED) continue;
            count++;
            if (gone) {
                numbers.removeInt(key);
                kinds.remove(known);
            } else if (known == 0) {
                numbers.put(key, nextNumber);
                kinds.put(nextNumber++, key);
            }
        }
        loading &= !pending.isEmpty();
        output.accept(new DeskUpdate(containerId, DeskUpdate.Kind.LIST, ONLINE | (loading ? MORE : 0), 0, packer.bytes()));
    }

    // ---- What the player does ----

    /** Whether this player may do something in the window now. */
    protected final boolean mayAct() {
        return isServer() && !player.isSpectator() && stillValid(player) && ++actions <= ACTIONS_PER_TICK;
    }

    /** Everything that a client asks for comes through here. */
    public void act(DeskAction action) {
        if (!mayAct()) return;
        Archive archive = archive();
        // Until the next tick the numbers may still belong to another archive.
        if (archive == null || archive != this.archive || restart) {
            if (action.op() == DeskAction.Op.PLAN) sendPlan(GONE);
            return;
        }
        ArchiveKey key = kinds.get(action.entry());
        JobBoard jobs = archive.jobs();
        switch (action.op()) {
            case TAKE_STACK -> take(archive, key, Integer.MAX_VALUE);
            case TAKE_HALF -> take(archive, key, half(archive, key));
            case TAKE_ONE -> take(archive, key, 1);
            case TAKE_TO_INVENTORY -> takeToInventory(archive, key);
            case STORE_ALL -> store(archive, getCarried(), getCarried().getCount());
            case STORE_ONE -> store(archive, getCarried(), 1);
            case FILL -> {
                if (key instanceof FluidKey fluid) fill(archive, fluid);
            }
            case EMPTY -> empty(archive);
            case PLAN -> {
                if (key == null || !craftable.contains(key)) {
                    drop(jobs);
                    sendPlan(GONE);
                    tell("no_longer");
                } else if (action.amount() > 0) wanted = new Amount(key, Math.min(MOST, action.amount()));
            }
            case START -> start(jobs);
            case DISCARD -> drop(jobs);
            case WATCH -> {
                watching = action.amount() == 1;
                if (watching) sendAllJobs();
            }
            case CANCEL -> action.job().ifPresent(jobs::cancel);
            case ABANDON -> action.job().ifPresent(jobs::abandon);
            case KEEP -> {
                if (key == null || !craftable.contains(key)) tell("no_longer");
                else if (action.amount() > 0 && !jobs.keep(key, Math.min(MOST, action.amount())))
                    tell("stock_full", JobBoard.MAX_STOCK);
            }
            case STOP_KEEPING -> {
                for (var entry : stockNumbers.entrySet()) if (entry.getValue() == action.amount()) {
                    jobs.keep(entry.getKey(), 0);
                    sendAllJobs();
                    break;
                }
            }
            default -> {}
        }
    }

    /** Shows a message in the window. */
    protected final void tell(String key, Object... args) {
        Packer packer = new Packer(player.registryAccess());
        packer.add(buffer -> ComponentSerialization.STREAM_CODEC.encode(buffer, Component.translatable("message.aetherworks.desk." + key, args)));
        output.accept(new DeskUpdate(containerId, DeskUpdate.Kind.MESSAGE, 0, 0, packer.bytes()));
    }

    private void drop(JobBoard jobs) {
        if (plan != null) jobs.discard(plan);
        plan = null;
        wanted = null;
    }

    /** Half of a stack, or of what is there if that is less. */
    private static long half(Archive archive, @Nullable ArchiveKey key) {
        return key instanceof ItemKey item ? Math.ceilDiv(Math.min(item.maxStackSize(), archive.amount(key)), 2) : 0;
    }

    /** Adds to what is in the hand, up to a stack. */
    private void take(Archive archive, @Nullable ArchiveKey key, long most) {
        if (!(key instanceof ItemKey item)) return;
        ItemStack carried = getCarried();
        if (!carried.isEmpty() && !item.matches(carried)) return;
        int taken = (int) archive.extract(key, Math.min(most, item.maxStackSize() - carried.getCount()), false);
        if (taken > 0) setCarried(item.stack(carried.getCount() + taken));
    }

    private void takeToInventory(Archive archive, @Nullable ArchiveKey key) {
        if (!(key instanceof ItemKey item)) return;
        int taken = (int) archive.extract(key, Math.min(item.maxStackSize(), room(item)), false);
        if (taken > 0) give(archive, item.stack(taken));
    }

    /** How many of these the inventory of the player still takes. */
    protected final int room(ItemKey item) {
        int room = 0, most = item.maxStackSize();
        for (ItemStack stack : player.getInventory().items) room += stack.isEmpty() ? most : item.matches(stack) ? Math.max(0, most - stack.getCount()) : 0;
        return room;
    }

    /** To the player, or to the archive if there is no room. As a last way out it lies at the player's feet. */
    protected final void give(@Nullable Archive archive, ItemStack stack) {
        player.getInventory().add(stack);
        if (!stack.isEmpty() && archive != null) store(archive, stack, stack.getCount());
        if (!stack.isEmpty()) player.getInventory().placeItemBackInInventory(stack);
    }

    /** Puts up to count of the stack into the archive and shrinks it by as much. */
    protected final void store(Archive archive, ItemStack stack, int count) {
        ItemKey key = ArchiveKey.of(stack);
        if (key != null) stack.shrink((int) archive.insert(key, Math.min(count, stack.getCount()), false));
    }

    // ---- Fluids ----

    @Nullable
    private static IFluidHandlerItem container(ItemStack single) {
        return single.isEmpty() ? null : single.getCapability(Capabilities.FluidHandler.ITEM);
    }

    /** One of the held containers. */
    private void fill(Archive archive, FluidKey key) {
        IFluidHandlerItem container = container(getCarried().copyWithCount(1));
        if (container == null) return;
        int there = (int) archive.extract(key, Integer.MAX_VALUE, true);
        int fits = there <= 0 ? 0 : container.fill(key.stack(there), FluidAction.SIMULATE);
        if (fits <= 0) return;
        int taken = (int) archive.extract(key, fits, false);
        int filled = taken <= 0 ? 0 : container.fill(key.stack(taken), FluidAction.EXECUTE);
        keep(archive, key, taken - filled);
        if (filled > 0) replaceCarried(container.getContainer());
    }

    private void empty(Archive archive) {
        IFluidHandlerItem container = container(getCarried().copyWithCount(1));
        if (container == null) return;
        FluidStack inside = container.drain(Integer.MAX_VALUE, FluidAction.SIMULATE);
        FluidKey key = ArchiveKey.of(inside);
        if (key == null) return;
        int fits = (int) archive.insert(key, inside.getAmount(), true);
        // A bucket gives all or nothing.
        int gives = fits <= 0 ? 0 : container.drain(key.stack(fits), FluidAction.SIMULATE).getAmount();
        if (gives <= 0) return;
        int drained = container.drain(key.stack(gives), FluidAction.EXECUTE).getAmount();
        keep(archive, key, drained);
        if (drained > 0) replaceCarried(container.getContainer());
    }

    private void replaceCarried(ItemStack container) {
        ItemStack carried = getCarried();
        if (carried.getCount() == 1) setCarried(container);
        else {
            carried.shrink(1);
            if (!container.isEmpty()) player.getInventory().placeItemBackInInventory(container);
        }
    }

    /** Stores a fluid. What does not fit is written down for the player and stored later. */
    private void keep(Archive archive, FluidKey key, long amount) {
        long left = amount <= 0 ? 0 : amount - archive.insert(key, amount, false);
        if (left <= 0) return;
        List<Amount> owed = new ArrayList<>(player.getData(DeskContent.OWED.get()));
        owed.add(new Amount(key, left));
        player.setData(DeskContent.OWED.get(), List.copyOf(owed));
    }

    private void giveBack() {
        if (!player.hasData(DeskContent.OWED.get())) return;
        List<Amount> owed = player.getData(DeskContent.OWED.get());
        player.removeData(DeskContent.OWED.get());
        for (Amount amount : owed) if (amount.key() instanceof FluidKey fluid) keep(archive, fluid, amount.amount());
    }

    // ---- Orders ----

    /** Plans take time to make, so at most one is asked for now and then. A later wish replaces an earlier one. */
    private void tickPlan() {
        JobBoard jobs = archive.jobs();
        if (planWait > 0) planWait--;
        if (wanted != null && planWait == 0) {
            if (plan != null) jobs.discard(plan);
            planned = wanted;
            wanted = null;
            planWait = PLAN_INTERVAL;
            answered = null;
            plan = jobs.plan(player.getUUID(), planned.key(), planned.amount());
        }
        if (plan == null) return;
        if (answered != null) {
            // The player may read for long. If it was dropped all the same, it is worked out again.
            if (wanted == null && ticks % KEEP_PLAN_INTERVAL == 0 && jobs.plan(plan) == null) {
                plan = null;
                wanted = planned;
            }
            return;
        }
        Plan now = jobs.plan(plan);
        if (now == null) {
            plan = null;
            sendPlan(GONE);
        } else if (now.state() != PlanState.WORKING) {
            answered = now.state();
            sendPlan(now);
        }
    }

    private void start(JobBoard jobs) {
        // Not while another amount is wanted, because the player has not seen that plan yet.
        if (plan == null || wanted != null || answered != PlanState.READY) return;
        boolean known = jobs.plan(plan) != null;
        if (jobs.start(plan) != null) {
            plan = null;
            sendPlan(STARTED);
        } else {
            // Something was taken since. Work it out again and show that.
            planChanged = known;
            wanted = planned;
        }
    }

    private void sendPlan(int state) {
        output.accept(new DeskUpdate(containerId, DeskUpdate.Kind.PLAN, state << STATE_SHIFT, 0, new byte[0]));
    }

    private void sendPlan(Plan now) {
        Packer packer = new Packer(player.registryAccess());
        // First what is missing, because that decides what happens next.
        int count = 0;
        List<Map<ArchiveKey, Long>> groups = List.of(now.missing(), now.made(), now.stored());
        for (int group = 0; group < groups.size(); group++) for (var entry : groups.get(group).entrySet()) {
            int number = group;
            if (entry.getValue() > 0 && count++ < MAX_PLANNED) packer.add(buffer -> {
                buffer.writeByte(number);
                Amount.STREAM_CODEC.encode(buffer, new Amount(entry.getKey(), entry.getValue()));
            });
        }
        output.accept(new DeskUpdate(containerId, DeskUpdate.Kind.PLAN, now.state().ordinal() << STATE_SHIFT | (planChanged ? CHANGED : 0), now.aether(), packer.bytes()));
        planChanged = false;
    }

    /** At once, but only one time in each tick, because the lists can be long. */
    private void sendAllJobs() {
        if (jobsSent) jobsWanted = true;
        else sendJobs(true);
    }

    private void sendJobs(boolean always) {
        if (always) {
            jobsSent = true;
            jobsWanted = false;
        }
        List<JobBoard.Job> jobs = archive.jobs().jobs();
        List<Amount> kept = archive.jobs().stock().entrySet().stream().filter(e -> e.getValue() > 0).map(e -> new Amount(e.getKey(), e.getValue())).toList();
        if (always || !jobs.equals(sentJobs)) {
            sentJobs = List.copyOf(jobs);
            Packer packer = new Packer(player.registryAccess());
            for (JobBoard.Job job : jobs.stream().limit(MAX_JOBS).toList()) packer.add(buffer -> DeskView.JobEntry.encode(buffer, job, owner(job.owner()), MAX_STEPS));
            output.accept(new DeskUpdate(containerId, DeskUpdate.Kind.JOBS, 0, jobs.size(), packer.bytes()));
        }
        if (always || !kept.equals(stock)) {
            stock = kept;
            Packer packer = new Packer(player.registryAccess());
            stockNumbers.keySet().retainAll(kept.stream().map(Amount::key).toList());
            for (Amount amount : kept) {
                if (!stockNumbers.containsKey(amount.key())) stockNumbers.put(amount.key(), nextStock++);
                packer.add(buffer -> {
                    buffer.writeVarInt(stockNumbers.get(amount.key()));
                    Amount.STREAM_CODEC.encode(buffer, amount);
                });
            }
            output.accept(new DeskUpdate(containerId, DeskUpdate.Kind.STOCK, 0, 0, packer.bytes()));
        }
    }

    /** The name of a player whom this server has seen, without asking anyone else. */
    private String owner(@Nullable UUID id) {
        MinecraftServer server = player.getServer();
        if (id == null || server == null) return "";
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) return online.getGameProfile().getName();
        return server.getProfileCache() == null ? "" : server.getProfileCache().get(id).map(profile -> profile.getName()).orElse("");
    }

    // ---- Slots ----

    /** Shift-click stores. The client waits for the answer. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Archive archive = archive();
        Slot slot = slots.get(index);
        if (archive == null || !slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        store(archive, stack, stack.getCount());
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return host == null || host.stillValid(player);
    }
}
