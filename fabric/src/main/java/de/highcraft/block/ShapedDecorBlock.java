package de.highcraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Non-rotating lab prop with a custom hitbox (barrels, gas cylinder, ceiling light). */
public class ShapedDecorBlock extends Block {
    private final VoxelShape shape;

    public ShapedDecorBlock(Properties properties, double[]... boxes) {
        super(properties);
        VoxelShape s = Shapes.empty();
        for (double[] b : boxes) s = Shapes.or(s, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
        this.shape = boxes.length == 0 ? Shapes.block() : s.optimize();
    }


    /** Villagers go around it. Vanilla takes every block that is not a full cube for passable, then they walk against it for hours. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shape;
    }
}
