package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.config.Preset;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineMenu;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.coreenergy.EnergyPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Machine kits, the better versions of upgrades, and Conduit Upgrades in machines of all kinds. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class LevelTests {
    private static final BlockPos POS = new BlockPos(4, 2, 4);

    private static MachineBlockEntity place(GameTestHelper helper, BlockPos pos, MachineType type, int level) {
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, ModBlocks.MACHINES.get(type).get().defaultBlockState().setValue(MachineBlock.LEVEL, level).setValue(MachineBlock.FACING, Direction.EAST));
        return helper.getBlockEntity(pos);
    }

    private static void click(GameTestHelper helper, BlockPos pos, Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(pos);
        helper.getLevel().getBlockState(at).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    private static void step(GameTestHelper helper, MachineBlockEntity machine, int ticks) {
        for (int i = 0; i < ticks; i++) MachineBlockEntity.serverTick(helper.getLevel(), machine.getBlockPos(), machine.getBlockState(), machine);
    }

    // ---- Kits ----

    @GameTest(template = "arena")
    public static void kitsRaiseAMachineStepByStep(GameTestHelper helper) {
        for (MachineType type : MachineType.values()) {
            MachineBlockEntity machine = place(helper, POS, type, 0);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            machine.energy.set(1234);
            ItemStack upgrade = new ItemStack(ModItems.CONDUIT_UPGRADE.get());
            machine.items.setStackInSlot(type.firstUpgrade(), upgrade.copy());
            for (var tank : machine.tanks) tank.setFluid(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 777));
            // One that is too good is refused and not used up.
            ItemStack last = new ItemStack(ModItems.MACHINE_KITS.get(2).get(), 2);
            click(helper, POS, player, last);
            helper.assertTrue(last.getCount() == 2 && machine.raised() == 0, type.id + " skipped a level");
            for (int level = 1; level <= MachineType.MAX_LEVEL; level++) {
                int open = 0;
                for (int slot : type.upgradeSlots()) if (machine.acceptsItem(slot, upgrade)) open++;
                helper.assertValueEqual(open, 1 + level, "open upgrade slots of " + type.id + " at level " + level);
                ItemStack kit = new ItemStack(ModItems.MACHINE_KITS.get(level - 1).get(), 2);
                click(helper, POS, player, kit);
                helper.assertTrue(helper.getBlockEntity(POS) == machine, type.id + " was replaced");
                helper.assertTrue(machine.raised() == level && kit.getCount() == 1, type.id + " did not take kit " + level);
                click(helper, POS, player, kit);
                helper.assertTrue(machine.raised() == level && kit.getCount() == 1, type.id + " took kit " + level + " twice");
                helper.assertValueEqual(machine.energy.capacity, type.energy * (1 + level), "room for aether in " + type.id);
                for (var tank : machine.tanks) helper.assertTrue(tank.getCapacity() == MachineType.TANK_CAPACITY * (1 + level) && tank.getFluidAmount() == 777, "tank of " + type.id);
            }
            helper.assertTrue(machine.energy.stored() == 1234 && machine.items.getStackInSlot(type.firstUpgrade()).is(upgrade.getItem()), type.id + " lost something");
        }
        helper.succeed();
    }

    /** The item keeps the level, and a battery also the aether that only fits because of it. New machines stay ordinary items. */
    @GameTest(template = "arena")
    public static void brokenMachinesKeepTheirLevel(GameTestHelper helper) {
        for (MachineType type : MachineType.values()) for (int level = 0; level <= MachineType.MAX_LEVEL; level++) {
            MachineBlockEntity machine = place(helper, POS, type, level);
            boolean battery = type == MachineType.BATTERY;
            if (battery) machine.energy.set(machine.energy.capacity);
            List<ItemStack> drops = Block.getDrops(machine.getBlockState(), helper.getLevel(), machine.getBlockPos(), machine);
            helper.assertTrue(drops.size() == 1, type.id + " drops " + drops);
            ItemStack drop = drops.getFirst();
            if (level == 0) {
                helper.assertFalse(drop.has(DataComponents.BLOCK_STATE), "a new " + type.id + " does not stack");
                if (!battery) helper.assertTrue(ItemStack.isSameItemSameComponents(drop, new ItemStack(ModBlocks.MACHINES.get(type).get())), "a new " + type.id + " does not stack");
            }
            helper.setBlock(POS, Blocks.AIR);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            BlockPos at = helper.absolutePos(POS);
            var result = ((BlockItem) drop.getItem()).place(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, drop, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
            helper.assertTrue(result.consumesAction(), "could not place " + type.id + " of level " + level);
            MachineBlockEntity again = helper.getBlockEntity(POS);
            helper.assertTrue(again != null && again.raised() == level, type.id + " forgot level " + level);
            if (battery) helper.assertValueEqual(again.energy.stored(), type.energy * (1 + level), "aether in the battery at level " + level);
        }
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void raisedMachinesKeepEverythingWhenSaved(GameTestHelper helper) {
        MachineBlockEntity machine = place(helper, POS, MachineType.CHEMICAL_REACTOR, 3);
        int[] slots = machine.type.upgradeSlots();
        for (int slot : slots) helper.assertTrue(machine.items.insertItem(slot, new ItemStack(Upgrades.Kind.SPEED.item(2), 2), false).isEmpty(), "slot " + slot + " refuses upgrades");
        machine.energy.set(machine.energy.capacity);
        machine.tanks[0].setFluid(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 32000));
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = machine.saveWithFullMetadata(registries);
        MachineBlockEntity copy = new MachineBlockEntity(machine.getBlockPos(), machine.getBlockState());
        copy.loadWithComponents(tag, registries);
        for (int slot : slots) helper.assertValueEqual(copy.items.getStackInSlot(slot).getCount(), 2, "upgrades in slot " + slot);
        helper.assertTrue(copy.energy.stored() == machine.type.energy * 4 && copy.tanks[0].getFluidAmount() == 32000, "aether or fluid was lost");

        // The menu sends amounts in 16 bits, and closed slots take nothing.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(1, player.getInventory(), machine);
        helper.assertTrue(menu.energy() == machine.energy.stored() && menu.fluid(0).getAmount() == 32000, "the screen shows " + menu.energy() + " and " + menu.fluid(0).getAmount());
        MachineBlockEntity small = place(helper, POS, MachineType.CHEMICAL_REACTOR, 1);
        MachineMenu other = new MachineMenu(2, player.getInventory(), small);
        player.getInventory().setItem(0, new ItemStack(ModItems.SPEED_UPGRADE.get(), 10));
        for (int i = 0; i < 5; i++) other.quickMoveStack(player, other.slots.size() - 9);
        helper.assertValueEqual(player.getInventory().countItem(ModItems.SPEED_UPGRADE.get()), 4, "upgrades left after filling three slots");
        int shown = 0;
        for (int slot : slots) if (other.slots.get(slot).isActive()) shown++;
        helper.assertValueEqual(shown, 3, "slots shown");
        helper.succeed();
    }

    // ---- Speed ----

    /** Faster at each level, for the same aether in all, up to rounding. */
    @GameTest(template = "arena")
    public static void raisedMachinesAreFasterAtTheSameCost(GameTestHelper helper) {
        int[] ticks = {120, 100, 86, 75};
        for (int level = 0; level <= MachineType.MAX_LEVEL; level++) {
            MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, level);
            crusher.energy.set(crusher.energy.capacity);
            crusher.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON));
            int took = 0;
            while (crusher.items.getStackInSlot(1).isEmpty() && took < 200) {
                step(helper, crusher, 1);
                took++;
            }
            helper.assertValueEqual(took, ticks[level], "ticks at level " + level);
            int used = crusher.energy.capacity - crusher.energy.stored();
            helper.assertTrue(Math.abs(used - 2400) <= 24, "a job at level " + level + " used " + used);

            // A burner gets as much out of a coal, only sooner.
            MachineBlockEntity burner = place(helper, POS, MachineType.AETHER_BURNER, level);
            burner.items.setStackInSlot(0, new ItemStack(Items.COAL));
            int burnt = 0, made = 0;
            do {
                burner.energy.set(0);
                step(helper, burner, 1);
                made += burner.energy.stored();
                burnt++;
            } while (burner.progress() > 0 && burnt < 2000);
            helper.assertValueEqual(made, Knob.GENERATOR_OUTPUT.scale(40) * 800, "aether from a coal at level " + level);
            int expected = (int) Math.round(800 / (1 + .2 * level));
            helper.assertTrue(Math.abs(burnt - expected) <= 1, "a coal burnt for " + burnt + " ticks at level " + level);
        }
        helper.succeed();
    }

    /** With the best upgrades of each level, the dearest job must still fit the buffer, or it would never start. */
    @GameTest(template = "arena")
    public static void theFastestMachinesCanStillWork(GameTestHelper helper) {
        double most = Knob.ENERGY_USE.forPreset(Preset.HARDCORE);
        for (int level = 0; level <= MachineType.MAX_LEVEL; level++) {
            MachineBlockEntity machine = place(helper, POS, MachineType.CRUSHER, level);
            int[] slots = machine.type.upgradeSlots();
            for (int i = 0; i < 2 + level; i++) machine.items.setStackInSlot(slots[i], new ItemStack(Upgrades.Kind.SPEED.item(Math.min(level, 2)), 2));
            double without = Upgrades.energyFactor(machine.items, slots, false);
            machine.items.setStackInSlot(slots[0], new ItemStack(PartItems.CHRONAL_UPGRADE.get()));
            double factor = Math.max(without, Upgrades.energyFactor(machine.items, slots, false)) / Knob.ENERGY_USE.get() * (1 + .2 * level) * most;
            for (var holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get()))
                for (MachineType type : MachineType.values()) if (type.id.equals(holder.value().machine()))
                    helper.assertTrue(holder.value().energy() * factor <= type.energy * (1 + level), holder.id() + " needs more in a tick than " + type.id + " holds at level " + level);
        }
        helper.succeed();
    }

    // ---- Better upgrades ----

    @GameTest(template = "arena")
    public static void betterUpgradesNeedALevel(GameTestHelper helper) {
        for (int level = 0; level <= MachineType.MAX_LEVEL; level++) {
            MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, level);
            for (Upgrades.Kind kind : Upgrades.Kind.values()) for (int step = 0; step < Upgrades.STEPS; step++) {
                ItemStack stack = new ItemStack(kind.item(step));
                helper.assertValueEqual(crusher.acceptsItem(crusher.type.firstUpgrade(), stack), step <= level, kind + " " + step + " at level " + level);
                helper.assertTrue(stack.is(PartItems.UPGRADE_TAG), stack + " lacks the tag");
            }
        }
        MachineBlockEntity crusher = place(helper, POS, MachineType.CRUSHER, 3);
        int[] slots = crusher.type.upgradeSlots();
        for (Upgrades.Kind kind : Upgrades.Kind.values()) {
            double before = kind == Upgrades.Kind.SPEED || kind == Upgrades.Kind.SIPHON ? 0 : 1;
            for (int step = 0; step < Upgrades.STEPS; step++) {
                crusher.items.setStackInSlot(slots[4], new ItemStack(kind.item(step)));
                double now = switch (kind) {
                    case SPEED -> Upgrades.speedFactor(crusher.items, slots, false);
                    case EFFICIENCY -> Upgrades.energyFactor(crusher.items, slots, false);
                    case SIPHON -> Upgrades.siphons(crusher.items, slots);
                    case WARD -> Upgrades.corruptionFactor(crusher.items, slots);
                };
                helper.assertTrue(kind == Upgrades.Kind.SPEED || kind == Upgrades.Kind.SIPHON ? now > before : now < before, kind + " " + step + " is no better than the one before");
                before = now;
            }
        }
        // Ten of the best save as much as four plain ones, or fuel could pay for its own making.
        for (int slot : slots) crusher.items.setStackInSlot(slot, new ItemStack(Upgrades.Kind.EFFICIENCY.item(2), 2));
        helper.assertTrue(Math.abs(Upgrades.energyFactor(crusher.items, slots, false) - Math.pow(.8, 4) * Knob.ENERGY_USE.get()) < 1e-9, "too much is saved");
        // Two different steps add up.
        for (int slot : slots) crusher.items.setStackInSlot(slot, ItemStack.EMPTY);
        crusher.items.setStackInSlot(slots[0], new ItemStack(Upgrades.Kind.SPEED.item(0), 2));
        crusher.items.setStackInSlot(slots[3], new ItemStack(Upgrades.Kind.SPEED.item(2), 1));
        helper.assertTrue(Math.abs(Upgrades.speedFactor(crusher.items, slots, false) - 3 * Knob.MACHINE_SPEED.get()) < 1e-9, "mixed upgrades");
        helper.succeed();
    }

    // ---- Conduit Upgrades ----

    private static void conduct(MachineBlockEntity machine) {
        machine.items.setStackInSlot(machine.type.firstUpgrade(), new ItemStack(ModItems.CONDUIT_UPGRADE.get()));
    }

    /** Sends aether into a side, after checking that a simulation promises the same amount. */
    private static long send(GameTestHelper helper, BlockPos pos, Direction side, int amount) {
        EnergyPort port = helper.getLevel().getCapability(CoreEnergy.BLOCK, helper.absolutePos(pos), side);
        long promised = port.insert(amount, true), moved = port.insert(amount, false);
        helper.assertValueEqual(moved, promised, "aether moved compared with simulated");
        return moved;
    }

    /** A machine of any kind passes aether on, takes its own share if it uses aether, and none is lost or made. */
    @GameTest(template = "arena")
    public static void aetherPassesThroughEveryMachine(GameTestHelper helper) {
        for (MachineType type : MachineType.values()) {
            MachineBlockEntity machine = place(helper, POS, type, 0);
            conduct(machine);
            MachineBlockEntity battery = place(helper, POS.east(), MachineType.BATTERY, 0);
            helper.assertValueEqual(send(helper, POS, Direction.WEST, 1000), 1000L, "aether into " + type.id);
            helper.assertValueEqual(machine.energy.stored() + battery.energy.stored(), 1000, "aether behind " + type.id);
            helper.assertValueEqual(machine.energy.stored() > 0, !type.isSource(), type.id + " took a share");
            helper.assertTrue(battery.energy.stored() > 0, type.id + " kept everything");
            // A full machine still lets everything through, and a full row takes nothing.
            machine.energy.set(machine.energy.capacity);
            battery.energy.set(0);
            helper.assertValueEqual(send(helper, POS, Direction.WEST, 1000), 1000L, "aether through a full " + type.id);
            helper.assertValueEqual(battery.energy.stored(), 1000, "aether behind a full " + type.id);
            battery.energy.set(battery.energy.capacity);
            helper.assertValueEqual(send(helper, POS, Direction.WEST, 1000), 0L, "aether into a full row with " + type.id);
            // Without the upgrade nothing passes.
            machine.items.setStackInSlot(type.firstUpgrade(), ItemStack.EMPTY);
            battery.energy.set(0);
            machine.energy.set(0);
            EnergyPort port = helper.getLevel().getCapability(CoreEnergy.BLOCK, helper.absolutePos(POS), Direction.WEST);
            if (port != null) port.insert(1000, false);
            helper.assertValueEqual(battery.energy.stored(), 0, "aether through a plain " + type.id);
            helper.setBlock(POS.east(), Blocks.AIR);
        }
        helper.succeed();
    }

    /** Three crushers side by side between conduits that also join them in a ring: each is counted once. */
    @GameTest(template = "arena")
    public static void aRowOfMachinesSharesAether(GameTestHelper helper) {
        BlockPos start = new BlockPos(2, 2, 3);
        MachineBlockEntity[] row = new MachineBlockEntity[3];
        for (int i = 0; i < 3; i++) {
            row[i] = place(helper, start.east(i), MachineType.CRUSHER, 0);
            conduct(row[i]);
            helper.setBlock(start.east(i).above(), ModBlocks.CONDUIT.get());
        }
        helper.assertValueEqual(send(helper, start, Direction.WEST, 900), 900L, "aether into the row");
        for (MachineBlockEntity machine : row) helper.assertValueEqual(machine.energy.stored(), 300, "share of a crusher");
        // One-way sides cut the row into networks that lead into each other.
        for (int i = 0; i < 3; i++) {
            helper.setBlock(start.east(i).above(), Blocks.AIR);
            row[i].cycleSide(Direction.WEST);
        }
        helper.assertValueEqual(send(helper, start, Direction.WEST, 900), 900L, "aether into the one-way row");
        int all = 0;
        for (MachineBlockEntity machine : row) all += machine.energy.stored();
        helper.assertValueEqual(all, 1800, "aether in the row");
        for (MachineBlockEntity machine : row) machine.energy.set(machine.energy.capacity);
        row[2].energy.set(row[2].energy.capacity - 50);
        helper.assertValueEqual(send(helper, start, Direction.WEST, 900), 50L, "aether into the last bit of room");
        helper.succeed();
    }

    /** A battery with the upgrade charges through its machine neighbours and still feeds them from its front. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aetherIsNeitherMadeNorLostAmongUpgradedMachines(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 3);
        MachineBlockEntity burner = place(helper, at, MachineType.AETHER_BURNER, 2), press = place(helper, at.east(), MachineType.PRESS, 1);
        MachineBlockEntity battery = place(helper, at.east(2), MachineType.BATTERY, 1), other = place(helper, at.east(3), MachineType.BATTERY, 0);
        MachineBlockEntity[] all = {burner, press, battery, other};
        for (MachineBlockEntity machine : all) conduct(machine);
        battery.energy.set(50_000);
        burner.energy.set(3000);
        helper.runAfterDelay(40, () -> {
            int sum = 0;
            for (MachineBlockEntity machine : all) sum += machine.energy.stored();
            helper.assertValueEqual(sum, 53_000, "aether in all");
            helper.assertTrue(burner.energy.stored() == 0 && press.energy.stored() > 0, "the burner kept its aether, or the press got none");
            helper.succeed();
        });
    }

    /** Kits and better upgrades are made in the ordinary ways. */
    @GameTest(template = "arena")
    public static void kitsAndBetterUpgradesCanBeMade(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (var kit : ModItems.MACHINE_KITS) helper.assertTrue(recipes.byKey(kit.getId()).isPresent(), "no recipe for " + kit.getId());
        for (Upgrades.Kind kind : Upgrades.Kind.values()) for (int step = 1; step < Upgrades.STEPS; step++) {
            var recipe = recipes.byKey(Aetherworks.id("infuser/" + kind.id + "_" + (step + 1)));
            helper.assertTrue(recipe.isPresent(), "no recipe for " + kind + " " + step);
            ItemStack before = new ItemStack(kind.item(step - 1));
            helper.assertTrue(((com.aetherworks.recipe.MachineRecipe) recipe.get().value()).inputs().stream().anyMatch(i -> i.ingredient().test(before)), kind + " " + step + " is not made from the one before");
        }
        helper.succeed();
    }
}
