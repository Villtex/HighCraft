package de.highcraft.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Breeding station: a greenhouse of 3x3 blocks, two high, placed and broken as one. The block in the middle of the floor ({@link #CENTRE}) has the block entity,
 * draws the model and drops the item; all others forward clicks, comparators, hoppers and pipes (see ModCapabilities) to it.
 */
public class BreedingStationBlock extends MachineBlock {
    /** x + 3 z + 9 y, seen from the front: x from left to right on the model, z from the front to the back. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 17);
    public static final int CENTRE = 4;
    private static final int PARTS = 18, FRONT = 1;
    private static final VoxelShape ROOF = Block.box(0, 0, 0, 16, 10, 16), RIDGE = Block.box(0, 0, 0, 16, 14, 16);

    public BreedingStationBlock(Properties properties) {
        super(properties, MachineType.BREEDING_STATION);
        registerDefaultState(defaultBlockState().setValue(PART, CENTRE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    /** Position of a part, from that of the centre. */
    private static BlockPos at(BlockPos centre, Direction facing, int part) {
        int x = part % 3 - 1, z = part / 3 % 3 - 1;
        for (Direction d = Direction.NORTH; d != facing; d = d.getClockWise()) {
            int old = x;
            x = -z;
            z = old;
        }
        return centre.offset(x, part / 9, z);
    }

    /** Where the block entity is, from any part. */
    public static BlockPos centre(BlockState state, BlockPos pos) {
        return pos.subtract(at(BlockPos.ZERO, state.getValue(FACING), state.getValue(PART)));
    }

    /** Sets all 18 blocks. */
    public static void build(Level level, BlockPos centre, BlockState state) {
        for (int part = 0; part < PARTS; part++) level.setBlock(at(centre, state.getValue(FACING), part), state.setValue(PART, part), Block.UPDATE_ALL);
    }

    // ---------------- Placement & removal ----------------

    /** The clicked block becomes the middle of the front, the rest lies behind it. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockState state = super.getStateForPlacement(ctx).setValue(PART, FRONT);
        BlockPos centre = centre(state, ctx.getClickedPos());
        for (int part = 0; part < PARTS; part++) {
            BlockPos pos = at(centre, state.getValue(FACING), part);
            BlockState there = state.setValue(PART, part);
            if (level.isInsideBuildHeight(pos.getY()) && level.getWorldBorder().isWithinBounds(pos) && level.getBlockState(pos).canBeReplaced(ctx)
                    && level.isUnobstructed(there, pos, CollisionContext.empty())) continue;
            if (!level.isClientSide() && ctx.getPlayer() != null) ctx.getPlayer().sendOverlayMessage(Component.translatable("message.highcraft.breeding_station.room").withStyle(ChatFormatting.RED));
            return null;
        }
        return state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        build(level, centre(state, pos), state);
    }

    /** A part goes when one next to it is gone, so all of them follow each other. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        BlockPos centre = centre(state, pos);
        for (int part = 0; part < PARTS; part++) {
            if (!at(centre, state.getValue(FACING), part).equals(neighborPos)) continue;
            boolean there = neighbor.is(this) && neighbor.getValue(PART) == part && neighbor.getValue(FACING) == state.getValue(FACING);
            return there ? state : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, dir, neighborPos, neighbor, random);
    }

    /** Creative: the centre would drop the item when it follows. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos centre = centre(state, pos);
        if (!level.isClientSide() && player.preventsBlockDrops() && !centre.equals(pos) && level.getBlockState(centre).is(this)) {
            level.setBlock(centre, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int part = state.getValue(PART);
        return part < 9 ? Shapes.block() : part % 3 == 1 ? RIDGE : ROOF;
    }

    // ---------------- All parts forward to the centre ----------------

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == CENTRE ? super.newBlockEntity(pos, state) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return super.useWithoutItem(state, level, centre(state, pos), player, hit);
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return super.getAnalogOutputSignal(state, level, centre(state, pos), direction);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) == CENTRE) super.animateTick(state, level, pos, random);
    }
}
