package com.aetherworks.client.belt;

import com.aetherworks.Aetherworks;
import com.aetherworks.belt.BeltBlockEntity;
import com.aetherworks.belt.BeltEngine;
import com.aetherworks.belt.BeltPath;
import com.aetherworks.belt.BeltShape;
import com.aetherworks.belt.Pile;
import com.aetherworks.config.AetherConfig;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Draws all items on belts at once, after the block entities. Vanilla sends this event straight from its level renderer,
 * which Sodium leaves as it is, and Sodium speeds up exactly this way of writing baked quads and keeps their textures
 * animated. A block entity renderer would cost each belt a call and Sodium a list entry, even without anything on it.
 */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
final class BeltItemRenderer {
    /** Items such as chests and shields that are drawn by their own renderers in one frame. The rest are flat pictures. */
    private static final int MOST_CUSTOM = 64;

    private record Section(List<BeltBlockEntity> belts, double distance) {}

    private static final BeltModelCache LOOKS = new BeltModelCache();
    /** Made when there is first something to draw. Sheets must not be touched while mods are still loading. */
    private static MultiBufferSource.BufferSource buffers;
    private static RenderType cutout, translucent;
    private static final List<Section> VISIBLE = new ArrayList<>();
    private static int left, customLeft;

    @SubscribeEvent
    static void modelsChanged(ModelEvent.BakingCompleted event) {
        LOOKS.clear();
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || mc.level == null) return;
        BeltEngine engine = BeltEngine.of(mc.level);
        int distance = AetherConfig.BELT_ITEM_DISTANCE.get();
        if (engine.sections().isEmpty() || distance == 0) return;

        Vec3 camera = event.getCamera().getPosition();
        // From the middle of a section to its corner it is not quite 14 blocks.
        double reach = (double) (distance + 14) * (distance + 14);
        for (var entry : engine.sections().long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            double x = SectionPos.sectionToBlockCoord(SectionPos.x(key)), y = SectionPos.sectionToBlockCoord(SectionPos.y(key)), z = SectionPos.sectionToBlockCoord(SectionPos.z(key));
            double away = camera.distanceToSqr(x + 8, y + 8, z + 8);
            if (away <= reach && event.getFrustum().isVisible(new AABB(x, y, z, x + 16, y + 17, z + 16))) VISIBLE.add(new Section(entry.getValue(), away));
        }
        if (VISIBLE.isEmpty()) return;
        VISIBLE.sort(Comparator.comparingDouble(Section::distance));

        if (buffers == null) {
            cutout = Sheets.cutoutBlockSheet();
            translucent = Sheets.translucentCullBlockSheet();
            buffers = MultiBufferSource.immediateWithBuffers(Util.make(new LinkedHashMap<>(), map -> {
                map.put(cutout, new ByteBufferBuilder(1 << 18));
                map.put(translucent, new ByteBufferBuilder(1 << 14));
            }), new ByteBufferBuilder(1 << 12));
        }
        left = AetherConfig.BELT_ITEM_LIMIT.get();
        customLeft = MOST_CUSTOM;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(mc.level.tickRateManager().runsNormally());
        double near = AetherConfig.BELT_MODEL_DISTANCE.get();
        PoseStack pose = event.getPoseStack();
        for (Section section : VISIBLE) for (BeltBlockEntity belt : section.belts) {
            if (belt.piles().isEmpty()) continue;
            double away = belt.getBlockPos().getCenter().distanceToSqr(camera);
            if (away <= (double) distance * distance && left > 0) drawBelt(engine, belt, pose, camera, partialTick, away <= near * near);
        }
        VISIBLE.clear();
        buffers.endBatch();
    }

    private static void drawBelt(BeltEngine engine, BeltBlockEntity belt, PoseStack pose, Vec3 camera, float partialTick, boolean near) {
        int light = LevelRenderer.getLightColor(belt.getLevel(), belt.getBlockPos());
        for (Pile pile : belt.piles()) {
            if (left-- <= 0) return;
            float at = pile.drawnAt(engine.time(), partialTick);
            BeltBlockEntity on = belt;
            // It crossed the border in this tick and is still on its way there.
            if (at < 0 && pile.before() != null) {
                on = pile.before();
                at += BeltPath.LENGTH;
            }
            at = Math.max(0, at);
            BeltShape shape = on.shape();
            Direction facing = on.facing();
            BlockPos pos = on.getBlockPos();
            Vec3 point = BeltPath.point(shape, facing, at);
            float aside = pile.aside(engine.time(), partialTick, belt.speed());
            Direction from = aside > 0 ? pile.from() : null;

            pose.pushPose();
            pose.translate(pos.getX() + point.x + (from == null ? 0 : from.getStepX() * aside) - camera.x, pos.getY() + point.y - camera.y,
                    pos.getZ() + point.z + (from == null ? 0 : from.getStepZ() * aside) - camera.z);
            pose.mulPose(Axis.YP.rotationDegrees(-BeltPath.yaw(shape, facing, at)));
            if (shape.isSlope()) pose.mulPose(Axis.XP.rotationDegrees(shape == BeltShape.UP ? -45 : 45));
            drawPile(pile, pose, light, near);
            pose.popPose();
        }
    }

    /** One, two or three of them, depending on how many there are. */
    private static void drawPile(Pile pile, PoseStack pose, int light, boolean near) {
        BeltModelCache.Look look = LOOKS.get(pile.stack);
        int count = pile.stack.getCount(), copies = count == 1 ? 1 : count <= 8 ? 2 : 3;
        if (look.custom() && near && customLeft-- > 0) {
            pose.translate(0, 0.19, 0);
            pose.scale(0.72f, 0.72f, 0.72f);
            Minecraft.getInstance().getItemRenderer().renderStatic(pile.stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, Minecraft.getInstance().level, 0);
            return;
        }
        // Blocks are drawn as they are at any distance, since they have few quads.
        BakedQuad[] quads = near ? look.near() : look.far();
        int[] colours = near ? look.nearColours() : look.farColours();
        VertexConsumer buffer = buffers.getBuffer(look.translucent() ? translucent : cutout);
        for (int copy = 0; copy < copies; copy++) {
            // Out of the belt a little, and beside the one below.
            if (copy > 0) pose.translate(copy == 1 ? 0.05 : -0.09, look.height() * 0.6 + 0.006, copy == 1 ? 0.04 : -0.06);
            PoseStack.Pose last = pose.last();
            for (int i = 0; i < quads.length; i++) {
                int colour = colours[i];
                buffer.putBulkData(last, quads[i], (colour >> 16 & 255) / 255f, (colour >> 8 & 255) / 255f, (colour & 255) / 255f, (colour >>> 24) / 255f, light, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    private BeltItemRenderer() {}
}
