package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.List;

/** How fluids, tanks and pipes look and describe themselves. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
final class FluidClient {
    @SubscribeEvent
    static void fluids(RegisterClientExtensionsEvent event) {
        for (ModFluids.Entry fluid : ModFluids.all()) {
            ResourceLocation still = fluid.texture(), flowing = still.withSuffix("_flow");
            int tint = 0xFF000000 | fluid.color();
            event.registerFluidType(new IClientFluidTypeExtensions() {
                @Override public ResourceLocation getStillTexture() { return still; }
                @Override public ResourceLocation getFlowingTexture() { return flowing; }
                @Override public int getTintColor() { return tint; }
            }, fluid.type().get());
        }
    }

    @SubscribeEvent
    static void bucketColours(RegisterColorHandlersEvent.Item event) {
        event.register(new DynamicFluidContainerModel.Colors(), ModFluids.all().stream().map(f -> f.bucket().get()).toArray(Item[]::new));
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModContent.TANK_BE.get(), TankRenderer::new);
    }

    @SubscribeEvent
    static void decorations(RegisterItemDecorationsEvent event) {
        event.register(ModBlocks.TANK, FluidClient::drawLevel);
    }

    /** A bar like a tool's durability, in the colour of the fluid. */
    private static boolean drawLevel(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        FluidStack fluid = contents(stack);
        if (fluid.isEmpty()) return false;
        int width = Math.max(1, Math.round(13f * Math.min(1, (float) fluid.getAmount() / TankBlockEntity.CAPACITY)));
        int color = 0xFF000000 | IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid);
        graphics.fill(RenderType.guiOverlay(), x + 2, y + 13, x + 15, y + 15, 0xFF000000);
        graphics.fill(RenderType.guiOverlay(), x + 2, y + 13, x + 2 + width, y + 14, color);
        return true;
    }

    private static FluidStack contents(ItemStack stack) {
        return stack.getOrDefault(ModContent.FLUID.get(), SimpleFluidContent.EMPTY).copy();
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        if (stack.is(ModBlocks.TANK.asItem())) {
            FluidStack fluid = contents(stack);
            lines.add(fluid.isEmpty() ? grey("portable_tank_empty", TankBlockEntity.CAPACITY)
                    : grey("portable_tank", fluid.getHoverName(), fluid.getAmount(), TankBlockEntity.CAPACITY));
            lines.add(grey("portable_tank_keeps"));
        } else if (stack.is(ModBlocks.CONDUIT.asItem())) {
            lines.add(grey("aether_conduit"));
            lines.add(grey("aether_conduit_wrench"));
        } else if (stack.is(ModBlocks.ITEM_PIPE.asItem()) || stack.is(ModBlocks.FLUID_PIPE.asItem())) {
            lines.add(grey(stack.is(ModBlocks.ITEM_PIPE.asItem()) ? "item_pipe" : "fluid_pipe"));
            lines.add(grey("pipe_wrench"));
            lines.add(grey("pipe_priority"));
            lines.add(grey("pipe_filter"));
        } else if (stack.is(ModBlocks.PUMP.asItem())) {
            lines.add(grey("pump"));
        } else if (stack.is(ModBlocks.DRAIN.asItem())) {
            lines.add(grey("fluid_drain"));
            lines.add(grey("fluid_drain_sludge"));
        } else if (stack.is(ModFluids.SLUDGE.bucket().get())) {
            lines.add(grey("aether_sludge_bucket"));
        }
    }

    private static Component grey(String key, Object... args) {
        return Component.translatable("tooltip.aetherworks." + key, args).withStyle(ChatFormatting.GRAY);
    }

    private FluidClient() {}
}
