package com.aetherworks.equipment.ascendant;

import com.aetherworks.entity.AetherBolt;
import com.aetherworks.entity.EntityContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

import java.util.List;

/** Fires strong bolts, or a beam that goes through everything alive. Sneaking and using it jumps ahead. */
public final class AscendantStaffItem extends Item implements Charge.Holder {
    public static final int CAPACITY = 10_000_000;
    public static final int BOLT_COST = 2000, BOLT_COOLDOWN = 12;
    public static final float BOLT_DAMAGE = 18;
    private static final float BOLT_SPEED = 3;

    /** Aether per tick, damage per hit, ticks between two hits. */
    public static final int BEAM_COST = 400, BEAM_INTERVAL = 10;
    public static final float BEAM_DAMAGE = 12;
    public static final double BEAM_RANGE = 24;
    /** Ticks before the first hit. */
    private static final int BEAM_START = 4;
    /** How far the beam may miss something, in blocks. */
    private static final double BEAM_WIDTH = 0.3;

    public static final int BLINK_COST = 20_000, BLINK_COOLDOWN = 20;
    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(1, 0.84f, 0.5f), 0.8f);

    public AscendantStaffItem(Properties properties) {
        super(properties);
    }

    @Override
    public int capacity() {
        return CAPACITY;
    }

    public static boolean isBeam(ItemStack stack) {
        return AscendantContent.isAlternate(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean blink = player.isSecondaryUseActive(), beam = isBeam(stack), free = player.hasInfiniteMaterials();
        int cost = blink ? BLINK_COST : beam ? BEAM_COST : BOLT_COST;
        if (!free && Charge.stored(stack) < cost) {
            refuse(level, player);
            return InteractionResultHolder.fail(stack);
        }
        if (blink) {
            if (player instanceof ServerPlayer server) {
                if (!Blink.go(server)) {
                    player.displayClientMessage(AscendantContent.message("no_landing"), true);
                    return InteractionResultHolder.fail(stack);
                }
                if (!free) Charge.take(stack, cost);
            }
            player.getCooldowns().addCooldown(this, BLINK_COOLDOWN);
        } else if (beam) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        } else {
            if (!level.isClientSide) {
                AetherBolt bolt = new AetherBolt(level, player, BOLT_DAMAGE);
                bolt.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, BOLT_SPEED, 0);
                level.addFreshEntity(bolt);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 1.3f);
                level.playSound(null, player.blockPosition(), SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 0.5f, 1.4f);
                if (!free) Charge.take(stack, cost);
            }
            player.getCooldowns().addCooldown(this, BOLT_COOLDOWN);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void refuse(Level level, Player player) {
        if (level.isClientSide) return;
        player.displayClientMessage(Component.translatable("message.aetherworks.staff_empty"), true);
        level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.4f);
    }

    // ---- Beam ----

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72_000;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        int used = getUseDuration(stack, user) - left;
        if (level.isClientSide) {
            drawBeam(level, user);
            return;
        }
        if (!(user instanceof Player player && player.hasInfiniteMaterials()) && !Charge.take(stack, BEAM_COST)) {
            user.stopUsingItem();
            if (user instanceof Player player) refuse(level, player);
            return;
        }
        if (used % BEAM_INTERVAL == BEAM_START) {
            burn(level, user);
            level.playSound(null, user.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.8f, 1.8f);
        }
    }

    /** Not frames, boats and the like. They would break, and mods that protect land are only asked about creatures here. */
    private static boolean isCreature(Entity entity) {
        return entity instanceof LivingEntity && !(entity instanceof ArmorStand) || entity instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity;
    }

    /** Hurts every creature on the line once. */
    static void burn(Level level, LivingEntity user) {
        Vec3 from = user.getEyePosition(), to = Blink.reach(user, BEAM_RANGE);
        for (Entity target : level.getEntities(user, new AABB(from, to).inflate(1), e -> isCreature(e) && e.isPickable() && e.isAlive() && !e.isSpectator() && !e.isPassengerOfSameVehicle(user)))
            if (target.getBoundingBox().inflate(BEAM_WIDTH).contains(from) || target.getBoundingBox().inflate(BEAM_WIDTH).clip(from, to).isPresent())
                target.hurt(level.damageSources().source(EntityContent.AETHER_BOLT_DAMAGE, user), BEAM_DAMAGE);
    }

    private static void drawBeam(Level level, LivingEntity user) {
        Vec3 look = user.getViewVector(1), to = Blink.reach(user, BEAM_RANGE);
        Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize().scale(user.getUsedItemHand() == InteractionHand.MAIN_HAND ? 0.3 : -0.3);
        Vec3 from = user.getEyePosition().add(look.scale(0.9)).add(side).add(0, -0.25, 0), way = to.subtract(from);
        RandomSource random = level.random;
        double length = way.length();
        for (double d = random.nextDouble() * 0.4; d < length; d += 0.4) {
            Vec3 at = from.add(way.scale(d / length));
            level.addParticle(DUST, at.x, at.y, at.z, 0, 0, 0);
        }
        for (int i = 0; i < 3; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, random.nextGaussian() * 0.15, random.nextGaussian() * 0.15, random.nextGaussian() * 0.15);
    }

    // ---- Looks ----

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Charge.tooltip(stack, lines);
        lines.add((isBeam(stack) ? AscendantContent.tooltip("staff.beam", BEAM_COST) : AscendantContent.tooltip("staff.bolt", Charge.number(BOLT_COST))).withStyle(ChatFormatting.GRAY));
        lines.add(AscendantContent.tooltip("staff.blink", Charge.number(BLINK_COST)).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Charge.barWidth(stack); }
    @Override public int getBarColor(ItemStack stack) { return Charge.barColour(stack); }
}
