package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.WellAnchor;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** A crystal that is pointed at both ends, in a band of bronze that turns the other way. */
public class WellAnchorModel extends HierarchicalModel<WellAnchor> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("well_anchor"), "main");

    private final ModelPart root, crystal, band;

    public WellAnchorModel(ModelPart root) {
        this.root = root;
        crystal = root.getChild("crystal");
        band = root.getChild("band");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var crystal = mesh.getRoot().addOrReplaceChild("crystal", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5, -5, -5, 10, 10, 10) // crystal
                .texOffs(0, 20).addBox(-3.5f, -10, -3.5f, 7, 5, 7) // crystal
                .texOffs(28, 20).addBox(-3.5f, 5, -3.5f, 7, 5, 7) // crystal
                .texOffs(20, 32).addBox(-2, -14, -2, 4, 4, 4) // crystal
                .texOffs(36, 32).addBox(-2, 10, -2, 4, 4, 4) // crystal
                , PartPose.offset(0, 9, 0));
        // Splinters that stand out at the corners.
        for (int i = 0; i < 4; i++) crystal.addOrReplaceChild("splinter" + i, CubeListBuilder.create()
                .texOffs(40, 0).addBox(-1.5f, -5, -8, 3, 10, 3) // crystal
                , PartPose.rotation(0, (i + 0.5f) * Mth.HALF_PI, 0));
        var band = mesh.getRoot().addOrReplaceChild("band", CubeListBuilder.create(), PartPose.offset(0, 9, 0));
        for (int i = 0; i < 4; i++) band.addOrReplaceChild("side" + i, CubeListBuilder.create()
                .texOffs(20, 40).addBox(-8, -2.5f, -8.5f, 16, 5, 2) // bronze
                .texOffs(0, 32).addBox(-4, -4, -9.5f, 8, 8, 2) // key
                , PartPose.rotation(0, i * Mth.HALF_PI, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(WellAnchor anchor, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        pose(ageInTicks, anchor.getHealth() / anchor.getMaxHealth());
    }

    /** Trembles more the closer it is to breaking. */
    public void pose(float age, float health) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float bob = Mth.sin(age * 0.08f) * 1.5f, shake = (1 - health) * 0.12f;
        crystal.y += bob;
        band.y += bob;
        crystal.yRot = age * 0.04f;
        crystal.zRot = Mth.sin(age * 1.7f) * shake;
        band.yRot = -age * 0.03f;
        band.xRot = 0.08f * Mth.sin(age * 0.05f);
        band.zRot = Mth.cos(age * 1.3f) * shake;
    }
}
