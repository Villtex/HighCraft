package de.highcraft.block;

import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Empty climbing frame, only in the Fabric version. {@link HopCropBlock} grows up into it; both can be climbed like a ladder. */
public class HopTrellisBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);

    public HopTrellisBlock(Properties properties) { super(properties); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) || below.is(ModBlocks.HOP_CROP.get()) || below.getBlock() instanceof FarmlandBlock || below.isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess tickAccess, BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, tickAccess, pos, dir, neighborPos, neighbor, random);
    }

    /** Another trellis goes on top. A rhizome takes the place of a trellis on farmland, which comes back: the foot of the plant has a pole of its own. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ModItems.HOP_TRELLIS.get())) return stack(stack, level, pos, player);
        BlockState hops = ModBlocks.HOP_CROP.get().defaultBlockState();
        if (!stack.is(ModItems.HOP_RHIZOME.get()) || !hops.canSurvive(level, pos)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide()) {
            level.setBlock(pos, hops, 3);
            level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1, 1);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
                ItemStack back = new ItemStack(this);
                if (!player.getInventory().add(back)) player.drop(back, false, Prediction.SERVER_ONLY);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Puts a trellis on top of the plant or the trellises at this place. */
    static InteractionResult stack(ItemStack stack, Level level, BlockPos pos, Player player) {
        BlockPos.MutableBlockPos top = pos.mutable();
        while (level.getBlockState(top).is(ModBlocks.HOP_TRELLIS.get()) || level.getBlockState(top).is(ModBlocks.HOP_CROP.get())) top.move(Direction.UP);
        if (!level.getBlockState(top).canBeReplaced() || !level.getFluidState(top).isEmpty() || level.isOutsideBuildHeight(top)) return InteractionResult.FAIL;
        if (level instanceof ServerLevel server) {
            if (!player.mayInteract(server, top)) return InteractionResult.FAIL;
            level.setBlock(top, ModBlocks.HOP_TRELLIS.get().defaultBlockState(), 3);
            level.getBlockState(top).getSounds(level).placeSound().ifPresent(sound -> level.playSound(null, top, sound.value(), SoundSource.BLOCKS, 1, 0.9f));
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}
