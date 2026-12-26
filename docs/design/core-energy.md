# Core Energy (CE): final design for Aetherworks 1.1.0 and Farwritten 0.1.2

**Checked for this version**
- I read the energy code of both mods, and the sources of NeoForge 21.1.267, FML 4.0.45 and ModDevGradle (MDG) 2.0.151.
- The corrected `EnergyShare` ran against a port of today's `insertEnergy` loop. 400,000 random setups (8.8 million target calls), many with offers far above the limit, gave the same calls, order and amounts. With the limit deliberately set wrong, the comparison failed at once, so it can catch this mistake.
- The library, `CoreEnergy`, `ItemCharge`, the bridge and `insertEnergy` were compiled in a scratch copy of the Aetherworks sources. They gave no errors. The five errors in that copy were in unfinished journal files.

**Not checked:** nothing ran in Gradle or in the game. That includes packing the library into the jar and choosing between two nested copies. Do not skip 4.4.

## Before you start

1. The name is Core Energy (CE), decided by the user.
2. **Wait until the journal and node effect work compiles and is paused.** Its files were being saved while I read them (`research/*`, `datagen/*`, `client/*`). It shares `AetherConfig`, `Aetherworks.java` and the datagen files with this work. The tree also does not compile between packages B and F.

## Facts that shape the design
- `CapabilityRegistry.create` returns the same capability for the same name, but throws if the class differs. The library must be one shared jar (jar-in-jar), never copied or shaded.
- `RegisterCapabilitiesEvent` runs phase by phase over all mods. A `LOWEST` listener sees everything registered in earlier phases.
- `registerBlock` and `registerItem` throw on an empty list.
- `level.invalidateCapabilities(pos)` covers every capability. CE and FE need no new invalidation code.
- `GameTestHelper.assertValueEqual` uses `equals`. `assertValueEqual(longValue, 500, ..)` compiles and always fails; write `500L`.
- The class name `Power` is taken in `equipment.ascendant`. The capability holder is therefore called `CoreEnergy`.

---

# 1. The library

## 1.1 Folder and build
New project `E:/Minecraft Mods/CoreEnergy` with its own git repository and wrapper (Gradle 9.2.1). Both mods use it through `includeBuild`.

```
CoreEnergy/
  settings.gradle
  build.gradle
  vectors/share.txt       test cases as text, for Java now and Rust later
  src/main/java/com/coreenergy/{EnergyPort,EnergyBuffer,TickLimit,EnergyShare,Transfer}.java
  src/test/java/com/coreenergy/...
```
```groovy
// settings.gradle
pluginManagement { repositories { gradlePluginPortal() } }
plugins { id 'org.gradle.toolchains.foojay-resolver-convention' version '1.0.0' }
rootProject.name = 'coreenergy'
```
```groovy
// build.gradle
plugins { id 'java-library' }
group = 'com.coreenergy'
version = '1.0.0'
java.toolchain.languageVersion = JavaLanguageVersion.of(21)
repositories { mavenCentral() }
dependencies {                       // for tests only: the library has no dependencies
    testImplementation platform('org.junit:junit-bom:5.13.4')
    testImplementation 'org.junit.jupiter:junit-jupiter'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}
tasks.withType(JavaCompile).configureEach {
    options.release = 21
    options.encoding = 'UTF-8'
    options.compilerArgs += ['-Xlint:all,-processing,-classfile', '-Werror']
}
test { useJUnitPlatform(); inputs.dir 'vectors' }
jar { manifest.attributes('Automatic-Module-Name': 'com.coreenergy', 'Implementation-Version': version) }
```
Do **not** set `FMLModType`. FML loads a nested jar without it as a library.

**Aetherworks:** add `includeBuild('../CoreEnergy') { name = 'coreenergy' }` to `settings.gradle`. In `build.gradle`:
```groovy
dependencies {
    compileOnly 'com.coreenergy:coreenergy:1.0.0'
    additionalRuntimeClasspath 'com.coreenergy:coreenergy:1.0.0'   // development runs
    jarJar('com.coreenergy:coreenergy') { version { strictly '[1.0.0,2.0.0)'; prefer '1.0.0' } }
}
tasks.named('check') { dependsOn gradle.includedBuild('coreenergy').task(':check') }
```
By the MDG source, the file ends up as `META-INF/jarjar/com.coreenergy.coreenergy-1.0.0.jar` with the range above.

**Farwritten:** the same, with one difference. This line goes after `def with = ...`:
```groovy
// With the real Aetherworks jar, the library comes out of that jar. Never have it twice.
if (!with.contains('aetherworks')) additionalRuntimeClasspath 'com.coreenergy:coreenergy:1.0.0'
```

**With both mods installed,** FML picks one version that fits both ranges and loads it once. Either mod alone brings its own copy.

**Rules**
- Never break the API within 1.x. A 2.0 needs both mods updated together, or FML stops with "conflicting dependencies".
- After the build change, run `./gradlew writeCheckClasspath` once in each mod, or `tools/check.sh` cannot find the library.
- Do not build both mods at the same moment after changing the library. They share its build folder.

## 1.2 Rules of the system
| Topic | Rule |
|---|---|
| Numbers | `long`, never negative. No floating point |
| Simulate | Changes nothing and returns what would move. Two simulations may promise the same room; only real moves count |
| No loss | Simulate taking, really insert, then take exactly what was accepted |
| Offer | **Cut to what the first network may still carry before it is split.** `EnergyShare` does this itself |
| Sharing | Higher priority first. Within a priority, first an equal share each (at least 1), then the rest in turn. The start moves on by one per real call |
| Limits | Per tick and network, on every network along the route, each counted once |
| Loops | The library never calls back except in `Transfer.move`. The mod keeps its `busy` flag per network |
| State | No statics that change, clock, random numbers, reflection or threads. The caller passes the tick |

