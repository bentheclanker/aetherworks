package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.network.BundleLook;
import com.aetherworks.network.ConduitShape;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Draws all conduits in a block, or the block that a facade copies. The texture layout is described in tools/textures/fluids.py. */
final class ConduitModel implements IDynamicBakedModel {
    static final ResourceLocation LOADER = Aetherworks.id("conduits");
    private static final ChunkRenderTypeSet CUTOUT = ChunkRenderTypeSet.of(RenderType.cutout());
    private static final int WHITE = 0xFFFFFFFF, INSERT = 0xFFB9C2CC, EXTRACT = 0xFFF08A24, BOTH = 0xFFB05CE8;
    /** Arms are drawn in pieces of this length, that of the arm in the texture. */
    private static final double PIECE = 5;

    /** The same for every conduit block, except for the texture of its particles. */
    static final class Geometry implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, net.minecraft.client.resources.model.ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               net.minecraft.client.resources.model.ModelState state, ItemOverrides overrides) {
            Map<ResourceLocation, TextureAtlasSprite> found = new HashMap<>();
            ModBlocks.allConduits().forEach(b -> found.put(BuiltInRegistries.BLOCK.getKey(b), sprite(sprites, BuiltInRegistries.BLOCK.getKey(b).getPath())));
            return new ConduitModel(sprites.apply(context.getMaterial("particle")), found, sprite(sprites, "aether_conduit_glow"), sprite(sprites, "conduit_connector"));
        }

        private static TextureAtlasSprite sprite(Function<Material, TextureAtlasSprite> sprites, String name) {
            return sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, Aetherworks.id("block/" + name)));
        }
    }

    private final TextureAtlasSprite particle, glow, connector;
    private final Map<ResourceLocation, TextureAtlasSprite> sprites;

    private ConduitModel(TextureAtlasSprite particle, Map<ResourceLocation, TextureAtlasSprite> sprites, TextureAtlasSprite glow, TextureAtlasSprite connector) {
        this.particle = particle;
        this.sprites = sprites;
        this.glow = glow;
        this.connector = connector;
    }

    private TextureAtlasSprite sprite(PipeKind kind, ConduitTier tier) {
        return sprites.get(BuiltInRegistries.BLOCK.getKey(ModBlocks.conduit(kind, tier)));
    }

    @Nullable
    private static BlockState facade(ModelData data) {
        BundleLook look = data.get(BundleLook.PROPERTY);
        return look == null ? null : look.facade();
    }

    private static BakedModel modelOf(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType type) {
        BlockState facade = facade(data);
        if (facade != null) {
            BakedModel model = modelOf(facade);
            return type == null || model.getRenderTypes(facade, rand, ModelData.EMPTY).contains(type) ? model.getQuads(facade, side, rand, ModelData.EMPTY, type) : List.of();
        }
        BundleLook look = data.get(BundleLook.PROPERTY);
        if (look == null || side != null || type != null && type != RenderType.cutout()) return List.of();
        List<BakedQuad> quads = new ArrayList<>();
        for (BundleLook.Part part : look.parts()) draw(quads, part, look.alone());
        return quads;
    }

    private void draw(List<BakedQuad> quads, BundleLook.Part part, boolean alone) {
        TextureAtlasSprite sprite = sprite(part.kind(), part.tier());
        AABB core = ConduitShape.core(part.kind(), alone);
        for (Direction face : Direction.values()) quad(quads, core, face, sprite, 0, 0, 6, 6, Direction.UP, WHITE, false);
        // Power shows through the gaps in its cage.
        boolean lit = part.kind() == PipeKind.POWER;
        double inset = alone ? 0.5 : 0.3;
        if (lit) for (Direction face : Direction.values()) quad(quads, core.deflate(inset), face, glow, 0, 0, 5, 5, Direction.UP, WHITE, true);

        for (Direction side : Direction.values()) {
            if (!part.arm(side)) continue;
            AABB arm = ConduitShape.arm(part.kind(), alone, side);
            tube(quads, arm, side, sprite, 6, 4, false);
            boolean covered = BundleLook.has(part.ends() | part.plates(), side);
            if (!covered) quad(quads, arm, side, sprite, 10, 0, 14, 4, Direction.UP, WHITE, false);
            if (lit) tube(quads, arm.inflate(side.getStepX() == 0 ? -inset : 0, side.getStepY() == 0 ? -inset : 0, side.getStepZ() == 0 ? -inset : 0), side, glow, 0, 4, true);
            if (BundleLook.has(part.ends(), side)) {
                double wide = alone ? 0.5 : 0.3;
                AABB ring = widen(end(arm, side), side, wide);
                Mode mode = part.modes().get(side.ordinal());
                box(quads, ring, connector, 5, mode == Mode.BOTH ? BOTH : mode == Mode.EXTRACT ? EXTRACT : INSERT);
            }
            if (BundleLook.has(part.plates(), side)) box(quads, widen(ConduitShape.plate(part.kind(), side), side, 0.3), connector, 5, INSERT);
        }
    }

    /** Thicker, but not longer, so its sides do not flicker against those of the arm inside it. */
    private static AABB widen(AABB box, Direction side, double by) {
        return box.inflate(side.getStepX() == 0 ? by : 0, side.getStepY() == 0 ? by : 0, side.getStepZ() == 0 ? by : 0);
    }

    /** The outermost pixel of an arm. */
    private static AABB end(AABB arm, Direction side) {
        return switch (side) {
            case DOWN -> arm.setMaxY(1);
            case UP -> arm.setMinY(15);
            case NORTH -> arm.setMaxZ(1);
            case SOUTH -> arm.setMinZ(15);
            case WEST -> arm.setMaxX(1);
            case EAST -> arm.setMinX(15);
        };
    }

    private static void box(List<BakedQuad> quads, AABB box, TextureAtlasSprite sprite, float size, int color) {
        for (Direction face : Direction.values()) quad(quads, box, face, sprite, 0, 0, size, size, Direction.UP, color, false);
    }

    /** The four long sides of an arm. The top of the texture, with its collar, is at the outer end. */
    private static void tube(List<BakedQuad> quads, AABB arm, Direction side, TextureAtlasSprite sprite, float u, float width, boolean lit) {
        Direction.Axis axis = side.getAxis();
        double outer = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? arm.max(axis) : arm.min(axis);
        double length = arm.max(axis) - arm.min(axis);
        int step = side.getAxisDirection().getStep();
        for (double done = 0; done < length - 1e-3; done += PIECE) {
            double piece = Math.min(PIECE, length - done), a = outer - step * done, b = outer - step * (done + piece);
            AABB part = switch (axis) {
                case X -> new AABB(a, arm.minY, arm.minZ, b, arm.maxY, arm.maxZ);
                case Y -> new AABB(arm.minX, a, arm.minZ, arm.maxX, b, arm.maxZ);
                case Z -> new AABB(arm.minX, arm.minY, a, arm.maxX, arm.maxY, b);
            };
            for (Direction face : Direction.values())
                if (face.getAxis() != axis) quad(quads, part, face, sprite, u, 0, u + width, (float) piece, side, WHITE, lit);
        }
    }

    /**
     * One face of a box given in pixels. The top of the texture points to up, or to the north on faces that look along it.
     */
    private static void quad(List<BakedQuad> quads, AABB box, Direction face, TextureAtlasSprite sprite, float u0, float v0, float u1, float v1, Direction up, int color, boolean lit) {
        if (face.getAxis() == up.getAxis()) up = up.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal()), top = Vec3.atLowerCornerOf(up.getNormal()), right = top.cross(normal);
        Vec3 half = new Vec3(box.getXsize(), box.getYsize(), box.getZsize()).scale(0.5 / 16), centre = box.getCenter().scale(1 / 16.0);
        var buffer = new QuadBakingVertexConsumer();
        buffer.setDirection(face);
        buffer.setSprite(sprite);
        buffer.setShade(!lit);
        buffer.setHasAmbientOcclusion(!lit);
        // Counter-clockwise seen from outside, starting at the top left.
        int[][] corners = {{-1, 1}, {-1, -1}, {1, -1}, {1, 1}};
        for (int[] c : corners) {
            Vec3 at = centre.add(normal.add(top.scale(c[1])).add(right.scale(c[0])).multiply(half));
            buffer.addVertex((float) at.x, (float) at.y, (float) at.z).setColor(color)
                    .setUv(sprite.getU((c[0] < 0 ? u0 : u1) / 16), sprite.getV((c[1] > 0 ? v0 : v1) / 16))
                    .setLight(lit ? LightTexture.FULL_BRIGHT : 0).setNormal((float) normal.x, (float) normal.y, (float) normal.z);
        }
        quads.add(buffer.bakeQuad());
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        BlockState facade = facade(data);
        return facade == null ? CUTOUT : modelOf(facade).getRenderTypes(facade, rand, ModelData.EMPTY);
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        BlockState facade = facade(data);
        return facade == null ? particle : modelOf(facade).getParticleIcon(ModelData.EMPTY);
    }

    @Override public TextureAtlasSprite getParticleIcon() { return particle; }
    @Override public boolean useAmbientOcclusion() { return true; }
    @Override public boolean isGui3d() { return true; }
    @Override public boolean usesBlockLight() { return true; }
    @Override public boolean isCustomRenderer() { return false; }
    @Override public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; }
}
