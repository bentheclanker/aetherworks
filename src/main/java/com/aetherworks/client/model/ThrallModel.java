package com.aetherworks.client.model;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.AetherThrall;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Gaunt humanoid with crystal growing from its back and right shoulder. Texture boxes are painted in tools/textures/combat.py. */
public class ThrallModel extends HumanoidModel<AetherThrall> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("aether_thrall"), "main");

    public ThrallModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("back_shard_a", CubeListBuilder.create().texOffs(32, 0).addBox(-1, -6, -1, 2, 6, 2), PartPose.offsetAndRotation(-2, 4, 2, -0.9f, 0, -0.3f));
        body.addOrReplaceChild("back_shard_b", CubeListBuilder.create().texOffs(32, 0).addBox(-1, -6, -1, 2, 6, 2), PartPose.offsetAndRotation(1.5f, 7, 2, -1.2f, 0, 0.4f));
        PartDefinition right = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-2, -2, -1.5f, 3, 13, 3), PartPose.offset(-5, 2, 0));
        right.addOrReplaceChild("shoulder", CubeListBuilder.create().texOffs(40, 0).addBox(-3, -3, -2.5f, 5, 3, 5), PartPose.ZERO);
        right.addOrReplaceChild("shoulder_shard", CubeListBuilder.create().texOffs(32, 0).addBox(-1, -6, -1, 2, 6, 2), PartPose.offsetAndRotation(-1, -2, 0, 0.1f, 0, -0.5f));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -1.5f, 3, 13, 3), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-1.5f, 0, -1.5f, 3, 12, 3), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-1.5f, 0, -1.5f, 3, 12, 3), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(AetherThrall thrall, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(thrall, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        AnimationUtils.animateZombieArms(leftArm, rightArm, thrall.isAggressive(), attackTime, ageInTicks);
        // The left arm hangs low while the crystal arm reaches out.
        leftArm.xRot *= 0.35f;
        head.zRot = 0.12f + (float) Math.sin(ageInTicks * 0.07f) * 0.05f;
    }
}
