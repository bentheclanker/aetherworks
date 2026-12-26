package com.aetherworks.client.finale;

import com.aetherworks.Aetherworks;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/** A plate that has torn loose. */
final class FallingPlateModel {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("falling_plate"), "main");

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("plate", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-16, -6, -15, 32, 6, 30) // sign
                .texOffs(0, 36).addBox(-11, -9, -10, 20, 3, 21) // trim
                .texOffs(82, 36).addBox(-19, -5, -9, 3, 4, 14) // bronze
                , PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    private FallingPlateModel() {}
}
