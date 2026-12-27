package de.highcraft.block;

import de.highcraft.block.entity.LabDeviceBlockEntity;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Lab furniture with a moving GeckoLib model (exhaust fan, fume hood). */
public class LabDeviceBlock extends LabDecorBlock implements EntityBlock {
    public LabDeviceBlock(Properties properties, boolean wallMounted, double[]... northBoxes) {
        super(properties, wallMounted, northBoxes);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabDeviceBlockEntity(pos, state);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.is(ModBlocks.EXHAUST_FAN.get()) && random.nextInt(16) == 0) MachineBlock.hum(level, pos, ModSounds.FAN.get(), 0.25f, random);
    }
}
