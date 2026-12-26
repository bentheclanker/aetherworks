package com.aetherworks.client.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.finale.Unfinished;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Half a statue on a scaffold: a torso of pale plates round a core of light, half a face, and a broken halo. The side to
 * the left of whoever looks at it is finished, the other one is not. Its hands are creatures of their own.
 * tools/textures/finale.py paints each box in the way that the word behind it says.
 */
public class UnfinishedModel extends HierarchicalModel<Unfinished> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Aetherworks.id("unfinished"), "main");

    private static final int HALO = 20, CHIPS = 7, CABLES = 6;
    private static final float HALO_RADIUS = 33;
    /** Which pieces of the halo have their plates, and which one is missing. */
    private static final int PLATED = 0b00000000000000101111, MISSING = 1 << 19;
    /** Sideways place, height and turn of each plate over the ribs, and how deep it lies. */
    private static final float[][] RIBS = {{-11, -14, -0.32f, -13.5f}, {-22, -8, -0.62f, -12}, {-31, 2, -1.05f, -9}, {-34, 14, -1.45f, -5}, {-26, 19, 0.42f, -10}, {-13, 24, 0.28f, -12.5f},
            {14, 21, -0.26f, -12.5f}, {25, 15, -0.55f, -9.5f}, {31, 5, -1.1f, -6}};

    private final ModelPart root, body, core, heart, head, halo, lower, pendulum, rightShoulder, leftShoulder, rightShutter, leftShutter, bigCog, smallCog, headCog;
    private final ModelPart[] pieces = new ModelPart[HALO], chips = new ModelPart[CHIPS], ribs = new ModelPart[RIBS.length], cables = new ModelPart[CABLES];
    private final ModelPart[] cloths;

    public UnfinishedModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        core = body.getChild("core");
        heart = body.getChild("heart");
        head = body.getChild("head");
        halo = body.getChild("halo");
        lower = body.getChild("lower");
        pendulum = lower.getChild("pendulum");
        rightShoulder = body.getChild("right_shoulder");
        leftShoulder = body.getChild("left_shoulder");
        rightShutter = body.getChild("right_shutter");
        leftShutter = body.getChild("left_shutter");
        bigCog = body.getChild("big_cog");
        smallCog = body.getChild("small_cog");
        headCog = head.getChild("cog");
        for (int i = 0; i < HALO; i++) if (hasPiece(i)) pieces[i] = halo.getChild("piece" + i);
        for (int i = 0; i < CHIPS; i++) chips[i] = body.getChild("chip" + i);
        for (int i = 0; i < ribs.length; i++) ribs[i] = body.getChild("rib" + i);
        for (int i = 0; i < CABLES; i++) cables[i] = lower.getChild("cable" + i);
        cloths = new ModelPart[]{lower.getChild("banner"), rightShoulder.getChild("banner"), leftShoulder.getChild("banner")};
    }

    private static boolean hasPiece(int i) {
        return (MISSING >> i & 1) == 0;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-24, -17, -4, 48, 34, 15) // works
                .texOffs(302, 60).addBox(-32, -21, -2, 64, 9, 12) // works
                , PartPose.offset(0, -55, 0));
        body.addOrReplaceChild("core", CubeListBuilder.create().texOffs(224, 0).addBox(-13, -13, -4, 26, 26, 7) /* core */, PartPose.offset(0, 0, -5));
        body.addOrReplaceChild("heart", CubeListBuilder.create().texOffs(76, 74).addBox(-7, -7, -3, 14, 14, 5) /* heart */, PartPose.offset(0, 0, -8));
        chest(body);
        head(body);
        halo(body);
        shoulders(body);
        lower(body);
        return LayerDefinition.create(mesh, 512, 128);
    }

    private static void chest(PartDefinition body) {
        // The cross that holds the core.
        body.addOrReplaceChild("cage", CubeListBuilder.create()
                .texOffs(366, 0).addBox(-2, -14, -13, 4, 29, 3) // bronze
                .texOffs(76, 108).addBox(-6, -4, -14, 12, 4, 3) // bronze
                .texOffs(336, 109).addBox(-4, -15, -14, 9, 3, 3) // bronze
                .texOffs(46, 109).addBox(-5, 12, -14, 10, 3, 3) // bronze
                .texOffs(108, 103).addBox(-21, -2, -12, 13, 4, 3) // bronze
                .texOffs(236, 109).addBox(8, -1, -12, 10, 3, 3) // bronze
                , PartPose.ZERO);
        body.addOrReplaceChild("hoops", CubeListBuilder.create()
                .texOffs(0, 109).addBox(-29, 7, -11, 20, 3, 3) // bronze
                .texOffs(146, 102).addBox(15, 5, -9, 15, 4, 4) // bronze
                .texOffs(150, 0).addBox(28, -14, -7, 3, 36, 3) // bronze
                .texOffs(126, 0).addBox(18, -20, -9, 3, 38, 3) // bronze
                .texOffs(138, 0).addBox(-29, -18, -6, 3, 38, 3) // bronze
                , PartPose.ZERO);
        for (int i = 0; i < RIBS.length; i++) {
            float[] r = RIBS[i];
            body.addOrReplaceChild("rib" + i, i % 3 == 2 ? CubeListBuilder.create()
                    .texOffs(146, 87).addBox(-9, -5, -2, 18, 10, 5) // plate
                    : CubeListBuilder.create()
                    .texOffs(372, 81).addBox(-10, -6, -2, 19, 12, 5) // plate
                    .texOffs(262, 99).addBox(9, -2, -1, 3, 7, 4) // plate
                    , PartPose.offsetAndRotation(r[0], r[1], r[3], 0, r[0] * -0.018f, r[2]));
        }
        // They close over the core in the first part of the fight.
        body.addOrReplaceChild("right_shutter", CubeListBuilder.create().texOffs(342, 32).addBox(-13, -12, -1, 13, 24, 3) /* trim */, PartPose.offset(0, 0, -15));
        body.addOrReplaceChild("left_shutter", CubeListBuilder.create().texOffs(224, 33).addBox(0, -12, -1, 13, 24, 3) /* trim */, PartPose.offset(0, 0, -15.4f));
        body.addOrReplaceChild("big_cog", CubeListBuilder.create().texOffs(256, 60).addBox(-10, -10, -1, 20, 20, 3) /* cog */, PartPose.offset(14, -14, -13));
        body.addOrReplaceChild("small_cog", CubeListBuilder.create().texOffs(420, 81).addBox(-7, -7, -1, 14, 14, 3) /* cog */, PartPose.offset(-17, 13, -13.5f));
        // The collar, whole on one side and a rail on the other.
        body.addOrReplaceChild("collar", CubeListBuilder.create()
                .texOffs(302, 81).addBox(-12, -4, -6, 23, 7, 12) // trim
                , PartPose.offsetAndRotation(-12, -22, -5, 0.15f, 0, 0.16f));
        body.addOrReplaceChild("rail", CubeListBuilder.create()
                .texOffs(106, 110).addBox(-2, -2, -4, 16, 3, 3) // bronze
                .texOffs(454, 81).addBox(11, 1, -5, 9, 12, 5) // plate
                , PartPose.offsetAndRotation(5, -23, -5, 0, 0, 0.3f));
        body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(182, 67).addBox(-2, -14, -3, 4, 16, 4) // rod
                .texOffs(146, 67).addBox(-8, -14, -2, 4, 15, 5) // works
                .texOffs(164, 67).addBox(4, -14, -2, 4, 15, 5) // works
                .texOffs(372, 111).addBox(-6, -10, -4, 12, 2, 2) // bronze
                , PartPose.offset(0, -21, 1));
    }

    private static void head(PartDefinition body) {
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(162, 0).addBox(-13, -25, -8, 13, 23, 14) // mask
                .texOffs(0, 95).addBox(-11, -28, -6, 9, 3, 11) // plate
                .texOffs(92, 49).addBox(-15, -21, -5, 2, 15, 10) // plate
                .texOffs(372, 98).addBox(-10, -2, -7, 8, 3, 10) // plate
                .texOffs(116, 67).addBox(0, -14, -8, 3, 9, 12) // plate
                .texOffs(262, 83).addBox(0, -24, -7, 2, 5, 11) // plate
                .texOffs(472, 31).addBox(0, -22, -3, 9, 19, 8) // works
                .texOffs(480, 0).addBox(9, -31, -6, 2, 29, 2) // bronze
                .texOffs(468, 98).addBox(4, -32, -6, 2, 10, 2) // bronze
                .texOffs(272, 55).addBox(4, -32, -6, 7, 2, 2) // bronze
                .texOffs(486, 110).addBox(1, -23, -5, 10, 2, 2) // bronze
                .texOffs(428, 114).addBox(2, -6, -5, 9, 2, 2) // bronze
                , PartPose.offset(0, -32, -2));
        head.addOrReplaceChild("cog", CubeListBuilder.create().texOffs(40, 95).addBox(-6, -6, -1, 12, 12, 2) /* cog */, PartPose.offset(8, -15, -7));
    }

    private static void halo(PartDefinition body) {
        PartDefinition halo = body.addOrReplaceChild("halo", CubeListBuilder.create(), PartPose.offset(0, -40, 9));
        for (int i = 0; i < HALO; i++) {
            if (!hasPiece(i)) continue;
            float angle = i * Mth.TWO_PI / HALO;
            // No two neighbours lie in one plane, or they would flicker.
            halo.addOrReplaceChild("piece" + i, (PLATED >> i & 1) != 0 ? CubeListBuilder.create()
                    .texOffs(114, 88).addBox(-6, -6, -2, 12, 11, 4) // emblem
                    : CubeListBuilder.create()
                    .texOffs(298, 114).addBox(-6, -4, -1, 12, 2, 2) // bronze
                    .texOffs(400, 114).addBox(-6, 2, -1, 12, 2, 2) // bronze
                    .texOffs(214, 53).addBox(-1, -2, -1, 2, 4, 2) // bronze
                    , PartPose.offsetAndRotation(-Mth.sin(angle) * HALO_RADIUS, -Mth.cos(angle) * HALO_RADIUS, (i % 2) * 0.6f, 0, 0, -angle));
        }
        // Beams that were meant to carry more of it.
        halo.addOrReplaceChild("right_beam", CubeListBuilder.create()
                .texOffs(144, 110).addBox(-14, -1, -1, 18, 2, 3) // bronze
                .texOffs(352, 100).addBox(-16, -2, -2, 4, 4, 4) // plate
                .texOffs(484, 98).addBox(-7, 1, -1, 2, 9, 2) // bronze
                , PartPose.offset(-33, -5, 1));
        halo.addOrReplaceChild("left_beam", CubeListBuilder.create()
                .texOffs(192, 101).addBox(-4, -2, -2, 18, 5, 4) // trim
                .texOffs(236, 101).addBox(9, 3, -1, 2, 6, 2) // bronze
                , PartPose.offsetAndRotation(32, -2, 1, 0, 0, -0.12f));
        halo.addOrReplaceChild("landing", CubeListBuilder.create()
                .texOffs(276, 100).addBox(-8, 0, -4, 16, 2, 8) // bronze
                .texOffs(298, 110).addBox(-8, -4, -4, 16, 4, 0) // railing
                .texOffs(494, 81).addBox(3, 2, -1, 2, 14, 2) // bronze
                .texOffs(502, 81).addBox(-5, 2, -1, 2, 14, 2) // bronze
                , PartPose.offset(23, 13, -6));
        float[][] chips = {{-36, -57, 4}, {-40, -47, 6}, {37, -46, 5}, {34, -30, 3}, {41, -36, 7}, {8, -80, 8}, {-47, -38, 2}};
        for (int i = 0; i < CHIPS; i++) body.addOrReplaceChild("chip" + i, i % 2 == 0 ? CubeListBuilder.create()
                .texOffs(360, 108).addBox(-2, -1, -1, 3, 3, 3) // plate
                : CubeListBuilder.create()
                .texOffs(324, 100).addBox(-2, -4, -1, 4, 8, 2) // plate
                , PartPose.offsetAndRotation(chips[i][0], chips[i][1], chips[i][2], 0.3f * i, 0.5f * i, i % 2 == 0 ? -0.2f : 0.4f));
    }

    private static void shoulders(PartDefinition body) {
        // Finished: three layers of plates, and one with the sign of its builders.
        PartDefinition right = body.addOrReplaceChild("right_shoulder", CubeListBuilder.create(), PartPose.offset(-36, -17, 0));
        right.addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(380, 31).addBox(-13, -10, -10, 26, 9, 20) // trim
                , PartPose.offsetAndRotation(-1, 0, 0, 0, 0, -0.2f));
        right.addOrReplaceChild("middle", CubeListBuilder.create()
                .texOffs(380, 0).addBox(-17, -2, -11, 28, 9, 22) // trim
                , PartPose.offsetAndRotation(-2, 1, 0, 0, 0, -0.3f));
        right.addOrReplaceChild("skirt", CubeListBuilder.create()
                .texOffs(290, 0).addBox(-3, 0, -8, 12, 16, 16) // trim
                .texOffs(290, 32).addBox(-16, 0, -7, 12, 14, 14) // trim
                , PartPose.offsetAndRotation(-5, 8, 0, 0, 0, -0.3f));
        right.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(0, 49).addBox(-9, -11, -2, 18, 22, 4) // emblem
                , PartPose.offsetAndRotation(9, 2, -13, -0.12f, -0.12f, -0.2f));
        right.addOrReplaceChild("banner", CubeListBuilder.create().texOffs(496, 0).addBox(-4, 0, 0, 8, 26, 0) /* banner */, PartPose.offset(2, 14, -9.5f));
        for (int i = 0; i < 3; i++) right.addOrReplaceChild("wire" + i, CubeListBuilder.create().texOffs(288, 83).addBox(-1, 0, -1, 2, 14, 2) /* cable */, PartPose.offsetAndRotation(-7 - i * 4, 20, i * 3 - 3, 0, 0, 0.25f - i * 0.2f));
        // Unfinished: two plates on a frame with a place to stand for whoever was to go on with it.
        PartDefinition left = body.addOrReplaceChild("left_shoulder", CubeListBuilder.create()
                .texOffs(0, 75).addBox(-4, 7, -10, 20, 2, 18) // bronze
                .texOffs(186, 110).addBox(-4, 2, -10, 20, 5, 0) // railing
                .texOffs(482, 81).addBox(10, -6, -6, 3, 14, 3) // bronze
                .texOffs(68, 95).addBox(0, 9, -4, 2, 12, 2) // bronze
                , PartPose.offset(30, -15, 0));
        left.addOrReplaceChild("plate", CubeListBuilder.create()
                .texOffs(44, 49).addBox(-4, -8, -8, 10, 11, 14) // plate
                , PartPose.offsetAndRotation(-3, 0, 0, 0, 0, 0.3f));
        left.addOrReplaceChild("end", CubeListBuilder.create()
                .texOffs(214, 60).addBox(-3, -6, -7, 9, 13, 12) // plate
                , PartPose.offsetAndRotation(7, 1, 0, 0, 0, 0.42f));
        left.addOrReplaceChild("banner", CubeListBuilder.create().texOffs(272, 33).addBox(-4, 0, 0, 8, 22, 0) /* banner */, PartPose.offset(9, 9, -9.5f));
    }

    /** Scaffolds, ladders and cables where legs should be. */
    private static void lower(PartDefinition body) {
        PartDefinition lower = body.addOrReplaceChild("lower", CubeListBuilder.create()
                .texOffs(126, 41).addBox(-16, 0, -5, 32, 14, 12) // works
                .texOffs(454, 60).addBox(-10, 14, -4, 20, 12, 9) // works
                .texOffs(76, 93).addBox(-5, 26, -3, 10, 9, 6) // works
                .texOffs(256, 33).addBox(19, -4, -7, 2, 24, 2) // bronze
                .texOffs(264, 33).addBox(-25, -4, -7, 2, 24, 2) // bronze
                .texOffs(488, 0).addBox(-12, 0, -7, 2, 28, 2) // bronze
                .texOffs(216, 0).addBox(8, 0, -7, 2, 34, 2) // bronze
                .texOffs(424, 110).addBox(-14, 9, -7, 29, 2, 2) // bronze
                .texOffs(162, 37).addBox(-11, 22, -6, 20, 2, 2) // bronze
                , PartPose.offset(0, 17, 0));
        lower.addOrReplaceChild("belt", CubeListBuilder.create()
                .texOffs(424, 98).addBox(-9, -4, -2, 18, 8, 4) // plate
                , PartPose.offsetAndRotation(-14, 5, -8, 0, 0.2f, 0.35f));
        lower.addOrReplaceChild("drop", CubeListBuilder.create().texOffs(494, 97).addBox(-3, 0, -1, 6, 11, 2) /* trim */, PartPose.offset(-9, 18, -7.5f));
        float[][] landings = {{-21, 17}, {23, 7}, {14, 28}};
        for (int i = 0; i < landings.length; i++) {
            float[] at = landings[i];
            lower.addOrReplaceChild("landing" + i, CubeListBuilder.create()
                    .texOffs(198, 85).addBox(-9, 0, -7, 18, 2, 14) // bronze
                    .texOffs(262, 110).addBox(-9, -5, -7, 18, 5, 0) // railing
                    .texOffs(198, 67).addBox(-3, 2, -4, 6, 18, 0) // ladder
                    , PartPose.offset(at[0], at[1], -2 - i));
        }
        lower.addOrReplaceChild("banner", CubeListBuilder.create().texOffs(346, 0).addBox(-5, 0, 0, 10, 32, 0) /* banner */, PartPose.offset(1, 0, -11));
        float[][] wires = {{-26, 2, -0.12f}, {-13, 14, -0.05f}, {-4, 24, 0.05f}, {7, 24, -0.08f}, {17, 16, 0.1f}, {27, 9, 0.05f}};
        for (int i = 0; i < CABLES; i++) {
            // Each hangs down, bends and comes up again.
            PartDefinition cable = lower.addOrReplaceChild("cable" + i, CubeListBuilder.create()
                    .texOffs(216, 36).addBox(-1, 0, -1, 2, 15, 2) // cable
                    , PartPose.offsetAndRotation(wires[i][0], wires[i][1], -6 + i % 2 * 3, 0, 0, wires[i][2]));
            PartDefinition bend = cable.addOrReplaceChild("bend", CubeListBuilder.create().texOffs(244, 101).addBox(-1, 0, -1, 2, 6, 2) /* rod */, PartPose.offsetAndRotation(0, 14.5f, 0, 0, 0, i < 3 ? -0.8f : 0.8f));
            bend.addOrReplaceChild("up", CubeListBuilder.create().texOffs(336, 100).addBox(-1, 0, -1, 2, 7, 2) /* cable */, PartPose.offsetAndRotation(0, 5.5f, 0, 0, 0, i < 3 ? -1 : 1));
        }
        lower.addOrReplaceChild("pendulum", CubeListBuilder.create()
                .texOffs(476, 98).addBox(-1, 0, -1, 2, 10, 2) // bronze
                .texOffs(408, 98).addBox(-2, 9, -2, 4, 9, 4) // bronze
                .texOffs(344, 100).addBox(-1, 18, -1, 2, 7, 2) // bronze
                .texOffs(116, 49).addBox(4, 1, 0, 2, 15, 2) // rod
                , PartPose.offset(-2, 34, 0));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Unfinished boss, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float partial = ageInTicks - boss.tickCount;
        pose(ageInTicks, boss.attack(), boss.attackAge(partial), boss.phase(), boss.heat(), boss.deathTime > 0 ? (boss.deathTime + partial) / Unfinished.DEATH_TICKS : 0);
    }

    /** Everything that moves. Death goes from 0 to 1. */
    public void pose(float age, Unfinished.Attack attack, float attackAge, int phase, float heat, float death) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float breath = Mth.sin(age * 0.05f), windup = attack.windup;
        float raise = ease(attackAge / Math.max(1, windup * 0.8f)), strike = ease((attackAge - windup + 1) / 5f), settle = 1 - ease((attackAge - windup - attack.recovery + 10) / 10f);
        float spin = age * (0.004f + 0.004f * phase), turn = age * (0.02f + 0.02f * phase), apart = 0.6f + 0.6f * breath, shut = phase == 1 ? 1 : 0, glow = 1 + 0.05f * Mth.sin(age * 0.1f * phase) + 0.25f * heat, limp = 0;
        body.y += breath * 1.5f;
        head.zRot = 0.02f * breath;

        switch (attack) {
            case RISE -> {
                // Its pieces come from all sides and find their places.
                float left = 1 - ease(attackAge / windup);
                apart += 55 * left;
                body.y += 18 * left;
                glow = Math.max(0.05f, 1 - left * 0.9f);
            }
            case BEAM -> {
                glow += 0.35f * raise * settle;
                shut *= 1 - raise * settle;
                body.xRot = (0.1f * raise - 0.05f * strike) * settle;
            }
            case RAIN -> {
                head.xRot = -0.35f * raise * settle;
                body.y -= 4 * raise * settle;
                turn += 6 * ease(attackAge / windup);
                spin += 0.9f * ease(attackAge / (windup + 10));
            }
            case PULSE -> {
                float up = raise * (1 - strike) * settle, down = strike * settle;
                body.y += -9 * up + 7 * down;
                apart += 4 * down;
            }
            case COLLAPSE -> {
                body.zRot = 0.04f * Mth.sin(attackAge * 1.1f) * settle;
                head.xRot = 0.3f * raise * settle;
                apart += 5 * raise * settle;
            }
            case BLAST -> {
                float swell = Mth.clamp(attackAge / windup, 0, 1) * settle;
                body.x += 1.2f * Mth.sin(attackAge * 1.9f) * swell * (1 - strike);
                glow += 0.6f * swell;
                apart += (6 * swell + 14 * strike) * settle;
            }
            case OPEN, STUNNED -> {
                limp = ease(attackAge / 12) * settle;
                shut *= 1 - limp;
                body.y += 7 * limp;
                body.xRot = 0.16f * limp;
                head.xRot = (0.55f + 0.04f * breath) * limp;
                head.zRot += 0.12f * limp;
                apart += 3 * limp;
                spin = age * 0.002f;
            }
            case NONE -> {}
        }
        float fall = 0;
        if (death > 0) {
            fall = ease(death);
            apart += 60 * fall * fall;
            body.y += 26 * fall;
            head.xRot += 0.7f * fall;
            glow *= 1 + 0.8f * Mth.sin(Math.min(1, death * 1.4f) * Mth.PI) - 0.9f * fall;
            shut = 0;
        }
        glow = Math.max(0.05f, glow);
        core.xScale = core.yScale = Math.min(1.12f, glow);
        heart.xScale = heart.yScale = glow;
        heart.z -= Math.max(0, glow - 1) * 3;
        leftShutter.x += (1 - shut) * 14;
        rightShutter.x -= (1 - shut) * 14;
        leftShutter.yRot = (shut - 1) * 1.1f;
        rightShutter.yRot = (1 - shut) * 1.1f;
        rightShutter.visible = leftShutter.visible = phase == 1 && death == 0;

        halo.zRot = Mth.sin(spin * 3) * 0.12f + (attack == Unfinished.Attack.RAIN ? 0.5f * raise * settle : 0);
        halo.y += breath;
        for (int i = 0; i < HALO; i++) if (pieces[i] != null) {
            float angle = i * Mth.TWO_PI / HALO, far = (apart * (0.6f + 0.4f * scatter(i)));
            pieces[i].x -= Mth.sin(angle) * far;
            pieces[i].y -= Mth.cos(angle) * far;
            pieces[i].z += far * (scatter(i + 40) - 0.3f);
            pieces[i].zRot += fall * 3 * (scatter(i + 3) - 0.5f);
        }
        for (int i = 0; i < CHIPS; i++) {
            chips[i].y += Mth.sin(age * 0.06f + i * 1.7f) * 1.6f;
            chips[i].yRot += age * 0.02f * (i % 2 == 0 ? 1 : -1);
            chips[i].x *= 1 + apart * 0.015f;
        }
        for (int i = 0; i < ribs.length; i++) {
            float out = 0.12f * apart + 3 * limp;
            ribs[i].x += Math.signum(RIBS[i][0]) * out;
            ribs[i].y += (RIBS[i][1] > 0 ? 0.5f : -0.5f) * out;
            ribs[i].z -= 0.5f * out;
            ribs[i].zRot += fall * (scatter(i) - 0.5f) * 2;
        }
        rightShoulder.x -= apart * 0.35f;
        rightShoulder.zRot = -0.02f * breath - 0.12f * limp - fall * 0.5f;
        leftShoulder.x += apart * 0.35f;
        leftShoulder.zRot = 0.02f * breath + 0.12f * limp + fall * 0.5f;
        bigCog.zRot = turn;
        smallCog.zRot = -turn * 1.4f;
        headCog.zRot = turn * 1.7f;
        lower.xRot = 0.03f * Mth.sin(age * 0.045f) - body.xRot * 0.8f;
        lower.y += apart * 0.2f;
        pendulum.zRot = 0.14f * Mth.sin(age * 0.08f);
        for (int i = 0; i < CABLES; i++) cables[i].zRot += 0.05f * Mth.sin(age * 0.07f + i);
        for (int i = 0; i < cloths.length; i++) cloths[i].xRot = -0.05f + 0.06f * Mth.sin(age * 0.06f + i * 2) - body.xRot;
    }

    /** The same number between 0 and 1 for the same piece each time. */
    private static float scatter(int i) {
        return Mth.frac(Mth.sin(i * 12.9898f) * 43758.547f);
    }

    static float ease(float t) {
        float x = Mth.clamp(t, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
