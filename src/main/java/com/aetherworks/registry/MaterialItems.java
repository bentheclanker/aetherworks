package com.aetherworks.registry;

import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** Registers one item or block for every form of every material. */
public final class MaterialItems {
    private static final Map<AetherMaterial, Map<Form, DeferredItem<? extends Item>>> ITEMS = new EnumMap<>(AetherMaterial.class);
    private static final Map<AetherMaterial, Map<Form, DeferredBlock<Block>>> BLOCKS = new EnumMap<>(AetherMaterial.class);

    static void init() {
        for (AetherMaterial m : AetherMaterial.values()) {
            var items = new EnumMap<Form, DeferredItem<? extends Item>>(Form.class);
            var blocks = new EnumMap<Form, DeferredBlock<Block>>(Form.class);
            for (Form form : m.forms) {
                if (form.block) {
                    DeferredBlock<Block> block = ModBlocks.BLOCKS.registerSimpleBlock(form.id(m), properties(m, form));
                    blocks.put(form, block);
                    items.put(form, ModItems.ITEMS.registerItem(form.id(m), p -> new BlockItem(block.get(), p)));
                } else {
                    items.put(form, ModItems.ITEMS.registerSimpleItem(form.id(m)));
                }
            }
            ITEMS.put(m, items);
            BLOCKS.put(m, blocks);
        }
    }

    private static BlockBehaviour.Properties properties(AetherMaterial m, Form form) {
        var p = BlockBehaviour.Properties.of().requiresCorrectToolForDrops();
        return switch (form) {
            case ORE -> p.mapColor(MapColor.STONE).strength(3f, 3f);
            case DEEPSLATE_ORE -> p.mapColor(MapColor.DEEPSLATE).strength(4.5f, 3f).sound(SoundType.DEEPSLATE);
            case NETHER_ORE -> p.mapColor(MapColor.NETHER).strength(3f, 3f).sound(SoundType.NETHER_ORE);
            case END_ORE -> p.mapColor(MapColor.SAND).strength(3f, 9f);
            case TARN_ORE -> p.mapColor(MapColor.COLOR_PURPLE).strength(4f, 6f).sound(SoundType.DEEPSLATE);
            default -> switch (m.kind) {
                case CRYSTAL -> p.mapColor(MapColor.COLOR_PURPLE).strength(1.5f).sound(SoundType.AMETHYST);
                case MINERAL -> p.mapColor(MapColor.SAND).strength(1.5f).sound(SoundType.SAND);
                default -> p.mapColor(MapColor.METAL).strength(5f, 6f).sound(SoundType.METAL);
            };
        };
    }

    /** The item for a material form, whether it comes from this mod or from vanilla. */
    public static Item item(AetherMaterial m, Form form) {
        Item vanilla = m.vanillaForms.get(form);
        if (vanilla != null) return vanilla;
        var held = ITEMS.get(m).get(form);
        if (held == null) throw new IllegalArgumentException(m + " has no " + form);
        return held.get();
    }

    public static Block block(AetherMaterial m, Form form) {
        var held = BLOCKS.get(m).get(form);
        return held != null ? held.get() : Block.byItem(item(m, form));
    }

    /** Visits only the items this mod registers. */
    public static void forEachItem(BiConsumer<AetherMaterial, Form> visitor) {
        for (AetherMaterial m : AetherMaterial.values()) for (Form f : Form.values()) if (m.forms.contains(f)) visitor.accept(m, f);
    }

    private MaterialItems() {}
}
