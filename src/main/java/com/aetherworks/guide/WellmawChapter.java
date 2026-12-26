package com.aetherworks.guide;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.entity.tarnish.Hushling;
import com.aetherworks.entity.tarnish.Lampback;
import com.aetherworks.entity.tarnish.Rustling;
import com.aetherworks.entity.tarnish.Slagwalker;
import com.aetherworks.entity.tarnish.TarnishMobContent;
import com.aetherworks.entity.tarnish.Weeper;
import com.aetherworks.entity.tarnish.WellAnchor;
import com.aetherworks.entity.tarnish.WellSealBlockEntity;
import com.aetherworks.entity.tarnish.Wellmaw;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.tarnish.TarnishContent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeManager;

/** The creatures of the Tarnish and its boss. */
final class WellmawChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("wellmaw", recipes);
        w.text("intro").heading("creatures")
                .entry(MaterialItems.item(AetherMaterial.MURKITE, Form.NUGGET), "rustling", Rustling.SWARM_MIN, Rustling.SWARM_MAX, health(TarnishMobContent.RUSTLING.get()), damage(TarnishMobContent.RUSTLING.get()));
        if (AetherConfig.SERVER_SPEC.isLoaded() && AetherConfig.RUSTLINGS_EAT_METAL.get()) w.text("rustling_eats");
        w.entry(MaterialItems.item(AetherMaterial.PYRELITH, Form.CRYSTAL), "slagwalker", health(TarnishMobContent.SLAGWALKER.get()), damage(TarnishMobContent.SLAGWALKER.get()),
                        Math.round(100 * Slagwalker.FRONT), Math.round(Slagwalker.BACK), Slagwalker.EMBERS / 20)
                .entry(MaterialItems.item(AetherMaterial.VEXALITE, Form.CRYSTAL), "weeper", health(TarnishMobContent.WEEPER.get()), Weeper.SHOTS, damage(TarnishMobContent.WEEPER.get()), Math.round(Weeper.SHY))
                .entry(TarnishContent.HUSHWOOD_LOG, "hushling", health(TarnishMobContent.HUSHLING.get()), damage(TarnishMobContent.HUSHLING.get()), Math.round(Hushling.HEARS_RUNNING), Math.round(Hushling.HEARS_BREAKING), Hushling.FORGETS / 20)
                .entry(Items.GLOWSTONE_DUST, "lampback", health(TarnishMobContent.LAMPBACK.get()), Lampback.CLEANSED, Lampback.MOST_IN_CHUNK);

        w.heading("well").entry(TarnishMobContent.WELL_OFFERING, "call").craft(TarnishMobContent.WELL_OFFERING)
                .text("boss", Math.round(Wellmaw.HEALTH * Knob.BOSS_HEALTH.get()), Math.round(Wellmaw.REACH))
                .text("phase_1", hit(Wellmaw.ROOT_DAMAGE), hit(Wellmaw.RING_DAMAGE))
                .text("reach", hit(Wellmaw.ROOT_DAMAGE))
                .text("phase_2", Math.round(100 * Wellmaw.SECOND), Wellmaw.ANCHORS, Math.round(WellAnchor.DRAIN), Wellmaw.ANCHOR_RETURN / 20, hit(Wellmaw.BOLT_DAMAGE))
                .text("phase_3", Math.round(100 * Wellmaw.THIRD), hit(Wellmaw.BITE_DAMAGE))
                .entry(TarnishMobContent.WELLBONE, "share").text("again", WellSealBlockEntity.REST / 1200, Wellmaw.RESET_TICKS / 20)
                .entry(TarnishMobContent.WELLMAW_TROPHY, "trophy");
        return w.bind(TarnishMobContent.WELLBONE);
    }

    private static long health(EntityType<? extends LivingEntity> type) {
        return Math.round(DefaultAttributes.getSupplier(type).getBaseValue(Attributes.MAX_HEALTH) * Knob.MOB_HEALTH.get());
    }

    private static long damage(EntityType<? extends LivingEntity> type) {
        return Math.round(DefaultAttributes.getSupplier(type).getBaseValue(Attributes.ATTACK_DAMAGE) * Knob.MOB_DAMAGE.get());
    }

    private static long hit(float base) {
        return Math.round(base * Knob.BOSS_DAMAGE.get());
    }

    private WellmawChapter() {}
}
