package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.belt.BeltBase;
import com.aetherworks.belt.BeltBlock;
import com.aetherworks.belt.BeltContent;
import com.aetherworks.belt.BeltShape;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.Tags;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.*;

/** Conveyor belts and their devices. */
final class BeltData implements FeatureData {
    // ---- Models. All of them travel north. ----

    /** A slab as high as a belt. Its long sides and ends are hidden by belts beside it. */
    private static BlockModelBuilder slab(BlockStateProvider p, String id, String top, String side, String end) {
        BlockModelBuilder model = p.models().withExistingParent(id, "block/block").texture("top", p.modLoc("block/" + top))
                .texture("side", p.modLoc("block/" + side)).texture("end", p.modLoc("block/" + end)).texture("particle", p.modLoc("block/" + side));
        return model.element().from(0, 0, 0).to(16, 5, 16).allFaces((dir, face) -> {
            if (dir != Direction.UP) face.cullface(dir);
            // The upper part of the side texture is plain metal.
            if (dir == Direction.DOWN) face.uvs(0, 0, 16, 10);
            face.texture(dir == Direction.UP ? "#top" : dir.getAxis() == Direction.Axis.Z ? "#end" : "#side");
        }).end();
    }

    /** A thin slab tilted by 45 degrees around the middle of the block, on four posts. */
    private static BlockModelBuilder slope(BlockStateProvider p, String id, String belt, boolean up) {
        BlockModelBuilder model = p.models().withExistingParent(id, "block/block").texture("top", p.modLoc("block/" + belt))
                .texture("side", p.modLoc("block/" + belt + "_side")).texture("particle", p.modLoc("block/" + belt + "_side"));
        model.element().from(0, 11, 0).to(16, 13, 16).rotation().origin(8, 13, 8).axis(Direction.Axis.X).angle(up ? 45 : -45).rescale(true).end()
                .allFaces((dir, face) -> {
                    if (dir == Direction.UP) face.texture("#top");
                    else if (dir == Direction.DOWN) face.uvs(0, 0, 16, 10).texture("#side");
                    else face.uvs(0, 11, 16, 13).texture("#side");
                }).end();
        for (int x : new int[]{1, 13}) for (int near : new int[]{1, 9}) {
            // The underside at the lower edge of the post.
            int height = up ? 15 - near : near + 1;
            model.element().from(x, 0, near).to(x + 2, height, near + 2).allFaces((dir, face) -> {
                if (dir == Direction.UP) face.uvs(0, 0, 2, 2);
                else if (dir == Direction.DOWN) face.uvs(0, 0, 2, 2).cullface(dir);
                else face.uvs(0, 0, 2, Math.min(10, height));
                face.texture("#side");
            }).end();
        }
        return model;
    }

    private static int turn(Direction facing) {
        return ((int) facing.toYRot() + 180) % 360;
    }

    private static void belt(BlockStateProvider p, BeltBlock block) {
        String id = DataGen.name(block), side = id + "_side", end = id + "_end";
        Map<BeltShape, ModelFile> models = new EnumMap<>(BeltShape.class);
        models.put(BeltShape.STRAIGHT, slab(p, id, id, side, end));
        // Corners show the end of a roller only where things come and go.
        models.put(BeltShape.LEFT, slab(p, id + "_left", id + "_left", side, end));
        models.put(BeltShape.RIGHT, slab(p, id + "_right", id + "_right", side, end));
        models.put(BeltShape.UP, slope(p, id + "_up", id, true));
        models.put(BeltShape.DOWN, slope(p, id + "_down", id, false));
        p.getVariantBuilder(block).forAllStates(s -> ConfiguredModel.builder().modelFile(models.get(s.getValue(BeltBlock.SHAPE))).rotationY(turn(s.getValue(BeltBase.FACING))).build());
        p.simpleBlockItem(block, models.get(BeltShape.STRAIGHT));
    }

    private static void device(BlockStateProvider p, Block block) {
        String id = DataGen.name(block);
        BlockModelBuilder model = slab(p, id, id, "belt_device_side", "belt_device_side").texture("post", p.modLoc("block/" + id + "_post"));
        for (int x : new int[]{0, 13}) for (int z : new int[]{0, 13})
            model.element().from(x, 5, z).to(x + 3, 10, z + 3).allFaces((dir, face) -> {
                if (dir == Direction.UP) face.uvs(0, 0, 3, 3);
                else face.uvs(0, 6, 3, 11);
                if (dir != Direction.DOWN) face.texture("#post");
                else face.texture("#side");
            }).end();
        p.getVariantBuilder(block).forAllStates(s -> ConfiguredModel.builder().modelFile(model).rotationY(turn(s.getValue(BeltBase.FACING))).build());
        p.simpleBlockItem(block, model);
    }

