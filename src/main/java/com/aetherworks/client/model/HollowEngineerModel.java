package com.aetherworks.client.model;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.HollowEngineer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** A hulking suit of armour: hammer on the right arm, bolt cannon on the left, and a turning gear on its back. */
public class HollowEngineerModel extends HierarchicalModel<HollowEngineer> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("hollow_engineer"), "main");
    public static final ModelLayerLocation SHIELD_LAYER = new ModelLayerLocation(Aetherworks.id("hollow_engineer"), "shield");

    private final ModelPart root, torso, chest, head, gear, rightArm, rightForearm, leftArm, leftForearm, rightLeg, leftLeg;

    public HollowEngineerModel(ModelPart root) {
        this.root = root;
        torso = root.getChild("torso");
        chest = torso.getChild("chest");
        head = chest.getChild("head");
        gear = chest.getChild("gear");
        rightArm = chest.getChild("right_arm");
        rightForearm = rightArm.getChild("right_forearm");
        leftArm = chest.getChild("left_arm");
        leftForearm = leftArm.getChild("left_forearm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createLayer(CubeDeformation grow) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition torso = root.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(34, 46).addBox(-7, -3, -4, 14, 4, 8, grow)
                .texOffs(0, 42).addBox(-5, -10, -3, 10, 8, 6, grow), PartPose.ZERO);
        PartDefinition chest = torso.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-9, -12, -5, 18, 12, 10, grow)
                .texOffs(60, 18).addBox(-3, -9, -6, 6, 6, 2, grow)
                .texOffs(100, 0).addBox(-8, -20, 3, 3, 10, 3, grow)
                .texOffs(100, 0).addBox(5, -20, 3, 3, 10, 3, grow), PartPose.offset(0, -10, 0));
        chest.addOrReplaceChild("gear", CubeListBuilder.create().texOffs(60, 0).addBox(-6, -6, -1, 12, 12, 2, grow), PartPose.offset(0, -5, 6.5f));
        chest.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -9, -4, 8, 9, 8, grow), PartPose.offset(0, -12, -1));
        PartDefinition rightArm = chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(60, 28).addBox(-5, -4, -4.5f, 8, 7, 9, grow)
                .texOffs(0, 58).addBox(-3.5f, 3, -2.5f, 5, 10, 5, grow), PartPose.offset(-12, -8, 0));
        rightArm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(22, 60).addBox(-3.5f, 0, -3.5f, 7, 11, 7, grow)
                .texOffs(52, 60).addBox(-4.5f, 10, -6, 9, 7, 12, grow), PartPose.offset(-1, 11, 0));
        PartDefinition leftArm = chest.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                .texOffs(60, 28).addBox(-3, -4, -4.5f, 8, 7, 9, grow)
                .texOffs(0, 58).addBox(-1.5f, 3, -2.5f, 5, 10, 5, grow), PartPose.offset(12, -8, 0));
        leftArm.addOrReplaceChild("left_forearm", CubeListBuilder.create().mirror()
                .texOffs(22, 60).addBox(-3.5f, 0, -3.5f, 7, 11, 7, grow)
                .texOffs(96, 28).addBox(-3, 11, -3, 6, 5, 6, grow), PartPose.offset(1, 11, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 82).addBox(-3, 0, -3, 6, 10, 6, grow)
                .texOffs(26, 82).addBox(-3.5f, 9, -4, 7, 12, 8, grow)
                .texOffs(58, 82).addBox(-4, 21, -7, 8, 3, 11, grow), PartPose.offset(-4.5f, 0, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                .texOffs(0, 82).addBox(-3, 0, -3, 6, 10, 6, grow)
                .texOffs(26, 82).addBox(-3.5f, 9, -4, 7, 12, 8, grow)
                .texOffs(58, 82).addBox(-4, 21, -7, 8, 3, 11, grow), PartPose.offset(4.5f, 0, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(HollowEngineer boss, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        gear.zRot = ageInTicks * 0.04f * boss.phase() * boss.phase();

        float stride = Mth.cos(limbSwing * 0.5f) * limbSwingAmount;
        rightLeg.xRot = stride;
        leftLeg.xRot = -stride;
        rightArm.xRot = -stride * 0.5f;
        leftArm.xRot = stride * 0.5f;
        torso.y = Math.abs(stride) * 1.2f;
        float breath = Mth.sin(ageInTicks * 0.08f);
        chest.xRot = 0.05f + breath * 0.02f;
        rightArm.zRot = 0.08f + breath * 0.02f;
        leftArm.zRot = -0.08f - breath * 0.02f;
        rightForearm.xRot = leftForearm.xRot = -0.25f;

        HollowEngineer.Attack attack = boss.attack();
        if (attack == HollowEngineer.Attack.NONE) return;
        float age = boss.attackAge(ageInTicks - boss.tickCount);
        float raise = ease(age / (attack.windup * 0.7f));
        float strike = ease((age - attack.windup + 2) / 4f);
        float settle = 1 - ease((age - attack.windup - attack.recovery + 6) / 6f);
        switch (attack) {
            case SWEEP -> {
                rightArm.xRot = settle * Mth.lerp(strike, -2.3f * raise, -0.7f);
                rightArm.yRot = settle * Mth.lerp(strike, 0.7f * raise, -0.9f);
                chest.yRot = settle * Mth.lerp(strike, 0.5f * raise, -0.6f);
            }
            case BOLTS -> {
                leftArm.xRot = settle * -1.45f * raise + head.xRot;
                leftForearm.xRot = -0.25f * (1 - raise * settle);
                // Kick back a little with each shot.
                if (age > attack.windup) leftArm.xRot -= 0.25f * settle * Math.max(0, 1 - (age - attack.windup) % 8 / 4f);
            }
            case SUMMON -> {
                rightArm.xRot = leftArm.xRot = settle * -2.6f * raise;
                rightArm.zRot = 0.4f * raise * settle;
                leftArm.zRot = -rightArm.zRot;
                head.xRot = -0.4f * raise * settle;
            }
            case SLAM -> {
                rightArm.xRot = leftArm.xRot = settle * Mth.lerp(strike, -2.9f * raise, -0.7f);
                chest.xRot = settle * Mth.lerp(strike, -0.3f * raise, 0.5f);
            }
            case NONE -> {}
        }
    }

    private static float ease(float t) {
        float x = Mth.clamp(t, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
