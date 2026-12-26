package com.aetherworks.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.structure.StructureIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Where the arenas are and what they are made of. The blocks come from the template that tools/structures/finale.py writes. */
public final class CrucibleArena {
    public static final int SPACING = 1024, RADIUS = 30;
    /** Height of the floor blocks. */
    public static final int FLOOR = 64;
    /** Higher, lower or further out than this one is outside, and is brought back. */
    public static final int CEILING = FLOOR + 45, DEPTH = FLOOR - 12, OUTSIDE = 42;
    /** Between these distances from the middle the floor can fall. What lies further in or out always stays. */
    public static final double SEGMENT_START = 9.5, SEGMENT_END = 24.5;
    public static final int SEGMENTS = 12;
    /** Seen from the middle of the floor. */
    public static final List<BlockPos> VALVES = List.of(new BlockPos(0, 1, -27), new BlockPos(27, 1, 0), new BlockPos(0, 1, 27), new BlockPos(-27, 1, 0));
    public static final BlockPos GATE = new BlockPos(10, 1, 24);
    static final ResourceLocation TEMPLATE = Aetherworks.id("crucible_arena");

    private static final int ARRIVAL = 21, MIDDLE = 8, BLOCKS_PER_TICK = 700, MARGIN = 34, LOW = FLOOR - 20, HIGH = FLOOR + 32;
    private static final TicketType<ChunkPos> TICKET = TicketType.create("aetherworks_crucible", Comparator.comparingLong(ChunkPos::toLong));
    /** Reaches three chunks out from the middle, which is all of the arena. */
    private static final int TICKET_RADIUS = 5;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    @Nullable private static StructureTemplate read;
    private static Map<BlockPos, BlockState> plan = Map.of();

    // ---- Places ----

    public static BlockPos centre(int slot) {
        return new BlockPos(slot * SPACING + MIDDLE, FLOOR, MIDDLE);
    }

    /** The place whose arena is nearest. */
    public static int slot(Vec3 at) {
        return Math.max(0, Mth.floor((at.x - MIDDLE) / SPACING + 0.5));
    }

    public static AABB area(BlockPos centre) {
        return new AABB(centre).inflate(MARGIN, 0, MARGIN).setMinY(LOW).setMaxY(HIGH);
    }

    private static BoundingBox chunks(BlockPos centre) {
        return new BoundingBox(centre).inflatedBy(MARGIN, 0, MARGIN);
    }

    /** Whether somebody has fallen off, or flown away. */
    public static boolean isOutside(BlockPos centre, Vec3 at) {
        double x = at.x - centre.getX() - 0.5, z = at.z - centre.getZ() - 0.5;
        return at.y < DEPTH || at.y > CEILING || x * x + z * z > OUTSIDE * OUTSIDE;
    }

    /** Places side by side in the south, with a view of the middle. */
    static Vec3 arrival(BlockPos centre, int index) {
        float angle = (index % 2 == 0 ? 1 : -1) * ((index + 1) / 2) * 7f;
        return Vec3.atBottomCenterOf(centre.above()).add(Vec3.directionFromRotation(0, angle).scale(ARRIVAL));
    }

