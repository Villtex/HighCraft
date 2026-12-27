package de.highcraft.block;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

// placeholder until part 2
public class CocaBushBlock extends HighCropBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_4;

    public CocaBushBlock(Properties properties) { super(properties); }

    @Override
    protected IntegerProperty getAgeProperty() { return AGE; }

    @Override
    public int getMaxAge() { return 4; }
}
