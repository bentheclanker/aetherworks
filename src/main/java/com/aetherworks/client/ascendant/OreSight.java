package com.aetherworks.client.ascendant;

import com.aetherworks.equipment.ascendant.AscendantEffects;
import com.aetherworks.equipment.ascendant.Power;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * Finds ores of the held material around the wearer of a crown, and draws them through walls. The shared tags connect the two: an item
 * tagged c:ingots/iron shows blocks tagged c:ores/iron, so it works for the game's own ores and those of other mods.
 */
final class OreSight {
    private static final int RANGE = AscendantEffects.SIGHT_RANGE;
    /** Sections looked through in one tick, so that searching never costs a frame, and ticks between two searches. */
    private static final int SECTIONS = 6, PAUSE = 20;
    private static final int MOST = 1024;

    private static final RenderType THROUGH_WALLS = RenderType.create("aetherworks_ore_sight", DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536,
            RenderType.CompositeState.builder().setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER).setLineState(new RenderStateShard.LineStateShard(OptionalDouble.empty()))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY).setWriteMaskState(RenderStateShard.COLOR_WRITE).setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST).createCompositeState(false));

    private static Set<TagKey<Block>> wanted = Set.of();
    private static Level level;
    private static BlockPos centre = BlockPos.ZERO;
    private static final Deque<SectionPos> LEFT = new ArrayDeque<>();
    private static List<BlockPos> found = new ArrayList<>(), shown = List.of();
    private static int pause;

    static void clear() {
        wanted = Set.of();
        level = null;
        LEFT.clear();
        found = new ArrayList<>();
        shown = List.of();
        pause = 0;
    }

    static void tick(LocalPlayer player) {
        Set<TagKey<Block>> now = Power.SIGHT.isActive(player) ? ores(player) : Set.of();
        if (now.isEmpty()) {
            if (!wanted.isEmpty()) clear();
            return;
        }
        if (!now.equals(wanted) || player.level() != level) {
            clear();
            wanted = now;
            level = player.level();
        }
        if (LEFT.isEmpty()) {
            if (pause-- > 0) return;
            pause = PAUSE;
            centre = player.blockPosition();
            SectionPos from = SectionPos.of(centre.offset(-RANGE, -RANGE, -RANGE)), to = SectionPos.of(centre.offset(RANGE, RANGE, RANGE));
            SectionPos.betweenClosedStream(from.x(), from.y(), from.z(), to.x(), to.y(), to.z()).forEach(LEFT::add);
        }
        for (int i = 0; i < SECTIONS && !LEFT.isEmpty(); i++) search(LEFT.poll());
        if (LEFT.isEmpty()) {
            shown = found;
            found = new ArrayList<>();
        }
    }

    /** Tags of the ores that belong to what the player holds. */
    private static Set<TagKey<Block>> ores(LocalPlayer player) {
        Set<TagKey<Block>> tags = new HashSet<>();
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            held.getTags().forEach(tag -> {
                ResourceLocation id = tag.location();
                int slash = id.getPath().lastIndexOf('/');
                if (!id.getNamespace().equals("c") || slash < 0) return;
                TagKey<Block> ore = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores" + id.getPath().substring(slash)));
                if (BuiltInRegistries.BLOCK.getTag(ore).filter(blocks -> blocks.size() > 0).isPresent()) tags.add(ore);
            });
        }
        return tags;
    }

    private static boolean isWanted(BlockState state) {
        for (TagKey<Block> tag : wanted) if (state.is(tag)) return true;
        return false;
    }

    private static void search(SectionPos at) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(at.x(), at.z());
        int index = level.getSectionIndexFromSectionY(at.y());
        if (chunk == null || index < 0 || index >= chunk.getSectionsCount()) return;
        LevelChunkSection section = chunk.getSection(index);
        // Most sections hold none, which their palette tells at once.
        if (section.hasOnlyAir() || !section.maybeHas(OreSight::isWanted)) return;
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (found.size() >= MOST) return;
            if (!isWanted(section.getBlockState(x, y, z))) continue;
            BlockPos pos = at.origin().offset(x, y, z);
            if (pos.distSqr(centre) <= RANGE * RANGE) found.add(pos);
        }
    }

    static void render(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (shown.isEmpty() || minecraft.level != level || level == null) return;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        var buffers = minecraft.renderBuffers().bufferSource();
        var lines = buffers.getBuffer(THROUGH_WALLS);
        for (BlockPos pos : shown) {
            AABB box = new AABB(pos).deflate(0.05);
            if (!event.getFrustum().isVisible(box) || !isWanted(level.getBlockState(pos))) continue;
            float strength = 1 - 0.7f * (float) Math.min(1, Math.sqrt(pos.distToCenterSqr(camera)) / RANGE);
            LevelRenderer.renderLineBox(pose, lines, box.move(camera.reverse()), 0.4f, 1, 0.9f, strength);
        }
        // The render type alone does not switch the test off when it is on already, and then walls would hide the lines.
        RenderSystem.disableDepthTest();
        buffers.endBatch(THROUGH_WALLS);
        RenderSystem.enableDepthTest();
    }

    private OreSight() {}
}
