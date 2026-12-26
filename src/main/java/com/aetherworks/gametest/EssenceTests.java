package com.aetherworks.gametest;

import com.aetherworks.material.PartItems;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineMenu;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeType;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;

/** Essence shards in machines, and the upgrades that work with nodes. Timings assume the Challenging preset. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class EssenceTests {
    private static final BlockPos POS = new BlockPos(4, 2, 4), NODE = new BlockPos(4, 3, 4), BESIDE = new BlockPos(4, 2, 6);

    private static MachineBlockEntity place(GameTestHelper helper, BlockPos pos, MachineType type, int energy) {
        helper.setBlock(pos, ModBlocks.MACHINES.get(type).get());
        MachineBlockEntity machine = helper.getBlockEntity(pos);
        machine.energy.set(energy);
        return machine;
    }

    private static void put(MachineBlockEntity machine, int slot, ItemLike item, int count) {
        machine.items.setStackInSlot(slot, new ItemStack(item, count));
    }

    private static void shards(MachineBlockEntity machine, Essence essence, int count) {
        put(machine, machine.type.essenceSlot(), ModItems.essenceShard(essence), count);
    }

    private static int shardsLeft(MachineBlockEntity machine) {
        return machine.items.getStackInSlot(machine.type.essenceSlot()).getCount();
    }

    private static NodeBlockEntity node(GameTestHelper helper, int capacity, int aether) {
        helper.setBlock(NODE, NodeFeatureContent.NODE.get());
        NodeBlockEntity node = helper.getBlockEntity(NODE);
        node.setContents(new NodeContents(NodeType.STABLE, List.of(1, 2, 3, 4, 5, 6), capacity, aether, false));
        return node;
    }

    private static void finish(GameTestHelper helper) {
        helper.setBlock(NODE, Blocks.AIR);
        helper.succeed();
    }

    // ---- Essences ----

    @GameTest(template = "arena")
    public static void everyMachineTakesTwoEssencesAndNoOthers(GameTestHelper helper) {
        for (MachineType type : MachineType.values()) {
            MachineBlockEntity machine = place(helper, POS, type, 0);
            IItemHandler view = machine.itemView(null);
            int slot = view.getSlots() - 1, taken = 0;
            for (Essence essence : Essence.values()) {
                ItemStack shard = new ItemStack(ModItems.essenceShard(essence));
                boolean fits = view.insertItem(slot, shard, true).isEmpty();
                helper.assertTrue(fits == (EssenceBonus.effect(type, essence) != null), type.id + " is wrong about " + essence.id);
                if (fits) taken++;
            }
            helper.assertValueEqual(taken, 2, "essences for " + type.id);
            shards(machine, EssenceBonus.of(type).getFirst().essence(), 1);
            helper.assertTrue(view.extractItem(slot, 1, true).isEmpty(), type.id + " gave its essence away");
            helper.setBlock(POS, Blocks.AIR);
        }
        helper.killAllEntities();
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void galeSpeedsUpTheCrusher(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, MachineType.CRUSHER.energy);
        put(crusher, 0, Items.RAW_IRON, 1);
        shards(crusher, Essence.GALE, 2);
        helper.runAfterDelay(90, () -> {
            helper.assertValueEqual(crusher.items.getStackInSlot(1).getCount(), 2, "crushed ore");
            helper.assertValueEqual(crusher.energy.stored(), MachineType.CRUSHER.energy - 80 * 20, "aether left");
            helper.assertValueEqual(shardsLeft(crusher), 1, "shards left");
            helper.assertValueEqual(crusher.essenceUses(), EssenceBonus.uses(MachineType.CRUSHER) - 1, "uses left");
            helper.succeed();
        });
    }

    /** With 32 jobs at a chance of one in four, no extra ore at all happens once in 10,000 runs. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void terraGivesExtraOre(GameTestHelper helper) {
        List<MachineBlockEntity> crushers = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            MachineBlockEntity crusher = place(helper, new BlockPos(i, 2, 1), MachineType.CRUSHER, MachineType.CRUSHER.energy);
            put(crusher, 0, Items.RAW_IRON, 4);
            put(crusher, crusher.type.firstUpgrade(), ModItems.SPEED_UPGRADE, 2);
            put(crusher, crusher.type.firstUpgrade() + 1, ModItems.SPEED_UPGRADE, 2);
            shards(crusher, Essence.TERRA, 1);
            crushers.add(crusher);
        }
        helper.runAfterDelay(200, () -> {
            int made = 0;
            for (MachineBlockEntity crusher : crushers) {
                helper.assertTrue(crusher.items.getStackInSlot(0).isEmpty(), "ore was left over");
                made += crusher.items.getStackInSlot(1).getCount() + crusher.items.getStackInSlot(2).getCount();
            }
            helper.assertTrue(made > 64 && made < 96, "made " + made + " from 32 ore");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 300)
    public static void terraIsSavedWhenCrushingIngots(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, MachineType.CRUSHER.energy);
        put(crusher, 0, Items.IRON_INGOT, 1);
        shards(crusher, Essence.TERRA, 1);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(crusher.items.getStackInSlot(0).isEmpty(), "still crushing"))
                .thenExecute(() -> {
                    helper.assertTrue(crusher.items.getStackInSlot(1).is(MaterialItems.item(AetherMaterial.IRON, Form.DUST)), "no dust");
                    helper.assertValueEqual(crusher.items.getStackInSlot(1).getCount(), 1, "dust");
                    helper.assertValueEqual(shardsLeft(crusher), 1, "shards left");
                }).thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void essencesHelpBurnersAndBatteries(GameTestHelper helper) {
        MachineBlockEntity burner = place(helper, POS, MachineType.AETHER_BURNER, 0);
        put(burner, 0, Items.COAL, 1);
        shards(burner, Essence.EMBER, 1);
        MachineBlockEntity lumen = place(helper, new BlockPos(1, 2, 1), MachineType.BATTERY, 0), umbra = place(helper, new BlockPos(7, 2, 1), MachineType.BATTERY, 0);
        shards(lumen, Essence.LUMEN, 1);
        shards(umbra, Essence.UMBRA, 1);
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(burner.progress() > 1100, "coal burns for " + burner.progress());
            int slow = lumen.energy.stored(), fast = umbra.energy.stored();
            helper.assertTrue(slow >= 900 && slow <= 1100, "lumen gave " + slow);
            helper.assertTrue(fast == 3 * slow, "umbra gave " + fast);
            helper.succeed();
        });
    }

    /** Before 1.0 a shard lasted 1,200 ticks in a battery. One that is partly used keeps what it has left. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void olderBatteriesKeepTheirShard(GameTestHelper helper) {
        MachineBlockEntity battery = place(helper, POS, MachineType.BATTERY, 0);
        shards(battery, Essence.UMBRA, 1);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(battery.essenceUses() > 0 && battery.essenceUses() < EssenceBonus.uses(MachineType.BATTERY), "a new shard has " + battery.essenceUses() + " uses left");
            var registries = helper.getLevel().registryAccess();
            CompoundTag tag = battery.saveWithFullMetadata(registries);
            tag.putInt("EssenceUses", 1000);
            battery.loadWithComponents(tag, registries);
            battery.energy.set(0);
        });
        helper.runAfterDelay(25, () -> {
            int used = 1000 - battery.essenceUses();
            helper.assertTrue(battery.essence() == Essence.UMBRA && used >= 19 && used <= 21, "uses left: " + battery.essenceUses());
            helper.assertValueEqual(battery.energy.stored(), used * 60, "aether from the old shard");
            helper.succeed();
        });
    }

    /** Machines from before the essence slot keep their items and gain the slot. */
    @GameTest(template = "arena")
    public static void olderMachinesGainTheSlot(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, 0);
        put(crusher, 0, Items.RAW_IRON, 5);
        put(crusher, crusher.type.firstUpgrade() + 1, ModItems.SPEED_UPGRADE, 1);
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = crusher.saveWithFullMetadata(registries);
        tag.getCompound("Items").putInt("Size", crusher.type.slots() - 1);
        crusher.loadWithComponents(tag, registries);
        helper.assertValueEqual(crusher.items.getSlots(), crusher.type.slots(), "slots");
        helper.assertTrue(crusher.items.getStackInSlot(0).getCount() == 5 && crusher.items.getStackInSlot(crusher.type.firstUpgrade() + 1).is(ModItems.SPEED_UPGRADE.get()), "items moved");
        shards(crusher, Essence.GALE, 1);
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void reloadKeepsTheEssence(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, MachineType.CRUSHER.energy);
        put(crusher, 0, Items.RAW_IRON, 1);
        shards(crusher, Essence.GALE, 1);
        helper.runAfterDelay(20, () -> {
            var registries = helper.getLevel().registryAccess();
            CompoundTag tag = crusher.saveWithFullMetadata(registries);
            MachineBlockEntity after = place(helper, new BlockPos(1, 2, 1), MachineType.CRUSHER, 0);
            after.loadWithComponents(tag, registries);
            helper.assertTrue(after.essence() == Essence.GALE && after.essenceUses() == crusher.essenceUses() && after.essenceUses() > 0, "essence was lost");
        });
        // At normal speed the reloaded one would need until tick 120.
        helper.runAfterDelay(90, () -> {
            MachineBlockEntity after = helper.getBlockEntity(new BlockPos(1, 2, 1));
            helper.assertValueEqual(after.items.getStackInSlot(1).getCount(), 2, "crushed ore");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void shiftClickFillsTheEssenceSlot(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, 0);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(9, new ItemStack(ModItems.essenceShard(Essence.GALE), 8));
        player.getInventory().setItem(10, new ItemStack(ModItems.essenceShard(Essence.EMBER), 8));
        MachineMenu menu = new MachineMenu(1, player.getInventory(), crusher);
        int own = crusher.type.slots();
        menu.quickMoveStack(player, own);
        menu.quickMoveStack(player, own + 1);
        helper.assertValueEqual(shardsLeft(crusher), 8, "gale shards in the machine");
        helper.assertTrue(crusher.items.getStackInSlot(crusher.type.essenceSlot()).is(ModItems.essenceShard(Essence.GALE)), "wrong shard");
        menu.quickMoveStack(player, crusher.type.essenceSlot());
        helper.assertValueEqual(shardsLeft(crusher), 0, "shards after taking them back");
        helper.succeed();
    }

    /** Shards that a recipe needs must not pile up in the essence slot. */
    @GameTest(template = "arena")
    public static void recipesGetTheirShardsFirst(GameTestHelper helper) {
        MachineBlockEntity infuser = place(helper, POS, MachineType.INFUSER, 0);
        shards(infuser, Essence.LUMEN, 1);
        ItemStack more = new ItemStack(ModItems.essenceShard(Essence.LUMEN), 16);
        helper.assertTrue(ItemHandlerHelper.insertItemStacked(infuser.itemView(null), more, false).isEmpty(), "shards were refused");
        helper.assertValueEqual(shardsLeft(infuser), 1, "shards in the essence slot");
        helper.assertValueEqual(infuser.items.getStackInSlot(0).getCount(), 16, "shards for recipes");
        MachineBlockEntity crusher = place(helper, new BlockPos(1, 2, 1), MachineType.CRUSHER, 0);
        ItemHandlerHelper.insertItemStacked(crusher.itemView(null), new ItemStack(ModItems.essenceShard(Essence.TERRA), 16), false);
        helper.assertValueEqual(shardsLeft(crusher), 16, "shards in the Crusher");
        helper.succeed();
    }

    /** Terra paid for with ore must not double ingots. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void swappingTheJobGivesTheUseBack(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, MachineType.CRUSHER.energy);
        put(crusher, 0, Items.RAW_IRON, 1);
        shards(crusher, Essence.TERRA, 1);
        int uses = EssenceBonus.uses(MachineType.CRUSHER);
        helper.runAfterDelay(10, () -> {
            helper.assertValueEqual(crusher.essenceUses(), uses - 1, "uses left while crushing ore");
            put(crusher, 0, Items.IRON_INGOT, 1);
        });
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(crusher.essenceUses(), uses, "uses left while crushing an ingot");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void terraWaitsForRoom(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, MachineType.CRUSHER.energy);
        put(crusher, 0, Items.RAW_IRON, 1);
        put(crusher, 1, MaterialItems.item(AetherMaterial.IRON, Form.CRUSHED), 62);
        put(crusher, 2, Items.STONE, 64);
        shards(crusher, Essence.TERRA, 1);
        helper.runAfterDelay(130, () -> {
            helper.assertValueEqual(crusher.items.getStackInSlot(0).getCount(), 1, "ore");
            helper.assertValueEqual(crusher.energy.stored(), MachineType.CRUSHER.energy, "aether");
            helper.succeed();
        });
    }

    // ---- Nodes ----

    /** Neither at the safe level nor with a nearly full buffer. */
    @GameTest(template = "arena", batch = "nodes", timeoutTicks = 100)
    public static void galeIsNotWastedInATap(GameTestHelper helper) {
        NodeBlockEntity node = node(helper, 1000, 1000);
        MachineBlockEntity tap = place(helper, BESIDE, MachineType.NODE_TAP, MachineType.NODE_TAP.energy - 120);
        tap.tanks[0].fill(ModFluids.LIQUID_AETHER.stack(tap.tanks[0].getCapacity()), IFluidHandler.FluidAction.EXECUTE);
        shards(tap, Essence.GALE, 1);
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(tap.energy.stored(), MachineType.NODE_TAP.energy, "aether in the tap");
            helper.assertTrue(node.aether() >= 998, "drew more than fits: " + node.aether());
            node.setContents(node.contents().withAether(100));
            tap.energy.set(0);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertValueEqual(shardsLeft(tap), 1, "shards after resting at the safe level");
            node.setContents(node.contents().withAether(1000));
            tap.energy.set(0);
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(tap.energy.stored() >= 3 * 240, "gale did nothing: " + tap.energy.stored());
            finish(helper);
        });
    }

    @GameTest(template = "arena", batch = "nodes", timeoutTicks = 200)
    public static void tideMakesTheTapGiveMoreLiquid(GameTestHelper helper) {
        node(helper, 1600, 1600);
        MachineBlockEntity tap = place(helper, BESIDE, MachineType.NODE_TAP, 0);
        shards(tap, Essence.TIDE, 1);
        helper.runAfterDelay(60, () -> {
            int drawn = tap.energy.stored() / 60, liquid = tap.tanks[0].getFluidAmount();
            helper.assertTrue(drawn >= 16, "tap drew only " + drawn);
            helper.assertValueEqual(liquid, drawn * 15 / 2, "Liquid Aether");
            finish(helper);
        });
    }

    @GameTest(template = "arena", batch = "nodes", timeoutTicks = 200)
    public static void preservingTapIsSlowerAndHarmless(GameTestHelper helper) {
        NodeBlockEntity node = node(helper, 1000, 90);
        MachineBlockEntity tap = place(helper, BESIDE, MachineType.NODE_TAP, 0);
        put(tap, tap.type.firstUpgrade(), ModItems.PRESERVATION_UPGRADE, 1);
        helper.setBlock(BESIDE.east(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(100, () -> {
            // A plain tap would draw 40.
            int drawn = tap.energy.stored() / 60;
            helper.assertTrue(drawn >= 18 && drawn <= 22, "drew " + drawn);
            helper.assertTrue(node.capacity() == 1000 && !node.contents().degraded(), "the node degraded");
            node.setContents(node.contents().withAether(node.capacity()));
            node.drainGently(node.capacity());
            helper.assertTrue(node.aether() == 0 && node.capacity() == 1000 && node.type() == NodeType.STABLE && !node.contents().degraded(), "emptying it did harm");
            finish(helper);
        });
    }

    @GameTest(template = "arena", batch = "nodes", timeoutTicks = 200)
    public static void siphonPowersAMachineFromANode(GameTestHelper helper) {
        NodeBlockEntity node = node(helper, 1000, 160);
        MachineBlockEntity crusher = place(helper, BESIDE, MachineType.CRUSHER, 0), plain = place(helper, BESIDE.west(2), MachineType.CRUSHER, 0);
        put(crusher, crusher.type.firstUpgrade(), ModItems.SIPHON_UPGRADE, 2);
        put(crusher, 0, Items.RAW_IRON, 1);
        helper.runAfterDelay(150, () -> {
            helper.assertValueEqual(crusher.items.getStackInSlot(1).getCount(), 2, "crushed ore");
            helper.assertTrue(node.aether() >= 100, "took more than is safe: " + node.aether());
            helper.assertValueEqual(plain.energy.stored(), 0, "aether in the machine without the upgrade");
            finish(helper);
        });
    }

    /** One infusion causes 0.5 corruption. All in one tick and cleaned up, because other tests share the chunk. */
    @GameTest(template = "arena")
    public static void wardUpgradesHoldCorruptionBack(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = helper.absolutePos(POS);
        float before = Corruption.get(level, at);
        float[] caused = new float[3];
        for (int wards = 0; wards < 3; wards++) {
            MachineBlockEntity infuser = place(helper, POS, MachineType.INFUSER, MachineType.INFUSER.energy);
            put(infuser, 0, Items.QUARTZ, 1);
            infuser.tanks[0].fill(ModFluids.LIQUID_AETHER.stack(100), IFluidHandler.FluidAction.EXECUTE);
            if (wards > 0) put(infuser, infuser.type.firstUpgrade(), PartItems.WARD_UPGRADE, wards);
            Corruption.set(level, at, 100);
            for (int i = 0; i < 205; i++) MachineBlockEntity.serverTick(level, at, infuser.getBlockState(), infuser);
            caused[wards] = Corruption.get(level, at) - 100;
            helper.assertTrue(infuser.items.getStackInSlot(infuser.type.itemsIn).is(Items.AMETHYST_SHARD), "nothing was infused");
            infuser.items.setStackInSlot(infuser.type.itemsIn, ItemStack.EMPTY);
            infuser.items.setStackInSlot(infuser.type.firstUpgrade(), ItemStack.EMPTY);
            helper.setBlock(POS, Blocks.AIR);
        }
        Corruption.set(level, at, before);
        helper.assertTrue(Math.abs(caused[0] - 0.5f) < 0.001f && Math.abs(caused[1] - 0.3f) < 0.001f && Math.abs(caused[2] - 0.18f) < 0.001f,
                "corruption with 0, 1 and 2 wards: " + java.util.Arrays.toString(caused));
        for (MachineType type : MachineType.values()) {
            boolean fits = type.kind == MachineType.Kind.RECIPE || type.kind == MachineType.Kind.GENERATOR || type.kind == MachineType.Kind.ENGINE;
            helper.assertValueEqual(place(helper, POS, type, 0).acceptsItem(type.firstUpgrade(), new ItemStack(PartItems.WARD_UPGRADE.get())), fits, "ward in " + type.id);
        }
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void nodeUpgradesOnlyFitWhereTheyHelp(GameTestHelper helper) {
        for (MachineType type : MachineType.values()) {
            MachineBlockEntity machine = place(helper, POS, type, 0);
            int slot = type.firstUpgrade();
            boolean tap = type == MachineType.NODE_TAP;
            helper.assertTrue(machine.acceptsItem(slot, new ItemStack(ModItems.PRESERVATION_UPGRADE.get())) == tap, "preservation in " + type.id);
            helper.assertTrue(machine.acceptsItem(slot, new ItemStack(ModItems.SIPHON_UPGRADE.get())) == !type.isSource(), "siphon in " + type.id);
        }
        helper.succeed();
    }

    /** Halves the sludge, and leaves the slurry alone. */
    @GameTest(template = "arena", timeoutTicks = 300)
    public static void lumenLeavesLessSludge(GameTestHelper helper) {
        MachineBlockEntity plain = place(helper, POS, MachineType.SLURRY_WASHER, MachineType.SLURRY_WASHER.energy);
        MachineBlockEntity bright = place(helper, new BlockPos(1, 2, 1), MachineType.SLURRY_WASHER, MachineType.SLURRY_WASHER.energy);
        shards(bright, Essence.LUMEN, 1);
        for (MachineBlockEntity washer : List.of(plain, bright)) {
            washer.fluidView(null).fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            washer.fluidView(null).fill(ModFluids.DIRTY.get(AetherMaterial.IRON).stack(1000), IFluidHandler.FluidAction.EXECUTE);
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(plain.tanks[3].getFluidAmount() > 0 && bright.tanks[3].getFluidAmount() > 0, "still washing"))
                .thenExecute(() -> {
                    helper.assertValueEqual(bright.tanks[3].getFluidAmount(), plain.tanks[3].getFluidAmount() / 2, "sludge with Lumen");
                    helper.assertValueEqual(bright.tanks[2].getFluidAmount(), plain.tanks[2].getFluidAmount(), "slurry with Lumen");
                }).thenSucceed();
    }
}
