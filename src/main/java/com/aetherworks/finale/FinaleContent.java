package com.aetherworks.finale;

import com.aetherworks.entity.finale.FinaleMobContent;
import com.aetherworks.entity.tarnish.TrophyBlock;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** The ritual, dimension and arena of the last boss. Its creatures are in {@link FinaleMobContent}. */
public final class FinaleContent {
    public static final DeferredItem<Item> CRUCIBLE_KEY = ModItems.ITEMS.registerSimpleItem("crucible_key", new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    // None of these has an item: they belong to the Crucible.
    public static final DeferredBlock<CrucibleTileBlock> CRUCIBLE_TILE = ModBlocks.BLOCKS.registerBlock("crucible_tile", CrucibleTileBlock::new, arena(0)),
            CRUCIBLE_INLAY = ModBlocks.BLOCKS.registerBlock("crucible_inlay", CrucibleTileBlock::new, arena(0));
    public static final DeferredBlock<Block> CRUCIBLE_FRAME = ModBlocks.BLOCKS.registerSimpleBlock("crucible_frame", arena(0).sound(SoundType.COPPER)),
            CRUCIBLE_LIGHT = ModBlocks.BLOCKS.registerSimpleBlock("crucible_light", arena(15).sound(SoundType.GLASS));
    public static final DeferredBlock<CoolantValveBlock> COOLANT_VALVE = ModBlocks.BLOCKS.registerBlock("coolant_valve", CoolantValveBlock::new,
            arena(0).noOcclusion().sound(SoundType.COPPER).lightLevel(s -> s.getValue(CoolantValveBlock.MODE) == CoolantValveBlock.Mode.SHUT ? 4 : 13));
    public static final DeferredBlock<CrucibleGateBlock> CRUCIBLE_GATE = ModBlocks.BLOCKS.registerBlock("crucible_gate", CrucibleGateBlock::new,
            arena(0).noOcclusion().sound(SoundType.COPPER).lightLevel(s -> s.getValue(CrucibleGateBlock.OPEN) ? 15 : 3));
    public static final DeferredBlock<SpoilsChestBlock> SPOILS_CHEST = ModBlocks.BLOCKS.registerBlock("spoils_chest", SpoilsChestBlock::new,
            arena(9).noOcclusion().sound(SoundType.COPPER));

    public static final DeferredBlock<TrophyBlock> UNFINISHED_TROPHY = ModBlocks.withItem("unfinished_trophy", TrophyBlock::new,
            Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(1.5f, 6f).noOcclusion().sound(SoundType.CALCITE).lightLevel(s -> 9).pushReaction(PushReaction.DESTROY));

    private static Properties arena(int light) {
        return Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(-1f, 3_600_000f).noLootTable().sound(SoundType.CALCITE).pushReaction(PushReaction.BLOCK)
                .isValidSpawn((s, l, p, t) -> false).lightLevel(s -> light);
    }

    /** Called from the mod constructor, before the shared registers are attached. */
    public static void register(IEventBus modBus) {
        FinaleMobContent.register(modBus);
        modBus.addListener(CruciblePayloads::register);
        RitualEffects.register(RitualRecipe.Effect.ASCEND, new AscendRitual());
    }

    private FinaleContent() {}
}
