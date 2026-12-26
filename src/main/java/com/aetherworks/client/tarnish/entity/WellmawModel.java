package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.Wellmaw;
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

/**
 * A mouth of bone round a whirl of light, on a stump of roots. The stump stands still; the mouth turns.
 * tools/textures/tarnish_mobs.py paints each box in the way that the word behind it says.
 */
public class WellmawModel extends HierarchicalModel<Wellmaw> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("wellmaw"), "main");
    public static final ModelLayerLocation SHIELD_LAYER = new ModelLayerLocation(Aetherworks.id("wellmaw"), "shield");

    private static final int TEETH = 14;
    /** Direction in degrees, length and thickness of each root, and whether a bronze plate lies on its knee. */
    private static final float[][] ROOTS = {{24, 1.05f, 1.1f, 1}, {-20, 1.12f, 1.1f, 1}, {68, 1, 1, 0}, {-64, 1.05f, 0.95f, 1}, {112, 0.95f, 1, 1}, {-108, 1, 1, 0}, {158, 0.9f, 1.1f, 0}, {-155, 1, 1, 1}};
    /** How long each tooth is, clockwise from the top. */
    private static final float[] BITE = {0.95f, 1.3f, 0.7f, 1.15f, 0.55f, 1, 1.25f, 0.6f, 1.2f, 0.75f, 1.1f, 0.5f, 1.3f, 0.9f};

    private final ModelPart root, base, maw, whirl, eddy, heart, leftHorn, rightHorn;
    private final ModelPart[] teeth = new ModelPart[TEETH], ring = new ModelPart[TEETH], limbs = new ModelPart[ROOTS.length];

    public WellmawModel(ModelPart root) {
        this.root = root;
        base = root.getChild("base");
        maw = root.getChild("maw");
        whirl = maw.getChild("whirl");
        eddy = maw.getChild("eddy");
        heart = maw.getChild("heart");
        leftHorn = maw.getChild("left_horn");
        rightHorn = maw.getChild("right_horn");
        for (int i = 0; i < TEETH; i++) {
            ring[i] = maw.getChild("ring" + i);
            teeth[i] = ring[i].getChild("tooth");
        }
        for (int i = 0; i < limbs.length; i++) limbs[i] = base.getChild("limb" + i);
    }

    public static LayerDefinition createLayer(CubeDeformation grow) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        stump(root.addOrReplaceChild("base", CubeListBuilder.create()
                .texOffs(198, 0).addBox(-14, -4, -10, 28, 28, 22, grow) // bark
                , PartPose.ZERO), grow);
        PartDefinition maw = root.addOrReplaceChild("maw", CubeListBuilder.create()
                .texOffs(82, 0).addBox(-20, -19, -3, 40, 38, 18, grow) // bark
                .texOffs(326, 40).addBox(-23.5f, -12, -1, 47, 25, 14, grow) // bark
                .texOffs(0, 0).addBox(-13, -23.5f, -1.5f, 26, 46, 15, grow) // bark
                .texOffs(0, 61).addBox(-15, -15, 15, 30, 28, 6, grow) // bark
                .texOffs(302, 79).addBox(-10, 17, -5, 20, 12, 18, grow) // bark
                .texOffs(406, 0).addBox(-19, -19, -5, 38, 38, 1, grow) // void
                , PartPose.offset(0, -22.5f, 0));
        maw.addOrReplaceChild("whirl", CubeListBuilder.create().texOffs(326, 0).addBox(-20, -20, 0, 40, 40, 0) /* whirl */, PartPose.offset(0, 0, -6.2f));
        maw.addOrReplaceChild("eddy", CubeListBuilder.create().texOffs(72, 91).addBox(-12, -12, 0, 24, 24, 0) /* eddy */, PartPose.offset(0, 0, -7.4f));
        maw.addOrReplaceChild("heart", CubeListBuilder.create().texOffs(302, 53).addBox(-3, -3, 0, 6, 6, 0) /* heart */, PartPose.offset(0, 0, -8.4f));
        mouth(maw, grow);
        bark(maw, grow);
        crown(maw, grow);
        return LayerDefinition.create(mesh, 512, 256);
    }

    /** Eight roots that reach out and hold on to the ground, and thin ones between them. */
    private static void stump(PartDefinition base, CubeDeformation grow) {
        for (int i = 0; i < ROOTS.length; i++) {
            float[] r = ROOTS[i];
            float turn = r[0] * Mth.DEG_TO_RAD, steep = 0.86f + (i % 3) * 0.08f;
            boolean lit = i % 3 == 0;
            PartDefinition thigh = base.addOrReplaceChild("limb" + i, lit ? CubeListBuilder.create()
                    .texOffs(198, 50).addBox(-6, -5.5f, -19, 12, 11, 24, grow) // vein
                    : CubeListBuilder.create()
                    .texOffs(82, 56).addBox(-6, -5.5f, -19, 12, 11, 24, grow) // bark
                    , PartPose.offsetAndRotation(-Mth.sin(turn) * 13, 2 + (i % 2), -Mth.cos(turn) * 8, steep, turn, 0));
            PartDefinition shin = thigh.addOrReplaceChild("shin", CubeListBuilder.create()
                    .texOffs(154, 85).addBox(-5, -4.5f, -15 * r[1], 10, 9, 17, grow) // vein
                    , PartPose.offsetAndRotation(0, 0.5f, -17, 0.34f - steep, (i % 2 == 0 ? 0.14f : -0.17f), 0));
            PartDefinition toe = shin.addOrReplaceChild("toe", CubeListBuilder.create()
                    .texOffs(304, 109).addBox(-4.5f, -4, -9, 9, 8, 11, grow) // bark
                    .texOffs(38, 113).addBox(-5, -4.5f, -14, 10, 9, 7, grow) // bronze
                    , PartPose.offsetAndRotation(0, 0.5f, -14 * r[1], -0.34f, (i % 2 == 0 ? -0.2f : 0.2f), 0));
            if (r[3] > 0) shin.addOrReplaceChild("plate", CubeListBuilder.create()
                    .texOffs(38, 95).addBox(-6.5f, -8, -4, 13, 14, 4, grow) // key
                    .texOffs(374, 126).addBox(-5.5f, -7.5f, 0, 11, 4, 9, grow) // bronze
                    , PartPose.offsetAndRotation(0, 0, -5, 0.05f, 0, 0));
            if (i % 2 == 0) base.addOrReplaceChild("rootlet" + i, CubeListBuilder.create()
                    .texOffs(378, 79).addBox(-3, -3, -20, 6, 6, 22, grow) // bark
                    , PartPose.offsetAndRotation(-Mth.sin(turn + 0.42f) * 12, 11, -Mth.cos(turn + 0.42f) * 9, 0.5f, turn + 0.42f, 0));
        }
        // Broken ribs that stick out of the stump.
        for (int side = -1; side <= 1; side += 2) {
            PartDefinition rib = base.addOrReplaceChild(side < 0 ? "right_rib" : "left_rib", CubeListBuilder.create()
                    .texOffs(432, 122).addBox(-7, -3.5f, -3.5f, 14, 7, 7, grow) // bone
                    , PartPose.offsetAndRotation(side * 27, -1, 3, 0, 0, side * 0.35f));
            rib.addOrReplaceChild("end", CubeListBuilder.create()
                    .texOffs(484, 0).addBox(-3, -2, -3, 6, 16, 6, grow) // bone
                    , PartPose.offsetAndRotation(side * 5, 1, 0, 0, 0, side * -0.4f));
        }
    }

    /** A ring of bone with teeth that point inwards. */
    private static void mouth(PartDefinition maw, CubeDeformation grow) {
        for (int i = 0; i < TEETH; i++) {
            float angle = i * Mth.TWO_PI / TEETH;
            // No two neighbours lie in one plane, or they would flicker.
            float far = 21.8f + new float[]{0, 0.9f, -0.3f, 1.3f, 0.4f}[i % 5];
            PartDefinition part = maw.addOrReplaceChild("ring" + i, i % 3 == 1 ? CubeListBuilder.create()
                    .texOffs(260, 109).addBox(-5, -4, -6, 10, 7, 12, grow) // bone
                    : CubeListBuilder.create()
                    .texOffs(164, 111).addBox(-5.5f, -3.5f, -5, 11, 6, 11, grow) // bone
                    , PartPose.offsetAndRotation(Mth.sin(angle) * far, -Mth.cos(angle) * far, -7.5f - (i % 2) * 0.9f, 0, 0, angle + (i % 4 - 1.5f) * 0.06f));
            part.addOrReplaceChild("tooth", CubeListBuilder.create()
                    .texOffs(302, 44).addBox(-2, -2, -2, 4, 5, 4, grow) // tooth
                    .texOffs(314, 53).addBox(-1.5f, 3, -1, 3, 3, 2, grow) // tip
                    .texOffs(508, 0).addBox(-0.5f, 6, -0.5f, 1, 3, 1, grow) // tip
                    , PartPose.offsetAndRotation(0, 2.5f, -3.5f, 0.12f, 0, i % 2 == 0 ? 0.12f : -0.1f));
        }
    }

    /** Thick roots that hold the ring, from behind and from the sides. */
    private static void bark(PartDefinition maw, CubeDeformation grow) {
        int vines = 12;
        for (int i = 0; i < vines; i++) {
            float angle = (i + 0.5f) * Mth.TWO_PI / vines;
            float far = 25.5f + (i % 3) * 0.8f;
            maw.addOrReplaceChild("vine" + i, i % 4 == 1 ? CubeListBuilder.create()
                    .texOffs(434, 103).addBox(-8, -4, -5, 16, 8, 11, grow) // vein
                    : CubeListBuilder.create()
                    .texOffs(378, 107).addBox(-8, -4, -5, 16, 8, 11, grow) // bark
                    , PartPose.offsetAndRotation(Mth.sin(angle) * far, -Mth.cos(angle) * far, -2.5f + (i % 2) * 1.6f, 0, (i % 2 == 0 ? 0.12f : -0.12f), angle + (i % 2 == 0 ? 0.2f : -0.16f)));
        }
        // Over the back, crosswise.
        float[][] back = {{-9, -4, 0.5f, 0}, {10, 2, -0.35f, 0.9f}, {0, 6, 1.3f, 1.7f}, {3, -13, 1.75f, 0.6f}};
        for (int i = 0; i < back.length; i++) maw.addOrReplaceChild("spine" + i, CubeListBuilder.create()
                .texOffs(298, 0).addBox(-4, -19, 0, 8, 38, 6, grow) // vein
                , PartPose.offsetAndRotation(back[i][0], back[i][1], 17.5f + back[i][3], 0, 0, back[i][2]));
        // Two that climb up beside the mouth.
        for (int side = -1; side <= 1; side += 2) maw.addOrReplaceChild(side < 0 ? "right_flank" : "left_flank", CubeListBuilder.create()
                .texOffs(448, 39).addBox(-5, -14, -6, 10, 24, 11, grow) // vein
                , PartPose.offsetAndRotation(side * 20, 18.5f, 1, -0.1f, side * -0.4f, side * -0.22f));
        for (int i = 0; i < 6; i++) {
            float angle = (i + 0.5f) * Mth.TWO_PI / 6;
            maw.addOrReplaceChild("strand" + i, CubeListBuilder.create()
                    .texOffs(208, 85).addBox(-3, -3, -9, 6, 6, 20, grow) // vein
                    , PartPose.offsetAndRotation(Mth.sin(angle) * 21, -Mth.cos(angle) * 21, 9, Mth.cos(angle) * 0.35f, Mth.sin(angle) * 0.35f, 0));
        }
    }

    /** Horns, ribs, and the bronze that once was meant to hold it shut. */
    private static void crown(PartDefinition maw, CubeDeformation grow) {
        maw.addOrReplaceChild("keystone", CubeListBuilder.create()
                .texOffs(0, 95).addBox(-6.5f, -9, -5, 13, 14, 6, grow) // key
                .texOffs(120, 111).addBox(-5, -9.5f, 1, 10, 6, 12, grow) // bronze
                , PartPose.offsetAndRotation(1, -24, -8.5f, -0.3f, 0, 0.08f));
        for (int side = -1; side <= 1; side += 2) {
            String name = side < 0 ? "right_" : "left_";
            maw.addOrReplaceChild(name + "clamp", CubeListBuilder.create()
                    .texOffs(208, 111).addBox(-6, -5.5f, -5, 12, 11, 6, grow) // key
                    .texOffs(448, 74).addBox(side < 0 ? -7 : 2, -4.5f, 0, 5, 9, 20, grow) // bronze
                    , PartPose.offsetAndRotation(side * 26.5f, 2, -10.5f, 0, side * -0.35f, side * 0.06f));
            maw.addOrReplaceChild(name + "bracket", CubeListBuilder.create()
                    .texOffs(474, 122).addBox(-5.5f, -2.5f, -4, 11, 5, 7, grow) // bronze
                    .texOffs(490, 39).addBox(side < 0 ? 0 : -5, 2, -3.5f, 5, 9, 5, grow) // bronze
                    , PartPose.offsetAndRotation(side * 9.5f, 27, -7, 0, 0, side * -0.15f));
            maw.addOrReplaceChild(name + "shoulder", CubeListBuilder.create()
                    .texOffs(0, 115).addBox(-4, -3, -4, 8, 6, 9, grow) // bronze
                    , PartPose.offsetAndRotation(side * 16, -23, 0, 0, 0, side * 0.6f));
            PartDefinition slab = maw.addOrReplaceChild(name + "slab", CubeListBuilder.create()
                    .texOffs(270, 50).addBox(-3.5f, -15, -4.5f, 7, 26, 9, grow) // bone
                    , PartPose.offsetAndRotation(side * 27, -5, 4, 0, 0, side * 0.1f));
            slab.addOrReplaceChild("spur", CubeListBuilder.create()
                    .texOffs(260, 85).addBox(-3, -12, -3.5f, 6, 14, 7, grow) // bone
                    , PartPose.offsetAndRotation(side * -4, -13, 1, 0, 0, side * 0.12f));
        }
        PartDefinition right = maw.addOrReplaceChild("right_horn", CubeListBuilder.create()
                .texOffs(154, 56).addBox(-4.5f, -12, -4, 9, 16, 8, grow) // bone
                .texOffs(72, 115).addBox(2.5f, -7, -3, 7, 9, 6, grow) // bone
                , PartPose.offsetAndRotation(-9, -24, 3, 0.05f, 0, -0.06f));
        right.addOrReplaceChild("tip", CubeListBuilder.create()
                .texOffs(120, 91).addBox(-3.5f, -13, -3, 7, 14, 6, grow) // bone
                , PartPose.offsetAndRotation(-1, -11, 0, 0, 0, 0.03f));
        PartDefinition left = maw.addOrReplaceChild("left_horn", CubeListBuilder.create()
                .texOffs(344, 109).addBox(-4, -7, -3.5f, 8, 11, 7, grow) // bone
                , PartPose.offsetAndRotation(12, -24, 3, 0.05f, 0, 0.3f));
        left.addOrReplaceChild("tip", CubeListBuilder.create()
                .texOffs(484, 22).addBox(-2.5f, -11, -2.5f, 5, 12, 5, grow) // bone
                , PartPose.offsetAndRotation(1.5f, -5, 0, 0, 0, -0.08f));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Wellmaw boss, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float partial = ageInTicks - boss.tickCount;
        pose(ageInTicks, netHeadYaw, headPitch, boss.attack(), boss.attackAge(partial), boss.phase(), boss.deathTime > 0 ? (boss.deathTime + partial) / Wellmaw.DEATH_TICKS : 0);
    }

    /** Everything that moves. Death goes from 0 to 1. */
    public void pose(float age, float yaw, float pitch, Wellmaw.Attack attack, float attackAge, int phase, float death) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float breath = Mth.sin(age * 0.06f), windup = attack.windup, raise = ease(attackAge / Math.max(1, windup * 0.8f));
        float strike = ease((attackAge - windup + 1) / 4f), settle = 1 - ease((attackAge - windup - attack.recovery + 8) / 8f);
        maw.yRot = yaw * Mth.DEG_TO_RAD;
        maw.xRot = pitch * Mth.DEG_TO_RAD * 0.6f + breath * 0.02f;
        maw.y += breath * 0.5f;
        float spin = age * (0.05f + 0.03f * phase), open = 0.12f * breath, push = 0, lift = 0;
        for (int i = 0; i < limbs.length; i++) limbs[i].xRot += 0.02f * Mth.sin(age * 0.05f + i * 1.9f);

        switch (attack) {
            case EMERGE -> {
                float up = ease(attackAge / windup);
                lift = (1 - up) * 78;
                open = strike * settle * 0.6f;
                maw.zRot = (1 - up) * 0.25f * Mth.sin(age * 0.5f);
                if (attackAge > windup) maw.xRot -= 0.3f * strike * settle;
            }
            case ROOTS, RING, CALL, SEEK -> {
                // Draws itself up, then drives its roots into the ground.
                float high = raise * (1 - strike) * settle, low = strike * settle;
                maw.y += -5 * high + 4 * low;
                maw.xRot += -0.18f * high + 0.16f * low;
                int step = attack == Wellmaw.Attack.ROOTS ? 2 : 1;
                for (int i = 0; i < limbs.length; i += step) limbs[i].xRot += -0.3f * high + 0.08f * low;
                if (attack == Wellmaw.Attack.CALL) maw.zRot = 0.12f * Mth.sin(attackAge * 0.9f) * settle;
            }
            case BOLTS -> {
                open = 0.5f * raise * settle;
                spin += attackAge * 0.25f;
                maw.xRot -= 0.1f * raise * settle;
            }
            case PULL -> {
                open = 0.7f * raise * settle;
                spin += attackAge * 0.35f;
                push = -3 * raise * settle;
                float bite = attackAge - windup - Wellmaw.PULL_TICKS;
                if (bite > -4) {
                    float shut = ease((bite + 4) / 4f) * (1 - ease((bite - 4) / 6f));
                    open = Mth.lerp(shut, open, -0.9f);
                    push = Mth.lerp(shut, push, -14);
                }
            }
            case BITE -> {
                open = settle * Mth.lerp(strike, 0.7f * raise, -0.9f);
                push = settle * Mth.lerp(strike, 5 * raise, -14);
                maw.xRot += settle * Mth.lerp(strike, -0.2f * raise, 0.25f);
            }
            case STUNNED -> {
                float limp = ease(attackAge / 10) * settle;
                maw.xRot += limp * (0.3f + 0.03f * Mth.sin(age * 0.3f));
                maw.y += 5 * limp;
                maw.zRot = 0.1f * limp;
                open = 0.4f * limp;
                spin = age * 0.02f;
            }
            case NONE -> {}
        }
        if (death > 0) {
            float fall = ease(death * 1.15f);
            maw.zRot += 0.15f * Mth.sin(age * 1.4f) * (1 - fall);
            maw.xRot += 0.5f * fall;
            lift += 82 * fall * fall;
            open = 0.8f - 1.6f * fall;
            spin += death * death * 12;
        }
        base.y += lift;
        maw.y += lift;
        // Straight ahead of the mouth, wherever it looks.
        maw.x += Mth.sin(maw.yRot) * push;
        maw.z += Mth.cos(maw.yRot) * push;

        whirl.zRot = -spin;
        eddy.zRot = -spin * 1.8f;
        heart.zRot = spin * 0.7f;
        float beat = 1 + 0.12f * Mth.sin(age * (0.1f + 0.07f * phase));
        heart.xScale = heart.yScale = beat * (1 + Math.max(0, open));
        for (int i = 0; i < TEETH; i++) {
            float out = Math.max(0, open), in = Math.max(0, -open);
            teeth[i].yScale = BITE[i] * (1 + in * 0.9f - out * 0.25f);
            teeth[i].xScale = teeth[i].zScale = 0.85f + 0.2f * BITE[i];
            teeth[i].xRot -= out * 0.9f;
            float angle = i * Mth.TWO_PI / TEETH, wide = out * 1.6f - in * 3;
            ring[i].x += Mth.sin(angle) * wide;
            ring[i].y -= Mth.cos(angle) * wide;
        }
        leftHorn.zRot += 0.03f * breath;
        rightHorn.zRot -= 0.03f * breath;
    }

    static float ease(float t) {
        float x = Mth.clamp(t, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
