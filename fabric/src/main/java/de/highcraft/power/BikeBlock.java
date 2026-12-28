package de.highcraft.power;

import de.highcraft.block.SeatBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Exercise bike with a dynamo: a seat, see {@link BikeBlockEntity}. */
public class BikeBlock extends SeatBlock implements EntityBlock {
    public BikeBlock(Properties properties, double height, double[]... northBoxes) {
        super(properties, height, true, northBoxes);
        registerDefaultState(defaultBlockState().setValue(PowerBlock.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, PowerBlock.LIT); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isPassenger() || player.isSecondaryUseActive()) return PowerBlock.use(level, pos, player);
        InteractionResult result = super.useWithoutItem(state, level, pos, player, hit);
        if (result.consumesAction() && !level.isClientSide()) player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.highcraft.power.pedal"));
        return result;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return PowerType.EXERCISE_BIKE.create(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) { return PowerBlock.ticker(level); }
}
