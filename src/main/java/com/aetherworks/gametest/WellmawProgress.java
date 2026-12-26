package com.aetherworks.gametest;

import com.aetherworks.entity.tarnish.TarnishMobContent;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.List;

/** What the Wellmaw and the creatures of the Tarnish drop. */
final class WellmawProgress implements ProgressRule {
    @Override
    public void apply(Progress progress) {
        if (!TarnishProgress.isOpen(progress)) return;
        for (Item drop : List.of(MaterialItems.item(AetherMaterial.MURKITE, Form.NUGGET), MaterialItems.item(AetherMaterial.PYRELITH, Form.CRYSTAL), MaterialItems.item(AetherMaterial.STEEL, Form.INGOT),
                MaterialItems.item(AetherMaterial.VEXALITE, Form.CRYSTAL), MaterialItems.item(AetherMaterial.AETHER_SALT, Form.DUST), ModItems.essenceShard(Essence.TIDE).asItem(), ModItems.essenceShard(Essence.UMBRA).asItem(),
                Items.IRON_NUGGET, Items.LEATHER, Items.GLOWSTONE_DUST)) progress.items.add(drop);
        if (!progress.has(TarnishMobContent.WELL_OFFERING)) return;
        for (ItemLike drop : List.<ItemLike>of(TarnishMobContent.WELLBONE, TarnishMobContent.WELLMAW_TROPHY, MaterialItems.item(AetherMaterial.HOLLOWITE, Form.CRYSTAL),
                MaterialItems.item(AetherMaterial.MNEMOSITE, Form.CRYSTAL))) progress.items.add(drop.asItem());
    }
}
