package com.aetherworks.client.model;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.Shardling;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Low six-legged body with a cluster of crystals on its back. */
public class ShardlingModel extends HierarchicalModel<Shardling> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("shardling"), "main");
    private static final float LEG_SPLAY = 0.65f;

    private final ModelPart root, body, head;
    private final ModelPart[] legs = new ModelPart[6];

    public ShardlingModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.head = body.getChild("head");
        for (int i = 0; i < 6; i++) legs[i] = root.getChild("leg" + i);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -2, -4, 6, 3, 8), PartPose.offset(0, 20, 0));
        body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 11).addBox(-2, -1.5f, -3, 4, 3, 3), PartPose.offset(0, 0, -3.5f));
        body.addOrReplaceChild("crystal_big", CubeListBuilder.create().texOffs(28, 0).addBox(-1.5f, -5, -1.5f, 3, 5, 3), PartPose.offsetAndRotation(0, -1.5f, 0.5f, -0.2f, 0.4f, 0.1f));
        body.addOrReplaceChild("crystal_mid", CubeListBuilder.create().texOffs(40, 0).addBox(-1, -4, -1, 2, 4, 2), PartPose.offsetAndRotation(1.6f, -1.5f, -1.8f, 0.3f, 0, 0.55f));
        body.addOrReplaceChild("crystal_small", CubeListBuilder.create().texOffs(48, 0).addBox(-1, -3, -1, 2, 3, 2), PartPose.offsetAndRotation(-1.7f, -1.5f, 2.2f, -0.4f, 0, -0.6f));
        for (int i = 0; i < 6; i++) {
            float side = i < 3 ? -1 : 1;
            root.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(56, 0).addBox(-0.5f, 0, -0.5f, 1, 5, 1),
                    PartPose.offsetAndRotation(side * 2.6f, 20, (i % 3 - 1) * 2.7f, 0, 0, -side * LEG_SPLAY));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Shardling shardling, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.6f;
        head.xRot = headPitch * Mth.DEG_TO_RAD * 0.6f;
        body.y += Mth.sin(ageInTicks * 0.15f) * 0.2f;
        for (int i = 0; i < 6; i++) {
            // Neighbouring legs step in turn, as on an insect.
            float phase = limbSwing * 1.6f + (i % 2 == 0 ? 0 : Mth.PI);
            legs[i].xRot = Mth.cos(phase) * 0.9f * limbSwingAmount;
            legs[i].y -= Math.max(0, Mth.sin(phase)) * 1.2f * limbSwingAmount;
        }
    }
}
