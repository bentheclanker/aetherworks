package com.aetherworks.client.belt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.math.Transformation;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.QuadTransformers;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What an item looks like on a belt: laid flat or stood upright on the origin, at its final size, facing south. Worked out
 * once for each item, so that drawing it is no more than copying a few quads.
 */
final class BeltModelCache {
    /** Quads with the colour of each. Custom items have a renderer of their own, which has to be asked every time. */
    record Look(BakedQuad[] near, int[] nearColours, BakedQuad[] far, int[] farColours, boolean translucent, boolean custom, float height) {}

    private static final int MOST = 2048, FEW_QUADS = 12;
    private static final float FLAT_SIZE = 0.45f, BLOCK_SCALE = 0.72f, LARGEST = 0.5f, FAR_LIFT = 0.012f;

    private final Map<ItemStack, Look> looks = new Object2ObjectOpenCustomHashMap<>(ItemStackLinkedSet.TYPE_AND_TAG);

    void clear() {
        looks.clear();
    }

    Look get(ItemStack stack) {
        Look look = looks.get(stack);
        if (look != null) return look;
        // Items whose components change all the time must not pile up here.
        if (looks.size() >= MOST) looks.clear();
        look = make(stack);
        looks.put(stack.copyWithCount(1), look);
        return look;
    }

    private static Look make(ItemStack stack) {
        var mc = Minecraft.getInstance();
        PoseStack pose = new PoseStack();
        BakedModel model = ClientHooks.handleCameraTransforms(pose, mc.getItemRenderer().getModel(stack, mc.level, null, 0), ItemDisplayContext.FIXED, false);
        pose.translate(-0.5f, -0.5f, -0.5f);
        BakedQuad[] picture = {picture(model.getParticleIcon())};
        if (model.isCustomRenderer()) return new Look(picture, new int[]{-1}, picture, new int[]{-1}, false, true, 0.02f);

        List<BakedQuad> quads = new ArrayList<>();
        RandomSource random = RandomSource.create();
        boolean translucent = false;
        for (BakedModel pass : model.getRenderPasses(stack, true)) {
            translucent |= stack.getItem() instanceof BlockItem && pass.getRenderTypes(stack, true).contains(Sheets.translucentCullBlockSheet());
            for (int side = 0; side <= 6; side++) {
                random.setSeed(42);
                quads.addAll(pass.getQuads(null, side == 6 ? null : Direction.values()[side], random));
            }
        }
        boolean solid = model.isGui3d();
        Matrix4f matrix = new Matrix4f();
        // The front of a flat item looks north in this pose. This lays it on its back.
        if (!solid) matrix.rotate(Axis.XP.rotationDegrees(90));
        matrix.mul(pose.last().pose());
        float[] box = box(quads, matrix);
        float width = Math.max(box[3] - box[0], box[5] - box[2]), scale = solid ? Math.min(BLOCK_SCALE, LARGEST / Math.max(width, 0.01f)) : FLAT_SIZE / Math.max(width, 0.01f);
        Matrix4f fitted = new Matrix4f().scale(scale).translate(0, -box[1], 0).mul(matrix);
        IQuadTransformer transformer = QuadTransformers.applying(new Transformation(fitted));
        BakedQuad[] near = quads.stream().map(transformer::process).toArray(BakedQuad[]::new), far;
        if (near.length <= FEW_QUADS) far = near;
        else if (solid) far = picture;
        else {
            // The faces of a flat item, one for each layer. Its edges are the other hundred quads.
            far = quads.stream().filter(q -> q.getDirection() == Direction.NORTH || q.getDirection() == Direction.SOUTH).map(transformer::process).filter(BeltModelCache::looksUp).toArray(BakedQuad[]::new);
            if (far.length == 0 || far.length > 4) far = picture;
        }
        return new Look(near, colours(near, stack), far, colours(far, stack), translucent, false, Math.max(0.02f, (box[4] - box[1]) * scale));
    }

    private static int[] colours(BakedQuad[] quads, ItemStack stack) {
        int[] colours = new int[quads.length];
        for (int i = 0; i < quads.length; i++) colours[i] = quads[i].isTinted() ? Minecraft.getInstance().getItemColors().getColor(stack, quads[i].getTintIndex()) | 0xFF000000 : -1;
        return colours;
    }

    private static boolean looksUp(BakedQuad quad) {
        int[] v = quad.getVertices();
        float[] y = new float[4];
        for (int i = 0; i < 4; i++) y[i] = Float.intBitsToFloat(v[i * IQuadTransformer.STRIDE + IQuadTransformer.POSITION + 1]);
        return (byte) (v[IQuadTransformer.NORMAL] >> 8) > 100 && Math.abs(y[0] - y[2]) < 0.001f;
    }

    /** Smallest and largest coordinates of the quads after the transformation. */
    private static float[] box(List<BakedQuad> quads, Matrix4f matrix) {
        float[] box = {1000, 1000, 1000, -1000, -1000, -1000};
        var point = new org.joml.Vector3f();
        for (BakedQuad quad : quads) for (int i = 0; i < 4; i++) {
            int at = i * IQuadTransformer.STRIDE + IQuadTransformer.POSITION;
            int[] v = quad.getVertices();
            matrix.transformPosition(Float.intBitsToFloat(v[at]), Float.intBitsToFloat(v[at + 1]), Float.intBitsToFloat(v[at + 2]), point);
            for (int axis = 0; axis < 3; axis++) {
                box[axis] = Math.min(box[axis], point.get(axis));
                box[axis + 3] = Math.max(box[axis + 3], point.get(axis));
            }
        }
        return quads.isEmpty() ? new float[6] : box;
    }

    /** One quad that lies on the belt and shows a texture. */
    private static BakedQuad picture(TextureAtlasSprite sprite) {
        float half = FLAT_SIZE / 2;
        float[][] corners = {{-half, -half, 0, 0}, {-half, half, 0, 1}, {half, half, 1, 1}, {half, -half, 1, 0}};
        int[] v = new int[4 * IQuadTransformer.STRIDE];
        for (int i = 0; i < 4; i++) {
            int at = i * IQuadTransformer.STRIDE;
            // Turned around, so that its top points the way it travels, like that of a real item.
            v[at + IQuadTransformer.POSITION] = Float.floatToRawIntBits(-corners[i][0]);
            v[at + IQuadTransformer.POSITION + 1] = Float.floatToRawIntBits(FAR_LIFT);
            v[at + IQuadTransformer.POSITION + 2] = Float.floatToRawIntBits(-corners[i][1]);
            v[at + IQuadTransformer.COLOR] = -1;
            v[at + IQuadTransformer.UV0] = Float.floatToRawIntBits(sprite.getU(corners[i][2]));
            v[at + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(sprite.getV(corners[i][3]));
            v[at + IQuadTransformer.NORMAL] = 127 << 8;
        }
        return new BakedQuad(v, -1, Direction.UP, sprite, false);
    }
}
