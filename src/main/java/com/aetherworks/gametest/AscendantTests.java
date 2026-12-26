package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.equipment.ascendant.AetherRingItem;
import com.aetherworks.equipment.ascendant.AscendantArmorItem;
import com.aetherworks.equipment.ascendant.AscendantContent;
import com.aetherworks.equipment.ascendant.AscendantEffects;
import com.aetherworks.equipment.ascendant.AscendantStaffItem;
import com.aetherworks.equipment.ascendant.AscendantToolItem;
import com.aetherworks.equipment.ascendant.Blink;
import com.aetherworks.equipment.ascendant.Charge;
import com.aetherworks.equipment.ascendant.GearPayload;
import com.aetherworks.equipment.ascendant.Power;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.node.AetherLensItem;
import com.aetherworks.registry.MaterialItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

/** Tests of the ascendant gear. Players that a test makes do not tick by themselves, so time passes for them only in {@link #pass}. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class AscendantTests {
    private static final String BATCH = "ascendant";
    private static final int FULL = AscendantArmorItem.CAPACITY;
    private static final BlockPos MIDDLE = new BlockPos(8, 2, 8), AIR = new BlockPos(8, 9, 8);
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    // ---- Help ----

    private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
        ServerPlayer player = WellmawTests.player(helper, helper.getLevel(), Vec3.atBottomCenterOf(helper.absolutePos(at)));
        settle(player);
        return player;
    }

    /** Answers the last teleport, without which the game ignores all movement. */
    private static void settle(ServerPlayer player) {
        try {
            var id = ServerGamePacketListenerImpl.class.getDeclaredField("awaitingTeleport");
            id.setAccessible(true);
            player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(id.getInt(player.connection)));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ItemStack charged(Item item, int aether) {
        ItemStack stack = new ItemStack(item);
        stack.set(EquipmentContent.STORED_AETHER.get(), aether);
        return stack;
    }

    private static void wear(ServerPlayer player, int aether) {
        for (int i = 0; i < SLOTS.length; i++) player.setItemSlot(SLOTS[i], charged(AscendantContent.armour().get(i).get(), aether));
        pass(player, 1);
    }

    /** Lets time pass for the player as the server does. */
    private static void pass(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) player.connection.tick();
    }

    /** As pass, while the player's game reports that it moves a little in the air. */
    private static void hover(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(), player.getY() + (i % 2 == 0 ? -0.02 : 0.02), player.getZ(), false));
            player.connection.tick();
        }
    }

    /** Puts the player somewhere else. The server moves players too, so only a real floor makes one stand. */
    private static void put(ServerPlayer player, double x, double y, double z) {
        player.teleportTo(player.serverLevel(), x, y, z, 0, 0);
        player.setDeltaMovement(Vec3.ZERO);
        settle(player);
        pass(player, 2);
    }

    private static void stand(GameTestHelper helper, ServerPlayer player) {
        Vec3 floor = Vec3.atBottomCenterOf(helper.absolutePos(MIDDLE));
        put(player, floor.x, floor.y, floor.z);
        helper.assertTrue(player.onGround(), "does not stand on the floor");
    }

    private static void takeOff(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(player.mayFly(), "the set does not allow flight");
        player.setOnGround(false);
        player.getAbilities().flying = true;
    }

    private static int stored(ServerPlayer player, EquipmentSlot slot) {
        return Charge.stored(player.getItemBySlot(slot));
    }

    private static float fall(ServerPlayer player) {
        float before = player.getHealth();
        player.invulnerableTime = 0;
        player.causeFallDamage(40, 1, player.damageSources().fall());
        return before - player.getHealth();
    }

    private static double value(LivingEntity entity, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        return entity.getAttributeValue(attribute);
    }

    private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static int cost(int ticks) {
        return (int) Math.ceil(AscendantEffects.share() * ticks);
    }

    // ---- Flight ----

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantFlightNeedsAFullChargedSet(GameTestHelper helper) {
        ServerPlayer player = player(helper, MIDDLE);
        wear(player, FULL);
        helper.assertTrue(player.mayFly(), "a full set does not fly");
        for (EquipmentSlot slot : SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            player.setItemSlot(slot, ItemStack.EMPTY);
            pass(player, 1);
            helper.assertFalse(player.mayFly(), "flies without " + slot);
            player.setItemSlot(slot, charged(piece.getItem(), 0));
            pass(player, 1);
            helper.assertFalse(player.mayFly(), "flies with an empty " + slot);
            player.setItemSlot(slot, piece);
            pass(player, 1);
            helper.assertTrue(player.mayFly(), "does not fly again with " + slot);
        }
        GearPayload.perform(player, Power.FLIGHT.ordinal());
        pass(player, 1);
        helper.assertFalse(player.mayFly(), "flies although it is switched off");
        GearPayload.perform(player, Power.FLIGHT.ordinal());
        pass(player, 1);
        helper.assertTrue(player.mayFly(), "does not fly after it was switched on again");
        WellmawTests.leave(player);
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantFlightIsPaidByEveryPiece(GameTestHelper helper) {
        ServerPlayer player = player(helper, AIR);
        wear(player, FULL);
        pass(player, 40);
        for (EquipmentSlot slot : SLOTS) helper.assertValueEqual(stored(player, slot), FULL, "aether after standing in " + slot);
        takeOff(helper, player);
        hover(player, 60);
        player.getAbilities().flying = false;
        pass(player, 1);
        for (EquipmentSlot slot : SLOTS) helper.assertValueEqual(stored(player, slot), FULL - cost(60), "aether after flying in " + slot);
        var advancement = player.server.getAdvancements().get(Aetherworks.id("progress/" + AscendantContent.OFF_THE_GROUND));
        helper.assertTrue(advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone(), "no advancement for flying");
        WellmawTests.leave(player);
        helper.succeed();
    }

    /** On a server that throws out whoever floats. */
    @GameTest(template = "arena_large", batch = "ascendant_kick")
    public static void ascendantFlyersAreNotKicked(GameTestHelper helper) {
        ServerPlayer player = player(helper, AIR);
        boolean allowed = player.server.isFlightAllowed();
        player.server.setFlightAllowed(false);
        try {
            // High above everything, because the game does not count close to the ground.
            put(player, player.getX(), player.getY() + 150, player.getZ());
            wear(player, FULL);
            takeOff(helper, player);
            hover(player, 300);
            helper.assertTrue(WellmawTests.isOnline(player) && player.getAbilities().flying, "a flying player was thrown out or stopped");
            // Enough for ten ticks. Then it floats down for longer than anybody can fall.
            wear(player, cost(10));
            hover(player, 1500);
            helper.assertTrue(player.connection.isAcceptingMessages(), "a player who floats down was thrown out");
            helper.assertTrue(AscendantEffects.isLanding(player) && !player.getAbilities().flying, "does not float down");

            // Without all this the game does throw players out. Otherwise the test would prove nothing.
            for (EquipmentSlot slot : SLOTS) player.setItemSlot(slot, ItemStack.EMPTY);
            stand(helper, player);
            put(player, player.getX(), player.getY() + 150, player.getZ());
            hover(player, 120);
            helper.assertFalse(player.connection.isAcceptingMessages(), "the game does not mind floating players");
        } finally {
            player.server.setFlightAllowed(allowed);
        }
        if (WellmawTests.isOnline(player)) WellmawTests.leave(player);
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantFlightEndsSoftly(GameTestHelper helper) {
        ServerPlayer player = player(helper, AIR);
        wear(player, cost(10));
        takeOff(helper, player);
        hover(player, 9);
        helper.assertTrue(player.getAbilities().flying, "fell too early");
        hover(player, 5);
        for (EquipmentSlot slot : SLOTS) helper.assertValueEqual(stored(player, slot), 0, "aether left in " + slot);
        helper.assertFalse(player.getAbilities().flying, "still flies");
        helper.assertTrue(AscendantEffects.isLanding(player), "does not float down");
        helper.assertTrue(value(player, Attributes.GRAVITY) < 0.011, "falls as fast as ever");
        helper.assertValueEqual(fall(player), 0f, "damage of the landing");
        stand(helper, player);
        helper.assertFalse(AscendantEffects.isLanding(player), "still floats on the ground");
        helper.assertTrue(value(player, Attributes.GRAVITY) > 0.079, "gravity stayed low");
        // The 40 ticks around a permit too.
        pass(player, 45);
        helper.assertFalse(player.mayFly(), "may still fly on the ground");
        helper.assertTrue(fall(player) > 10, "falls stay harmless with empty boots");
        WellmawTests.leave(player);
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantArmourTakenOffInTheAir(GameTestHelper helper) {
        ServerPlayer player = player(helper, AIR);
        wear(player, FULL);
        takeOff(helper, player);
        pass(player, 5);
        ItemStack plate = player.getItemBySlot(EquipmentSlot.CHEST);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        pass(player, 1);
        helper.assertTrue(!player.getAbilities().flying && AscendantEffects.isLanding(player), "does not float down after the plate was taken off");
        for (EquipmentSlot slot : SLOTS) player.setItemSlot(slot, ItemStack.EMPTY);
        pass(player, 60);
        helper.assertTrue(AscendantEffects.isLanding(player) && fall(player) == 0, "falls after all pieces were taken off");
        // Gliding with an elytra is no fall.
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        player.startFallFlying();
        pass(player, 1);
        helper.assertTrue(player.isFallFlying(), "does not glide");
        player.stopFallFlying();
        helper.assertFalse(AscendantEffects.isLanding(player), "low gravity with an elytra");
        wear(player, FULL);
        player.setItemSlot(EquipmentSlot.CHEST, plate);
        pass(player, 1);
        takeOff(helper, player);
        pass(player, 1);
        helper.assertTrue(player.getAbilities().flying && value(player, Attributes.GRAVITY) > 0.079, "does not fly again");
        WellmawTests.leave(player);
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantFlightLeavesOtherFlightAlone(GameTestHelper helper) {
        ServerPlayer player = player(helper, AIR);
        wear(player, FULL);
        player.setGameMode(GameType.CREATIVE);
        takeOff(helper, player);
        hover(player, 30);
        helper.assertValueEqual(stored(player, EquipmentSlot.CHEST), FULL, "aether used in creative mode");
        // Back to survival in the air: the armour takes over at once.
        player.setGameMode(GameType.SURVIVAL);
        hover(player, 30);
        helper.assertTrue(player.getAbilities().flying, "fell when creative mode ended");
        player.setGameMode(GameType.CREATIVE);
        pass(player, 1);
        helper.assertValueEqual(stored(player, EquipmentSlot.CHEST), FULL - cost(30), "aether used in survival");
        for (EquipmentSlot slot : SLOTS) player.setItemSlot(slot, ItemStack.EMPTY);
        pass(player, 2);
        helper.assertTrue(player.mayFly() && player.getAbilities().flying && !AscendantEffects.isLanding(player), "creative flight ended with the armour");

        // Something of another mod.
        player.setGameMode(GameType.SURVIVAL);
        pass(player, 1);
        stand(helper, player);
        var other = Aetherworks.id("test_flight");
        player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT).addTransientModifier(new AttributeModifier(other, 1, AttributeModifier.Operation.ADD_VALUE));
        wear(player, FULL);
        takeOff(helper, player);
        hover(player, 30);
        helper.assertValueEqual(stored(player, EquipmentSlot.CHEST), FULL, "aether used beside flight of another mod");
        wear(player, 0);
        pass(player, 2);
        helper.assertTrue(player.getAbilities().flying && !AscendantEffects.isLanding(player), "an empty set ends flight of another mod");
        player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT).removeModifier(other);
        pass(player, 1);
        helper.assertFalse(player.getAbilities().flying, "flies with nothing");
        WellmawTests.leave(player);
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantFlightEndsWithDeath(GameTestHelper helper) {
        ServerPlayer player = player(helper, AIR), again = null;
        wear(player, FULL);
        takeOff(helper, player);
        pass(player, 5);
        try {
            player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(player.isDeadOrDying(), "did not die");
            pass(player, 1);
            again = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
            again.connection.player = again;
            again.getInventory().clearContent();
            pass(again, 2);
            helper.assertFalse(again.mayFly() || again.getAbilities().flying || AscendantEffects.isLanding(again), "something of the flight survived");
            helper.assertTrue(value(again, Attributes.GRAVITY) > 0.079, "gravity stayed low");
            wear(again, FULL);
            helper.assertTrue(again.mayFly(), "does not fly after coming back");
        } finally {
            if (again != null) WellmawTests.leave(again);
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MIDDLE)).inflate(12)).forEach(Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = "ascendant_dimension", timeoutTicks = 400)
    public static void ascendantFlightGoesThroughPortals(GameTestHelper helper) {
        ServerPlayer player = player(helper, AIR);
        wear(player, FULL);
        takeOff(helper, player);
        pass(player, 5);
        for (ResourceKey<Level> to : List.of(Level.NETHER, Level.OVERWORLD)) {
            BlockPos at = helper.absolutePos(AIR);
            player.teleportTo(player.server.getLevel(to), at.getX(), to == Level.NETHER ? 200 : at.getY(), at.getZ(), 0, 0);
            player.hasChangedDimension();
            settle(player);
            player.setOnGround(false);
            pass(player, 3);
            helper.assertTrue(player.level().dimension() == to && player.mayFly() && player.getAbilities().flying, "no longer flies in " + to.location());
        }
        WellmawTests.leave(player);
        helper.succeed();
    }

    /** Somebody else in the same place, as the game makes him from what was saved. */
    private static ServerPlayer reload(GameTestHelper helper, ServerPlayer player, CompoundTag saved) {
        ServerPlayer loaded = new ServerPlayer(player.server, helper.getLevel(), player.getGameProfile(), player.clientInformation());
        loaded.load(saved);
        loaded.loadGameTypes(saved);
        loaded.connection = player.connection;
        loaded.setOnGround(false);
        return loaded;
    }

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantFlightSurvivesRelogging(GameTestHelper helper) {
        ServerPlayer player = player(helper, AIR);
        wear(player, FULL);
        takeOff(helper, player);
        pass(player, 5);
        ServerPlayer loaded = reload(helper, player, player.saveWithoutId(new CompoundTag()));
        helper.assertTrue(loaded.getAttribute(NeoForgeMod.CREATIVE_FLIGHT).getModifiers().isEmpty(), "the right to fly was saved, and would outlast the armour");
        loaded.doTick();
        helper.assertTrue(loaded.mayFly() && loaded.getAbilities().flying, "fell after coming back");

        // Left while floating down.
        wear(player, cost(2));
        pass(player, 5);
        helper.assertTrue(AscendantEffects.isLanding(player), "does not float down");
        loaded = reload(helper, player, player.saveWithoutId(new CompoundTag()));
        loaded.doTick();
        helper.assertTrue(AscendantEffects.isLanding(loaded) && fall(loaded) == 0, "falls to death after coming back");

        // Left in flight, and the armour is empty now.
        wear(player, FULL);
        takeOff(helper, player);
        pass(player, 2);
        for (EquipmentSlot slot : SLOTS) player.getItemBySlot(slot).set(EquipmentContent.STORED_AETHER.get(), 0);
        loaded = reload(helper, player, player.saveWithoutId(new CompoundTag()));
        loaded.doTick();
        helper.assertTrue(!loaded.getAbilities().flying && AscendantEffects.isLanding(loaded), "falls after coming back with empty armour");
        WellmawTests.leave(player);
        helper.succeed();
    }

    // ---- Other powers ----

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantHeartHealsOnceAMinute(GameTestHelper helper) {
        ServerPlayer player = player(helper, MIDDLE);
        wear(player, FULL);
        player.setHealth(AscendantEffects.HEART_LIMIT + 1);
        pass(player, 1);
        helper.assertValueEqual(stored(player, EquipmentSlot.CHEST), FULL, "aether used too early");
        player.setHealth(AscendantEffects.HEART_LIMIT);
        pass(player, 1);
        helper.assertTrue(player.getHealth() >= AscendantEffects.HEART_LIMIT + AscendantEffects.HEART_HEALING, "did not heal");
        helper.assertValueEqual(stored(player, EquipmentSlot.CHEST), FULL - AscendantEffects.HEART_COST, "aether after healing");
        player.setHealth(1);
        pass(player, 5);
        helper.assertValueEqual(stored(player, EquipmentSlot.CHEST), FULL - AscendantEffects.HEART_COST, "aether after a second wound");
        // The pause is saved, and ends.
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        ServerPlayer loaded = reload(helper, player, saved);
        loaded.doTick();
        helper.assertTrue(loaded.getHealth() < 3, "coming back shortens the pause");
        CompoundTag state = saved.getCompound("neoforge:attachments").getCompound("aetherworks:ascendant_wearer");
        helper.assertValueEqual(state.getLong("heart_ready") - helper.getLevel().getGameTime(), (long) AscendantEffects.HEART_PAUSE, "pause");
        state.putLong("heart_ready", helper.getLevel().getGameTime());
        loaded = reload(helper, player, saved);
        loaded.doTick();
        helper.assertTrue(loaded.getHealth() > AscendantEffects.HEART_LIMIT, "does not heal after the pause");
        WellmawTests.leave(player);
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantPowersNeedAether(GameTestHelper helper) {
        ServerPlayer player = player(helper, MIDDLE);
        double speed = value(player, Attributes.MOVEMENT_SPEED), step = value(player, Attributes.STEP_HEIGHT);
        wear(player, FULL);
        helper.assertValueEqual(player.getArmorValue(), 24, "armour");
        helper.assertTrue(Math.abs(value(player, Attributes.MOVEMENT_SPEED) / speed - 1 - AscendantEffects.FLEET_SPEED) < 0.001, "wrong speed");
        helper.assertTrue(value(player, Attributes.STEP_HEIGHT) >= 1 && value(player, Attributes.KNOCKBACK_RESISTANCE) >= 1, "the greaves do nothing");
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200));
        helper.assertFalse(player.hasEffect(MobEffects.BLINDNESS), "the crown does not keep blindness away");
        helper.assertTrue(AetherLensItem.isActive(player), "the crown is no lens");
        var corruption = player.damageSources().source(EquipmentContent.CORRUPTION_DAMAGE);
        helper.assertFalse(player.hurt(corruption, 5), "corruption hurts a full set");
        GearPayload.perform(player, Power.FLIGHT.ordinal());
        pass(player, 1);
        helper.assertValueEqual(fall(player), 0f, "damage with the boots");

        GearPayload.perform(player, Power.FEATHER.ordinal());
        GearPayload.perform(player, Power.FLEET.ordinal());
        pass(player, 1);
        helper.assertTrue(fall(player) > 0 && value(player, Attributes.MOVEMENT_SPEED) == speed, "powers of the boots cannot be switched off");

        wear(player, 0);
        helper.assertValueEqual(player.getArmorValue(), 24, "armour without aether");
        helper.assertTrue(value(player, Attributes.MOVEMENT_SPEED) == speed && value(player, Attributes.STEP_HEIGHT) == step, "powers without aether");
        helper.assertTrue(!AetherLensItem.isActive(player) && fall(player) > 0, "powers without aether");
        player.invulnerableTime = 0;
        helper.assertTrue(player.hurt(corruption, 5), "corruption does not hurt an empty set");
        for (EquipmentSlot slot : SLOTS) helper.assertFalse(player.getItemBySlot(slot).isDamageableItem(), slot + " wears out");
        WellmawTests.leave(player);
        helper.succeed();
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void ascendantKeysAreChecked(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(4, 2, 4));
        player.setItemSlot(EquipmentSlot.HEAD, charged(AscendantContent.CROWN.get(), FULL));
        ItemStack crown = player.getItemBySlot(EquipmentSlot.HEAD).copy(), sword = new ItemStack(Items.IRON_SWORD);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        for (int what : new int[]{Integer.MIN_VALUE, -2, GearPayload.MODE, Power.FLIGHT.ordinal(), Power.FLEET.ordinal(), Power.values().length, Integer.MAX_VALUE}) GearPayload.perform(player, what);
        helper.assertTrue(ItemStack.matches(crown, player.getItemBySlot(EquipmentSlot.HEAD)) && ItemStack.matches(player.getMainHandItem(), new ItemStack(Items.IRON_SWORD)), "a key changed what it must not");
        GearPayload.perform(player, Power.SIGHT.ordinal());
        helper.assertFalse(Power.SIGHT.isActive(player), "not switched off");
        GearPayload.perform(player, Power.SIGHT.ordinal());
        helper.assertTrue(ItemStack.matches(crown, player.getItemBySlot(EquipmentSlot.HEAD)), "switching twice leaves something behind");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AscendantContent.TOOL.get()));
        GearPayload.perform(player, GearPayload.MODE);
        helper.assertFalse(AscendantToolItem.isWide(player.getMainHandItem()), "the mode key does nothing");
        WellmawTests.leave(player);
        helper.succeed();
    }

    // ---- Charge and recipes ----

    private static ItemStack craft(GameTestHelper helper, int width, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(width, grid.length / width, List.of(grid));
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(r -> r.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }

    @GameTest(template = "arena")
    public static void everfullGearKeepsWhatItHasAndGivesNothing(GameTestHelper helper) {
        ItemStack axiomite = new ItemStack(MaterialItems.item(AetherMaterial.AXIOMITE, Form.CRYSTAL));
        for (Item item : List.of(AscendantContent.CROWN.get(), AscendantContent.PLATE.get(), AscendantContent.GREAVES.get(), AscendantContent.BOOTS.get(), AscendantContent.STAFF.get(), AscendantContent.TOOL.get())) {
            ItemStack piece = charged(item, 5);
            int capacity = Charge.capacity(piece);
            var battery = piece.getCapability(Capabilities.EnergyStorage.ITEM);
            helper.assertTrue(battery != null && battery.getMaxEnergyStored() == capacity && battery.receiveEnergy(100, false) == 100 && battery.extractEnergy(50, false) == 50, item + " cannot be charged");
            helper.assertValueEqual(Charge.stored(piece), 55, "charge of " + item);
            piece.enchant(enchantment(helper, Enchantments.VANISHING_CURSE), 1);
            piece.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));

            ItemStack full = craft(helper, 2, piece, axiomite);
            helper.assertTrue(full.is(item) && Charge.isEverfull(full) && Charge.stored(full) == capacity, item + " is not everfull");
            helper.assertTrue(full.isEnchanted() && full.getHoverName().getString().equals("Mine"), item + " lost its enchantment or name");
            helper.assertTrue(craft(helper, 2, full, axiomite).isEmpty(), "axiomite can be wasted on " + item);
            battery = full.getCapability(Capabilities.EnergyStorage.ITEM);
            helper.assertTrue(battery.extractEnergy(1000, false) == 0 && battery.receiveEnergy(1000, false) == 0 && !battery.canExtract(), "endless aether from " + item);
            // This is how Farwritten knows that its portable portals may run on it.
            helper.assertTrue(!battery.canReceive() && battery.getEnergyStored() == capacity, item + " does not look full to others");
            helper.assertTrue(Charge.take(full, capacity) && Charge.stored(full) == capacity, item + " can be emptied");
        }
        helper.assertTrue(craft(helper, 2, new ItemStack(Items.IRON_SWORD), axiomite).isEmpty(), "anything can be everfull");
        helper.assertTrue(craft(helper, 2, charged(AscendantContent.CROWN.get(), 5), charged(AscendantContent.BOOTS.get(), 5), axiomite, ItemStack.EMPTY).isEmpty(), "a piece is lost");
        helper.assertTrue(craft(helper, 2, charged(AscendantContent.CROWN.get(), 5), axiomite, axiomite, ItemStack.EMPTY).isEmpty(), "a crystal is lost");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void ascendantStaffKeepsTheAetherOfTheOldOne(GameTestHelper helper) {
        ItemStack old = charged(EquipmentContent.STAFF.get(), 12_345), none = ItemStack.EMPTY, rod = new ItemStack(MaterialItems.item(AetherMaterial.ASCENDIUM, Form.ROD));
        old.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        ItemStack staff = craft(helper, 3, none, new ItemStack(PartItems.ASCENDANT_CORE.get()), new ItemStack(MaterialItems.item(AetherMaterial.HORALITE, Form.CRYSTAL)),
                rod, old, new ItemStack(PartItems.UNFINISHED_PLATE.get()), rod, none, none);
        helper.assertTrue(staff.is(AscendantContent.STAFF.get()), "no staff");
        helper.assertValueEqual(Charge.stored(staff), 12_345, "aether");
        helper.assertValueEqual(staff.getHoverName().getString(), "Mine", "name");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void ascendantGearTakesUsefulEnchantments(GameTestHelper helper) {
        ItemStack boots = new ItemStack(AscendantContent.BOOTS.get()), tool = new ItemStack(AscendantContent.TOOL.get());
        helper.assertTrue(boots.isEnchantable() && tool.isEnchantable(), "cannot be enchanted");
        helper.assertTrue(boots.supportsEnchantment(enchantment(helper, Enchantments.PROTECTION)) && tool.supportsEnchantment(enchantment(helper, Enchantments.EFFICIENCY))
                && tool.supportsEnchantment(enchantment(helper, Enchantments.FORTUNE)), "a useful enchantment does not fit");
        for (ItemStack stack : List.of(boots, tool)) for (var useless : List.of(Enchantments.UNBREAKING, Enchantments.MENDING))
            helper.assertFalse(stack.supportsEnchantment(enchantment(helper, useless)), useless.location() + " fits " + stack);
        helper.succeed();
    }

    // ---- Tool ----

    /** A wall of three by three, with the player in front of its middle. */
    private static final BlockPos WALL = new BlockPos(4, 3, 6);

    private static ServerPlayer digger(GameTestHelper helper, int aether) {
        ServerPlayer player = player(helper, new BlockPos(4, 2, 4));
        player.moveTo(player.getX(), player.getY(), player.getZ(), 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, charged(AscendantContent.TOOL.get(), aether));
        pass(player, 1);
        return player;
    }

    private static void wall(GameTestHelper helper, Block block) {
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) helper.setBlock(WALL.offset(x, y, 0), block);
    }

    private static int left(GameTestHelper helper) {
        int left = 0;
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) if (!helper.getBlockState(WALL.offset(x, y, 0)).isAir()) left++;
        return left;
    }

    /** Returns the number of items on the ground, and removes them. */
    private static int sweep(GameTestHelper helper, Item item) {
        int count = 0;
        for (ItemEntity e : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(WALL)).inflate(4))) {
            if (e.getItem().is(item)) count += e.getItem().getCount();
            e.discard();
        }
        return count;
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void ascendantToolDigsAnArea(GameTestHelper helper) {
        ServerPlayer player = digger(helper, 100_000);
        BlockPos middle = helper.absolutePos(WALL);
        wall(helper, Blocks.STONE);
        player.gameMode.destroyBlock(middle);
        helper.assertValueEqual(left(helper), 0, "blocks left");
        helper.assertValueEqual(sweep(helper, Items.COBBLESTONE), 9, "cobblestone");
        helper.assertValueEqual(Charge.stored(player.getMainHandItem()), 100_000 - 9 * AscendantToolItem.COST, "aether");

        // What must stay: the unbreakable, the much harder, whatever has contents.
        wall(helper, Blocks.STONE);
        helper.setBlock(WALL.offset(1, 0, 0), Blocks.BEDROCK);
        helper.setBlock(WALL.offset(-1, 0, 0), Blocks.OBSIDIAN);
        helper.setBlock(WALL.offset(0, 1, 0), Blocks.CHEST);
        player.gameMode.destroyBlock(middle);
        helper.assertValueEqual(left(helper), 3, "blocks left beside bedrock, obsidian and a chest");
        helper.assertValueEqual(sweep(helper, Items.COBBLESTONE), 6, "cobblestone beside others");

        // Sneaking, and the other mode.
        wall(helper, Blocks.STONE);
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(middle);
        helper.assertValueEqual(left(helper), 8, "blocks left while sneaking");
        player.setShiftKeyDown(false);
        wall(helper, Blocks.STONE);
        GearPayload.perform(player, GearPayload.MODE);
        player.gameMode.destroyBlock(middle);
        helper.assertValueEqual(left(helper), 8, "blocks left in the other mode");
        GearPayload.perform(player, GearPayload.MODE);

        // Aether for three blocks, then none.
        sweep(helper, Items.COBBLESTONE);
        wall(helper, Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, charged(AscendantContent.TOOL.get(), 3 * AscendantToolItem.COST));
        player.gameMode.destroyBlock(middle);
        helper.assertValueEqual(left(helper), 6, "blocks left with little aether");
        helper.setBlock(WALL, Blocks.STONE);
        int before = left(helper);
        helper.assertTrue(player.getMainHandItem().getDestroySpeed(Blocks.STONE.defaultBlockState()) == AscendantToolItem.EMPTY_SPEED, "digs fast without aether");
        player.gameMode.destroyBlock(middle);
        helper.assertValueEqual(left(helper), before - 1, "blocks left without aether");
        helper.assertValueEqual(sweep(helper, Items.COBBLESTONE), 4, "cobblestone with little aether");
        WellmawTests.leave(player);
        helper.succeed();
    }

    @GameTest(template = "arena", batch = "ascendant_protection")
    public static void ascendantToolRespectsProtection(GameTestHelper helper) {
        ServerPlayer player = digger(helper, 100_000);
        BlockPos middle = helper.absolutePos(WALL), guarded = middle.above();
        Consumer<BlockEvent.BreakEvent> guard = event -> {
            if (event.getPos().equals(guarded)) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, guard);
        try {
            wall(helper, Blocks.STONE);
            player.gameMode.destroyBlock(middle);
            helper.assertBlockPresent(Blocks.STONE, WALL.above());
            helper.assertValueEqual(left(helper), 1, "blocks left around a protected one");
            helper.assertValueEqual(sweep(helper, Items.COBBLESTONE), 8, "cobblestone");
            helper.assertValueEqual(Charge.stored(player.getMainHandItem()), 100_000 - 8 * AscendantToolItem.COST, "aether");
        } finally {
            NeoForge.EVENT_BUS.unregister(guard);
        }
        // The edge of the world.
        var border = helper.getLevel().getWorldBorder();
        double x = border.getCenterX(), z = border.getCenterZ(), size = border.getSize();
        try {
            wall(helper, Blocks.STONE);
            border.setCenter(middle.getX() - 9, middle.getZ());
            border.setSize(20);
            helper.assertFalse(helper.getLevel().mayInteract(player, middle.east()), "the border is elsewhere");
            player.gameMode.destroyBlock(middle);
            helper.assertValueEqual(left(helper), 3, "blocks left beyond the border");
        } finally {
            border.setCenter(x, z);
            border.setSize(size);
        }
        wall(helper, Blocks.STONE);
        player.setGameMode(GameType.ADVENTURE);
        player.gameMode.destroyBlock(middle);
        helper.assertValueEqual(left(helper), 9, "blocks left in adventure mode");
        sweep(helper, Items.COBBLESTONE);
        WellmawTests.leave(player);
        helper.succeed();
    }

    // ---- Staff ----

    private static final BlockPos START = new BlockPos(8, 2, 2);

    private static ServerPlayer wielder(GameTestHelper helper, int aether) {
        ServerPlayer player = player(helper, START);
        player.setItemInHand(InteractionHand.MAIN_HAND, charged(AscendantContent.STAFF.get(), aether));
        pass(player, 1);
        return player;
    }

    private static void use(ServerPlayer player) {
        player.getCooldowns().removeCooldown(player.getMainHandItem().getItem());
        player.gameMode.useItem(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static LivingEntity golem(GameTestHelper helper, BlockPos at) {
        var golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, at);
        golem.setNoGravity(true);
        return golem;
    }

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantStaffFiresBolts(GameTestHelper helper) {
        ServerPlayer player = wielder(helper, 5000);
        LivingEntity golem = golem(helper, new BlockPos(8, 2, 8));
        use(player);
        helper.assertValueEqual(Charge.stored(player.getMainHandItem()), 5000 - AscendantStaffItem.BOLT_COST, "aether after a bolt");
        helper.runAfterDelay(12, () -> {
            helper.assertValueEqual(golem.getHealth(), golem.getMaxHealth() - AscendantStaffItem.BOLT_DAMAGE, "health after a bolt");
            player.getMainHandItem().set(EquipmentContent.STORED_AETHER.get(), 10);
            use(player);
            helper.assertValueEqual(Charge.stored(player.getMainHandItem()), 10, "aether of an empty staff");
            helper.assertTrue(helper.getEntities(com.aetherworks.entity.EntityContent.AETHER_BOLT.get()).isEmpty(), "fires without aether");
            golem.discard();
            WellmawTests.leave(player);
            helper.succeed();
        });
    }

    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantBeamGoesThroughCreaturesNotWalls(GameTestHelper helper) {
        ServerPlayer player = wielder(helper, AscendantStaffItem.BEAM_COST * 5);
        LivingEntity first = golem(helper, new BlockPos(8, 2, 5)), second = golem(helper, new BlockPos(8, 2, 8)), beside = golem(helper, new BlockPos(12, 2, 8)), behind = golem(helper, new BlockPos(8, 2, 14));
        for (int y = 2; y < 6; y++) for (int x = 6; x <= 10; x++) helper.setBlock(new BlockPos(x, y, 11), Blocks.STONE);
        GearPayload.perform(player, GearPayload.MODE);
        use(player);
        helper.assertTrue(player.isUsingItem(), "no beam");
        pass(player, 20);
        helper.assertFalse(player.isUsingItem(), "the beam goes on without aether");
        helper.assertValueEqual(Charge.stored(player.getMainHandItem()), 0, "aether after the beam");
        for (LivingEntity hit : List.of(first, second)) helper.assertValueEqual(hit.getHealth(), hit.getMaxHealth() - AscendantStaffItem.BEAM_DAMAGE, "health in the beam");
        for (LivingEntity safe : List.of(beside, behind)) helper.assertValueEqual(safe.getHealth(), safe.getMaxHealth(), "health out of the beam");
        for (LivingEntity golem : List.of(first, second, beside, behind)) golem.discard();
        WellmawTests.leave(player);
        helper.succeed();
    }

    /** What claims protect does not break, but the parts of a dragon are hit. */
    @GameTest(template = "arena_large", batch = BATCH)
    public static void ascendantBeamSparesThings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = wielder(helper, AscendantStaffItem.BEAM_COST * 5);
        helper.setBlock(new BlockPos(8, 3, 11), Blocks.STONE);
        ItemFrame frame = new ItemFrame(level, helper.absolutePos(new BlockPos(8, 3, 10)), Direction.NORTH);
        frame.setItem(new ItemStack(Items.DIAMOND));
        level.addFreshEntity(frame);
        List<Entity> things = List.of(frame, helper.spawn(EntityType.CHEST_BOAT, new Vec3(8.5, 3.3, 5.5)), helper.spawn(EntityType.CHEST_MINECART, new Vec3(8.5, 3.3, 7.5)),
                helper.spawn(EntityType.ARMOR_STAND, new Vec3(8.5, 2.2, 8.5)), helper.spawn(EntityType.END_CRYSTAL, new Vec3(8.5, 2.5, 9.3)));
        EnderDragon dragon = new EnderDragon(EntityType.ENDER_DRAGON, level);
        dragon.setNoAi(true);
        Vec3 away = helper.absoluteVec(new Vec3(8.5, 40, 8.5)), head = helper.absoluteVec(new Vec3(8.5, 3.1, 4.5));
        dragon.moveTo(away.x, away.y, away.z, 0, 0);
        level.addFreshEntity(dragon);
        for (var part : dragon.getSubEntities()) part.setPos(away);
        dragon.head.setPos(head);
        GearPayload.perform(player, GearPayload.MODE);
        use(player);
        pass(player, 20);
        float hurt = dragon.getMaxHealth() - dragon.getHealth();
        dragon.discard();
        boolean whole = things.stream().allMatch(Entity::isAlive) && frame.getItem().is(Items.DIAMOND);
        things.forEach(Entity::discard);
        WellmawTests.leave(player);
        helper.assertTrue(whole, "the beam broke something");
        helper.assertValueEqual(hurt, AscendantStaffItem.BEAM_DAMAGE, "damage to the dragon's head");
        helper.succeed();
    }

    /** Boots that take away the harm of a fall are no help over the void. */
    @GameTest(template = "arena_large", batch = "ascendant_blink_void")
    public static void ascendantBlinkAvoidsTheVoid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = wielder(helper, 5 * AscendantStaffItem.BLINK_COST);
        Vec3 start = player.position();
        ItemStack boots = charged(AscendantContent.BOOTS.get(), FULL);
        java.util.Map<BlockPos, BlockState> before = new java.util.HashMap<>();
        int bottom = level.getMinBuildHeight(), quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockPos from = helper.absolutePos(new BlockPos(7, 1, 3)), to = helper.absolutePos(new BlockPos(9, 1, 15));
        for (BlockPos pos : BlockPos.betweenClosed(from.atY(bottom), to)) before.put(pos.immutable(), level.getBlockState(pos));
        player.setShiftKeyDown(true);
        try {
            for (BlockPos pos : before.keySet()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), quiet);
            for (Block ground : new Block[]{Blocks.AIR, Blocks.LAVA, Blocks.STONE}) for (boolean feather : new boolean[]{true, false}) {
                for (BlockPos pos : before.keySet()) if (pos.getY() == bottom) level.setBlock(pos, ground.defaultBlockState(), quiet);
                player.setItemSlot(EquipmentSlot.FEET, feather ? boots : ItemStack.EMPTY);
                player.teleportTo(level, start.x, start.y, start.z, 0, 0);
                pass(player, 1);
                helper.assertTrue(Power.FEATHER.isActive(player) == feather, "the boots are wrong");
                use(player);
                double went = player.getZ() - start.z;
                if (feather && ground == Blocks.STONE) helper.assertTrue(Math.abs(went - Blink.RANGE) < 0.6, "went " + went + " blocks over deep ground");
                else helper.assertTrue(went < 0.1, "went " + went + " blocks over " + ground + (feather ? " with" : " without") + " the boots");
            }
        } finally {
            before.forEach((pos, state) -> level.setBlock(pos, state, quiet));
            WellmawTests.leave(player);
        }
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = "ascendant_blink")
    public static void ascendantBlinkIsSafe(GameTestHelper helper) {
        ServerPlayer player = wielder(helper, 5 * AscendantStaffItem.BLINK_COST);
        Vec3 start = player.position();
        Runnable back = () -> {
            player.teleportTo(helper.getLevel(), start.x, start.y, start.z, 0, 0);
            pass(player, 1);
        };
        player.setShiftKeyDown(true);
        use(player);
        helper.assertTrue(Math.abs(player.getZ() - start.z - Blink.RANGE) < 0.6, "went " + (player.getZ() - start.z) + " blocks");
        helper.assertValueEqual(Charge.stored(player.getMainHandItem()), 4 * AscendantStaffItem.BLINK_COST, "aether after a jump");

        // Never through a wall, and not into it.
        back.run();
        for (int y = 2; y < 6; y++) for (int x = 0; x < 17; x++) helper.setBlock(new BlockPos(x, y, 8), Blocks.STONE);
        use(player);
        helper.assertTrue(player.getZ() < helper.absolutePos(new BlockPos(8, 2, 8)).getZ() && player.getZ() > start.z + 3, "went through a wall or not at all");
        helper.assertTrue(helper.getLevel().noCollision(player), "stuck in a wall");

        // Lava everywhere: no jump, and nothing is paid.
        back.run();
        int before = Charge.stored(player.getMainHandItem());
        for (int x = 7; x <= 9; x++) for (int z = 3; z < 8; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
        use(player);
        helper.assertTrue(player.position().distanceTo(start) < 0.1, "jumped into lava");
        helper.assertValueEqual(Charge.stored(player.getMainHandItem()), before, "aether without a jump");
        for (int x = 7; x <= 9; x++) for (int z = 3; z < 8; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.SMOOTH_STONE);

        // Another mod is against it.
        Consumer<EntityTeleportEvent> guard = event -> {
            if (event.getEntity() == player) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EntityTeleportEvent.class, guard);
        try {
            use(player);
        } finally {
            NeoForge.EVENT_BUS.unregister(guard);
        }
        helper.assertTrue(player.position().distanceTo(start) < 0.1 && Charge.stored(player.getMainHandItem()) == before, "jumped although it was forbidden");
        WellmawTests.leave(player);
        helper.succeed();
    }

    // ---- Ring ----

    @GameTest(template = "arena_large", batch = "ascendant_ring")
    public static void aetherRingPullsItems(GameTestHelper helper) {
        ServerPlayer player = player(helper, MIDDLE);
        ItemStack ring = new ItemStack(AscendantContent.RING.get());
        player.getInventory().setItem(3, ring);
        ItemEntity near = item(helper, new Vec3(8.5, 2.2, 13.5)), far = item(helper, new Vec3(0.6, 2.2, 0.6)), fresh = item(helper, new Vec3(3.5, 2.2, 8.5)), stays = item(helper, new Vec3(12.5, 2.2, 8.5)),
                foreign = item(helper, new Vec3(8.5, 2.2, 4.5));
        fresh.setPickUpDelay(1000);
        stays.getPersistentData().putBoolean("PreventRemoteMovement", true);
        foreign.setTarget(new java.util.UUID(1, 2));
        pass(player, 1);
        helper.assertTrue(near.getDeltaMovement().z < -0.1, "the ring does not pull");
        for (ItemEntity left : List.of(far, fresh, stays, foreign)) helper.assertTrue(left.getDeltaMovement().horizontalDistance() < 0.01, "the ring pulls what it must not");

        near.setDeltaMovement(Vec3.ZERO);
        player.setShiftKeyDown(true);
        pass(player, 1);
        helper.assertTrue(near.getDeltaMovement().z == 0, "pulls while sneaking");
        player.setShiftKeyDown(false);
        for (int slot = 0; slot < 36; slot++) if (slot != 3) player.getInventory().setItem(slot, new ItemStack(Items.IRON_SWORD));
        pass(player, 1);
        helper.assertTrue(near.getDeltaMovement().z == 0, "pulls although there is no room");
        player.getInventory().clearContent();
        player.getInventory().setItem(20, ring);
        pass(player, 1);
        helper.assertTrue(near.getDeltaMovement().z == 0, "works in the backpack");
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.OFF_HAND, ring);
        ring.use(player.level(), player, InteractionHand.OFF_HAND);
        pass(player, 1);
        helper.assertTrue(!AetherRingItem.isWorking(player.getOffhandItem()) && near.getDeltaMovement().z == 0, "pulls although it is off");
        ring.use(player.level(), player, InteractionHand.OFF_HAND);
        pass(player, 1);
        helper.assertTrue(near.getDeltaMovement().z < -0.1, "does not work in the off hand");
        for (ItemEntity item : List.of(near, far, fresh, stays, foreign)) item.discard();
        WellmawTests.leave(player);
        helper.succeed();
    }

    private static ItemEntity item(GameTestHelper helper, Vec3 at) {
        Vec3 pos = helper.absoluteVec(at);
        ItemEntity item = new ItemEntity(helper.getLevel(), pos.x, pos.y, pos.z, new ItemStack(Items.DIAMOND), 0, 0, 0);
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    private AscendantTests() {}
}
