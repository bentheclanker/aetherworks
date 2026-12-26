package com.aetherworks.node;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.equipment.ascendant.Power;
import com.aetherworks.research.Perk;
import com.aetherworks.research.Research;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Reveals nodes and ley lines while held or worn. Using it points to the nearest natural node; sneak-using puts it on. */
public final class AetherLensItem extends Item implements Equipable {
    /** How far a scan reaches. {@link Perk#FAR_SIGHT} holds the longer range. */
    public static final double SEARCH_RANGE = 64;
    /** Clockwise from south, matching Minecraft's yaw. */
    public static final String[] DIRECTIONS = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};

    public AetherLensItem(Properties properties) {
        super(properties);
    }

    /** Whether this creature is looking through a lens, or through an ascendant crown. */
    public static boolean isActive(LivingEntity viewer) {
        Item lens = NodeFeatureContent.LENS.get();
        return viewer.getMainHandItem().is(lens) || viewer.getOffhandItem().is(lens) || viewer.getItemBySlot(EquipmentSlot.HEAD).is(lens) || Power.SIGHT.isActive(viewer);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive()) return swapWithEquipmentSlot(this, level, player, hand);
        ItemStack lens = player.getItemInHand(hand);
        player.getCooldowns().addCooldown(this, 20);
        if (player instanceof ServerPlayer server) pointToNearest(server);
        return InteractionResultHolder.sidedSuccess(lens, level.isClientSide);
    }

    /** What a scan from here finds: natural nodes only, unless the settings say otherwise. */
    @Nullable
    public static NodeBlockEntity findFor(ServerLevel level, BlockPos from) {
        return findFor(level, from, SEARCH_RANGE);
    }

    @Nullable
    private static NodeBlockEntity findFor(ServerLevel level, BlockPos from, double range) {
        boolean all = AetherConfig.LENS_FINDS_PLACED.get();
        return NodeIndex.nearest(level, from, range, node -> all || !node.isPlaced());
    }

    private static void pointToNearest(ServerPlayer player) {
        double range = Research.hasPerk(player, Perk.FAR_SIGHT) ? Perk.FAR_SIGHT.value : SEARCH_RANGE;
        NodeBlockEntity node = findFor(player.serverLevel(), player.blockPosition(), range);
        if (node == null) {
            player.displayClientMessage(Component.translatable(AetherConfig.LENS_FINDS_PLACED.get() ? "message.aetherworks.lens.none" : "message.aetherworks.lens.none_natural", (int) range).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        player.displayClientMessage(describe(player.blockPosition(), node.getBlockPos()), true);
        Vec3 eye = player.getEyePosition();
        Vec3 to = Vec3.atCenterOf(node.getBlockPos()).subtract(eye);
        double reach = Math.min(8, to.length());
        Vec3 step = to.normalize();
        for (double d = 1.5; d <= reach; d += 0.5)
            player.serverLevel().sendParticles(player, ParticleTypes.END_ROD, false, eye.x + step.x * d, eye.y - 0.3 + step.y * d, eye.z + step.z * d, 1, 0, 0, 0, 0);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.2f);
    }

    /** For example "Node 42 blocks north-east, 12 up". */
    public static Component describe(BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX(), dy = to.getY() - from.getY(), dz = to.getZ() - from.getZ();
        int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));
        Component direction = Component.translatable("direction.aetherworks." + DIRECTIONS[Math.floorMod(Math.round(yaw / 45), 8)]);
        String key = "message.aetherworks.lens." + (distance == 0 ? "column" : "found") + (dy > 1 ? "_above" : dy < -1 ? "_below" : "");
        return Component.translatable(key, distance, direction, Math.abs(dy)).withStyle(ChatFormatting.AQUA);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.aetherworks.aether_lens").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.aetherworks.aether_lens.use").withStyle(ChatFormatting.GRAY));
    }
}
