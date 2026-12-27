package de.highcraft.block.entity;

import de.highcraft.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// placeholder until part 3
public class DryingRackBlockEntity extends BlockEntity {
    public DryingRackBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.DRYING_RACK.get(), pos, state); }
}
