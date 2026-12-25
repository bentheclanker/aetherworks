package com.aetherworks.compat.modulararms;

import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import dev.modulararms.client.ManualPages;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Our chapter in the Weaponsmith's Manual. Loaded only on clients with Modular Arms. */
final class ModularArmsManual {
    static void register() {
        ManualPages.registerChapter(ModularArmsManual::pages);
    }

    /** Built each time the manual opens, so it matches the installed modules and settings. */
    private static List<ManualPages.Page> pages() {
        var pages = new ArrayList<ManualPages.Page>();
        if (!ModularArmsCondition.module(ModularArmsHooks.CORE).test()) return pages;
        pages.add(page("metals", MaterialItems.item(AetherMaterial.BRONZE, Form.INGOT), 3));
        pages.add(page("traits", MaterialItems.item(AetherMaterial.AETHERIUM, Form.INGOT), 2));
        if (ModularArmsCondition.module(ModularArmsHooks.SMELTERY).test()) {
            var smeltery = page("smeltery", MaterialItems.item(AetherMaterial.STEEL, Form.INGOT), 4);
            var entries = new ArrayList<>(smeltery.entries());
            if (ModularArmsHooks.castOnly()) entries.add(new ManualPages.Entry(Component.translatable("manual.aetherworks.smeltery.cast_only")));
            pages.add(new ManualPages.Page(smeltery.title(), smeltery.icon(), entries));
        }
        if (ModularArmsCondition.module(ModularArmsHooks.POWER).test()) pages.add(page("power", ModBlocks.CONDUIT, 2));
        return pages;
    }

    private static ManualPages.Page page(String id, ItemLike icon, int entries) {
        String key = "manual.aetherworks." + id + ".";
        return new ManualPages.Page(Component.translatable(key + "title"), new ItemStack(icon), IntStream.rangeClosed(1, entries)
                .mapToObj(i -> new ManualPages.Entry(Component.translatable(key + i))).toList());
    }

    private ModularArmsManual() {}
}
