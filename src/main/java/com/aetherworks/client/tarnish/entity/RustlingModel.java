package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.Rustling;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** A beetle with a broken gear for a shell. */
public class RustlingModel extends HierarchicalModel<Rustling> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("rustling"), "main");

    private final ModelPart root, body, shell, head, rightJaw, leftJaw;
    private final ModelPart[] legs = new ModelPart[6];

    public RustlingModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        shell = body.getChild("shell");
        head = body.getChild("head");
        rightJaw = head.getChild("right_jaw");
        leftJaw = head.getChild("left_jaw");
        for (int i = 0; i < 6; i++) legs[i] = root.getChild("leg" + i);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3, -1.5f, -4, 6, 3, 9) // iron
                , PartPose.offset(0, 20.5f, 0));
        var shell = body.addOrReplaceChild("shell", CubeListBuilder.create()
                .texOffs(30, 0).addBox(-3.5f, -2, -4, 7, 2, 8) // rust
                .texOffs(44, 10).addBox(-2, -3, -2, 4, 1, 4) // brass
                , PartPose.offsetAndRotation(0, -1, 1, -0.08f, 0, 0));
        // Teeth of the gear. One is missing.
        for (int i = 0; i < 8; i++) if (i != 2) {
            float turn = i * Mth.PI / 4;
            shell.addOrReplaceChild("tooth" + i, CubeListBuilder.create()
                    .texOffs(0, 12).addBox(-1, -1.8f, -6.3f, 2, 2, 3) // rust
                    , PartPose.offsetAndRotation(0, 0, 0, 0, turn, 0));
        }
        var head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(30, 10).addBox(-2, -1.5f, -3, 4, 3, 3) // face
                , PartPose.offset(0, 0, -4));
        head.addOrReplaceChild("right_jaw", CubeListBuilder.create()
                .texOffs(10, 12).addBox(-0.5f, -0.5f, -3, 1, 1, 3) // brass
                , PartPose.offsetAndRotation(-1.5f, 1, -2.5f, 0, 0.3f, 0));
        head.addOrReplaceChild("left_jaw", CubeListBuilder.create()
                .texOffs(18, 12).addBox(-0.5f, -0.5f, -3, 1, 1, 3) // brass
                , PartPose.offsetAndRotation(1.5f, 1, -2.5f, 0, -0.3f, 0));
        for (int i = 0; i < 6; i++) {
            int side = i % 2 == 0 ? -1 : 1;
            root.addOrReplaceChild("leg" + i, CubeListBuilder.create()
                    .texOffs(44, 15).addBox(side < 0 ? -5 : 0, -0.5f, -0.5f, 5, 1, 1) // iron
                    , PartPose.offsetAndRotation(side * 2.5f, 21, -2 + (i / 2) * 2.5f, 0, side * (i / 2 - 1) * -0.45f, side * 0.6f));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Rustling rustling, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        pose(ageInTicks, limbSwing, limbSwingAmount, netHeadYaw, headPitch, attackTime);
    }

    public void pose(float age, float swing, float amount, float yaw, float pitch, float bite) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = Mth.clamp(yaw, -40, 40) * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.5f;
        float jaw = 0.12f * Mth.sin(age * 0.35f) + 0.5f * Mth.sin(bite * Mth.PI);
        rightJaw.yRot += jaw;
        leftJaw.yRot -= jaw;
        shell.yRot = 0.03f * Mth.sin(age * 0.9f) + swing * 0.12f;
        body.y += 0.25f * Mth.sin(age * 0.2f);
        for (int i = 0; i < 6; i++) {
            float step = swing * 2.4f + ((i / 2 + i) % 2) * Mth.PI;
            legs[i].yRot += Mth.cos(step) * 0.6f * amount;
            legs[i].zRot += (i % 2 == 0 ? 1 : -1) * Math.max(0, Mth.sin(step)) * 0.5f * amount;
        }
    }
}
