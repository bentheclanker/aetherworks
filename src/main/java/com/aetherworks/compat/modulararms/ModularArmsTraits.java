package com.aetherworks.compat.modulararms;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.node.NodeIndex;
import dev.modulararms.effect.Params;
import dev.modulararms.effect.Trait;
import dev.modulararms.effect.Traits;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Traits added to Modular Arms. Loaded only when it is installed. */
final class ModularArmsTraits {
    static final TagKey<EntityType<?>> CORRUPTED = TagKey.create(Registries.ENTITY_TYPE, Aetherworks.id("corrupted"));

    static final Trait AETHERIC = Traits.register(new Aetheric());
    static final Trait VOIDBOUND = Traits.register(new Voidbound());

    /** Loading this class registers the traits, which must happen before any material is read. */
    static void register() {}

    /** Repairs slowly while carried near an aether node. */
    private static final class Aetheric extends Trait {
        Aetheric() {
            super(Aetherworks.id("aetheric"), AetherMaterial.AETHERIUM.color);
            param("repair", 1);
            param("seconds", 4);
            param("range", 24);
        }

        @Override
        public void inventoryTick(ItemStack stack, int traitLevel, Params params, Level level, Entity holder) {
            if (!(level instanceof ServerLevel server) || !stack.isDamaged()) return;
            int interval = Math.max(1, Math.round(params.get("seconds") * 20));
            // The holder's id spreads the work of many players over different ticks.
            if ((server.getGameTime() + holder.getId()) % interval != 0) return;
            if (NodeIndex.nearest(server, holder.blockPosition(), params.get("range")) == null) return;
            stack.setDamageValue(stack.getDamageValue() - Math.max(1, Math.round(params.get("repair") * traitLevel)));
        }
    }

    /** Hits corrupted creatures harder. */
    private static final class Voidbound extends Trait {
        Voidbound() {
            super(Aetherworks.id("voidbound"), AetherMaterial.VOIDSTEEL.color);
            param("damage", 2);
            param("bonus_percent", 0.1f);
        }

        @Override
        public float bonusDamage(ItemStack stack, int traitLevel, Params params, Entity target, float damage, DamageSource source) {
            return target.getType().is(CORRUPTED) ? (params.get("damage") + damage * params.get("bonus_percent")) * traitLevel : 0;
        }
    }

    private ModularArmsTraits() {}
}