    @Override
    public void blockStates(BlockStateProvider p) {
        belt(p, BeltContent.BELT.get());
        belt(p, BeltContent.FAST_BELT.get());
        device(p, BeltContent.SPLITTER.get());
        device(p, BeltContent.SORTER.get());
        var side = p.modLoc("block/belt_loader_side");
        var loader = p.models().cube("belt_loader", p.modLoc("block/belt_device_side"), p.modLoc("block/belt_loader_top"), p.modLoc("block/belt_loader_front"), p.modLoc("block/belt_loader_back"), side, side)
                .texture("particle", side);
        p.getVariantBuilder(BeltContent.LOADER.get()).forAllStates(s -> ConfiguredModel.builder().modelFile(loader).rotationY(turn(s.getValue(BeltBase.FACING))).build());
        p.simpleBlockItem(BeltContent.LOADER.get(), loader);
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.conveyor_belt", "Conveyor Belt");
        add.accept("block.aetherworks.fast_conveyor_belt", "Fast Conveyor Belt");
        add.accept("block.aetherworks.belt_loader", "Belt Loader");
        add.accept("block.aetherworks.belt_splitter", "Belt Splitter");
        add.accept("block.aetherworks.belt_sorter", "Belt Sorter");
        add.accept("tag.item.aetherworks.belt_material", "Belt Materials");

        add.accept("tooltip.aetherworks.belt_speed", "%s blocks a second");
        add.accept("tooltip.aetherworks.belt", "Use it on top of the last belt to add the next. An Aether Wrench turns it, and makes slopes while you sneak.");
        add.accept("tooltip.aetherworks.belt_loader", "Moves items from the block behind it to the block in front.");
        add.accept("tooltip.aetherworks.belt_splitter", "Shares what comes in between three ways out. An Aether Wrench changes how, and turns it while you sneak.");
        add.accept("tooltip.aetherworks.belt_sorter", "Sends chosen items left, ahead or right.");
        add.accept("message.aetherworks.splitter.even", "Splitter: even shares");
        add.accept("message.aetherworks.splitter.front", "Splitter: front first");

        gui(add, "allow", "Only these");
        gui(add, "deny", "All but these");
        gui(add, "deny.hint", "Whether it takes only the items above, or everything else. Without samples it takes everything.");
        gui(add, "same_item", "Same item");
        gui(add, "exact", "Exact match");
        gui(add, "exact.hint", "Same item: damage, names and enchantments do not matter. Exact match: they have to be the same.");
        gui(add, "size", "Items at once: %s");
        gui(add, "size.hint", "The most items it takes at a time. They travel together.");
        gui(add, "control.always", "Always on");
        gui(add, "control.with_signal", "With redstone");
        gui(add, "control.without_signal", "Without redstone");
        gui(add, "control.hint", "When it works.");
        gui(add, "left", "Left");
        gui(add, "front", "Front");
        gui(add, "right", "Right");
        gui(add, "rest.hint", "Everything else: this way also gets the items that no way out asks for.");
        gui(add, "sample.hint", "Click with an item, or shift-click one below, to set a sample. The item stays yours.");

        guide(add, "title", "Conveyor Belts");
        guide(add, "intro", "Belts carry items in plain sight, need no aether and can be built from the first day. Up to 16 items of a kind travel as one pile, and each belt has room for four piles.");
        guide(add, "conveyor", "Moves %s blocks a second and up to %s items.");
        guide(add, "fast", "Moves %s blocks a second and up to %s items. Use one on a slower belt to replace it, with everything on it.");
        guide(add, "laying", "Laying Belts");
        guide(add, "placing", "A belt runs the way you look. Put against either end of a belt, it goes on with that line. Use a belt on top of the last one to add the next, so a long line takes one click for each belt.");
        guide(add, "corners", "A belt that is fed only from one side turns into a corner. If it is also fed from behind it stays straight, and what comes from the side slips into the gaps. Both take turns.");
        guide(add, "slopes", "A belt that meets one a block higher becomes a slope. You can also sneak and use an Aether Wrench: level, up, down. Without sneaking, the wrench turns the belt.");
        guide(add, "riding", "Items dropped on a belt are taken along, and so is whoever stands on it. Sneak to stay where you are.");
        guide(add, "joining", "Feeding and Emptying");
        guide(add, "ends", "A belt that ends at a chest or machine puts its items in, as far as the settings of that side allow. If nothing can go on, the piles wait. They never fall off. Pipes and hoppers do not join belts, so both can run side by side.");
        guide(add, "loader", "Takes items from what is behind it and gives them to what is in front: chest, machine, pipe or belt. Behind a belt it fills the belt. Beside a passing belt it picks items off. It also accepts items from pipes and hoppers at its back and sides.");
        guide(add, "loader_settings", "Its window has samples of what to take, the size of a pile and a redstone switch.");
        guide(add, "sharing", "Sharing and Sorting");
        guide(add, "splitter", "Gives one pile after the other to the front, the left and the right, and skips a way that is blocked. Use an Aether Wrench on it to fill the front first.");
        guide(add, "sorter", "Has six samples for each way out. Ways marked with a tick get everything that no sample asks for. If the right way is blocked, the pile waits, so nothing ends up in the wrong place.");

        Steps.advancement(add, "belt", "Moving Along", "Make a Conveyor Belt");
        Steps.advancement(add, "sorter", "A Place for Everything", "Make a Belt Sorter");
    }

