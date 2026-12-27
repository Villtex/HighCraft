package de.highcraft.block.entity;

import de.highcraft.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// placeholder until part 3
public class GrowTentBlockEntity extends BlockEntity {
    public GrowTentBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.GROW_TENT.get(), pos, state); }
}
