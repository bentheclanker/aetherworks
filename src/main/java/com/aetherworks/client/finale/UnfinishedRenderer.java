package com.aetherworks.client.finale;

import com.aetherworks.entity.finale.Unfinished;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Draws the boss, the essence that it has taken up, its beams and its rings. */
final class UnfinishedRenderer extends GlowingRenderer<Unfinished, UnfinishedModel> {
    private static final int TEAL = 0x4FE3D0, WHITE = 0xE8FFFA, HOT = 0xFF6A22;

    UnfinishedRenderer(EntityRendererProvider.Context context) {
        super(context, new UnfinishedModel(context.bakeLayer(UnfinishedModel.LAYER)), "unfinished", 2.4f);
    }

    @Override
    public void render(Unfinished boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(boss, yaw, partialTick, pose, buffers, light);
        if (!boss.isAlive()) return;
        Unfinished.Attack attack = boss.attack();
        float age = boss.attackAge(partialTick), time = boss.tickCount + partialTick;
        if (attack != Unfinished.Attack.BEAM && attack != Unfinished.Attack.PULSE && attack != Unfinished.Attack.BLAST && boss.essence() == null) return;
        VertexConsumer buffer = buffers.getBuffer(RenderType.lightning());
        if (boss.essence() != null) essence(pose, buffer, boss.essence().color, time);
        switch (attack) {
            case BEAM -> beams(boss, age, pose, buffer);
            case PULSE -> {
                double radius = Unfinished.ringRadius(age);
                if (radius >= 0) {
                    ring(pose, buffer, 0, 0.12, 0, radius + 0.5, 1.1, TEAL, 0.75f, 0);
                    ring(pose, buffer, 0, 0.4, 0, radius + 0.15, 0.4, WHITE, 0.8f, 0);
                } else ring(pose, buffer, 0, 0.1, 0, Unfinished.RING_START * (1.6 - 0.6 * age / attack.windup), 0.4, TEAL, 0.3f + 0.5f * age / attack.windup, 0.12f);
            }
            case BLAST -> {
                // Closes in from the edge of the arena while it is about to boil over.
                float near = Mth.clamp(age / attack.windup, 0, 1);
                for (int i = 0; i < 3; i++) {
                    float at = Mth.frac(near * 2 + i / 3f);
                    if (age < attack.windup) ring(pose, buffer, 0, 0.1 + i * 0.02, 0, Mth.lerp(at, 30, 3), 0.8, HOT, 0.25f + 0.5f * near, 0);
                }
                float since = age - attack.windup;
                if (since >= 0 && since < 12) for (int i = 0; i < 3; i++) ring(pose, buffer, 0, 0.3 + i * 1.5, 0, 4 + since * 2.6, 3, i == 1 ? WHITE : HOT, 0.8f * (1 - since / 12), 0);
            }
            default -> {}
        }
    }

    /** A wide ring of colour turns round its chest. */
    private static void essence(PoseStack pose, VertexConsumer buffer, int color, float time) {
        pose.pushPose();
        pose.translate(0, 5, 0);
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(time * (i == 0 ? 2 : -3)));
            pose.mulPose(Axis.XP.rotationDegrees(i == 0 ? 18 : -24));
            ring(pose, buffer, 0, 0, 0, 3.9 + i * 0.5, 0.28, color, 0.7f, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    /** A thin line and a fan on the floor say where it starts and which way it goes. */
    private static void beams(Unfinished boss, float age, PoseStack pose, VertexConsumer buffer) {
        int windup = Unfinished.Attack.BEAM.windup;
        if (age > windup + Unfinished.BEAM_TICKS + 2) return;
        double y = (Unfinished.BEAM_LOW + Unfinished.BEAM_HIGH) / 2;
        boolean burns = age >= windup;
        for (int beam = 0; beam < boss.beams(); beam++) {
            float turn = beam * 360f / boss.beams();
            Vec3 way = Vec3.directionFromRotation(0, boss.beamAngle(age) + turn);
            double length = length(boss, way, y);
            Vec3 core = new Vec3(0, 5, 0).add(way.scale(0.6)), foot = way.scale(Unfinished.BEAM_START).add(0, y, 0), end = way.scale(length).add(0, y, 0);
            if (burns) {
                bar(pose, buffer, core, foot, 0.22, TEAL, 0.5f);
                bar(pose, buffer, foot, end, Unfinished.BEAM_WIDTH, TEAL, 0.55f);
                bar(pose, buffer, foot, end, Unfinished.BEAM_WIDTH * 0.45, WHITE, 0.95f);
                ring(pose, buffer, end.x, 0.1, end.z, 0.9, 0.5, WHITE, 0.6f, 0);
                continue;
            }
            float ready = age / windup;
            bar(pose, buffer, core, foot, 0.05, TEAL, 0.3f + 0.5f * ready);
            bar(pose, buffer, foot, end, 0.05, TEAL, 0.3f + 0.6f * ready);
            float from = boss.beamAngle(0), to = boss.beamAngle(windup + Unfinished.BEAM_TICKS);
            int steps = 14;
            for (int i = 0; i < steps * ready; i++) {
                Vec3 a = Vec3.directionFromRotation(0, turn + Mth.lerp(i / (float) steps, from, to)), b = Vec3.directionFromRotation(0, turn + Mth.lerp((i + 1f) / steps, from, to));
                quad(pose, buffer, a.scale(4).add(0, 0.08, 0), b.scale(4).add(0, 0.08, 0), b.scale(12).add(0, 0.08, 0), a.scale(12).add(0, 0.08, 0), TEAL, 0.28f * (1 - i / (float) steps));
            }
        }
    }

    /** Pillars stop the beam. */
    private static double length(Unfinished boss, Vec3 way, double y) {
        Vec3 from = boss.position().add(0, y, 0);
        HitResult hit = boss.level().clip(new ClipContext(from.add(way.scale(Unfinished.BEAM_START)), from.add(way.scale(Unfinished.BEAM_LENGTH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
        return hit.getType() == HitResult.Type.MISS ? Unfinished.BEAM_LENGTH : hit.getLocation().distanceTo(from);
    }
}
