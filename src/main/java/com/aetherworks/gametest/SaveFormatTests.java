package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.everwell.EverwellBlockEntity;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.network.Conduit;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.oil.OilContent;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.vault.BatteryVaultBlockEntity;
import com.aetherworks.vault.VaultContent;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Worlds from 1.0.1 must keep their aether. The data here is written as that version wrote it, so never adapt it to a change. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class SaveFormatTests {
    private static CompoundTag parse(String data) {
        try {
            return TagParser.parseTag(data);
        } catch (CommandSyntaxException e) {
            throw new IllegalArgumentException(data, e);
        }
    }

    /** Loads a block entity from old data, and checks that these entries are saved again with the same type and value. */
    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> T load(GameTestHelper helper, Block block, String data, String... keys) {
        CompoundTag old = parse(data);
        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(helper.absolutePos(new BlockPos(4, 2, 4)), block.defaultBlockState(), old, registries);
        helper.assertTrue(loaded != null, "cannot load " + data);
        CompoundTag saved = loaded.saveWithFullMetadata(registries);
        for (String key : keys) same(helper, old.get(key), saved.get(key), key + " of " + block);
        return (T) loaded;
    }

    private static ItemStack item(GameTestHelper helper, String id, String component, String value) {
        CompoundTag old = parse("{id:\"" + id + "\",count:1,components:{\"" + component + "\":" + value + "}}");
        var registries = helper.getLevel().registryAccess();
        ItemStack stack = ItemStack.parse(registries, old).orElseThrow(() -> new IllegalStateException("cannot load " + old));
        same(helper, old.getCompound("components").get(component), ((CompoundTag) stack.save(registries)).getCompound("components").get(component), component + " of " + id);
        return stack;
    }

    /** Tags are equal only if their types are too. */
    private static void same(GameTestHelper helper, Tag before, Tag now, String what) {
        helper.assertTrue(before.equals(now), what + " was " + before + " and is saved as " + now);
    }

    @GameTest(template = "arena")
    public static void blocksKeepTheirAether(GameTestHelper helper) {
        MachineBlockEntity battery = load(helper, ModBlocks.MACHINES.get(MachineType.BATTERY).get(), "{id:\"aetherworks:machine\",Energy:123456}", "id", "Energy");
        helper.assertValueEqual(battery.energy.stored(), 123_456, "aether in a battery");
        HeartBlockEntity heart = load(helper, ArchiveContent.HEART.get(), "{id:\"aetherworks:archive_heart\",Energy:54321,Powered:1b}", "id", "Energy", "Powered");
        helper.assertValueEqual(heart.energy().stored(), 54_321L, "aether in the Heart");
        load(helper, ModBlocks.PUMP.get(), "{id:\"aetherworks:pump\",Energy:4321}", "id", "Energy");
        load(helper, OilContent.PUMPJACK.get(), "{id:\"aetherworks:pumpjack\",Items:{},Energy:1234}", "id", "Energy");
        BatteryVaultBlockEntity vault = load(helper, VaultContent.BATTERY_CONTROLLER.get(), "{id:\"aetherworks:battery_vault\",Stored:3000000000L}", "id", "Stored");
        helper.assertValueEqual(vault.stored(), 3_000_000_000L, "aether in a giant battery");
        EverwellBlockEntity well = load(helper, EverwellContent.EVERWELL.get(), "{id:\"aetherworks:everwell\",Output:40,LiquidAether:7000}", "id", "Output", "LiquidAether");
        helper.assertTrue(well.output() == 40 && well.fluidAmount() == 7000, "the Everwell gives " + well.output() + " and holds " + well.fluidAmount());
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void conduitsKeepTheirSettings(GameTestHelper helper) {
        String plain = "{Mode:0b,Priority:0b,Channel:0b,Control:0b,Signal:0b,Deny:0b,Exact:0b}", set = "{Mode:1b,Priority:2b,Channel:14b,Control:1b,Signal:3b,Deny:0b,Exact:0b}";
        String sides = "[" + set + ("," + plain).repeat(5) + "]";
        PipeBlockEntity bundle = load(helper, ModBlocks.CONDUIT.get(), "{id:\"aetherworks:pipe\",Conduits:[{Kind:\"power\",Tier:\"improved\",Sides:" + sides + ",Links:4b,Ends:8b,Plates:0b}]}", "id", "Conduits");
        Conduit conduit = bundle.conduit(PipeKind.POWER);
        helper.assertTrue(conduit.tier == ConduitTier.IMPROVED && conduit.mode(Direction.DOWN) == Mode.EXTRACT && conduit.priority(Direction.DOWN) == 2 && conduit.channel(Direction.DOWN) == 14, "wrong settings");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void itemsKeepTheirAether(GameTestHelper helper) {
        ItemStack staff = item(helper, "aetherworks:aether_staff", "aetherworks:stored_aether", "12345");
        helper.assertValueEqual(staff.getCapability(CoreEnergy.ITEM).stored(), 12_345L, "aether in a staff");
        ItemStack ascendant = item(helper, "aetherworks:ascendant_staff", "aetherworks:stored_aether", "7654321");
        helper.assertValueEqual(ascendant.getCapability(CoreEnergy.ITEM).stored(), 7_654_321L, "aether in an ascendant staff");
        item(helper, "aetherworks:battery", "aetherworks:stored_aether", "123456");
        ItemStack vault = item(helper, "aetherworks:battery_controller", "aetherworks:stored_energy", "3000000000L");
        helper.assertValueEqual(vault.get(VaultContent.STORED_ENERGY.get()), 3_000_000_000L, "aether in a battery controller");
        ItemStack well = item(helper, "aetherworks:everwell", "aetherworks:everwell_output", "40");
        helper.assertValueEqual(well.get(EverwellContent.OUTPUT.get()), 40, "output of an Everwell");
        helper.succeed();
    }

    private SaveFormatTests() {}
}