## 1.3 Source (package `com.coreenergy`; add Javadoc)

```java
/** One side of something that holds or passes on power. Amounts of 0 or less move nothing. */
public interface EnergyPort {
    String ID = "coreenergy:port";   // the capability name, the same in every mod
    EnergyPort NONE = new EnergyPort() {
        @Override public long insert(long amount, boolean simulate) { return 0; }
        @Override public long extract(long amount, boolean simulate) { return 0; }
        @Override public long stored() { return 0; }
        @Override public long capacity() { return 0; }
        @Override public boolean canInsert() { return false; }
        @Override public boolean canExtract() { return false; }
    };

    long insert(long amount, boolean simulate);    // what was accepted, 0..amount
    long extract(long amount, boolean simulate);   // what was given, 0..amount
    long stored();
    long capacity();
    boolean canInsert();                           // whether it ever takes power, not whether it has room now
    boolean canExtract();
}

/** Plain storage. Tells nobody about changes: the caller looks at the result. */
public final class EnergyBuffer implements EnergyPort {
    private final long capacity;
    private long stored;

    public EnergyBuffer(long capacity) { this.capacity = Math.max(0, capacity); }
    public void set(long stored) { this.stored = Math.clamp(stored, 0, capacity); }
    public long room() { return capacity - stored; }

    @Override public long insert(long amount, boolean simulate) {
        long moved = Math.clamp(amount, 0, room());
        if (!simulate) stored += moved;
        return moved;
    }
    @Override public long extract(long amount, boolean simulate) {
        long moved = Math.clamp(amount, 0, stored);
        if (!simulate) stored -= moved;
        return moved;
    }
    @Override public long stored() { return stored; }
    @Override public long capacity() { return capacity; }
    @Override public boolean canInsert() { return true; }
    @Override public boolean canExtract() { return true; }
}

/** What may still pass in one tick. */
public final class TickLimit {
    private long tick, used;

    public long used(long tick) { return this.tick == tick ? used : 0; }
    public long left(long tick, long limit) { return Math.max(0, limit - used(tick)); }
    public void use(long tick, long amount) {
        used = used(tick) + amount;
        this.tick = tick;
    }
}

/** A convenience for Java. Other languages write the three steps out (see 1.6). */
public final class Transfer {
    public static long move(EnergyPort from, EnergyPort to, long max) {
        if (max <= 0 || !from.canExtract() || !to.canInsert()) return 0;
        long offered = from.extract(max, true);
        long moved = offered <= 0 ? 0 : to.insert(offered, false);
        if (moved > 0) from.extract(moved, false);
        return moved;
    }
    private Transfer() {}
}
```

`EnergyShare` replaces callbacks: the caller asks what to do next, does it and reports the result. **Network 0 and route 0 are where the power enters**, and the constructor makes both.
```java
var share = new EnergyShare(amount, leftInFirstNetwork, turn, simulate);
int net = share.addNetwork(leftThisTick);     // 1, 2, ..
int route = share.addRoute(net, before);      // 1, 2, ..; "before" is the route it continues
int target = share.addTarget(priority, route);
while (share.next()) share.accept(ports.get(share.target()).insert(share.amount(), simulate));
share.moved();  share.movedThrough(net);
```
```java
public final class EnergyShare {
    private final long offered;
    private final int turn;
    private final boolean simulate;
    private long[] limit = new long[4], rest = new long[4];
    private int[] routeNetwork = new int[4], routeBefore = new int[4], priority = new int[8], targetRoute = new int[8];
    private int networks, routes, targets;
    private int[] order;
    private int first, last, pass, step, current = -1;
    private long left, share, amount;

    /** The offer is cut to what the first network may still carry. Without that, the first target would get an unfair share. */
    public EnergyShare(long amount, long startLeft, int turn, boolean simulate) {
        offered = left = Math.max(0, Math.min(amount, startLeft));
        this.turn = turn;
        this.simulate = simulate;
        limit[0] = rest[0] = Math.max(0, startLeft);
        routeBefore[0] = -1;
        networks = routes = 1;
    }

    public int addNetwork(long limitLeft) {
        if (networks == limit.length) {
            limit = Arrays.copyOf(limit, 2 * networks);
            rest = Arrays.copyOf(rest, 2 * networks);
        }
        limit[networks] = rest[networks] = Math.max(0, limitLeft);
        return networks++;
    }

    public int addRoute(int network, int before) {
        if (network < 0 || network >= networks || before < 0 || before >= routes) throw new IllegalArgumentException("network " + network + ", before " + before);
        if (routes == routeNetwork.length) {
            routeNetwork = Arrays.copyOf(routeNetwork, 2 * routes);
            routeBefore = Arrays.copyOf(routeBefore, 2 * routes);
        }
        routeNetwork[routes] = network;
        routeBefore[routes] = before;
        return routes++;
    }

    public int addTarget(int priority, int route) {
        if (order != null || route < 0 || route >= routes) throw new IllegalArgumentException("route " + route);
        if (targets == targetRoute.length) {
            this.priority = Arrays.copyOf(this.priority, 2 * targets);
            targetRoute = Arrays.copyOf(targetRoute, 2 * targets);
        }
        this.priority[targets] = priority;
        targetRoute[targets] = route;
        return targets++;
    }

    public boolean next() {
        if (current >= 0) throw new IllegalStateException("accept was not called");
        if (order == null) {
            sort();
            group(0);
        }
        while (left > 0 && first < targets) {
            int count = last - first;
            if (step == count) {
                step = 0;
                if (++pass == 2) group(last);
                else share = left;
                continue;
            }
            int target = order[first + (turn % count + step++) % count];
            long most = Math.min(share, left);
            for (int r = targetRoute[target]; r >= 0; r = routeBefore[r]) most = Math.min(most, rest[routeNetwork[r]]);
            if (most <= 0) continue;
            current = target;
            amount = most;
            return true;
        }
        return false;
    }

    public int target() { return current; }
    public long amount() { return amount; }

    public void accept(long moved) {
        if (current < 0) throw new IllegalStateException("next was not called");
        moved = Math.clamp(moved, 0, amount);
        left -= moved;
        int from = targetRoute[current];
        for (int r = from; r >= 0; r = routeBefore[r]) if (!passed(from, r)) rest[routeNetwork[r]] -= moved;
        current = -1;
    }

    private boolean passed(int from, int until) {
        for (int r = from; r != until; r = routeBefore[r]) if (routeNetwork[r] == routeNetwork[until]) return true;
        return false;
    }

    public long moved() { return offered - left; }
    public long movedThrough(int network) { return limit[network] - rest[network]; }

    /** Highest priority first, otherwise in the order they were added. */
    private void sort() {
        order = new int[targets];
        for (int i = 0; i < targets; i++) {
            int at = i;
            for (; at > 0 && priority[order[at - 1]] < priority[i]; at--) order[at] = order[at - 1];
            order[at] = i;
        }
    }

    private void group(int from) {
        first = last = from;
        while (last < targets && priority[order[last]] == priority[order[from]]) last++;
        step = 0;
        pass = simulate ? 1 : 0;      // a simulation needs only the second pass, or room would count twice
        share = simulate || last == first ? left : Math.max(1, left / (last - first));
    }
}
```
`turn` must not be negative.

