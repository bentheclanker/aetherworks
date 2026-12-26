package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.Listener;
import com.aetherworks.archive.craft.BlueprintData;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.structure.Plant;
import com.mojang.serialization.Codec;
import io.netty.buffer.Unpooled;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** What all parts of the archive share: keys, blueprints and the rules that {@link TestArchive} keeps. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class NetworkTests {
    private static ItemStack named(String name) {
        ItemStack stack = new ItemStack(Items.DIAMOND_SWORD);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static ItemKey iron() {
        return ArchiveKey.of(new ItemStack(Items.IRON_INGOT));
    }

    /** Through a save and through a packet. */
    private static <T> void roundTrip(GameTestHelper helper, T value, Codec<T> codec, StreamCodec<RegistryFriendlyByteBuf, T> stream) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        helper.assertValueEqual(codec.parse(ops, codec.encodeStart(ops, value).getOrThrow()).getOrThrow(), value, "saved and loaded");
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        stream.encode(buffer, value);
        helper.assertValueEqual(stream.decode(buffer), value, "sent and received");
        helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
    }

    @GameTest(template = "arena")
    public static void keysAreEqualForWhatStacks(GameTestHelper helper) {
        ItemStack sword = named("A"), damaged = new ItemStack(Items.DIAMOND_SWORD);
        ItemKey key = ArchiveKey.of(sword);
        helper.assertTrue(key.equals(ArchiveKey.of(named("A"))) && key.hashCode() == ArchiveKey.of(named("A")).hashCode(), "two like stacks have different keys");
        helper.assertFalse(key.equals(ArchiveKey.of(named("B"))), "the name is left out");
        damaged.setDamageValue(3);
        helper.assertFalse(ArchiveKey.of(damaged).equals(ArchiveKey.of(new ItemStack(Items.DIAMOND_SWORD))), "damage is left out");
        helper.assertValueEqual(ArchiveKey.of(new ItemStack(Items.DIRT, 5)), ArchiveKey.of(new ItemStack(Items.DIRT, 60)), "keys of two amounts");
        helper.assertTrue(ArchiveKey.of(ItemStack.EMPTY) == null, "nothing has a key");

        // The key keeps what it was made from, whatever happens to the stack or to one that it gave out.
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("C"));
        key.stack(1).set(DataComponents.CUSTOM_NAME, Component.literal("D"));
        helper.assertValueEqual(key, ArchiveKey.of(named("A")), "the key after a change of its stack");
        helper.assertTrue(key.matches(named("A")) && !key.matches(named("C")) && ItemStack.matches(key.stack(1), named("A")), "the key gives another stack");
        helper.assertValueEqual(key.maxStackSize(), 1, "swords in a stack");

        ArchiveKey fluid = ArchiveKey.of(ModFluids.of(AetherMaterial.ICHOR).stack(300));
        helper.assertTrue(fluid.isFluid() && fluid.equals(ArchiveKey.of(ModFluids.of(AetherMaterial.ICHOR).stack(1))) && !fluid.equals(key), "wrong key of a fluid");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void keysSurviveSavingAndSending(GameTestHelper helper) {
        for (ArchiveKey key : List.of(iron(), ArchiveKey.of(named("A")), ArchiveKey.of(ModFluids.of(AetherMaterial.ICHOR).stack(1)))) {
            roundTrip(helper, key, ArchiveKey.CODEC, ArchiveKey.STREAM_CODEC);
            roundTrip(helper, new Amount(key, 5_000_000_000L), Amount.CODEC, Amount.STREAM_CODEC);
        }
        // An item whose mod is gone fails on its own, so that the rest can still be read.
        CompoundTag gone = new CompoundTag();
        gone.putString("item", "gone:thing");
        helper.assertTrue(ArchiveKey.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), gone).isError(), "an unknown item was read");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void hugeItemsAreRefused(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack stack = named("A");
        helper.assertTrue(ArchiveKey.of(stack).isStorable(registries) && iron().isStorable(registries), "small items are refused");
        CompoundTag data = new CompoundTag();
        data.putByteArray("data", new byte[ArchiveKey.MAX_BYTES - 1000]);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        helper.assertTrue(ArchiveKey.of(stack).isStorable(registries), "an item just below the limit is refused");
        data.putByteArray("data", new byte[ArchiveKey.MAX_BYTES]);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        helper.assertFalse(ArchiveKey.of(stack).isStorable(registries), "an item above the limit is taken");
        helper.succeed();
    }

    // ---- Blueprints ----

    private static BlueprintData.Processing processing(List<Amount> in, List<Amount> out) {
        return new BlueprintData.Processing(in, out, Optional.of(Aetherworks.id("press")), Optional.of(iron()));
    }

    @GameTest(template = "arena")
    public static void blueprintsKeepTheirPlan(GameTestHelper helper) {
        List<Optional<ItemKey>> grid = new ArrayList<>(java.util.Collections.nCopies(BlueprintData.GRID, Optional.empty()));
        grid.set(1, Optional.of(iron()));
        grid.set(3, Optional.of(iron()));
        grid.set(5, Optional.of(ArchiveKey.of(named("A"))));
        BlueprintData crafting = new BlueprintData.Crafting(ResourceLocation.withDefaultNamespace("bucket"), grid, new Amount(ArchiveKey.of(new ItemStack(Items.BUCKET)), 1), true);
        BlueprintData processing = processing(List.of(new Amount(iron(), 3), new Amount(ArchiveKey.of(ModFluids.of(AetherMaterial.ICHOR).stack(1)), 250)),
                List.of(new Amount(ArchiveKey.of(named("B")), BlueprintData.MAX_AMOUNT)));
        for (BlueprintData data : List.of(crafting, processing)) {
            helper.assertTrue(data.problem() == null, "refused: " + data.problem());
            roundTrip(helper, data, BlueprintData.CODEC, BlueprintData.STREAM_CODEC);
            ItemStack stack = new ItemStack(CraftContent.BLUEPRINT.get());
            stack.set(CraftContent.BLUEPRINT_DATA.get(), data);
            roundTrip(helper, stack.getComponentsPatch(), net.minecraft.core.component.DataComponentPatch.CODEC, net.minecraft.core.component.DataComponentPatch.STREAM_CODEC);
        }
        helper.assertValueEqual(crafting.inputs(), List.of(new Amount(iron(), 2), new Amount(ArchiveKey.of(named("A")), 1)), "what the grid uses up");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void wrongBlueprintsAreRefused(GameTestHelper helper) {
        Amount one = new Amount(iron(), 1), much = new Amount(iron(), BlueprintData.MAX_AMOUNT + 1);
        List<Amount> seven = List.of(Items.DIRT, Items.STONE, Items.SAND, Items.CLAY, Items.GLASS, Items.COAL, Items.FLINT).stream().map(i -> new Amount(ArchiveKey.of(new ItemStack(i)), 1)).toList();
        List<BlueprintData> wrong = List.of(processing(List.of(), List.of(one)), processing(List.of(one), List.of()), processing(List.of(one), List.of(much)), processing(List.of(one, one), List.of(one)),
                processing(List.of(one), seven), new BlueprintData.Crafting(Aetherworks.id("a"), List.of(Optional.of(iron())), one, false),
                new BlueprintData.Crafting(Aetherworks.id("a"), java.util.Collections.nCopies(BlueprintData.GRID, Optional.empty()), one, false));
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (BlueprintData data : wrong) {
            helper.assertTrue(data.problem() != null, "accepted: " + data);
            helper.assertTrue(BlueprintData.CODEC.encodeStart(ops, data).isError(), "saved: " + data);
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            boolean refused = false;
            try {
                BlueprintData.STREAM_CODEC.encode(buffer, data);
                BlueprintData.STREAM_CODEC.decode(buffer);
            } catch (io.netty.handler.codec.CodecException e) {
                refused = true;
            }
            helper.assertTrue(refused, "sent: " + data);
        }
        CompoundTag tag = (CompoundTag) BlueprintData.CODEC.encodeStart(ops, processing(List.of(one), List.of(one))).getOrThrow();
        helper.assertTrue(BlueprintData.CODEC.parse(ops, tag).isSuccess(), "a right one does not load");
        tag.putString("kind", "weaving");
        helper.assertTrue(BlueprintData.CODEC.parse(ops, tag).isError(), "a kind that nobody knows loads as the work of a machine");
        helper.succeed();
    }

    // ---- The archive for tests ----

    @GameTest(template = "arena")
    public static void testArchiveKeepsTheRules(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        ItemKey iron = iron(), dirt = ArchiveKey.of(new ItemStack(Items.DIRT));
        Map<ArchiveKey, Long> heard = new HashMap<>();
        int[] resets = {0};
        Listener listener = new Listener() {
            @Override public void changed(ArchiveKey key, long total) { heard.put(key, total); }
            @Override public void reset() { resets[0]++; }
            @Override public Set<ArchiveKey> keys() { return Set.of(iron); }
        };
        archive.listen(listener);
        archive.capacity = 100;
        helper.assertTrue(archive.insert(iron, 80, true) == 80 && archive.amount(iron) == 0 && heard.isEmpty(), "a simulated insert changed something");
        helper.assertTrue(archive.insert(iron, 80, false) == 80 && archive.insert(dirt, 80, false) == 20, "took another amount than fits");
        helper.assertValueEqual(heard, Map.of(iron, 80L), "what the listener heard");
        helper.assertTrue(archive.extract(iron, 100, true) == 80 && archive.extract(iron, 30, false) == 30 && archive.amount(iron) == 50, "gave a wrong amount");
        archive.setOnline(false);
        helper.assertTrue(archive.insert(iron, 1, false) == 0 && archive.extract(iron, 1, false) == 0 && archive.amount(iron) == 0 && resets[0] == 1, "works while it is offline");
        archive.setOnline(true);
        archive.forget(listener);
        archive.extract(iron, 50, false);
        helper.assertTrue(heard.get(iron) == 50 && archive.contents().equals(Map.of(dirt, 20L)), "forgotten listeners still hear, or empty kinds stay");
        archive.power = 10;
        helper.assertTrue(!archive.usePower(11) && archive.usePower(10) && archive.power == 0, "power is taken in part");
        helper.assertTrue(archive.jobs() == JobBoard.NONE && archive.jobs().isEmpty() && archive.jobs().claim(iron, 5, false) == 0, "an empty board does something");
        helper.succeed();
    }

    /** The first rows are saved in worlds and lie in lists by number, so new ones only come after them. */
    @GameTest(template = "arena")
    public static void newRowsComeLast(GameTestHelper helper) {
        helper.assertTrue(Plant.ORE_PLANT.ordinal() < Plant.NODE_CHAMBER.ordinal(), "the chamber moved the older plants");
        helper.assertTrue(Plant.NODE_CHAMBER.ordinal() < Plant.AETHER_REACTOR.ordinal(), "the reactor moved the older plants");
        List<String> effects = Stream.of(RitualRecipe.Effect.values()).map(RitualRecipe.Effect::getSerializedName).toList();
        helper.assertValueEqual(effects, List.of("craft", "stabilise", "cleanse", "summon", "open_rift", "ascend", "everwell"), "effects of rituals, whose position is sent");
        for (AetherMaterial m : AetherMaterial.values()) helper.assertValueEqual(m.isAscendanceAge(), m.ordinal() >= AetherMaterial.IRIDIUM.ordinal(), "whether " + m + " is of 1.0");
        helper.assertValueEqual(AetherMaterial.values().length, 120, "materials");
        boolean later = false;
        for (AetherMaterial m : AetherMaterial.values()) {
            helper.assertTrue(m.isNetworkAge() || !later, m + " of 0.2 comes after a material of 0.3");
            later |= m.isNetworkAge();
        }
        helper.assertTrue(later, "there are no materials of 0.3");
        helper.succeed();
    }

    private NetworkTests() {}
}
