package com.aetherworks.client.archive;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.Amount;
import com.aetherworks.archive.craft.BlueprintData;
import com.aetherworks.archive.craft.BlueprintData.Crafting;
import com.aetherworks.archive.craft.BlueprintData.Processing;
import com.aetherworks.archive.craft.BlueprintItem;
import com.aetherworks.archive.craft.Blueprints;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.archive.craft.JobData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

/** Screens and hints of autocrafting. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class CraftClient {
    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(CraftContent.BLUEPRINT.get(), Aetherworks.id("written"), (stack, level, holder, seed) -> Blueprints.data(stack) == null ? 0 : 1));
    }

    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(CraftContent.MAKER_MENU.get(), CraftScreen::new);
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        var lines = event.getToolTip();
        if (stack.getItem() instanceof BlueprintItem) {
            BlueprintData data = Blueprints.data(stack);
            if (data == null) lines.add(grey("blank"));
            else describe(lines, data);
        } else if (stack.is(CraftContent.FOREMAN.asItem())) lines.add(grey("foreman"));
        else if (stack.is(CraftContent.ASSEMBLER.asItem())) lines.add(grey("assembler"));
        else if (stack.is(CraftContent.PLANNING_CORE.asItem())) lines.add(grey("planning_core", JobData.MAX_JOBS));
    }

    private static void describe(List<Component> lines, BlueprintData data) {
        lines.add(grey("makes"));
        for (Amount out : data.outputs()) lines.add(amount(out, ChatFormatting.AQUA));
        lines.add(grey("needs"));
        for (Amount in : data.inputs()) lines.add(amount(in, ChatFormatting.WHITE));
        switch (data) {
            case Crafting crafting -> lines.add(grey(crafting.substitutes() ? "substitutes" : "crafting"));
            case Processing work -> {
                lines.add(work.machine().isPresent() ? grey("machine", BuiltInRegistries.BLOCK.get(work.machine().get()).getName()) : grey("any_machine"));
                work.catalyst().ifPresent(catalyst -> lines.add(grey("catalyst", catalyst.name())));
            }
        }
        lines.add(Component.translatable("tooltip.aetherworks.craft.clear").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component amount(Amount amount, ChatFormatting colour) {
        return Component.literal(" ").append(JobData.amount(amount.key(), amount.amount())).withStyle(colour);
    }

    private static Component grey(String key, Object... args) {
        return Component.translatable("tooltip.aetherworks.craft." + key, args).withStyle(ChatFormatting.GRAY);
    }

    private CraftClient() {}
}
