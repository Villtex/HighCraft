package de.highcraft.block;

import de.highcraft.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// placeholder until part 2
public class GrowLampBlock extends Block {
    public GrowLampBlock(Properties properties) { super(properties); }

    public static class GrowLampBlockEntity extends BlockEntity {
        public GrowLampBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.GROW_LAMP.get(), pos, state); }
    }
}
