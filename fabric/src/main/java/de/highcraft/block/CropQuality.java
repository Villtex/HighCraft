package de.highcraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

// placeholder until part 2
public final class CropQuality {
    private CropQuality() {}

    public static int compute(ServerLevel level, BlockPos pos, BlockState state) { return 1; }
}
