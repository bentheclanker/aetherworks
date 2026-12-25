package com.aetherworks.oil;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.equipment.AetherStaffItem;
import com.aetherworks.equipment.EquipmentContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Listens for oil below the land around the player. Charged in an Aether Battery like the staff. */
public class LeySounderItem extends Item {
    public static final int CAPACITY = 200_000, CHARGE_RATE = 2000, COST = 5000;
    /** Time to hold it, and time before it works again. */
    private static final int LISTEN = 40, COOLDOWN = 100;
    /** Chunks shown on each side of the player's, and how far it still hears a field that is not on the map. */
    public static final int RANGE = 8, FAR_RANGE = 2 * OilFields.CELL;

    public LeySounderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.hasInfiniteMaterials() && AetherStaffItem.stored(stack) < COST) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.aetherworks.sounder_empty"), true);
                level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.4f);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return LISTEN;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int left) {
        // Slower and slower knocks, each a little deeper.
        if (!level.isClientSide && left % 10 == 0)
            level.playSound(null, entity.blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.PLAYERS, 0.7f, 0.5f + left * 0.01f);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player)) return stack;
        int stored = AetherStaffItem.stored(stack);
        if (!player.hasInfiniteMaterials()) {
            if (stored < COST) return stack;
            stack.set(EquipmentContent.STORED_AETHER.get(), stored - COST);
        }
        PacketDistributor.sendToPlayer(player, survey(player.serverLevel(), player.position()));
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 0.6f);
        player.getCooldowns().addCooldown(this, COOLDOWN);
        player.awardStat(Stats.ITEM_USED.get(this));
        return stack;
    }

    /** What a sounding here finds. Fields on the map are written down, so that they stay whatever happens to the settings. */
    public static SurveyPayload survey(ServerLevel level, Vec3 at) {
        ChunkPos centre = new ChunkPos(SectionPos.blockToSectionCoord(at.x), SectionPos.blockToSectionCoord(at.z));
        OilFieldData data = OilFieldData.of(level);
        List<SurveyPayload.Found> found = new ArrayList<>();
        for (OilField field : OilFields.near(level, centre, RANGE)) {
            OilFieldData.Stock stock = data.keep(field);
            // While fields do not run dry, what was taken before does not count.
            long reserve = stock.reserve(), left = AetherConfig.OIL_DEPLETES.get() ? stock.left() : reserve;
            // What a new well with no upgrades gives.
            double flow = field.flow() * Knob.OIL_FLOW.get() * Knob.MACHINE_SPEED.get();
            found.add(new SurveyPayload.Found(field.x(), field.z(), field.radius(), field.kind(), (int) (reserve / 1000), (int) (left / 1000),
                    Math.round(flow * 10) / 10f, field.depth(), stock.wells(level.getGameTime())));
        }
        if (found.isEmpty()) {
            List<OilField> far = OilFields.near(level, centre, FAR_RANGE);
            if (!far.isEmpty()) {
                double dx = SectionPos.sectionToBlockCoord(far.getFirst().x(), 8) - at.x, dz = SectionPos.sectionToBlockCoord(far.getFirst().z(), 8) - at.z;
                return new SurveyPayload(centre, found, (int) Math.round(Math.sqrt(dx * dx + dz * dz)), direction(dx, dz));
            }
        }
        return new SurveyPayload(centre, found, -1, 0);
    }

    /** Index into AetherLensItem.DIRECTIONS. */
    static int direction(double dx, double dz) {
        return Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45), 8);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * Math.min(AetherStaffItem.stored(stack), CAPACITY) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x4FE3D0;
    }

    /** Charging and spending change the stack, which would otherwise replay the equip animation. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    /** Nor may a new amount of aether stop the listening. */
    @Override
    public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.aetherworks.staff_aether", String.format("%,d", AetherStaffItem.stored(stack)), String.format("%,d", CAPACITY))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.aetherworks.ley_sounder", String.format("%,d", COST)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.aetherworks.staff_charge").withStyle(ChatFormatting.GRAY));
    }
}
