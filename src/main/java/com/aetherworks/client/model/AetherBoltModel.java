package com.aetherworks.client.model;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.AetherBolt;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/** A sliver of light pointing along its flight. */
public class AetherBoltModel extends HierarchicalModel<AetherBolt> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("aether_bolt"), "main");

    private final ModelPart root, bolt;

    public AetherBoltModel(ModelPart root) {
        this.root = root;
        this.bolt = root.getChild("bolt");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("bolt", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1.5f, -1.5f, -4, 3, 3, 8)
                .texOffs(0, 11).addBox(-0.5f, -0.5f, -7, 1, 1, 14), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(AetherBolt entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        bolt.zRot = ageInTicks * 0.5f;
    }
}
