package com.aetherworks.tarnish.world;

import com.aetherworks.Aetherworks;
import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.tarnish.TarnishKeys;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * The Last Well: a round arena deep in the rock, and a stair that winds up from its corner to a small house on the
 * surface. A jigsaw could not make a shaft that is as long as the land is high, so this is a structure of its own.
 */
public final class LastWell extends Structure {
    public static final MapCodec<LastWell> CODEC = simpleCodec(LastWell::new);
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, Aetherworks.id("last_well"));
    public static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET, Aetherworks.id("last_well"));

    /** Size of the arena's template. */
    public static final int WIDTH = 41, HEIGHT = 24;
    /** Where the seal lies in the template: in the middle of the floor. The floor one walks on is at the same height. */
    public static final BlockPos SEAL = new BlockPos(20, 1, 20);
    /** Blocks from the seal to the wall. */
    public static final int RADIUS = 17;
    /** Middle of the stair in the arena's template. */
    static final int STAIR = 4;
    static final int SEGMENT = 8, LOWEST = 8, HEAD = 11;
    static final ResourceLocation ARENA_TEMPLATE = Aetherworks.id("last_well/arena"), SHAFT_TEMPLATE = Aetherworks.id("last_well/shaft"), HEAD_TEMPLATE = Aetherworks.id("last_well/head");

    public LastWell(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return TarnishWorld.LAST_WELL.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos stair = stair(context.chunkPos());
        int top = Math.max(TarnishWorld.SLUDGE_LEVEL, context.chunkGenerator().getBaseHeight(stair.getX(), stair.getZ(), Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState()) - 1);
        // On the highest pillars the house would not fit below the top of the world.
        int highest = context.heightAccessor().getMaxBuildHeight() - 16;
        int entrance = Math.min(top, highest);
        return Optional.of(new GenerationStub(stair.atY(entrance), builder -> build(builder, context.structureTemplateManager(), stair, entrance)));
    }

    private static BlockPos stair(ChunkPos chunk) {
        return chunk.getBlockAt(8, 0, 8);
    }

    /** The arena's lowest layer is as deep as whole segments of the stair allow. */
    static int bottom(int entrance) {
        return LOWEST + Math.floorMod(entrance - LOWEST - HEIGHT, SEGMENT);
    }

    static void build(StructurePiecesBuilder builder, StructureTemplateManager templates, BlockPos stair, int entrance) {
        int bottom = bottom(entrance);
        BlockPos corner = stair.offset(-STAIR, 0, -STAIR);
        builder.addPiece(new Piece(templates, ARENA_TEMPLATE, corner.atY(bottom)));
        for (int y = bottom + HEIGHT; y < entrance; y += SEGMENT) builder.addPiece(new Piece(templates, SHAFT_TEMPLATE, stair.offset(-2, 0, -2).atY(y)));
        builder.addPiece(new Piece(templates, HEAD_TEMPLATE, stair.offset(-HEAD / 2, 0, -HEAD / 2).atY(entrance)));
    }

    // ---- For the boss and the compass ----

    /** The seal of the well around this place, or null if there is no well here. Only looks at loaded chunks. */
    @Nullable
    public static BlockPos seal(ServerLevel level, BlockPos pos) {
        StructureStart start = start(level, pos);
        return start == null ? null : corner(start).offset(SEAL);
    }

    /** The whole arena around this place without the stair and the house above, or null. */
    @Nullable
    public static BoundingBox arena(ServerLevel level, BlockPos pos) {
        StructureStart start = start(level, pos);
        return start == null ? null : start.getPieces().getFirst().getBoundingBox();
    }

    private static BlockPos corner(StructureStart start) {
        BoundingBox box = start.getPieces().getFirst().getBoundingBox();
        return new BlockPos(box.minX(), box.minY(), box.minZ());
    }

    @Nullable
    private static StructureStart start(ServerLevel level, BlockPos pos) {
        Structure well = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(KEY);
        if (well == null || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return null;
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, well);
        return start.isValid() ? start : null;
    }

    /** The nearest entrance in reach, with an unknown height of 0. It follows from the seed alone. */
    @Nullable
    public static BlockPos nearest(ServerLevel level, BlockPos from, int chunks) {
        return level.structureManager().shouldGenerateStructures() ? planned(level, from, chunks) : null;
    }

    /** The same without asking whether this world has structures at all. */
    @Nullable
    public static BlockPos planned(ServerLevel level, BlockPos from, int chunks) {
        Holder<StructureSet> set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getHolder(SET).orElse(null);
        if (set == null || !(set.value().placement() instanceof RandomSpreadStructurePlacement spread)) return null;
        var state = level.getChunkSource().getGeneratorState();
        ChunkPos here = new ChunkPos(from);
        int regions = chunks / spread.spacing() + 1;
        BlockPos best = null;
        for (int x = -regions; x <= regions; x++) for (int z = -regions; z <= regions; z++) {
            ChunkPos chunk = spread.getPotentialStructureChunk(state.getLevelSeed(), here.x + x * spread.spacing(), here.z + z * spread.spacing());
            if (here.getChessboardDistance(chunk) > chunks || !spread.isStructureChunk(state, chunk.x, chunk.z)) continue;
            BlockPos at = stair(chunk);
            if (best == null || at.distSqr(from.atY(0)) < best.distSqr(from.atY(0))) best = at;
        }
        return best;
    }

    // ---- Pieces ----

    static final class Piece extends TemplateStructurePiece {
        private static final int DEEPEST_PILLAR = 24;

        Piece(StructureTemplateManager templates, ResourceLocation template, BlockPos pos) {
            super(TarnishWorld.LAST_WELL_PIECE.get(), 0, templates, template, template.toString(), settings(), pos);
        }

        Piece(StructureTemplateManager templates, CompoundTag tag) {
            super(TarnishWorld.LAST_WELL_PIECE.get(), tag, templates, id -> settings());
        }

        private static StructurePlaceSettings settings() {
            return new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
        }

        @Override
        protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {}

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pos) {
            super.postProcess(level, structures, generator, random, box, chunk, pos);
            if (templateName.equals(HEAD_TEMPLATE.toString())) support(level, box);
        }

        /** Pillars down to the ground below the house, and walls around the stair where it stands free. */
        private void support(WorldGenLevel level, BoundingBox box) {
            BlockState bricks = TarnishContent.TARNSTONE_BRICKS.get().defaultBlockState();
            for (int x = 0; x < HEAD; x++) for (int z = 0; z < HEAD; z++) {
                if (x > 2 && x < 8 && z > 2 && z < 8) continue;
                BlockPos.MutableBlockPos at = templatePosition.offset(x, -1, z).mutable();
                for (int i = 0; i < DEEPEST_PILLAR && box.isInside(at) && at.getY() > level.getMinBuildHeight(); i++, at.move(0, -1, 0)) {
                    BlockState there = level.getBlockState(at);
                    if (!there.isAir() && !there.is(TarnishContent.TARN_SLUDGE.get()) && !there.is(TarnishContent.SLUDGE_ICE.get())) break;
                    level.setBlock(at, bricks, Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