    private static void gui(BiConsumer<String, String> add, String key, String text) {
        add.accept("gui.aetherworks.belt." + key, text);
    }

    private static void guide(BiConsumer<String, String> add, String key, String text) {
        add.accept("guide.aetherworks.belts." + key, text);
    }

    // ---- Everything else ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var redstone = Tags.Items.DUSTS_REDSTONE;
        var gear = in(AetherMaterial.BRONZE, Form.GEAR);
        var bronze = MaterialItems.item(AetherMaterial.BRONZE, Form.GEAR);
        save(out, shaped(BeltContent.BELT, 8, "MMM", "IGI", " R ").define('M', BeltContent.BELT_MATERIAL).define('I', Tags.Items.INGOTS_IRON)
                .define('G', gear).define('R', redstone), bronze);
        shaped(BeltContent.BELT, 16, "MMM", "PGP", " R ").define('M', in(AetherMaterial.RUBBER, Form.SHEET)).define('P', in(AetherMaterial.ALUMINUM, Form.PLATE))
                .define('G', gear).define('R', redstone).unlockedBy("has_rubber", DataGen.has(MaterialItems.item(AetherMaterial.RUBBER, Form.SHEET)))
                .save(out, Aetherworks.id("conveyor_belt_from_rubber"));
        save(out, shaped(BeltContent.FAST_BELT, 4, "BZB", "RMR", "BGB").define('B', BeltContent.BELT).define('Z', in(AetherMaterial.ZEPHYRITE, Form.CRYSTAL))
                .define('R', in(AetherMaterial.RUBBER, Form.SHEET)).define('M', PartItems.AETHER_MOTOR).define('G', in(AetherMaterial.STARBRASS, Form.GEAR)), PartItems.AETHER_MOTOR);
        save(out, shaped(BeltContent.LOADER, 1, "IHI", "GP ", "BBB").define('I', Tags.Items.INGOTS_IRON).define('H', Items.HOPPER)
                .define('G', gear).define('P', Items.PISTON).define('B', BeltContent.BELT), BeltContent.BELT);
        save(out, shaped(BeltContent.SPLITTER, 1, "BRB", "DGD", "BBB").define('B', BeltContent.BELT).define('R', redstone)
                .define('D', in(AetherMaterial.DURALUMIN, Form.PLATE)).define('G', in(AetherMaterial.STARBRASS, Form.GEAR)), BeltContent.BELT);
        save(out, shaped(BeltContent.SORTER, 1, "BFB", "CGS", "BBB").define('B', BeltContent.BELT).define('F', ModItems.PIPE_FILTER).define('C', Items.COMPARATOR)
                .define('G', in(AetherMaterial.STARBRASS, Form.GEAR)).define('S', in(AetherMaterial.RESONANT_SILICON, Form.CRYSTAL)), BeltContent.BELT);
    }

    @Override
    public void tags(TagSink tags) {
        tags.item(BeltContent.BELT_MATERIAL, Items.LEATHER, Items.DRIED_KELP_BLOCK);
        tags.itemTag(BeltContent.BELT_MATERIAL, Form.SHEET.itemTag(AetherMaterial.RUBBER));
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, BeltContent.BELT.get(), BeltContent.FAST_BELT.get(), BeltContent.LOADER.get(), BeltContent.SPLITTER.get(), BeltContent.SORTER.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(BeltContent.BELT.get());
        loot.dropSelf(BeltContent.FAST_BELT.get());
        loot.dropSelf(BeltContent.LOADER.get());
        loot.dropSelf(BeltContent.SPLITTER.get());
        loot.dropSelf(BeltContent.SORTER.get());
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        AdvancementHolder belt = Steps.item(save, Steps.step("machine_frame"), "belt", BeltContent.BELT, AdvancementType.TASK);
        Steps.item(save, belt, "sorter", BeltContent.SORTER, AdvancementType.TASK);
    }
}