## 1.4 Test cases as text
`vectors/share.txt`, one case per line; `#` starts a comment. The fields are separated by `|`:
1. amount, start limit, turn, `real` or `simulate`
2. limits of networks 1, 2, ..
3. routes 1, 2, .. as `network:before`
4. targets as `priority:route:room`. In a real run, the room shrinks by what was taken
5. expected calls as `target:asked>taken`
6. total moved
7. moved through each network, starting with network 0

These lines came out of the source above:
```
200000 8000 0 real | | | 0:0:99999 0:0:99999 0:0:99999 0:0:99999 | 0:2000>2000 1:2000>2000 2:2000>2000 3:2000>2000 | 8000 | 8000
5 8000 1 real | | | 0:0:99 0:0:99 0:0:99 0:0:99 | 1:1>1 2:1>1 3:1>1 0:1>1 1:1>1 | 5 | 5
1000 8000 0 real | | | 0:0:9999 5:0:600 | 1:1000>600 1:400>0 0:400>400 | 1000 | 1000
100000 128000 0 real | 8000 | 1:0 | 0:1:500000 | 0:8000>8000 | 8000 | 8000 8000
1000 8000 1 simulate | | | 0:0:300 0:0:300 0:0:9999 | 1:1000>300 2:700>700 | 1000 | 1000
1000 8000 0 real | 300 | 1:0 0:1 | 0:1:9999 0:2:9999 | 0:300>300 | 300 | 300 300
```
Line 1 guards the equal split. Add cases for no targets, a start limit of 0 and amounts above an int.

## 1.5 What moves and what stays
| Into the library | Stays in `PipeNetworks` / `Conduit` |
|---|---|
| Equal shares, priorities, turn | Finding connected conduits (shared with items, fluids, redstone) |
| Limits on every network of a route | Colours, side settings, redstone control, one-way taps |
| Allowance per tick | Links to far blocks, unloaded chunks, cache and invalidation |
| Safe move between two ports | `owner()`: one entry per block or structure. The `busy` flag |

## 1.6 Porting to Rust and Corestone
Suggested crate: `crates/energy`, no dependencies; `sim` may depend on it.

| Java | Rust |
|---|---|
| `long` amounts | `i64`, `debug_assert!(>= 0)` |
| `EnergyBuffer` | `struct EnergyBuffer { capacity: i64, stored: i64 }` with `insert(&mut self, ..)` and so on |
| `TickLimit` | `struct TickLimit { tick: i64, used: i64 }` |
| `EnergyShare`, grown arrays | `struct EnergyShare` with `Vec<i64>` and `Vec<usize>`; "before" is `Option<usize>` |
| `new EnergyShare(amount, startLeft, ..)` | `EnergyShare::new(amount, start_left, ..)`, with the same cut inside |
| `next()`, `target()`, `amount()` | `fn next(&mut self) -> Option<Offer>`, `struct Offer { target: usize, amount: i64 }` |
| `accept(long)` | `fn accept(&mut self, moved: i64)` |
| `EnergyPort` | A trait for plain buffers only. Conduits and machines become functions on the world: `fn insert(world: &mut World, target: PortId, amount: i64, simulate: bool) -> i64` |
| `Transfer.move` | **Do not translate it with two `&mut` ports.** A conduit and its source both change the same world. Do three calls with ids: simulate taking, insert, take what was accepted |

`EnergyShare` holds only numbers, so the Rust loop can borrow the world mutably for each target.

