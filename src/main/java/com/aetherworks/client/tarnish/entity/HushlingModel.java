package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.Hushling;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** Folded up it is a stump of hushwood. Then the bark opens over a mouth, and thin limbs lift it up. */
public class HushlingModel extends HierarchicalModel<Hushling> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("hushling"), "main");

    private final ModelPart root, body, hood, rightArm, leftArm, rightClaw, leftClaw;
    private final ModelPart[] legs = new ModelPart[4];

    public HushlingModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        hood = body.getChild("hood");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightClaw = rightArm.getChild("claw");
        leftClaw = leftArm.getChild("claw");
        for (int i = 0; i < 4; i++) legs[i] = root.getChild("leg" + i);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -9, -7, 14, 9, 14) // log
                .texOffs(56, 21).addBox(-5.5f, -14, -5.5f, 11, 6, 11) // maw
                , PartPose.offset(0, 24, 0));
        body.addOrReplaceChild("hood", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-7, -7, -14, 14, 7, 14) // stump
                , PartPose.offset(0, -9, 7));
        for (int side = -1; side <= 1; side += 2) {
            var arm = body.addOrReplaceChild(side < 0 ? "right_arm" : "left_arm", CubeListBuilder.create()
                    .texOffs(112, 19).addBox(-1.5f, -1.5f, -1.5f, 3, 14, 3) // twig
                    , PartPose.offset(side * 5.5f, -7, -2));
            arm.addOrReplaceChild("claw", CubeListBuilder.create()
                    .texOffs(100, 21).addBox(-1, 0, -1, 2, 11, 2) // twig
                    .texOffs(124, 0).addBox(-2.5f, 9, -1.5f, 1, 6, 1) // claw
                    .texOffs(124, 7).addBox(-0.5f, 10, -1.5f, 1, 6, 1) // claw
                    .texOffs(124, 14).addBox(1.5f, 9, -1.5f, 1, 6, 1) // claw
                    , PartPose.offset(0, 11.5f, 0));
        }
        for (int i = 0; i < 4; i++) root.addOrReplaceChild("leg" + i, CubeListBuilder.create()
                .texOffs(112, 0).addBox(-1.5f, 0, -1.5f, 3, 16, 3) // twig
                , PartPose.offset(i % 2 == 0 ? -4 : 4, 8, i < 2 ? -4 : 4));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Hushling hushling, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        pose(ageInTicks, limbSwing, limbSwingAmount, netHeadYaw, headPitch, attackTime, hushling.open(ageInTicks - hushling.tickCount));
    }

    /** Open goes from 0, a stump, to 1. */
    public void pose(float age, float swing, float amount, float yaw, float pitch, float blow, float open) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float up = open * open * (3 - 2 * open);
        for (ModelPart leg : legs) leg.visible = up > 0.02f;
        rightArm.visible = leftArm.visible = up > 0.02f;
        body.y -= 14 * up;
        for (int i = 0; i < 4; i++) {
            float step = Mth.cos(swing * 1.1f + (i == 0 || i == 3 ? 0 : Mth.PI)) * amount;
            legs[i].y = Mth.lerp(up, 21, 9.3f);
            legs[i].yScale = Mth.lerp(up, 0.15f, 1);
            legs[i].xRot = (i < 2 ? -0.3f : 0.3f) * up + step * 0.8f;
            legs[i].zRot = (i % 2 == 0 ? 0.28f : -0.28f) * up;
        }
        body.yRot = Mth.clamp(yaw, -60, 60) * Mth.DEG_TO_RAD * up;
        body.xRot = 0.12f * up + pitch * Mth.DEG_TO_RAD * 0.4f * up;
        body.zRot = Mth.cos(swing * 0.55f) * 0.08f * amount;
        // The lid opens towards the front, and claps while it listens.
        hood.xRot = -(0.55f + 0.08f * Mth.sin(age * 0.15f) + 0.5f * Mth.sin(blow * Mth.PI)) * up;
        float strike = Mth.sin(Mth.sqrt(blow) * Mth.PI);
        rightArm.xRot = (-0.7f + 0.08f * Mth.sin(age * 0.09f) - strike * 1.4f) * up;
        leftArm.xRot = (-0.7f - 0.08f * Mth.sin(age * 0.09f) - strike * 1.1f) * up;
        rightArm.zRot = 0.5f * up;
        leftArm.zRot = -0.5f * up;
        rightArm.yScale = leftArm.yScale = Mth.lerp(up, 0.3f, 1);
        rightClaw.xRot = leftClaw.xRot = (-0.8f + strike * 0.5f) * up;
        rightClaw.zRot = -0.35f * up;
        leftClaw.zRot = 0.35f * up;
    }
}
