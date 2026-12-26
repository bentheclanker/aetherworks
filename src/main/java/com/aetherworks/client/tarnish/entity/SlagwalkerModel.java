package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.Slagwalker;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** A walking furnace that was put on back to front: a riveted plate for a chest, and the open fire behind. */
public class SlagwalkerModel extends HierarchicalModel<Slagwalker> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("slagwalker"), "main");

    private final ModelPart root, body, head, rightArm, leftArm, rightLeg, leftLeg;

    public SlagwalkerModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8, -20, -4, 16, 18, 10) // furnace
                .texOffs(52, 0).addBox(-9.5f, -21, -7, 19, 19, 4) // plate
                .texOffs(30, 41).addBox(-6, -2, -3.5f, 12, 4, 8) // slag
                .texOffs(108, 37).addBox(-7, -25, 1, 4, 7, 4) // iron
                .texOffs(98, 15).addBox(4, -23, 1, 3, 5, 3) // iron
                , PartPose.offsetAndRotation(0, 13, 0, 0.12f, 0, 0));
        body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 28).addBox(-4, -5, -6, 8, 7, 7) // visor
                .texOffs(70, 51).addBox(-5, -1, -6.5f, 10, 3, 6) // slag
                , PartPose.offset(0, -18, -6));
        for (int side = -1; side <= 1; side += 2) {
            var arm = body.addOrReplaceChild(side < 0 ? "right_arm" : "left_arm", CubeListBuilder.create()
                    .texOffs(98, 0).addBox(-3.5f, -4, -4, 7, 7, 8) // plate2
                    .texOffs(30, 28).addBox(-2.5f, 3, -2.5f, 5, 7, 5) // slag
                    , PartPose.offsetAndRotation(side * 11.5f, -15, -1, -0.12f, 0, side * -0.06f));
            arm.addOrReplaceChild("fist", CubeListBuilder.create()
                    .texOffs(52, 23).addBox(-4, 0, -4, 8, 10, 8) // molten
                    , PartPose.offsetAndRotation(0, 9, 0, -0.25f, 0, 0));
            root.addOrReplaceChild(side < 0 ? "right_leg" : "left_leg", CubeListBuilder.create()
                    .texOffs(84, 37).addBox(-3, -1, -3, 6, 8, 6) // slag
                    .texOffs(84, 23).addBox(-4, 6, -5, 8, 5, 9) // plate2
                    , PartPose.offset(side * 4.5f, 13, 0));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Slagwalker walker, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        pose(ageInTicks, limbSwing, limbSwingAmount, netHeadYaw, headPitch, attackTime);
    }

    public void pose(float age, float swing, float amount, float yaw, float pitch, float blow) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = Mth.clamp(yaw, -50, 50) * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.6f;
        float step = Mth.cos(swing * 0.8f) * Math.min(1, amount * 2.2f);
        rightLeg.xRot = step * 0.7f;
        leftLeg.xRot = -step * 0.7f;
        rightArm.xRot += -step * 0.4f;
        leftArm.xRot += step * 0.4f;
        body.zRot = step * 0.07f;
        body.y += Math.abs(step) * -0.8f + 0.3f * Mth.sin(age * 0.07f);
        if (blow > 0) {
            // Both fists come down.
            float lift = Mth.sin(Mth.sqrt(blow) * Mth.PI);
            rightArm.xRot -= lift * 1.7f;
            leftArm.xRot -= lift * 1.7f;
            body.xRot += Mth.sin(blow * Mth.TWO_PI) * -0.15f;
        }
    }
}