**Corestone today**
- It has no power system for mods. `docs/porting-from-neoforge.md` lists `IEnergyStorage` as missing. The library would work, but the conduit layer has to wait.
- Its mod guide describes no nested jars and says there are no optional dependencies. There the library must become its own Corestone mod, named in `depends`, or part of the engine.
- Farwritten's optional link to Aetherworks needs another solution there too.

---

# 2. The NeoForge side

## 2.1 Capabilities (new package `com.aetherworks.energy`)
```java
public final class CoreEnergy {
    private static final ResourceLocation ID = ResourceLocation.parse(EnergyPort.ID);
    public static final BlockCapability<EnergyPort, @Nullable Direction> BLOCK = BlockCapability.createSided(ID, EnergyPort.class);
    public static final ItemCapability<EnergyPort, @Nullable Void> ITEM = ItemCapability.createVoid(ID, EnergyPort.class);

    /** Blocks that stand for another block may pass on requests for power, as they may for FE. */
    public static void register(IEventBus modBus) {
        modBus.addListener(EventPriority.HIGH, (RegisterCapabilitiesEvent event) -> event.setProxyable(BLOCK));
    }
}
```
```java
/** The aether in an item, kept in the component "stored_aether". Same arithmetic as ComponentEnergyStorage today. */
public class ItemCharge implements EnergyPort {
    protected final ItemStack stack;
    protected final int capacity, rate;

    public ItemCharge(ItemStack stack, int capacity, int rate) { .. }

    @Override public long insert(long amount, boolean simulate) {
        if (!canInsert() || amount <= 0) return 0;
        long stored = stored(), moved = Math.min(capacity - stored, Math.min(rate, amount));
        if (moved > 0 && !simulate) set(stored + moved);
        return moved;
    }
    @Override public long extract(long amount, boolean simulate) {
        if (!canExtract() || amount <= 0) return 0;
        long stored = stored(), moved = Math.min(stored, amount);
        if (moved > 0 && !simulate) set(stored - moved);
        return moved;
    }
    private void set(long amount) { stack.set(EquipmentContent.STORED_AETHER.get(), (int) amount); }

    @Override public long stored() { return Math.clamp(stack.getOrDefault(EquipmentContent.STORED_AETHER.get(), 0), 0, capacity); }
    @Override public long capacity() { return capacity; }
    @Override public boolean canInsert() { return rate > 0; }
    @Override public boolean canExtract() { return capacity > 0; }
}
```
Farwritten has its own `com.farwritten.pipe.CoreEnergy` with the same content. NeoForge returns the same two capability objects. Marking them proxyable twice is allowed; calling `setNonProxyable` anywhere would throw.

## 2.2 The bridge (only `com.aetherworks.compat.fe`)
```java
public final class FeBridge {
    public static void register(IEventBus modBus) { modBus.addListener(EventPriority.LOWEST, FeBridge::capabilities); }

    static boolean on() { return !AetherConfig.SERVER_SPEC.isLoaded() || AetherConfig.FE_BRIDGE.get(); }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        var feBlock = Capabilities.EnergyStorage.BLOCK;
        var feItem = Capabilities.EnergyStorage.ITEM;
        // All four lists first, because registering changes the answers.
        Block[] ceBlocks = blocks(b -> event.isBlockRegistered(CoreEnergy.BLOCK, b) && !event.isBlockRegistered(feBlock, b));
        Block[] feBlocks = blocks(b -> event.isBlockRegistered(feBlock, b) && !event.isBlockRegistered(CoreEnergy.BLOCK, b));
        Item[] ceItems = items(i -> event.isItemRegistered(CoreEnergy.ITEM, i) && !event.isItemRegistered(feItem, i));
        Item[] feItems = items(i -> event.isItemRegistered(feItem, i) && !event.isItemRegistered(CoreEnergy.ITEM, i));
        // An empty list is an error for NeoForge.
        if (ceBlocks.length > 0) event.registerBlock(feBlock, (level, pos, state, be, side) -> on() ? toFe(level.getCapability(CoreEnergy.BLOCK, pos, state, be, side)) : null, ceBlocks);
        if (feBlocks.length > 0) event.registerBlock(CoreEnergy.BLOCK, (level, pos, state, be, side) -> on() ? toCe(level.getCapability(feBlock, pos, state, be, side)) : null, feBlocks);
        if (ceItems.length > 0) event.registerItem(feItem, (stack, context) -> on() ? toFe(stack.getCapability(CoreEnergy.ITEM)) : null, ceItems);
        if (feItems.length > 0) event.registerItem(CoreEnergy.ITEM, (stack, context) -> on() ? toCe(stack.getCapability(feItem)) : null, feItems);
    }

    private static Block[] blocks(Predicate<Block> which) { return BuiltInRegistries.BLOCK.stream().filter(which).toArray(Block[]::new); }
    private static Item[] items(Predicate<Item> which) { return BuiltInRegistries.ITEM.stream().filter(which).toArray(Item[]::new); }

    @Nullable static IEnergyStorage toFe(@Nullable EnergyPort port) {
        return port == null ? null : port instanceof CeFromFe(var storage) ? storage : new FeFromCe(port);
    }
    @Nullable static EnergyPort toCe(@Nullable IEnergyStorage storage) {
        return storage == null ? null : storage instanceof FeFromCe(var port) ? port : new CeFromFe(storage);
    }
}

/** What mods that use FE see of something that holds aether. */
record FeFromCe(EnergyPort port) implements IEnergyStorage {
    @Override public int receiveEnergy(int amount, boolean simulate) { return amount <= 0 || !FeBridge.on() ? 0 : (int) port.insert(amount, simulate); }
    @Override public int extractEnergy(int amount, boolean simulate) { return amount <= 0 || !FeBridge.on() ? 0 : (int) port.extract(amount, simulate); }
    @Override public int getEnergyStored() { return FeBridge.on() ? shown(port.stored(), port.capacity()) : 0; }
    @Override public int getMaxEnergyStored() { return FeBridge.on() ? (int) Math.min(Integer.MAX_VALUE, port.capacity()) : 0; }
    @Override public boolean canExtract() { return FeBridge.on() && port.canExtract(); }
    @Override public boolean canReceive() { return FeBridge.on() && port.canInsert(); }
    // static int shown(long stored, long capacity): moved here unchanged from BatteryVaultBlockEntity
}

/** What Aetherworks sees of something that uses FE. Never believes that more was moved than was asked for. */
record CeFromFe(IEnergyStorage storage) implements EnergyPort {
    @Override public long insert(long amount, boolean simulate) {
        if (amount <= 0 || !FeBridge.on()) return 0;          // Math.clamp throws if asked is negative
        int asked = (int) Math.min(amount, Integer.MAX_VALUE);
        return Math.clamp(storage.receiveEnergy(asked, simulate), 0, asked);
    }
    // extract: the same with extractEnergy
    @Override public long stored() { return FeBridge.on() ? Math.max(0, storage.getEnergyStored()) : 0; }
    @Override public long capacity() { return FeBridge.on() ? Math.max(0, storage.getMaxEnergyStored()) : 0; }
    @Override public boolean canInsert() { return FeBridge.on() && storage.canReceive(); }
    @Override public boolean canExtract() { return FeBridge.on() && storage.canExtract(); }
}
```
All other code asks only for `CoreEnergy`. Conduits, machines, ports, the Everwell and item charging therefore reach FE blocks with no special case.

