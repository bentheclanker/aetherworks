package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/** A splinter of crystal that flies with its tip ahead. */
final class TarnBoltModel {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("tarn_bolt"), "main");

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("bolt", CubeListBuilder.create()
                .texOffs(34, 0).addBox(-1.5f, -1.5f, -4, 3, 3, 8) // crystal
                .texOffs(0, 0).addBox(-0.5f, -0.5f, -8, 1, 1, 16) // crystal
                , PartPose.rotation(0, 0, 0.785f));
        return LayerDefinition.create(mesh, 64, 32);
    }

    private TarnBoltModel() {}
}
