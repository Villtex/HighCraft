package de.highcraft.block;

import de.highcraft.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/**
 * Furniture to sit on (models: tools/furniture.py). Right-click sits down on a {@link Seat}. Blocks with a COLOR can be dyed, blocks with a SHAPE
 * join their neighbours. The front looks towards FACING.
 */
public class SeatBlock extends LabDecorBlock {
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);

    private final double height;
    private final boolean hasBack;

    /** height of the seat in pixels; with a back people look to the front when they sit down. */
    public SeatBlock(Properties properties, double height, boolean hasBack, double[]... northBoxes) {
        super(properties, false, northBoxes);
        this.height = height;
        this.hasBack = hasBack;
    }

    // ---------------- Sitting ----------------
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // whoever sits already uses the item in the hand
        if (player.isSecondaryUseActive() || player.isPassenger() || !level.getEntitiesOfClass(Seat.class, new AABB(pos)).isEmpty()) return InteractionResult.PASS;
        if (level instanceof ServerLevel serverLevel) {
            float yRot = state.getValue(FACING).toYRot();
            Seat seat = new Seat(ModEntities.SEAT.get(), level);
            seat.snapTo(pos.getX() + 0.5, pos.getY() + height / 16, pos.getZ() + 0.5, yRot, 0);
            serverLevel.addFreshEntity(seat);
            player.startRiding(seat, true, true); // without the pause of 3 seconds after getting up
            if (hasBack) player.forceSetRotation(yRot, false, 0, false);
            level.playSound(null, pos, SoundEvents.CUSHION_SIT, SoundSource.BLOCKS);
        }
        return InteractionResult.SUCCESS;
    }

    /** Villagers go around it. Else they plan their way through the block and walk against it for hours. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    // ---------------- Colour ----------------
    /** The item keeps the colour of the block in this component; the default one makes crafted and collected items the same. */
    public static BlockItemStateProperties itemColor(DyeColor color) {
        return BlockItemStateProperties.EMPTY.with(COLOR, color);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        DyeColor dye = stack.get(DataComponents.DYE);
        if (dye == null || !state.hasProperty(COLOR) || state.getValue(COLOR) == dye || !player.mayBuild()) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, state.setValue(COLOR, dye));
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS);
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        ItemStack stack = super.getCloneItemStack(level, pos, state, includeData);
        if (state.hasProperty(COLOR)) stack.set(DataComponents.BLOCK_STATE, itemColor(state.getValue(COLOR)));
        return stack;
    }

    public static class BeanBag extends SeatBlock {
        public BeanBag(Properties properties, double height, double[]... northBoxes) {
            super(properties, height, true, northBoxes);
            registerDefaultState(defaultBlockState().setValue(COLOR, DyeColor.BROWN));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, COLOR); }
    }

    // ---------------- Rows ----------------
    public static class Bench extends SeatBlock {
        public static final EnumProperty<SeatShape> SHAPE = EnumProperty.create("shape", SeatShape.class, SeatShape.SINGLE, SeatShape.LEFT, SeatShape.RIGHT, SeatShape.MIDDLE);

        public Bench(Properties properties, double height, double[]... northBoxes) {
            super(properties, height, true, northBoxes);
            registerDefaultState(defaultBlockState().setValue(shape(), SeatShape.SINGLE));
        }

        protected EnumProperty<SeatShape> shape() { return SHAPE; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, shape()); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            BlockState state = super.getStateForPlacement(ctx);
            return state.setValue(shape(), findShape(state, ctx.getLevel(), ctx.getClickedPos()));
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos neighbourPos,
                                         BlockState neighbour, RandomSource random) {
            return side.getAxis().isHorizontal() ? state.setValue(shape(), findShape(state, level, pos)) : state;
        }

        protected SeatShape findShape(BlockState state, BlockGetter level, BlockPos pos) {
            boolean left = joins(state, level, pos, state.getValue(FACING).getCounterClockWise()), right = joins(state, level, pos, state.getValue(FACING).getClockWise());
            return left && right ? SeatShape.MIDDLE : left ? SeatShape.RIGHT : right ? SeatShape.LEFT : SeatShape.SINGLE;
        }

        /** The neighbour goes on in the same line, or it is a corner that ends here. */
        private boolean joins(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            BlockState other = level.getBlockState(pos.relative(side));
            if (!other.is(this)) return false;
            Direction front = other.getValue(FACING);
            Direction wall = switch (other.getValue(shape())) {
                case CORNER_LEFT -> front.getCounterClockWise();
                case CORNER_RIGHT -> front.getClockWise();
                default -> null;
            };
            return front == state.getValue(FACING) ? wall != side.getOpposite() : wall != null && front == side.getOpposite() && wall == state.getValue(FACING).getOpposite();
        }
    }

    /** Turns into a corner piece like stairs: when the sofa in front of it looks to the side. */
    public static class Sofa extends Bench {
        public static final EnumProperty<SeatShape> SHAPE = EnumProperty.create("shape", SeatShape.class);
        private static final double[] CORNER_BACK = {0, 5, 0, 5, 15, 16};

        private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

        public Sofa(Properties properties, double height, double[] seat, double[] back, double[] arm) {
            super(properties, height, seat, back);
            registerDefaultState(defaultBlockState().setValue(COLOR, DyeColor.BROWN));
            for (BlockState state : stateDefinition.getPossibleStates()) {
                double[] none = seat, left = none, right = none;
                switch (state.getValue(SHAPE)) {
                    case SINGLE -> { left = arm; right = mirrored(arm); }
                    case LEFT -> left = arm;
                    case RIGHT -> right = mirrored(arm);
                    case CORNER_LEFT -> left = CORNER_BACK;
                    case CORNER_RIGHT -> right = mirrored(CORNER_BACK);
                    default -> { }
                }
                shapes.put(state, rotated(state.getValue(FACING), seat, back, left, right));
            }
        }

        private static double[] mirrored(double[] b) { return new double[]{16 - b[3], b[1], b[2], 16 - b[0], b[4], b[5]}; }

        @Override
        protected EnumProperty<SeatShape> shape() { return SHAPE; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, SHAPE, COLOR); }

        @Override
        protected SeatShape findShape(BlockState state, BlockGetter level, BlockPos pos) {
            Direction facing = state.getValue(FACING);
            BlockState front = level.getBlockState(pos.relative(facing));
            if (front.is(this) && front.getValue(FACING) == facing.getClockWise()) return SeatShape.CORNER_LEFT;
            if (front.is(this) && front.getValue(FACING) == facing.getCounterClockWise()) return SeatShape.CORNER_RIGHT;
            return super.findShape(state, level, pos);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return shapes.get(state); }
    }
}