**Blocks that pass on another block's capabilities ("remote access")**

| How such a mod registers | Result |
|---|---|
| All proxyable capabilities, as NeoForge advises | It passes on CE and FE by itself. The bridge leaves it alone |
| Only FE, before our `LOWEST` listener | The bridge adds CE |
| Only FE, in the `LOWEST` phase after Aetherworks | **Conduits do not connect.** A known limit; the Modular Arms code registers in the normal phase |

## 2.3 Dangers
| Danger | Why it is safe |
|---|---|
| A block offers CE and FE itself | The bridge touches only blocks with exactly one. Our code uses CE only, FE mods use FE only |
| Counted twice in one network | `owner()` works by position, not by capability |
| A side limit used twice (Everwell, terminal, conduit) | Limits live in the block. The FE wrapper calls the same port |
| Wrapper around a wrapper | `toFe` and `toCe` unwrap, and no block gets both wrappers |
| Circles through FE cables | The conduit network is `busy` and takes 0, as today |
| A second bridge in another mod | It sees both capabilities registered and does nothing |
| Rounding | 1:1 whole numbers |

One risk stays as it is today: an FE source that gives less than it promised in the simulation would create the difference. Modular Arms generators keep their promise.

## 2.4 Off switch
`AetherConfig.FE_BRIDGE`: server setting `feBridge` in "features", default on, no `worldRestart`. The wrappers read it live.
```java
FE_BRIDGE = s.comment("Machines, batteries and items of other mods that use FE can trade it with aether, one for one.").translation(key("feBridge")).define("feBridge", true);
```
In `MachineData`: `option(add, "feBridge", "Connect to FE machines", "Machines, batteries and items of other mods that use FE can trade it with aether, one for one. After changing this, open the world again.");`

Flow through conduits changes at once. Reopening the world is needed because conduit arms do not look again by themselves, and other mods may remember that nothing was there. When off, Modular Arms generators, panels, batteries, Vault and Void Miner no longer connect. Aetherworks alone is unaffected.

---

# 3. Changes

## 3.1 Shared signatures
Method names stay; only types change. Replace `receiveEnergy`→`insert`, `extractEnergy`→`extract`, `getEnergyStored`→`stored`, `getMaxEnergyStored`→`capacity`, `canReceive`→`canInsert`. `canExtract` keeps its name.

**Never cast a `long` amount straight to `int`.** Return 0 for amounts of 0 or less, then use `(int) Math.min(amount, Integer.MAX_VALUE)`.
```java
// MachineEnergy: int API unchanged (capacity, stored, set, add, take), holds a EnergyBuffer
public EnergyPort view(boolean receive, boolean extract);
public void give(EnergyPort target, int max);   // if canInsert: insert min(max, stored), then take what was accepted
// PipeNetworks
static long powerLimit(NetworkNode node);
public static long insertEnergy(NetworkNode start, long amount, @Nullable Place except, int channel, boolean simulate);
// Conduit, PipeBlockEntity, MachineBlockEntity
@Nullable public EnergyPort energyView(@Nullable Direction side);
// StructureController (default null), StructureAccess, PortBlockEntity
@Nullable EnergyPort energy(PortMode mode, @Nullable Direction side);
@Nullable static EnergyPort energy(StructureController controller, @Nullable EnergyPort to);
@Nullable public EnergyPort energy(@Nullable Direction side);
// HeartBlockEntity, EverwellBlockEntity, ArchiveBlockEntity
public EnergyPort energy();
public EnergyPort energy(@Nullable Direction from);
public static final EnergyPort NO_ENERGY = EnergyPort.NONE;
```

## 3.2 Work packages
**A and B run in order. C, D, E and F touch separate files and can run in parallel. Then G, H, I.** Between B and the end of F the tree does not compile; use `tools/check.sh <path>` to see only your own errors.

**A. Library** – the whole `CoreEnergy` folder with its tests.

