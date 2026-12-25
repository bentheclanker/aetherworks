package com.aetherworks.client;

import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.PedestalBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** The floating, turning item above an altar or pedestal. It rises and glows while an altar works. */
public class AltarRenderer<T extends PedestalBlockEntity> implements BlockEntityRenderer<T> {
    private final ItemRenderer items;

    public AltarRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(T holder, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack stack = holder.item();
        if (stack.isEmpty() || holder.getLevel() == null) return;
        boolean active = holder instanceof AltarBlockEntity altar && altar.isActive();
        // The offset keeps neighbouring pedestals from moving in lockstep. Taking the remainder first keeps the motion smooth in old worlds.
        float time = holder.getLevel().getGameTime() % 72000 + partialTick + Math.floorMod(holder.getBlockPos().hashCode(), 360);
        pose.pushPose();
        pose.translate(0.5, (active ? 1.4 : 1.15) + Mth.sin(time * 0.08f) * 0.05, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(time * (active ? 12 : 2) % 360));
        float scale = active ? 1.2f + 0.1f * Mth.sin(time * 0.4f) : 1f;
        pose.scale(scale, scale, scale);
        items.renderStatic(stack, ItemDisplayContext.GROUND, active ? LightTexture.FULL_BRIGHT : light, overlay, pose, buffers, holder.getLevel(), 0);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(T holder) {
        return new AABB(holder.getBlockPos()).expandTowards(0, 1, 0);
    }
}
