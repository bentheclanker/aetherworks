package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/** A root that breaks through the floor. The Wellmaw's renderer sets many of them up in lines and rings. */
final class RootSpikeModel {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("wellmaw"), "spike");

    /** Its tip points up; its foot is at 0. */
    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var low = mesh.getRoot().addOrReplaceChild("spike", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -12, -4, 8, 14, 8) // vein
                , PartPose.rotation(0.12f, 0, 0));
        var mid = low.addOrReplaceChild("mid", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-3, -11, -3, 6, 12, 6) // vein
                , PartPose.offsetAndRotation(0, -11, 0, -0.35f, 0, 0.1f));
        mid.addOrReplaceChild("tip", CubeListBuilder.create()
                .texOffs(32, 18).addBox(-1.5f, -10, -1.5f, 3, 11, 3) // bone
                , PartPose.offsetAndRotation(0, -10, 0, -0.35f, 0, 0.1f));
        return LayerDefinition.create(mesh, 64, 32);
    }

    private RootSpikeModel() {}
}