**B. Foundation** – Aetherworks `settings.gradle` and `build.gradle`; new `energy/CoreEnergy` and `energy/ItemCharge`; `machine/MachineEnergy`; `structure/StructureController`; `config/AetherConfig` (`FE_BRIDGE`); `CoreEnergy.register(modBus)` in `Aetherworks.java`.

**C. Network** – `network/`
| File | Change |
|---|---|
| `PipeNetworks` | `Network.used/usedAt` → one `TickLimit power`. `insertEnergy` as below. Remove `Found` |
| `Conduit` | `extractPower` keeps its order (simulate, insert, take) with `long`; `energyView` |
| `PipeBlockEntity` | Type of `energyView` |
| `PipeKind` | `canServe` asks `CoreEnergy.BLOCK`. Correct the comment "which is the same thing as FE" |

```java
// in Network
private final TickLimit power = new TickLimit();
private long powerLeft(int time) { return power.left(time, (long) CONDUIT_LIMIT * tier.speed); }

/** A network and the colour in which power entered it. Its place in the list is the number of its route. */
private record Reached(Network network, int channel) {}

public static long insertEnergy(NetworkNode start, long amount, @Nullable Place except, int channel, boolean simulate) {
    Network first = idle(start);
    if (first == null || amount <= 0) return 0;
    Spot from = owner(except);
    int time = now(start);
    long room = first.powerLeft(time);
    if (room <= 0) return 0;
    // Network 0 and route 0 are where the power enters. The offer is cut to the room there.
    var share = new EnergyShare(amount, room, first.next, simulate);
    List<Reached> reached = new ArrayList<>(List.of(new Reached(first, channel)));
    List<Network> networks = new ArrayList<>(List.of(first));
    List<EnergyPort> ports = new ArrayList<>();
    first.busy = true;
    try {
        // One entry for each block, so touching a machine twice does not give it two shares.
        Set<Spot> found = new HashSet<>();
        for (int n = 0; n < reached.size(); n++) {
            Reached now = reached.get(n);
            for (var end : now.network.endpoints) {
                if (!end.serves(now.channel)) continue;
                Spot owner = owner(end.target());
                if (found.contains(owner)) continue;
                EnergyPort target = handler(end, CoreEnergy.BLOCK, from);
                if (target == null || !target.canInsert()) continue;
                NetworkNode next = nodeAt(end.target(), PipeKind.POWER);
                if (next == null) {
                    found.add(owner);
                    ports.add(target);
                    share.addTarget(end.node().priority(end.side()), n);
                    continue;
                }
                Direction side = end.target().face();
                if (next.isRemoved() || !next.accepts(side) || !next.active(side)) continue;
                Reached further = new Reached(get(next), next.channel(side));
                int id = networks.indexOf(further.network);
                // Already searched in this colour, or in use by something else that is still running.
                if (reached.contains(further) || further.network.busy && id < 0) continue;
                if (id < 0) {
                    id = share.addNetwork(further.network.powerLeft(time));
                    networks.add(further.network);
                    further.network.busy = true;
                }
                share.addRoute(id, n);
                reached.add(further);
            }
        }
        if (ports.isEmpty()) return 0;
        while (share.next()) share.accept(ports.get(share.target()).insert(share.amount(), simulate));
        if (!simulate) {
            first.next = first.next == Integer.MAX_VALUE ? 0 : first.next + 1;
            for (int i = 0; i < networks.size(); i++) networks.get(i).power.use(time, share.movedThrough(i));
        }
        return share.moved();
    } finally {
        for (Network network : networks) network.busy = false;
    }
}
```
Keep `Network` without its own `equals`; the list lookups need identity.

**D. Machines, items, archive**
| File | Change |
|---|---|
| `machine/MachineBlockEntity` | Views, `conductingView` included; the battery's item charging (1000) and `pushEnergyTo` use `energy.give`; battery slot and `isFull` ask `CoreEnergy.ITEM` |
| `registry/ModContent`, `multiblock/ForgeContent` | Register `CoreEnergy.BLOCK` |
| `equipment/EquipmentContent`, `oil/OilContent` | `new ItemCharge(stack, CAPACITY, CHARGE_RATE)` |
| `equipment/ascendant/{AscendantContent,Charge}` | `Charge.Storage extends ItemCharge`, same three overrides (`stored`, `canInsert`, `canExtract`) |
| `archive/{ArchiveContent, craft/CraftContent, menu/DeskContent}` | Register `CoreEnergy.BLOCK`, and `ITEM` for the Pocket Archive |
| `archive/block/{ArchiveBlockEntity,HeartBlockEntity,HeartMenu}` | Types; `HeartMenu:63` uses `stored()` |

**E. Structures**
| File | Change |
|---|---|
| `structure/{PortBlockEntity,StructureAccess,StructureContent}` | Types, registration |
| `vault/BatteryVaultBlockEntity` | `long` port with true amounts. `capacity()` of the port is `max(capacity(), stored)`. `shown` moves to the bridge |
| `vault/VaultPortBlockEntity` | `in`, `out`, `countedAt` → two `TickLimit`; `push` uses `Transfer.move(from, to, TERMINAL_LIMIT)` after its null checks |
| `vault/VaultContent`, `everwell/EverwellContent` | Registration |
| `everwell/EverwellBlockEntity` | `used[]`, `usedAt` → six `TickLimit`; port type. `giving` and `pausedUntil` stay |
| `chamber/NodeChamberBlockEntity`, `oil/OilPlantBlockEntity`, `plant/OrePlantBlockEntity`, `reactor/ReactorBlockEntity` | Type of `energy(..)` |

