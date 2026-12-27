package de.highcraft.block;

import com.mojang.serialization.MapCodec;
import de.highcraft.block.entity.GrowTentBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Grow tent, two blocks tall. The lower half owns the block entity and draws the whole model; the upper half passes clicks,
 * hoppers, cables and comparators on to it.
 * <p>
 * Tents placed before 1.3.0 are only one block tall. They keep working and get their upper half as soon as there is air above
 * (see {@link GrowTentBlockEntity}), which is why a lower half without an upper one is allowed.
 */
public class GrowTentBlock extends MachineBlock {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final MapCodec<GrowTentBlock> CODEC = simpleCodec(GrowTentBlock::new);

    public GrowTentBlock(Properties properties) {
        super(properties, MachineType.GROW_TENT);
        registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HALF);
    }

    public static boolean isUpper(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    /** Position of the lower half. */
    public static BlockPos basePos(BlockState state, BlockPos pos) {
        return isUpper(state) ? pos.below() : pos;
    }

    /** Whether the lower half at {@code pos} has its upper half. */
    public static boolean hasUpper(BlockGetter level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        return above.getBlock() instanceof GrowTentBlock && isUpper(above);
    }

    @Nullable
    public static GrowTentBlockEntity tentAt(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(basePos(state, pos)) instanceof GrowTentBlockEntity tent ? tent : null;
    }

    // ---------------- Placing and breaking ----------------

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos above = ctx.getClickedPos().above();
        if (above.getY() >= ctx.getLevel().getMaxBuildHeight() || !ctx.getLevel().getBlockState(above).canBeReplaced(ctx)) return null;
        return super.getStateForPlacement(ctx);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        placeUpper(level, pos, state);
    }

    public static void placeUpper(Level level, BlockPos pos, BlockState lower) {
        level.setBlock(pos.above(), lower.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && isUpper(state) && level.getBlockState(pos.below()).is(this)) {
            // Breaking the top breaks the tent; the drops come from the lower half
            level.destroyBlock(pos.below(), !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        if (newState.is(this)) return;
        level.invalidateCapabilities(pos);
        if (isUpper(state)) {
            BlockState below = level.getBlockState(pos.below());
            if (below.is(this) && !isUpper(below)) level.destroyBlock(pos.below(), true); // e.g. explosions
        } else if (hasUpper(level, pos)) {
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 35);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!oldState.is(this)) level.invalidateCapabilities(pos);
    }

    // ---------------- The upper half stands for the lower one ----------------

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? null : super.newBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return super.useWithoutItem(state, level, basePos(state, pos), player, hit);
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return super.getAnalogOutputSignal(state, level, basePos(state, pos));
    }
}
