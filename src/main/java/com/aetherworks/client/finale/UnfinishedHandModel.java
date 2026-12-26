package com.aetherworks.client.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.finale.UnfinishedHand;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** A hand of plates with light in its joints. It rests with the palm up, and turns over to strike. The left one is the mirror image of the right one. */
public class UnfinishedHandModel extends HierarchicalModel<UnfinishedHand> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("unfinished_hand"), "right"), LEFT_LAYER = new ModelLayerLocation(Aetherworks.id("unfinished_hand"), "left");
    /** Sideways place, how far forward, and size of each finger. */
    private static final float[][] FINGERS = {{10, -9, 0.95f}, {3.5f, -11, 1.05f}, {-3.5f, -11, 1}, {-10, -9, 0.85f}};
    private static final float MIDDLE = 10;

    private final ModelPart root, hand, thumb;
    private final ModelPart[] fingers = new ModelPart[FINGERS.length];

    public UnfinishedHandModel(ModelPart root) {
        this.root = root;
        hand = root.getChild("hand");
        thumb = hand.getChild("thumb");
        for (int i = 0; i < fingers.length; i++) fingers[i] = hand.getChild("finger" + i);
    }

    public static LayerDefinition createLayer(boolean left) {
        int side = left ? -1 : 1;
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition hand = mesh.getRoot().addOrReplaceChild("hand", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-13, -3, -10, 26, 9, 21) // emblem
                .texOffs(134, 0).addBox(-10, 5, -8, 20, 4, 17) // emblem
                .texOffs(134, 21).addBox(-9, -4, -7, 18, 2, 14) // core
                .texOffs(0, 30).addBox(-6, -2, 11, 12, 7, 5) // works
                , PartPose.offset(0, MIDDLE, 0));
        hand.addOrReplaceChild("edge", CubeListBuilder.create().texOffs(94, 0).addBox(-2, -2, -7, 4, 7, 16) /* trim */, PartPose.offset(14 * side, 0, 0));
        for (int i = 0; i < FINGERS.length; i++) finger(hand, "finger" + i, PartPose.offsetAndRotation(FINGERS[i][0] * side, -1, FINGERS[i][1], 0, FINGERS[i][0] * side * -0.02f, 0));
        finger(hand, "thumb", PartPose.offsetAndRotation(-14 * side, 0, 4, 0, 1.15f * side, 0));
        return LayerDefinition.create(mesh, 256, 64);
    }

    private static void finger(PartDefinition hand, String name, PartPose pose) {
        PartDefinition finger = hand.addOrReplaceChild(name, CubeListBuilder.create()
                .texOffs(238, 17).addBox(-2, -1, -3, 4, 5, 5) // joint
                .texOffs(208, 0).addBox(-3, -2, -12, 6, 7, 10) // trim
                , pose);
        PartDefinition middle = finger.addOrReplaceChild("middle", CubeListBuilder.create()
                .texOffs(240, 0).addBox(-2, -1, -3, 4, 5, 4) // joint
                .texOffs(208, 17).addBox(-3, -2, -11, 6, 7, 9) // trim
                , PartPose.offset(0, 0, -12));
        middle.addOrReplaceChild("tip", CubeListBuilder.create()
                .texOffs(238, 27).addBox(-2, -1, -3, 4, 5, 4) // joint
                .texOffs(94, 23).addBox(-3, -2, -10, 6, 6, 8) // trim
                , PartPose.offset(0, 0, -11));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(UnfinishedHand mob, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        pose(ageInTicks, mob.act(), mob.actAge(ageInTicks - mob.tickCount));
    }

    public void pose(float age, UnfinishedHand.Act act, float actAge) {
        root.getAllParts().forEach(ModelPart::resetPose);
        // Curl is how far the fingers bend, over how far the palm has turned down.
        float curl = 0.55f + 0.08f * Mth.sin(age * 0.07f), over = 0, spread = 0;
        switch (act) {
            case CHASE -> {
                over = UnfinishedModel.ease(actAge / 14);
                curl = Mth.lerp(over, curl, 0.25f);
            }
            case LOCK -> {
                // Draws back for the blow.
                over = 1;
                float pull = UnfinishedModel.ease(actAge / 10);
                curl = 0.25f - 0.35f * pull;
                spread = 0.12f * pull;
                hand.y -= 7 * pull * (1 - UnfinishedModel.ease((actAge - UnfinishedHand.LOCK_TICKS + 3) / 3));
                hand.zRot = 0.05f * Mth.sin(actAge * 2) * pull;
            }
            case DOWN -> {
                over = 1;
                curl = 0.12f;
                spread = 0.15f;
                hand.y += 3;
            }
            case RETURN -> {
                over = 1 - UnfinishedModel.ease(actAge / 16);
                curl = Mth.lerp(over, 0.55f, 0.12f);
            }
            case LIMP -> {
                over = 0;
                float limp = UnfinishedModel.ease(actAge / 10);
                curl = Mth.lerp(limp, 0.55f, 0.95f) + 0.02f * Mth.sin(age * 0.4f);
                hand.zRot = 0.3f * limp;
                hand.y += 6 * limp;
            }
            case REST -> hand.xRot = 0.08f * Mth.sin(age * 0.05f);
        }
        hand.zRot += over * Mth.PI;
        for (int i = 0; i < fingers.length; i++) {
            float size = FINGERS[i][2];
            bend(fingers[i], curl * (0.9f + 0.1f * i), size);
            fingers[i].yRot += -Math.signum(fingers[i].x) * spread * (Math.abs(FINGERS[i][0]) > 5 ? 1.4f : 0.5f);
        }
        bend(thumb, curl * 0.8f, 0.95f);
    }

    private static void bend(ModelPart finger, float curl, float size) {
        finger.xScale = finger.yScale = finger.zScale = size;
        finger.xRot -= curl;
        ModelPart middle = finger.getChild("middle"), tip = middle.getChild("tip");
        middle.xRot -= curl * 1.1f;
        tip.xRot -= curl * 0.9f;
    }
}
