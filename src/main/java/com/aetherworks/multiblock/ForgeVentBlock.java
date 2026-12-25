package com.aetherworks.multiblock;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The grate over the forge's core. While the forge works it glows and the fire below shows through. */
public class ForgeVentBlock extends ForgePartBlock {
    private static final DustParticleOptions AETHER = new DustParticleOptions(Vec3.fromRGB24(0x4FE3D0).toVector3f(), 1.2f);

    public ForgeVentBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(ForgeVentBlock::new);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        double x = pos.getX() + 0.5, z = pos.getZ() + 0.5;
        for (int i = 0; i < 4; i++) {
            double dx = (random.nextDouble() - 0.5) * 0.8, dz = (random.nextDouble() - 0.5) * 0.8;
            level.addParticle(i % 2 == 0 ? ParticleTypes.FLAME : AETHER, x + dx, pos.getY() - 1.9 + random.nextDouble() * 1.5, z + dz, 0, 0.03, 0);
        }
        level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, pos.getY() + 1.05, z, 0, 0.05, 0);
        level.addParticle(AETHER, x + (random.nextDouble() - 0.5) * 0.6, pos.getY() + 1.1, z + (random.nextDouble() - 0.5) * 0.6, 0, 0.05, 0);
        if (random.nextInt(8) == 0) {
            level.addParticle(ParticleTypes.LAVA, x, pos.getY() + 1.0, z, 0, 0, 0);
            level.playLocalSound(x, pos.getY(), z, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1f, 0.7f, false);
        }
    }
}
