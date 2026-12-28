package de.highcraft.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Takes the lightning from the lightning rod that stands on it. */
public class LightningCatcherBlockEntity extends PowerBlockEntity {
    public static final int STRIKE = 200_000;
    private static final int GLOW_TICKS = 600;

    private int glow;

    public LightningCatcherBlockEntity(PowerType type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** A bolt has appeared: it stands on top of the block it hits. */
    static void onLightning(LightningBolt bolt, ServerLevel level) {
        BlockPos pos = BlockPos.containing(bolt.getX(), bolt.getY() - 1.0E-6, bolt.getZ());
        if (level.getBlockState(pos).getBlock() instanceof LightningRodBlock) pos = pos.below();
        if (level.getBlockEntity(pos) instanceof LightningCatcherBlockEntity catcher) catcher.strike(level);
    }

    public void strike(ServerLevel level) {
        setStored(energy.amount + STRIKE);
        glow = GLOW_TICKS;
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, 60, 0.5, 0.5, 0.5, 0.2);
        level.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1, 0.7f);
    }

    @Override
    protected int produce(ServerLevel level) {
        if (glow > 0) glow--;
        setLit(glow > 0);
        return 0;
    }
}
