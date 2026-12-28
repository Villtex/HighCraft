package de.highcraft.power;

import de.highcraft.block.LabDecorBlock;
import de.highcraft.block.MachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Generator, biogas tank, lightning catcher and fuse box. LIT: it runs, or the switch is on. */
public class PowerBlock extends LabDecorBlock implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    protected final PowerType type;

    public PowerBlock(Properties properties, PowerType type, double[]... northBoxes) {
        super(properties, type == PowerType.FUSE_BOX, northBoxes);
        this.type = type;
        if (stateDefinition.getProperties().contains(LIT)) registerDefaultState(defaultBlockState().setValue(LIT, type == PowerType.FUSE_BOX));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT); }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return type.geo ? RenderShape.INVISIBLE : super.getRenderShape(state); }

    /** Villagers go around it, see SeatBlock. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return type.create(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) { return ticker(level); }

    @Nullable
    public static <T extends BlockEntity> BlockEntityTicker<T> ticker(Level level) {
        return level.isClientSide() ? null : (l, p, s, be) -> { if (be instanceof PowerBlockEntity power) power.serverTick(); };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) { return use(level, pos, player); }

    /** Opens the screen, or tells in the action bar how it is going. */
    static InteractionResult use(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof PowerBlockEntity be) {
            if (be.powerType().hasMenu()) server.openMenu(PowerMenu.provider(be));
            else player.sendOverlayMessage(be.status());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        switch (type) {
            case GENERATOR -> {
                Vec3 pipe = MachineBlock.onModel(state, pos, 13.5, 17.5, 12);
                level.addParticle(ParticleTypes.LARGE_SMOKE, pipe.x, pipe.y, pipe.z, 0, 0.04, 0);
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, pipe.x, pipe.y, pipe.z, 0, 0.03, 0);
                if (random.nextInt(4) == 0) MachineBlock.hum(level, pos, SoundEvents.MINECART_RIDING, 0.12f, random);
            }
            case BIOGAS_TANK -> {
                if (random.nextInt(8) == 0) MachineBlock.hum(level, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.6f, random);
            }
            case LIGHTNING_CATCHER -> {
                if (random.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.6 + random.nextDouble() * 1.4, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.02, 0);
                }
            }
            default -> { }
        }
    }

    /** Lies flat on the ground; panels side by side lose the frame between them. */
    public static class Solar extends PowerBlock {
        public static final BooleanProperty NORTH = BlockStateProperties.NORTH, EAST = BlockStateProperties.EAST, SOUTH = BlockStateProperties.SOUTH, WEST = BlockStateProperties.WEST;

        public Solar(Properties properties) {
            super(properties, PowerType.SOLAR_PANEL, new double[]{0, 0, 0, 16, 3, 16});
            registerDefaultState(defaultBlockState().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, NORTH, EAST, SOUTH, WEST); }

        private static BooleanProperty side(Direction d) {
            return switch (d) { case NORTH -> NORTH; case EAST -> EAST; case SOUTH -> SOUTH; default -> WEST; };
        }

        /** All look the same way, the frame does not turn. */
        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            BlockState state = defaultBlockState();
            for (var d : Direction.Plane.HORIZONTAL) state = state.setValue(side(d), ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d)).is(this));
            return state;
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                         Direction side, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
            return side.getAxis().isHorizontal() ? state.setValue(side(side), neighbour.is(this)) : state;
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            BlockState out = state;
            for (var d : Direction.Plane.HORIZONTAL) out = out.setValue(side(rotation.rotate(d)), state.getValue(side(d)));
            return out;
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            BlockState out = state;
            for (var d : Direction.Plane.HORIZONTAL) out = out.setValue(side(mirror.mirror(d)), state.getValue(side(d)));
            return out;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}
    }
}
