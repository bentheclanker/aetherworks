package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.node.AetherLensItem;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeJarItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.SectionPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jetbrains.annotations.Nullable;

/** Client setup for nodes, and what the lens is showing right now. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class NodeClient {
    private static final double LOOK_RANGE = 24;
    /** How far the crosshair may miss the centre of a node, in blocks. */
    private static final double LOOK_SLACK = 0.8;

    private static float clarity, lastClarity;
    @Nullable private static NodeBlockEntity target;

    /** 0 to 1: how strongly the lens reveals nodes, eased so it fades in and out. */
    static float clarity(float partialTick) {
        return Mth.lerp(partialTick, lastClarity, clarity);
    }

    /** The node being looked at through a lens, or null. */
    @Nullable
    static NodeBlockEntity target() {
        return target;
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean active = player != null && AetherLensItem.isActive(player);
        lastClarity = clarity;
        clarity = Mth.clamp(clarity + (active ? 0.15f : -0.15f), 0, 1);
        target = active ? findTarget(player) : null;
    }

    /** Nodes have a small outline that is hard to hit from afar, so this picks the node closest to the line of sight. */
    @Nullable
    private static NodeBlockEntity findTarget(LocalPlayer player) {
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1f);
        NodeBlockEntity best = null;
        double bestMiss = LOOK_SLACK;
        int reach = (int) LOOK_RANGE;
        int minX = SectionPos.blockToSectionCoord(eye.x - reach), maxX = SectionPos.blockToSectionCoord(eye.x + reach);
        int minZ = SectionPos.blockToSectionCoord(eye.z - reach), maxZ = SectionPos.blockToSectionCoord(eye.z + reach);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            LevelChunk chunk = player.level().getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (!(be instanceof NodeBlockEntity node)) continue;
                Vec3 to = Vec3.atCenterOf(node.getBlockPos()).subtract(eye);
                double along = to.dot(look);
                if (along < 0 || along > LOOK_RANGE) continue;
                double miss = to.subtract(look.scale(along)).length();
                if (miss < bestMiss && isVisible(player, eye, eye.add(to))) {
                    best = node;
                    bestMiss = miss;
                }
            }
        }
        return best;
    }

    private static boolean isVisible(LocalPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(NodeFeatureContent.JAR.get(), Aetherworks.id("filled"),
                (stack, level, entity, seed) -> NodeJarItem.contents(stack) == null ? 0 : 1));
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(NodeFeatureContent.NODE_BE.get(), NodeRenderer::new);
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Aetherworks.id("aether_lens"), LensOverlay::render);
    }

    /** The glow inside a filled jar takes the colour of the node's essences. */
    @SubscribeEvent
    static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> {
            NodeContents contents = layer == 1 ? NodeJarItem.contents(stack) : null;
            return contents == null ? -1 : FastColor.ARGB32.opaque(contents.color());
        }, NodeFeatureContent.JAR.get());
    }

    private NodeClient() {}
}
