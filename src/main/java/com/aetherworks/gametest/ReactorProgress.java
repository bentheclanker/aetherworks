package com.aetherworks.gametest;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.registry.MaterialItems;
import net.minecraft.world.level.ItemLike;

import java.util.stream.Stream;

/** What an Aether Reactor makes, and what a meltdown leaves behind. */
final class ReactorProgress implements ProgressRule {
    @Override
    public void apply(Progress progress) {
        if (!Stream.<ItemLike>of(ReactorContent.REACTOR, ReactorContent.CASING, ReactorContent.CORE, ReactorContent.COIL, ReactorContent.VENT, ReactorContent.PORT, PartItems.FUEL_CELL).allMatch(progress::has)) return;
        progress.items.add(MaterialItems.item(AetherMaterial.SPENT_AETHERIUM, Form.INGOT));
        progress.fluids.add(ModFluids.of(AetherMaterial.AETHER_PLASMA).source().get());
        progress.items.add(ReactorContent.RUINED_CORE.asItem());
    }
}
