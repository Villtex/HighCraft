package de.highcraft.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Thin cable that lies on a floor, a wall or a ceiling (FACE points to it) and joins its neighbours by itself, also up a wall in the same corner and around
 * an edge. The four ARMS go along that surface, in the order of {@link #arm}.
 */
public class PowerCableBlock extends Block {
    public enum Arm implements StringRepresentable {
        NONE("none"),
        /** To the edge of the block. */
        SIDE("side"),
        /** To the edge and on along the wall there. */
        UP("up");

        private final String name;

        Arm(String name) { this.name = name; }

        @Override
        public String getSerializedName() { return name; }
    }

    /** What the cable at one place reaches, and the side of it where it arrives. */
    public record Target(BlockPos pos, Direction side) {}

    public static final EnumProperty<Direction> FACE = BlockStateProperties.FACING;
    public static final List<EnumProperty<Arm>> ARMS = List.of(EnumProperty.create("arm_a", Arm.class), EnumProperty.create("arm_b", Arm.class),
            EnumProperty.create("arm_c", Arm.class), EnumProperty.create("arm_d", Arm.class));
    private static final Direction[][] ALONG = new Direction[6][];

    static {
        for (Direction face : Direction.values()) {
            List<Direction> along = new ArrayList<>();
            for (Direction d : Direction.values()) if (d.getAxis() != face.getAxis()) along.add(d);
            ALONG[face.ordinal()] = along.toArray(Direction[]::new);
        }
    }

    private final VoxelShape[] shapes = new VoxelShape[6 * 81];

    public PowerCableBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(FACE, Direction.DOWN);
        for (EnumProperty<Arm> arm : ARMS) state = state.setValue(arm, Arm.NONE);
        registerDefaultState(state);
    }

    /** Direction of arm i of a cable that lies on this face: down, up, north, south, west, east without the axis of the face. */
    public static Direction arm(Direction face, int i) { return ALONG[face.ordinal()][i]; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE);
        ARMS.forEach(builder::add);
    }

    // ---------------- Joining ----------------
    private static boolean isCable(BlockState state, Direction face) { return state.getBlock() instanceof PowerCableBlock && state.getValue(FACE) == face; }

    /** Finds the arm in one direction and adds to targets what it reaches. */
    private static Arm look(LevelReader level, BlockPos pos, Direction face, Direction d, @Nullable List<Target> targets) {
        Arm arm = Arm.NONE;
        BlockPos next = pos.relative(d);
        if (!level.hasChunkAt(next)) return arm;
        BlockState state = level.getBlockState(next);
        if (isCable(state, face) || isCable(state, d) || !(state.getBlock() instanceof PowerCableBlock) && PowerGrid.isDevice(level, next, state, d.getOpposite())) {
            arm = Arm.SIDE;
            if (targets != null) targets.add(new Target(next, d.getOpposite()));
        }
        BlockPos around = next.relative(face);
        if (level.hasChunkAt(around) && isCable(level.getBlockState(around), d.getOpposite()) && !state.isFaceSturdy(level, next, d.getOpposite())) {
            arm = Arm.SIDE;
            if (targets != null) targets.add(new Target(around, d.getOpposite()));
        }
        BlockPos above = pos.relative(face.getOpposite());
        if (isCable(level.getBlockState(above), d)) {
            arm = Arm.UP;
            if (targets != null) targets.add(new Target(above, face));
        }
        return arm;
    }

    /** Everything the cable at pos is joined to. */
    static List<Target> targets(LevelReader level, BlockPos pos, BlockState state) {
        Direction face = state.getValue(FACE);
        List<Target> out = new ArrayList<>();
        for (int i = 0; i < 4; i++) look(level, pos, face, arm(face, i), out);
        BlockPos below = pos.relative(face);
        if (level.hasChunkAt(below) && PowerGrid.isDevice(level, below, level.getBlockState(below), face.getOpposite())) out.add(new Target(below, face.getOpposite()));
        return out;
    }

    private static BlockState joined(LevelReader level, BlockPos pos, BlockState state) {
        Direction face = state.getValue(FACE);
        for (int i = 0; i < 4; i++) state = state.setValue(ARMS.get(i), look(level, pos, face, arm(face, i), null));
        return state;
    }

    /** Cables around an edge or a corner are no neighbours of this block, so vanilla does not tell them. */
    private static void tellDiagonal(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (p.distManhattan(pos) != 2 || !level.hasChunkAt(p)) continue;
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof PowerCableBlock) level.setBlock(p, joined(level, p, state), UPDATE_CLIENTS);
        }
    }

    // ---------------- Placing ----------------
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        for (Direction face : ctx.getNearestLookingDirections()) {
            BlockState state = defaultBlockState().setValue(FACE, face);
            if (state.canSurvive(ctx.getLevel(), ctx.getClickedPos())) return joined(ctx.getLevel(), ctx.getClickedPos(), state);
        }
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction face = state.getValue(FACE);
        BlockPos on = pos.relative(face);
        return canSupportCenter(level, on, face.getOpposite()) || PowerGrid.isDevice(level, on, level.getBlockState(on), face.getOpposite());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos neighbourPos,
                                     BlockState neighbour, RandomSource random) {
        return side == state.getValue(FACE) && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : joined(level, pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (oldState.is(this) && oldState.getValue(FACE) == state.getValue(FACE) || !(level instanceof ServerLevel server)) return;
        tellDiagonal(level, pos);
        PowerGrid.of(server).invalidate();
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        tellDiagonal(level, pos);
        PowerGrid.of(level).invalidate();
    }

    // ---------------- Shape ----------------
    /** A box on the face: from..to along d, half as wide as given, h high. */
    private static VoxelShape strip(Direction face, @Nullable Direction d, double half, double h) {
        double[] min = {8 - half, 8 - half, 8 - half}, max = {8 + half, 8 + half, 8 + half};
        int f = face.getAxis().ordinal();
        boolean low = face.getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        min[f] = low ? 0 : 16 - h;
        max[f] = low ? h : 16;
        if (d != null) {
            if (d.getAxisDirection() == Direction.AxisDirection.NEGATIVE) min[d.getAxis().ordinal()] = 0;
            else max[d.getAxis().ordinal()] = 16;
        }
        return box(min[0], min[1], min[2], max[0], max[1], max[2]);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction face = state.getValue(FACE);
        int index = face.ordinal();
        for (EnumProperty<Arm> arm : ARMS) index = index * 3 + state.getValue(arm).ordinal();
        VoxelShape shape = shapes[index];
        if (shape == null) {
            shape = strip(face, null, 2.5, 3);
            for (int i = 0; i < 4; i++) {
                Arm arm = state.getValue(ARMS.get(i));
                if (arm != Arm.NONE) shape = Shapes.or(shape, strip(face, arm(face, i), 1.5, 2));
                if (arm == Arm.UP) shape = Shapes.or(shape, strip(arm(face, i), face, 1.5, 2), strip(arm(face, i), face.getOpposite(), 1.5, 2));
            }
            shapes[index] = shape;
        }
        return shape;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return Shapes.empty(); }

    // ---------------- Turning (structures) ----------------
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) { return turned(state, rotation::rotate); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return turned(state, mirror::mirror); }

    private static BlockState turned(BlockState state, java.util.function.UnaryOperator<Direction> turn) {
        Direction face = state.getValue(FACE), newFace = turn.apply(face);
        BlockState out = state.setValue(FACE, newFace);
        for (int i = 0; i < 4; i++) {
            Direction to = turn.apply(arm(face, i));
            for (int k = 0; k < 4; k++) if (arm(newFace, k) == to) out = out.setValue(ARMS.get(k), state.getValue(ARMS.get(i)));
        }
        return out;
    }
}