**F. Bridge and texts** – new `compat/fe/*`; `FeBridge.register(modBus)` in `Aetherworks.java`; `datagen/{MachineData,FluidData,GuideData,ModularArmsData}`. Run `runData` once everything compiles, with nobody else editing. It also rewrites the output of the journal and node effects; look through that difference.

| Key | New text |
|---|---|
| `conduit.aetherworks.power.tooltip` | Carries aether between machines, and to machines of other mods that use FE |
| `guide...pipes.conduit` | Carries up to %s aether each tick and shares it evenly between sides of the same priority. Machines that use FE can be connected too: 1 aether is worth 1 FE. |
| `guide...modular_arms.power_text` | Its generators, solar panels and batteries use FE. Conduits connect to them and trade 1 FE for 1 aether. |
| `manual.aetherworks.power.1` | 1 FE is worth 1 aether. Put an Aether Conduit against a Fuel Generator or Solar Panel to carry its power to your machines. |

`manual...power.2` is already correct. `quests/plan.py:44` and `quests/PLAN.md:114` have the same wrong sentence; skip them if the quests are removed in 1.1.

**G. Tests** – `gametest/*`, see part 4.

**H. Guards and release** – `checkPowerBoundary` and `checkJar` (4.3), changelog. `mod_version` is already 1.1.0.

**I. Farwritten 0.1.2**, after the Aetherworks jar is built

*Step I-1, only build and tests:*
- Change `settings.gradle` and `build.gradle` (see 1.1).
- In `libs/`, **replace** `aetherworks-1.0.1.jar` with 1.1.0. The pattern would load both.
- In `PipeTestsConduits`, rename the calls on `energyView(null)`, and nothing else.
- Run `tools/gametest.sh aetherworks` with the main code of 0.1.1 unchanged. This shows that the old Farwritten works with the new Aetherworks. Add the tests from 4.2 "Old Farwritten" first.

*Step I-2, the change itself:*
| File | Change |
|---|---|
| `neoforge.mods.toml` | Optional `aetherworks` range `[1.1.0,)`, so an old version gives a clear message |
| New `pipe/CoreEnergy` | The two capabilities and `register(modBus)`, called from `PipeContent.register` |
| `pipe/FrameHandlers` | A CE wrapper beside the FE one. Both use `Goods.ENERGY`, so they **share one limit** |
| `compat/aetherworks/AetherPower` | `CoreEnergy.ITEM`, amounts as `long`. Keep the rule that an always full item can pay. Correct the comment "works with every version" |
| `gametest/{PipeTestBlocks,PipeTests,PipeTestsConduits,PortalTests}` | Adapt, add CE cases |
| `gradle.properties` | `mod_version=0.1.2` |

`Wrapper.move` works with `int`, so the CE wrapper cuts the amount first:
```java
@Override public long insert(long amount, boolean simulate) {
    if (amount <= 0) return 0;
    int asked = (int) Math.min(amount, Integer.MAX_VALUE);
    return far(0, h -> move(true, 0, asked, simulate, n -> (int) h.insert(n, simulate)));
}
```
Frames keep FE on purpose: they pass on pipes of any mod, with or without Aetherworks. As they register both kinds, the bridge leaves them alone.

## 3.3 Must not change
- **NBT:** `Energy` (int), `Stored` (long), `Conduits`, `Output`, `LiquidAether`.
- **Components:** `aetherworks:stored_aether` (int), `aetherworks:stored_energy` (long), `aetherworks:everwell_output`.
- **Numbers:** `CONDUIT_LIMIT` 8000 × 1/4/16, `TERMINAL_LIMIT` 50,000, all capacities and rates.
- **API:** `ConduitLinks` stays as it is.

---

# 4. Tests

## 4.1 Library (plain Java)
- `EnergyBufferTest`, `TickLimitTest`, `TransferTest`: limits, negative amounts, simulate changes nothing, new tick, amounts above an int.
- `EnergyShareTest`: every line of `vectors/share.txt`.
- `EnergyShareRandomTest`: fixed seeds against a small, plain copy of the old algorithm. A good part of the offers must be **above the limit** (200,000 and the largest int). Also: moved ≤ offered, no network over its limit, no target asked for more than its share.
- `LibraryRulesTest`: scans the sources. Only `java.util` imports; no non-final static fields, reflection, `System.`, `float` or `double`.

## 4.2 Game tests
**Existing:** switch Archive, Ascendant, Chamber, Combat, ConduitLink, Conduit, Craft, Desk, Everwell, Forge, Machine, ModularArms, Oil, Pipe, Power, Reactor, Structure, TestPlant and Vault to CE where they use energy, with `L` on expected numbers. Expected amounts must stay the same: that is the proof that balance did not move. The `shown` check in `VaultTests` (line 523) moves to the bridge tests.

**New in `ConduitTests`:** one basic conduit with four empty batteries gets an offer of 200,000. Each battery gets 2000.

