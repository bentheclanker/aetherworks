package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.Weeper;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** A pale mask before a cluster of crystal, with a veil of splinters below. */
public class WeeperModel extends HierarchicalModel<Weeper> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("weeper"), "main");

    private final ModelPart root, head, veil, tears;
    private final ModelPart[] strands = new ModelPart[8], hanging = new ModelPart[3];

    public WeeperModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        veil = root.getChild("veil");
        tears = root.getChild("tears");
        for (int i = 0; i < strands.length; i++) strands[i] = veil.getChild("strand" + i);
        for (int i = 0; i < hanging.length; i++) hanging[i] = tears.getChild("tear" + i);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(30, 0).addBox(-4, -5, -5, 8, 11, 2) // mask
                .texOffs(8, 16).addBox(-2.5f, 6, -4.7f, 5, 2, 2) // chin
                .texOffs(0, 0).addBox(-4, -5, -3, 8, 9, 7) // shroud
                , PartPose.offset(0, 5, 0));
        float[][] crown = {{-3, -4, 1, -0.45f, 8}, {0, -5, 1, 0, 11}, {3, -4, 1, 0.45f, 8}};
        for (int i = 0; i < crown.length; i++) head.addOrReplaceChild("crown" + i, CubeListBuilder.create()
                .texOffs(50, 0).addBox(-1.5f, -9, -1.5f, 3, 10, 3) // crystal
                , PartPose.offsetAndRotation(crown[i][0], crown[i][1], crown[i][2], -0.25f, 0, crown[i][3]));
        var veil = root.addOrReplaceChild("veil", CubeListBuilder.create()
                .texOffs(38, 13).addBox(-3, 0, -2, 6, 5, 5) // shroud
                , PartPose.offset(0, 9, 0));
        for (int i = 0; i < 8; i++) {
            float turn = i * Mth.PI / 4;
            veil.addOrReplaceChild("strand" + i, CubeListBuilder.create()
                    .texOffs(30, 13).addBox(-1.5f, 0, -0.5f, 3, 11, 1) // strand
                    , PartPose.offsetAndRotation(Mth.sin(turn) * 3, 2, 0.5f + Mth.cos(turn) * 2.5f, 0.16f, turn, 0));
        }
        var tears = root.addOrReplaceChild("tears", CubeListBuilder.create(), PartPose.offset(0, 6, 0));
        for (int i = 0; i < 3; i++) tears.addOrReplaceChild("tear" + i, CubeListBuilder.create()
                .texOffs(0, 16).addBox(-1, -3, -1, 2, 6, 2) // crystal
                , PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Weeper weeper, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        pose(ageInTicks, limbSwingAmount, netHeadYaw, headPitch, weeper.glow(ageInTicks - weeper.tickCount));
    }

    /** The three tears circle it, and come together before its face when it is about to shoot. */
    public void pose(float age, float speed, float yaw, float pitch, float glow) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float bob = Mth.sin(age * 0.1f);
        head.y += bob;
        veil.y += bob * 0.7f;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD - 0.15f * glow;
        veil.yRot = yaw * Mth.DEG_TO_RAD * 0.5f;
        veil.xRot = Math.min(1, speed) * 0.4f;
        for (int i = 0; i < strands.length; i++) strands[i].xRot += 0.1f * Mth.sin(age * 0.13f + i * 0.8f) + 0.25f * glow;
        for (int i = 0; i < hanging.length; i++) {
            float turn = age * 0.07f + i * Mth.TWO_PI / 3, face = yaw * Mth.DEG_TO_RAD;
            float x = Mth.lerp(glow, Mth.sin(turn) * 9, (i - 1) * 4 * Mth.cos(face) - Mth.sin(face) * 9), z = Mth.lerp(glow, Mth.cos(turn) * 9, (1 - i) * 4 * Mth.sin(face) - Mth.cos(face) * 9);
            hanging[i].setPos(x, Mth.lerp(glow, Mth.sin(age * 0.12f + i * 2) * 1.5f, 2), z);
            hanging[i].xRot = glow * Mth.HALF_PI;
            hanging[i].yRot = glow * face;
        }
    }
}
