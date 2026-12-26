package com.aetherworks.tarnish;

import com.aetherworks.equipment.GearSet;
import com.aetherworks.equipment.ascendant.AscendantContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Tarn sludge fills the low parts of the Tarnish. It is not a fluid: it never flows, and pumps get nothing from it. One
 * sinks into it slowly, and can climb out again by jumping, because it is tagged as climbable.
 */
public class SludgeBlock extends HalfTransparentBlock {
    public static final float DAMAGE = 1f;
    public static final int DAMAGE_INTERVAL = 40;
    private static final Vec3 DRAG = new Vec3(0.45, 1, 0.45);

    public SludgeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof Player player && player.getAbilities().flying) return;
        if (entity instanceof LivingEntity living && isProtected(living)) {
            living.resetFallDistance();
            return;
        }
        entity.makeStuckInBlock(state, DRAG);
        if (level.isClientSide || !(entity instanceof LivingEntity living) || living.tickCount % DAMAGE_INTERVAL != 0) return;
        // Creatures of the Tarnish are used to it.
        if (living instanceof Player) living.hurt(level.damageSources().source(TarnishHazards.SLUDGE_DAMAGE), DAMAGE);
    }

    /** Boots of murksteel keep the sludge off, and so do ascendant ones, charged or not. */
    public static boolean isProtected(LivingEntity entity) {
        ItemStack boots = entity.getItemBySlot(EquipmentSlot.FEET);
        return GearSet.MURKSTEEL.isArmor(boots) || boots.is(AscendantContent.BOOTS);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /** Nobody should be blinded by the inside of a block that one can walk into. */
    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