    /** Solid ground near the edge, as close as there is to where somebody went over it. The inner part of the floor never falls. */
    static Vec3 edge(ServerLevel level, BlockPos centre, Vec3 from) {
        Vec3 middle = Vec3.atBottomCenterOf(centre.above()), way = from.subtract(middle).multiply(1, 0, 1);
        float angle = way.lengthSqr() < 0.01 ? 0 : (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        for (int turn = 0; turn <= 180; turn += 10) for (int side = -1; side <= 1; side += 2) {
            Vec3 at = middle.add(Vec3.directionFromRotation(0, angle + side * turn).scale(RADIUS - 4));
            if (isFree(level, at)) return at;
        }
        return middle.add(Vec3.directionFromRotation(0, angle).scale(SEGMENT_START - 2.5));
    }

    private static boolean isFree(ServerLevel level, Vec3 at) {
        BlockPos feet = BlockPos.containing(at);
        return level.getBlockState(feet.below()).isCollisionShapeFullBlock(level, feet.below()) && level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir();
    }

    // ---- Segments ----

    /** Which part of the floor this is, or -1 for one that always stays. */
    public static int segment(int x, int z) {
        double far = Math.sqrt(x * x + z * z);
        if (far < SEGMENT_START || far > SEGMENT_END) return -1;
        return Mth.clamp((int) ((Mth.atan2(z, x) / Mth.TWO_PI + 0.5) * SEGMENTS), 0, SEGMENTS - 1);
    }

    /** What happens to a part of the floor. */
    public enum Floor { WHOLE, CRACKED, FALLEN }

    /** Changes every tile in the segments of a mask. Whoever is in the way of a tile that returns is set on top of it. */
    public static void set(ServerLevel level, BlockPos centre, int mask, Floor floor) {
        if (level.dimension() != CrucibleKeys.LEVEL) return;
        plan(level).forEach((at, state) -> {
            if (at.getY() != 0 || !(state.getBlock() instanceof CrucibleTileBlock)) return;
            int segment = segment(at.getX(), at.getZ());
            if (segment < 0 || (mask >> segment & 1) == 0) return;
            BlockPos pos = centre.offset(at);
            level.setBlock(pos, floor == Floor.FALLEN ? Blocks.AIR.defaultBlockState() : state.setValue(CrucibleTileBlock.CRACKED, floor == Floor.CRACKED), QUIET);
        });
        if (floor != Floor.WHOLE) return;
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(centre).inflate(RADIUS, 0, RADIUS), e -> !e.isSpectator() && !e.noPhysics)) {
            int segment = segment(e.getBlockX() - centre.getX(), e.getBlockZ() - centre.getZ());
            if (segment < 0 || (mask >> segment & 1) == 0) continue;
            e.teleportTo(e.getX(), centre.getY() + 1, e.getZ());
            e.resetFallDistance();
        }
    }

    // ---- Building ----

    /** Every block of the arena, seen from the middle of the floor, from the bottom up. Air is left out. */
    static Map<BlockPos, BlockState> plan(ServerLevel level) {
        StructureTemplate template = level.getStructureManager().getOrCreate(TEMPLATE);
        if (template == read) return plan;
        CompoundTag tag = template.save(new CompoundTag());
        List<BlockState> palette = tag.getList("palette", Tag.TAG_COMPOUND).stream().map(t -> NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), (CompoundTag) t)).toList();
        Map<BlockPos, BlockState> blocks = new TreeMap<>(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        // The floor is the layer with the most blocks.
        int[] layers = new int[Math.max(1, template.getSize().getY())];
        ListTag list = tag.getList("blocks", Tag.TAG_COMPOUND);
        for (Tag t : list) layers[((CompoundTag) t).getList("pos", Tag.TAG_INT).getInt(1)]++;
        int floor = 0;
        for (int y = 0; y < layers.length; y++) if (layers[y] > layers[floor]) floor = y;
        BlockPos middle = new BlockPos(template.getSize().getX() / 2, floor, template.getSize().getZ() / 2);
        for (Tag t : list) {
            ListTag at = ((CompoundTag) t).getList("pos", Tag.TAG_INT);
            BlockState state = palette.get(((CompoundTag) t).getInt("state"));
            if (!state.isAir()) blocks.put(new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2)).subtract(middle), state);
        }
        read = template;
        return plan = new LinkedHashMap<>(blocks);
    }

    static void hold(ServerLevel level, Fight fight) {
        if (fight.held) return;
        fight.held = true;
        ChunkPos pos = new ChunkPos(fight.centre());
        level.getChunkSource().addRegionTicket(TICKET, pos, TICKET_RADIUS, pos, true);
    }

    static void release(ServerLevel level, Fight fight) {
        if (!fight.held) return;
        fight.held = false;
        ChunkPos pos = new ChunkPos(fight.centre());
        level.getChunkSource().removeRegionTicket(TICKET, pos, TICKET_RADIUS, pos, true);
    }

    static boolean isReady(ServerLevel level, BlockPos centre) {
        return StructureIndex.isReady(level, chunks(centre));
    }

    /** Whether everything that moves in there is loaded and does move. Before that, nothing in the outer chunks would be found. */
    static boolean hasEntities(ServerLevel level, BlockPos centre) {
        BoundingBox box = chunks(centre);
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++)
            if (!level.areEntitiesLoaded(ChunkPos.asLong(x, z)) || !level.isPositionEntityTicking(new BlockPos(x << 4, FLOOR, z << 4))) return false;
        return true;
    }

    /** Places some more blocks. Returns true when all are there. */
    static boolean build(ServerLevel level, Fight fight) {
        Map<BlockPos, BlockState> plan = plan(level);
        if (fight.step >= plan.size()) return true;
        if (!isReady(level, fight.centre())) return false;
        plan.entrySet().stream().skip(fight.step).limit(BLOCKS_PER_TICK).forEach(e -> level.setBlock(fight.centre().offset(e.getKey()), e.getValue(), QUIET));
        fight.step = Math.min(plan.size(), fight.step + BLOCKS_PER_TICK);
        return fight.step >= plan.size();
    }

    /** Clears one more slice. Returns true when nothing is left. Things that hold items, such as the grave of another mod, drop them. */
    static boolean clear(ServerLevel level, Fight fight) {
        if (fight.step > MARGIN * 2) return true;
        if (!isReady(level, fight.centre())) return false;
        BlockPos centre = fight.centre();
        int x = centre.getX() - MARGIN + fight.step++;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = LOW; y <= HIGH; y++) for (int z = centre.getZ() - MARGIN; z <= centre.getZ() + MARGIN; z++) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (!state.isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), state.hasBlockEntity() ? Block.UPDATE_ALL : QUIET);
        }
        return fight.step > MARGIN * 2;
    }

    public static boolean isHere(@Nullable Level level) {
        return level != null && level.dimension() == CrucibleKeys.LEVEL;
    }

    private CrucibleArena() {}
}
