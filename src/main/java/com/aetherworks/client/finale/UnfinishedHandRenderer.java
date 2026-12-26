package com.aetherworks.client.finale;

import com.aetherworks.entity.finale.UnfinishedHand;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws a hand, and the ring that shows where it is about to strike. */
final class UnfinishedHandRenderer extends GlowingRenderer<UnfinishedHand, UnfinishedHandModel> {
    private final UnfinishedHandModel left, right;

    UnfinishedHandRenderer(EntityRendererProvider.Context context) {
        super(context, new UnfinishedHandModel(context.bakeLayer(UnfinishedHandModel.LAYER)), "unfinished_hand", 1);
        right = model;
        left = new UnfinishedHandModel(context.bakeLayer(UnfinishedHandModel.LEFT_LAYER));
    }

    @Override
    public void render(UnfinishedHand hand, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        model = hand.isLeft() ? left : right;
        super.render(hand, yaw, partialTick, pose, buffers, light);
        if (hand.act() != UnfinishedHand.Act.LOCK) return;
        float ready = Math.min(1, hand.actAge(partialTick) / UnfinishedHand.LOCK_TICKS);
        double floor = hand.floorBelow() - hand.getY(partialTick) + 0.1;
        var buffer = buffers.getBuffer(RenderType.lightning());
        ring(pose, buffer, 0, floor, 0, UnfinishedHand.RADIUS, 0.25, 0xFF9A3A, 0.9f, 0.15f + 0.3f * ready);
        ring(pose, buffer, 0, floor + 0.02, 0, UnfinishedHand.RADIUS * (1 - ready) + 0.2, 0.15, 0xFFFFFF, 0.8f, 0);
    }
}