**New `FeBridgeTests`** with stand-in blocks `FeTestBlocks` (an `@EventBusSubscriber`, as in Farwritten's `PipeTestBlocks`). Only these two files may use FE:
1. FE source → conduit → battery, and battery → FE consumer. The sum stays the same every tick.
2. For each of our blocks and items, FE is there exactly when CE is, on every side, including a closed side.
3. A block with CE and FE on one store gets 1000 once, and both views are its own.
4. A ring of conduits and a careless FE pipe ends and creates nothing.
5. An FE item is charged in the Aether Battery. A staff is charged through FE. An everfull item gives nothing.
6. A `BlockCapabilityCache` for FE at a port turns null when the structure breaks.
7. FE answers that are too large or negative are clamped. **Requests of 0 or less return 0 in both wrappers and do not throw.** A vault above an int is shown correctly.
8. `CoreEnergy.BLOCK.isProxyable()` is true.
9. The switch, in its own `batch`, restored in the end even after a failure: FE is gone both ways, a kept wrapper gives 0, CE still flows.

**New `SaveFormatTests`:** the keys and types from 3.3, and loading a tag written the 1.0.1 way.

**Old Farwritten (step I-1):** a conduit beside a frame feeds an FE machine beyond it. A portable portal is paid from a staff and from an everfull item.

**Farwritten 0.1.2:** CE through a frame both ways; CE and FE together do not exceed one frame limit; one offer above an int.

## 4.3 Checks that fail the build
The library has no dependencies, so an import of game code does not compile there. For Aetherworks:
```groovy
def checkPowerBoundary = tasks.register('checkPowerBoundary') {
    def sources = fileTree('src/main/java') {
        include '**/*.java'
        exclude 'com/aetherworks/compat/fe/**', 'com/aetherworks/gametest/Fe*.java'
    }
    def stamp = layout.buildDirectory.file('check/power-boundary.txt')
    inputs.files sources
    outputs.file stamp
    doLast {
        def bad = sources.files.findAll { it.getText('UTF-8') =~ /net\.neoforged\.neoforge\.energy|EnergyStorage/ }
        if (bad) throw new GradleException('FE belongs in compat/fe only: ' + bad*.name.join(', '))
        stamp.get().asFile.text = 'ok'
    }
}
tasks.named('compileJava') { dependsOn checkPowerBoundary }   // add in package H, or it blocks C to F

def checkJar = tasks.register('checkJar') {
    def jarFile = tasks.named('jar', Jar).flatMap { it.archiveFile }
    def stamp = layout.buildDirectory.file('check/jar.txt')
    inputs.file jarFile
    outputs.file stamp
    doLast {
        def names = new java.util.zip.ZipFile(jarFile.get().asFile).withCloseable { z -> Collections.list(z.entries())*.name }
        if (names.count { it ==~ /META-INF\/jarjar\/.*coreenergy.*\.jar/ } != 1) throw new GradleException('The jar must hold the library exactly once')
        if (names.any { it.startsWith('com/coreenergy/') || it.contains('/gametest/') }) throw new GradleException('Loose library or test classes in the jar')
        stamp.get().asFile.text = 'ok'
    }
}
tasks.named('assemble') { dependsOn checkJar }
```
Give Farwritten the same `checkJar`.

## 4.4 Before release
1. Aetherworks: `tools/gametest.sh none`, `core`, `all`.
2. Farwritten 0.1.2: `tools/gesttest.sh` does not exist; use `tools/gametest.sh none`, `aetherworks`, `aetherworks,portals`. The second loads the real Aetherworks jar with its nested library.
3. Start a NeoForge server with **finished jars** in `mods`: both new ones, each new one alone, and **Farwritten 0.1.1 with Aetherworks 1.1.0**. Only this tests the choice between nested copies.
4. Open a copy of an existing world. Compare the aether in a battery, a giant battery, the Heart and a staff with the old version.

---

# Choices to confirm
- **Core Energy or Core Energy** (see "Before you start"). This one blocks package A.
- **`long` instead of `int`:** needed for giant batteries and later growth. The cost is the `L` in the tests.
- **A folder beside both mods:** neither mod builds without it.
- **Farwritten 0.1.2 needs Aetherworks 1.1.0 or newer** if Aetherworks is installed.

# What became of the criticism

| # | Result |
|---|---|
| 1. Equal split | **Confirmed.** 200,000 into four targets gave `[8000, 0, 0, 0]`. Fixed inside the library instead of by a rule for callers: the constructor now takes the limit of the first network, so no port can forget it |
| 2. Name | **Accepted as an open question**, not as a decision. The note's author is not established, so the relayed request stands until the user answers |
| 3. Mods that forward capabilities | **Confirmed.** CE is now proxyable, and the remaining gap is written down. I put this in `CoreEnergy`, not in the bridge, because it also holds with the bridge off or with Farwritten alone |
| 4. `Transfer` in Rust | **Confirmed.** Kept in Java, replaced by three steps with ids in Rust |
| 5. Old Farwritten untested | **Confirmed.** Step I-1 and a server start cover it. The old test sources need the small rename, because `energyView` returns a new type |
| 6. Outdated project state | **Confirmed**, and stronger than stated: the files are being edited right now |
| 7. Guard in `CeFromFe` | **Confirmed.** `Math.clamp(3, 0, -1)` throws |
| 8. `int` in frames | **Confirmed.** The cut is in the code above and in the general rule in 3.1 |
| 9. Conduits look connected | **Confirmed.** Text changed. Only looks are stale; flow stops at once, because each delivery asks again |
| 10. Corestone packaging | **Confirmed** in `docs/modding.md` |

**Rejected parts, with reasons**
- **From 1: a rule in the Javadoc and in package C that the caller must cut the offer.** Every port would have to remember it, and it is easy to miss, as the first design showed.
- **From 3: "otherwise, correct the claim" as an alternative.** Both are needed. Marking CE as proxyable does not help with a mod that forwards only FE in the last phase.

**My own additions:** the toolchain plugin for the library (as in both mods), two compiler warnings switched off that test libraries can trigger (as in Corestone), the text format for test cases, and the code of `insertEnergy` and `checkJar`. `checkJar` and the other Gradle parts have not been run.