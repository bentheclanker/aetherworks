package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.Lampback;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** A heavy, mossy beast on short legs. A lamp of crystal grows between the plates of its back. */
public class LampbackModel extends HierarchicalModel<Lampback> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("lampback"), "main");

    private final ModelPart root, body, lamp, neck, head, rightEar, leftEar, tail;
    private final ModelPart[] legs = new ModelPart[4];

    public LampbackModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        lamp = body.getChild("lamp");
        neck = body.getChild("neck");
        head = neck.getChild("head");
        rightEar = head.getChild("right_ear");
        leftEar = head.getChild("left_ear");
        tail = body.getChild("tail");
        for (int i = 0; i < 4; i++) legs[i] = root.getChild("leg" + i);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -6, -9, 14, 11, 19) // hide
                .texOffs(0, 30).addBox(-8, -8, -7, 16, 5, 6) // shell
                .texOffs(44, 31).addBox(-8, -8, 3, 16, 5, 6) // shell
                , PartPose.offset(0, 11, 0));
        var lamp = body.addOrReplaceChild("lamp", CubeListBuilder.create()
                .texOffs(98, 0).addBox(-2.5f, -9, -2.5f, 5, 11, 5) // lamp
                , PartPose.offset(0, -5, 1));
        float[][] shards = {{-3.5f, 0, -0.45f, 0.1f}, {3.5f, 0.5f, 0.45f, -0.1f}, {0.5f, -3, 0.1f, 0.4f}, {-0.5f, 3, -0.1f, -0.4f}};
        for (int i = 0; i < shards.length; i++) lamp.addOrReplaceChild("shard" + i, CubeListBuilder.create()
                .texOffs(0, 41).addBox(-1.5f, -7, -1.5f, 3, 8, 3) // lamp
                , PartPose.offsetAndRotation(shards[i][0], 0, shards[i][1], shards[i][3], 0, shards[i][2]));
        var neck = body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(66, 0).addBox(-3.5f, -3.5f, -7, 7, 7, 9) // hide
                , PartPose.offsetAndRotation(0, -1, -8, -0.15f, 0, 0));
        var head = neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(66, 16).addBox(-4, -4, -7, 8, 7, 8) // snout
                .texOffs(12, 41).addBox(-4.5f, -5.5f, -3, 9, 2, 5) // shell
                , PartPose.offsetAndRotation(0, 0, -6, 0.15f, 0, 0));
        head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(88, 41).addBox(-5, -1, -0.5f, 5, 3, 1) // hide
                , PartPose.offsetAndRotation(-4, -2, 0, 0, 0.3f, -0.35f));
        head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(100, 41).addBox(0, -1, -0.5f, 5, 3, 1) // hide
                , PartPose.offsetAndRotation(4, -2, 0, 0, -0.3f, 0.35f));
        body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(98, 30).addBox(-1.5f, -1, 0, 3, 3, 8) // hide
                , PartPose.offsetAndRotation(0, -2, 9.5f, -0.5f, 0, 0));
        for (int i = 0; i < 4; i++) root.addOrReplaceChild("leg" + i, CubeListBuilder.create()
                .texOffs(98, 16).addBox(-2.5f, 0, -2.5f, 5, 9, 5) // leg
                , PartPose.offset(i % 2 == 0 ? -4.5f : 4.5f, 15, i < 2 ? -6 : 7));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    /** Young ones are smaller all over, with a larger head. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        pose.pushPose();
        if (young) {
            pose.scale(0.5f, 0.5f, 0.5f);
            pose.translate(0, 1.5f, 0);
        }
        super.renderToBuffer(pose, buffer, light, overlay, color);
        pose.popPose();
    }

    @Override
    public void setupAnim(Lampback lampback, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        pose(ageInTicks, limbSwing, limbSwingAmount, netHeadYaw, headPitch, young);
    }

    public void pose(float age, float swing, float amount, float yaw, float pitch, boolean young) {
        root.getAllParts().forEach(ModelPart::resetPose);
        neck.yRot = yaw * Mth.DEG_TO_RAD * 0.4f;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.5f;
        head.xRot += pitch * Mth.DEG_TO_RAD;
        neck.xRot += 0.04f * Mth.sin(age * 0.06f);
        if (young) head.xScale = head.yScale = head.zScale = 1.35f;
        float walk = Math.min(1, amount * 1.6f);
        for (int i = 0; i < 4; i++) legs[i].xRot = Mth.cos(swing * 0.9f + (i == 0 || i == 3 ? 0 : Mth.PI)) * 0.7f * walk;
        body.zRot = Mth.cos(swing * 0.45f) * 0.04f * walk;
        rightEar.zRot += 0.08f * Mth.sin(age * 0.11f);
        leftEar.zRot -= 0.08f * Mth.sin(age * 0.11f + 1);
        tail.yRot = 0.25f * Mth.sin(age * 0.08f);
        lamp.yRot = 0.02f * Mth.sin(age * 0.05f);
    }
}
