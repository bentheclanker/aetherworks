package com.aetherworks.material;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** A shape a material can take. */
public enum Form {
    ORE("%s_ore", "ores", "%s Ore", true),
    DEEPSLATE_ORE("deepslate_%s_ore", "ores", "Deepslate %s Ore", true),
    BLOCK("%s_block", "storage_blocks", "Block of %s", true),
    RAW("raw_%s", "raw_materials", "Raw %s", false),
    CRUSHED("crushed_%s_ore", "crushed_ores", "Crushed %s Ore", false),
    INGOT("%s_ingot", "ingots", "%s Ingot", false),
    NUGGET("%s_nugget", "nuggets", "%s Nugget", false),
    DUST("%s_dust", "dusts", "%s Dust", false),
    PLATE("%s_plate", "plates", "%s Plate", false),
    GEAR("%s_gear", "gears", "%s Gear", false),
    ROD("%s_rod", "rods", "%s Rod", false),
    WIRE("%s_wire", "wires", "%s Wire", false);

    private final String idPattern, tagFolder, namePattern;
    public final boolean block;

    Form(String idPattern, String tagFolder, String namePattern, boolean block) {
        this.idPattern = idPattern;
        this.tagFolder = tagFolder;
        this.namePattern = namePattern;
        this.block = block;
    }

    public String id(AetherMaterial m) {
        return idPattern.formatted(m.id);
    }

    public String displayName(AetherMaterial m) {
        return namePattern.formatted(m.displayName);
    }

    public TagKey<Item> itemTag(AetherMaterial m) {
        return TagKey.create(Registries.ITEM, tagId(m));
    }

    public TagKey<Block> blockTag(AetherMaterial m) {
        return TagKey.create(Registries.BLOCK, tagId(m));
    }

    public TagKey<Item> parentItemTag() {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", tagFolder));
    }

    public TagKey<Block> parentBlockTag() {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", tagFolder));
    }

    private ResourceLocation tagId(AetherMaterial m) {
        return ResourceLocation.fromNamespaceAndPath("c", tagFolder + "/" + m.id);
    }
}
