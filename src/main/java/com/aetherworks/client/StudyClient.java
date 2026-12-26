package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.node.AetherLensItem;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.research.ClientResearch;
import com.aetherworks.research.Perk;
import com.aetherworks.research.Study;
import com.aetherworks.research.StudyPayload;
import com.aetherworks.research.Target;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Holding a key to study what the player looks at through a lens. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
final class StudyClient {
    static final KeyMapping STUDY = new KeyMapping("key.aetherworks.study", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "itemGroup.aetherworks");
    private static final int RING_DOTS = 24, RING_RADIUS = 9, PROMPT_Y = 18;
    private static final int TEAL = 0xFF4FE3D0, TROUGH = 0xA026323A, TEXT = 0xFFE4EEF0, KNOWN = 0xFF7FD67F;

    /** Something in view that the journal asks about. */
    private record Subject(Target target, Set<String> facts) {
        boolean isKnown() {
            return ClientResearch.book.facts().containsAll(facts);
        }
    }

    @Nullable private static Subject subject;
    /** Ticks the key was held on the same subject. */
    private static int held;

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.register(STUDY);
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Aetherworks.id("study"), StudyClient::render);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Subject before = subject;
        subject = player != null && player.isAlive() && !player.isSpectator() && AetherLensItem.isActive(player) ? find(player) : null;
        if (subject == null || subject.isKnown() || !subject.equals(before) || minecraft.screen != null || !STUDY.isDown()) {
            held = 0;
            return;
        }
        if (minecraft.isPaused() || held > ticks()) return;
        // One more than full means that it was sent, so nothing is sent again until the key is let go or something else is in view.
        if (++held == ticks()) {
            held++;
            PacketDistributor.sendToServer(new StudyPayload(subject.target));
        }
    }

    private static int ticks() {
        return ClientResearch.hasPerk(Perk.QUICK_STUDY) ? (int) Perk.QUICK_STUDY.value : Study.TICKS;
    }

    // ---- What is in view ----

    /** The first thing that is still unknown, or else the first that is known. */
    @Nullable
    private static Subject find(LocalPlayer player) {
        Subject known = null;
        for (Target target : targets(player)) {
            Subject found = new Subject(target, Study.facts(player, target));
            if (found.facts.isEmpty()) continue;
            if (!found.isKnown()) return found;
            if (known == null) known = found;
        }
        return known;
    }

    private static List<Target> targets(LocalPlayer player) {
        List<Target> targets = new ArrayList<>();
        NodeBlockEntity node = NodeClient.target();
        if (node != null && !node.isRemoved()) targets.add(new Target.Node(node.getBlockPos()));

        Vec3 eye = player.getEyePosition(), reach = player.getViewVector(1f).scale(Study.RANGE);
        BlockHitResult block = player.level().clip(new ClipContext(eye, eye.add(reach), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        // Glass and the like hide no creature, so only what is seen as solid ends the look for one.
        Vec3 end = player.level().clip(new ClipContext(eye, eye.add(reach), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getLocation();
        EntityHitResult creature = ProjectileUtil.getEntityHitResult(player, eye, end, player.getBoundingBox().expandTowards(reach).inflate(1),
                e -> !e.isSpectator() && e.isPickable() && !e.isInvisibleTo(player), eye.distanceToSqr(end));
        if (creature != null) {
            Entity entity = creature.getEntity() instanceof PartEntity<?> part ? part.getParent() : creature.getEntity();
            targets.add(new Target.Creature(entity.getId()));
        }
        if (block.getType() == HitResult.Type.BLOCK) targets.add(new Target.Block(block.getBlockPos()));
        targets.add(new Target.Hand());
        return targets;
    }

    // ---- Drawing ----

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (subject == null || minecraft.options.hideGui || minecraft.screen != null || minecraft.getDebugOverlay().showDebugScreen()) return;
        int x = graphics.guiWidth() / 2, y = graphics.guiHeight() / 2;
        if (subject.isKnown()) {
            mark(graphics, x + 5, y + 5);
            return;
        }
        if (held > 0) ring(graphics, x, y, Math.min(1, (held + delta.getGameTimeDeltaPartialTick(false)) / ticks()));
        else {
            Component prompt = Component.translatable("hud.aetherworks.study", STUDY.getTranslatedKeyMessage());
            int width = minecraft.font.width(prompt);
            // The panel of the lens is on the right while a node is in view.
            int left = subject.target instanceof Target.Node ? x + 10 - width : x - width / 2;
            graphics.drawString(minecraft.font, prompt, left, y + PROMPT_Y, TEXT);
        }
    }

    /** Fills clockwise from the top. */
    private static void ring(GuiGraphics graphics, int x, int y, float share) {
        for (int i = 0; i < RING_DOTS; i++) {
            double angle = 2 * Math.PI * i / RING_DOTS;
            int dotX = x + (int) Math.round(Math.sin(angle) * RING_RADIUS), dotY = y - (int) Math.round(Math.cos(angle) * RING_RADIUS);
            graphics.fill(dotX - 1, dotY - 1, dotX + 1, dotY + 1, i < share * RING_DOTS ? TEAL : TROUGH);
        }
    }

    private static void mark(GuiGraphics graphics, int x, int y) {
        for (int i = 0; i < 3; i++) graphics.fill(x + i, y + 2 + i, x + i + 1, y + 4 + i, KNOWN);
        for (int i = 0; i < 4; i++) graphics.fill(x + 3 + i, y + 3 - i, x + 4 + i, y + 5 - i, KNOWN);
    }

    private StudyClient() {}
}
