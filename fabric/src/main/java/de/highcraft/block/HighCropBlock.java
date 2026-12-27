package de.highcraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

// placeholder until part 2
public abstract class HighCropBlock extends CropBlock {
    public static final BooleanProperty FERTILIZED = BooleanProperty.create("fertilized");

    protected HighCropBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FERTILIZED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(getAgeProperty(), FERTILIZED);
    }

    public boolean fertilize(Level level, BlockPos pos, BlockState state) { return false; }
}
