package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.config.Preset;
import com.aetherworks.entity.AetherBolt;
import com.aetherworks.entity.AetherThrall;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.entity.HollowEngineer;
import com.aetherworks.equipment.AetherStaffItem;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.equipment.GearSet;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class CombatTests {
    private static final BlockPos CENTRE = new BlockPos(8, 2, 8);

    // ---- Tools and armour ----

    /** Steel mines what iron does; only voidsteel can take obsidian. */
    @GameTest(template = "arena")
    public static void toolTiers(GameTestHelper helper) {
        ItemStack steel = GearSet.STEEL.pickaxe.toStack(), voidsteel = GearSet.VOIDSTEEL.pickaxe.toStack();
        helper.assertTrue(steel.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()), "steel should mine diamond ore");
        helper.assertFalse(steel.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "steel should not mine obsidian");
        helper.assertTrue(voidsteel.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "voidsteel should mine obsidian");
        float iron = new ItemStack(Items.IRON_PICKAXE).getDestroySpeed(Blocks.STONE.defaultBlockState());
        float diamond = new ItemStack(Items.DIAMOND_PICKAXE).getDestroySpeed(Blocks.STONE.defaultBlockState());
        float steelSpeed = steel.getDestroySpeed(Blocks.STONE.defaultBlockState());
        helper.assertTrue(steelSpeed > iron && steelSpeed < diamond, "steel speed should sit between iron and diamond");
        helper.assertTrue(voidsteel.getDestroySpeed(Blocks.STONE.defaultBlockState()) > diamond, "voidsteel should be faster than diamond");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void voidsteelHurtsCorruptedMobsMore(GameTestHelper helper) {
        float thrall = damageBy(helper, GearSet.VOIDSTEEL.sword.toStack(), EntityContent.THRALL.get());
        float thrallSteel = damageBy(helper, GearSet.STEEL.sword.toStack(), EntityContent.THRALL.get());
        float pig = damageBy(helper, GearSet.VOIDSTEEL.sword.toStack(), EntityType.PIG);
        helper.assertTrue(thrall > thrallSteel * 1.2f, "no bonus against a thrall: " + thrall + " against " + thrallSteel);
        helper.assertTrue(Math.abs(pig - 4) < 0.01f, "a pig should take plain damage but took " + pig);
        helper.succeed();
    }

    /** Four points from a mock player holding the weapon. The perk depends on what is held, not on the swing. */
    private static float damageBy(GameTestHelper helper, ItemStack weapon, EntityType<? extends net.minecraft.world.entity.Mob> type) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        var victim = helper.spawnWithNoFreeWill(type, new BlockPos(4, 2, 4));
        float before = victim.getHealth();
        victim.hurt(helper.getLevel().damageSources().playerAttack(player), 4);
        float lost = before - victim.getHealth();
        victim.discard();
        return lost;
    }

    @GameTest(template = "arena")
    public static void fullVoidsteelHalvesCorruptionDamage(GameTestHelper helper) {
        AetherThrall wearer = helper.spawnWithNoFreeWill(EntityContent.THRALL.get(), new BlockPos(4, 2, 4));
        wearer.setItemSlot(EquipmentSlot.HEAD, GearSet.VOIDSTEEL.helmet.toStack());
        wearer.setItemSlot(EquipmentSlot.CHEST, GearSet.VOIDSTEEL.chestplate.toStack());
        wearer.setItemSlot(EquipmentSlot.LEGS, GearSet.VOIDSTEEL.leggings.toStack());
        helper.assertFalse(GearSet.VOIDSTEEL.isFullyWornBy(wearer), "three pieces are not a full set");
        wearer.setItemSlot(EquipmentSlot.FEET, GearSet.STEEL.boots.toStack());
        helper.assertFalse(GearSet.VOIDSTEEL.isFullyWornBy(wearer), "a mixed set is not a full set");
        wearer.setItemSlot(EquipmentSlot.FEET, GearSet.VOIDSTEEL.boots.toStack());
        helper.assertTrue(GearSet.VOIDSTEEL.isFullyWornBy(wearer), "four pieces are a full set");

        var type = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolder(EquipmentContent.CORRUPTION_DAMAGE);
        helper.assertTrue(type.isPresent(), "the corruption damage type is missing");
        var event = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(wearer,
                new net.neoforged.neoforge.common.damagesource.DamageContainer(new net.minecraft.world.damagesource.DamageSource(type.get()), 4));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
        helper.assertTrue(Math.abs(event.getAmount() - 2) < 0.01f, "corruption damage was " + event.getAmount() + " instead of 2");
        helper.succeed();
    }

    // ---- Staff ----

    @GameTest(template = "arena")
    public static void staffSpendsAetherAndRefusesWithout(GameTestHelper helper) {
        ItemStack staff = EquipmentContent.STAFF.toStack();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
        player.setPos(at.x, at.y, at.z);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);

        var energy = staff.getCapability(Capabilities.EnergyStorage.ITEM);
        helper.assertTrue(energy != null, "the staff has no energy storage");
        energy.receiveEnergy(AetherStaffItem.COST - 1, false);
        var refused = staff.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(refused.getResult() == InteractionResult.FAIL, "fired without enough aether");
        helper.assertTrue(AetherStaffItem.stored(staff) == AetherStaffItem.COST - 1, "a refused shot used aether");
        helper.assertEntityNotPresent(EntityContent.AETHER_BOLT.get());

        energy.receiveEnergy(1, false);
        var fired = staff.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(fired.getResult().consumesAction(), "did not fire with exactly enough aether");
        helper.assertTrue(AetherStaffItem.stored(staff) == 0, "aether left: " + AetherStaffItem.stored(staff));
        helper.assertTrue(player.getCooldowns().isOnCooldown(staff.getItem()), "no cooldown after firing");
        helper.assertEntitiesPresent(EntityContent.AETHER_BOLT.get(), 1);
        helper.killAllEntitiesOfClass(AetherBolt.class);
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 60, setupTicks = 20)
    public static void boltHurtsWhatItHits(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 6));
        Pig shooter = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 2));
        AetherBolt bolt = new AetherBolt(helper.getLevel(), shooter, 3);
        Vec3 from = helper.absoluteVec(new Vec3(4.5, 2.4, 3.5));
        Vec3 aim = pig.position().add(0, 0.4, 0).subtract(from);
        bolt.setPos(from);
        bolt.shoot(aim.x, aim.y, aim.z, 1f, 0f);
        helper.getLevel().addFreshEntity(bolt);
        helper.succeedWhen(() -> {
            helper.assertTrue(Math.abs(pig.getMaxHealth() - 3 - pig.getHealth()) < 0.01f, "pig has " + pig.getHealth());
            helper.assertTrue(bolt.isRemoved(), "the bolt survived its hit");
        });
    }

    @GameTest(template = "arena", timeoutTicks = 60)
    public static void batteryChargesStaff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, ModBlocks.MACHINES.get(MachineType.BATTERY).get());
        MachineBlockEntity battery = helper.getBlockEntity(pos);
        battery.energy.set(5000);
        battery.items.setStackInSlot(0, EquipmentContent.STAFF.toStack());
        helper.succeedWhen(() -> {
            int held = AetherStaffItem.stored(battery.items.getStackInSlot(0));
            helper.assertTrue(held == 5000 && battery.energy.stored() == 0, "staff holds " + held + ", battery " + battery.energy.stored());
        });
    }

    // ---- Mobs ----

    /** The preset is changed and restored within one tick, so tests running alongside are not affected. */
    @GameTest(template = "arena")
    public static void presetScalesMobs(GameTestHelper helper) {
        Preset before = AetherConfig.PRESET.get();
        try {
            for (Preset preset : new Preset[]{Preset.RELAXED, Preset.CHALLENGING, Preset.HARDCORE}) {
                AetherConfig.PRESET.set(preset);
                AetherThrall thrall = helper.spawn(EntityContent.THRALL.get(), new BlockPos(3, 2, 3));
                HollowEngineer boss = helper.spawn(EntityContent.HOLLOW_ENGINEER.get(), new BlockPos(5, 2, 5));
                check(helper, preset + " thrall health", thrall.getHealth(), 28 * Knob.MOB_HEALTH.forPreset(preset));
                check(helper, preset + " thrall damage", thrall.getAttributeValue(Attributes.ATTACK_DAMAGE), 4.5 * Knob.MOB_DAMAGE.forPreset(preset));
                check(helper, preset + " boss health", boss.getHealth(), 300 * Knob.BOSS_HEALTH.forPreset(preset));
                check(helper, preset + " boss damage", boss.getAttributeValue(Attributes.ATTACK_DAMAGE), 10 * Knob.BOSS_DAMAGE.forPreset(preset));
                thrall.discard();
                boss.discard();
            }
        } finally {
            AetherConfig.PRESET.set(before);
        }
        helper.succeed();
    }

    private static void check(GameTestHelper helper, String what, double actual, double expected) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01, what + " is " + actual + " instead of " + expected);
    }

    @GameTest(template = "arena")
    public static void thrallDrainsArmourOrSlows(GameTestHelper helper) {
        AetherThrall thrall = helper.spawnWithNoFreeWill(EntityContent.THRALL.get(), new BlockPos(3, 2, 4));
        AetherThrall bare = helper.spawnWithNoFreeWill(EntityContent.THRALL.get(), new BlockPos(5, 2, 4));
        AetherThrall armoured = helper.spawnWithNoFreeWill(EntityContent.THRALL.get(), new BlockPos(6, 2, 6));
        armoured.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        helper.assertTrue(thrall.doHurtTarget(bare), "the first blow did not land");
        helper.assertTrue(bare.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "an unarmoured target should be slowed");
        helper.assertTrue(thrall.doHurtTarget(armoured), "the second blow did not land");
        helper.assertFalse(armoured.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "an armoured target should not be slowed");
        int worn = armoured.getItemBySlot(EquipmentSlot.CHEST).getDamageValue();
        helper.assertTrue(worn >= AetherThrall.ARMOR_DRAIN, "armour only lost " + worn);
        helper.succeed();
    }

    // ---- Boss ----

    @GameTest(template = "arena_large", timeoutTicks = 200)
    public static void bossChangesPhaseAtThresholds(GameTestHelper helper) {
        HollowEngineer boss = helper.spawn(EntityContent.HOLLOW_ENGINEER.get(), CENTRE);
        boss.setHealth(boss.getMaxHealth() * 0.7f);
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(boss.phase() == 1, "phase 2 began above its threshold");
                    boss.setHealth(boss.getMaxHealth() * 0.2f);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(boss.phase() == 2, "expected phase 2 first but was in phase " + boss.phase());
                    helper.assertTrue(boss.isPowered(), "phase 2 should open with a shield");
                    float before = boss.getHealth();
                    boss.hurt(helper.getLevel().damageSources().generic(), 20);
                    helper.assertTrue(boss.getHealth() == before, "the shield let damage through");
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(!boss.thralls(helper.getLevel()).isEmpty(), "no thralls were summoned");
                    boss.thralls(helper.getLevel()).forEach(AetherThrall::discard);
                })
                // The shield falls early once its thralls are gone, which lets the last phase begin.
                .thenExecuteAfter(20, () -> {
                    helper.assertFalse(boss.isPowered(), "the shield outlived the thralls");
                    helper.assertTrue(boss.phase() == 3, "expected phase 3 but was in phase " + boss.phase());
                    boss.discard();
                })
                .thenSucceed();
    }

    @GameTest(template = "arena_large")
    public static void bossSummonsAreCapped(GameTestHelper helper) {
        HollowEngineer boss = helper.spawnWithNoFreeWill(EntityContent.HOLLOW_ENGINEER.get(), CENTRE);
        int called = 0;
        for (int i = 0; i < 5; i++) called += boss.summonThralls();
        int alive = boss.thralls(helper.getLevel()).size();
        helper.assertTrue(called == HollowEngineer.MAX_THRALLS && alive == HollowEngineer.MAX_THRALLS, "called " + called + ", alive " + alive);
        boss.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(boss.thralls(helper.getLevel()).isEmpty(), "thralls outlived the boss");
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.succeed();
    }

    @GameTest(template = "arena_large", timeoutTicks = 60)
    public static void bossDropsExactlyOneCore(GameTestHelper helper) {
        HollowEngineer boss = helper.spawnWithNoFreeWill(EntityContent.HOLLOW_ENGINEER.get(), CENTRE);
        boss.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
        helper.runAfterDelay(5, () -> {
            int cores = 0;
            for (ItemEntity drop : helper.getEntities(EntityType.ITEM))
                if (drop.getItem().is(ModItems.HOLLOW_CORE.get())) cores += drop.getItem().getCount();
            helper.assertTrue(cores == 1, "dropped " + cores + " cores");
            helper.killAllEntitiesOfClass(ItemEntity.class);
            helper.succeed();
        });
    }

    @GameTest(template = "arena_large", timeoutTicks = 60)
    public static void bossKeepsPhaseWhenReloaded(GameTestHelper helper) {
        HollowEngineer boss = helper.spawn(EntityContent.HOLLOW_ENGINEER.get(), CENTRE);
        boss.setHealth(boss.getMaxHealth() * 0.5f);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(boss.phase() == 2, "the boss did not reach phase 2");
            CompoundTag saved = new CompoundTag();
            helper.assertTrue(boss.save(saved), "the boss was not saved");
            float health = boss.getHealth();
            boss.discard();
            HollowEngineer loaded = (HollowEngineer) EntityType.create(saved, helper.getLevel()).orElseThrow();
            helper.getLevel().addFreshEntity(loaded);
            helper.assertTrue(loaded.phase() == 2, "came back in phase " + loaded.phase());
            helper.assertTrue(loaded.isPowered(), "the shield was lost");
            helper.assertTrue(Math.abs(loaded.getHealth() - health) < 0.01f, "health changed to " + loaded.getHealth());
            loaded.discard();
            helper.succeed();
        });
    }

    /** With nobody left to fight, the boss heals fully and starts again. */
    @GameTest(template = "arena_large", timeoutTicks = 600)
    public static void bossResetsWhenAbandoned(GameTestHelper helper) {
        HollowEngineer boss = helper.spawn(EntityContent.HOLLOW_ENGINEER.get(), CENTRE);
        helper.runAfterDelay(5, () -> boss.setHealth(boss.getMaxHealth() * 0.5f));
        helper.runAfterDelay(100, () -> helper.assertTrue(boss.phase() == 2, "the boss did not reach phase 2"));
        helper.runAfterDelay(HollowEngineer.RESET_TICKS + 40, () -> {
            helper.assertTrue(boss.phase() == 1 && boss.getHealth() == boss.getMaxHealth(), "phase " + boss.phase() + ", health " + boss.getHealth());
            helper.assertTrue(boss.thralls(helper.getLevel()).isEmpty(), "summoned thralls were left behind");
            boss.discard();
            helper.succeed();
        });
    }

    /** Players in creative mode count while they strike it from nearby, but nobody wears it down from outside its arena. */
    @GameTest(template = "arena_large", timeoutTicks = 700)
    public static void bossDoesNotHealWhileItIsStruck(GameTestHelper helper) {
        HollowEngineer boss = helper.spawn(EntityContent.HOLLOW_ENGINEER.get(), CENTRE);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        float[] left = new float[1];
        helper.startSequence().thenExecuteAfter(HollowEngineer.RESET_TICKS + 40, () -> {
            player.setPos(boss.position().add(3, 0, 0));
            helper.assertTrue(boss.hurt(player.damageSources().playerAttack(player), 20), "no harm");
            left[0] = boss.getHealth();
        }).thenExecuteAfter(60, () -> helper.assertTrue(left[0] < boss.getMaxHealth() && boss.getHealth() == left[0], "it healed while it was fought"))
        .thenExecute(() -> {
            boss.lastFoughtForTest(helper.getLevel().getGameTime() - HollowEngineer.RESET_TICKS);
            player.setPos(boss.position().add(HollowEngineer.ARENA_RADIUS + 5, 0, 0));
            boss.hurt(player.damageSources().playerAttack(player), 20);
        }).thenExecuteAfter(25, () -> {
            helper.assertTrue(boss.getHealth() == boss.getMaxHealth(), "it was worn down from afar");
            boss.discard();
        }).thenSucceed();
    }

    // ---- 0.3 ----

    private static void wear(net.minecraft.world.entity.LivingEntity wearer, GearSet set) {
        wearer.setItemSlot(EquipmentSlot.HEAD, set.helmet.toStack());
        wearer.setItemSlot(EquipmentSlot.CHEST, set.chestplate.toStack());
        wearer.setItemSlot(EquipmentSlot.LEGS, set.leggings.toStack());
        wearer.setItemSlot(EquipmentSlot.FEET, set.boots.toStack());
    }

    /** A full set keeps corruption off, except where the land is almost lost. In a batch of its own, because the chunk is shared. */
    @GameTest(template = "arena", batch = "corruption")
    public static void murksteelKeepsCorruptionOff(GameTestHelper helper) {
        var level = helper.getLevel();
        AetherThrall wearer = helper.spawnWithNoFreeWill(EntityContent.THRALL.get(), new BlockPos(4, 2, 4));
        var source = new net.minecraft.world.damagesource.DamageSource(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(EquipmentContent.CORRUPTION_DAMAGE));
        BlockPos at = wearer.blockPosition();
        float before = com.aetherworks.corruption.Corruption.get(level, at);
        try {
            for (boolean full : new boolean[]{true, false})
                for (float corruption : new float[]{EquipmentContent.MURKSTEEL_LIMIT - 1, EquipmentContent.MURKSTEEL_LIMIT}) {
                    wear(wearer, GearSet.MURKSTEEL);
                    if (!full) wearer.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
                    com.aetherworks.corruption.Corruption.set(level, at, corruption);
                    var event = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(wearer, new net.neoforged.neoforge.common.damagesource.DamageContainer(source, 4));
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
                    helper.assertTrue(event.isCanceled() == (full && corruption < EquipmentContent.MURKSTEEL_LIMIT), "wrong at " + corruption + (full ? " with" : " without") + " a full set");
                }
        } finally {
            com.aetherworks.corruption.Corruption.set(level, at, before);
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var night = net.minecraft.world.effect.MobEffects.NIGHT_VISION;
        EquipmentContent.sharpenSight(player, com.aetherworks.tarnish.TarnishKeys.LEVEL);
        helper.assertFalse(player.hasEffect(night), "sees in the dark without the set");
        wear(player, GearSet.MURKSTEEL);
        EquipmentContent.sharpenSight(player, level.dimension());
        helper.assertFalse(player.hasEffect(night), "sees in the dark outside the Tarnish");
        EquipmentContent.sharpenSight(player, com.aetherworks.tarnish.TarnishKeys.LEVEL);
        helper.assertTrue(player.hasEffect(night), "the set gives no night vision");
        helper.assertTrue(GearSet.MURKSTEEL.pickaxe.toStack().isCorrectToolForDrops(Blocks.ANCIENT_DEBRIS.defaultBlockState()), "murksteel should mine what netherite does");
        helper.succeed();
    }

    /** A boss for many players needs more health than an attribute can hold, so the rest is taken off the damage. */
    @GameTest(template = "arena")
    public static void bossesGrowWithPlayers(GameTestHelper helper) {
        double knob = Knob.BOSS_HEALTH.get();
        for (int players : new int[]{0, 1, 2, 5, 20}) {
            var boss = EntityType.ZOMBIE.create(helper.getLevel());
            com.aetherworks.entity.MobScaling.applyBoss(boss, 600, Knob.BOSS_HEALTH, Knob.BOSS_DAMAGE, players);
            double wanted = 600 * knob * switch (players) { case 0, 1 -> 1; case 2 -> 1.4; case 5 -> 2.6; default -> 3; };
            check(helper, "health for " + players, boss.getMaxHealth(), Math.min(1024, wanted));
            helper.assertTrue(boss.getHealth() == boss.getMaxHealth(), "it does not start with full health");
            var loaded = EntityType.ZOMBIE.create(helper.getLevel());
            loaded.load(boss.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
            com.aetherworks.entity.MobScaling.applyBoss(loaded, 600, Knob.BOSS_HEALTH, Knob.BOSS_DAMAGE, 1);
            check(helper, "health after loading", loaded.getMaxHealth(), boss.getMaxHealth());
            helper.assertTrue(Math.abs(loaded.getMaxHealth() / com.aetherworks.entity.MobScaling.damageTaken(loaded) - wanted) < 0.5, "worth " + loaded.getMaxHealth() / com.aetherworks.entity.MobScaling.damageTaken(loaded) + " health instead of " + wanted);
        }
        helper.succeed();
    }

}
