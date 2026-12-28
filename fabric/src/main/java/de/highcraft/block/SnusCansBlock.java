package de.highcraft.block;

import de.highcraft.block.entity.SnusCansBlockEntity;
import de.highcraft.block.entity.SnusCansBlockEntity.Placed;
import de.highcraft.item.BottleItem;
import de.highcraft.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Snus cans, rolls and bottles standing around: as many in one block as fit, each where the player put it, and only they themselves can be hit.
 * There is no item for it, the cans, rolls and bottles place it ({@link #place}).
 */
public class SnusCansBlock extends BaseEntityBlock {
    private static final VoxelShape UNKNOWN = Block.box(5.5, 0, 5.5, 10.5, SnusCansBlockEntity.CAN_HEIGHT, 10.5);

    public SnusCansBlock(Properties properties) { super(properties); }

    // ---------------- Putting down ----------------
    /** {@code useOn} of can, roll and bottle. Only while sneaking, a normal right-click takes a pouch, opens the roll or drinks. */
    public static InteractionResult place(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !ctx.isSecondaryUseActive()) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Vec3 at = ctx.getClickLocation();
        double x = at.x, z = at.z;
        boolean onTop = false;
        if (level.getBlockEntity(pos) instanceof SnusCansBlockEntity cans) {
            Placed clicked = cans.at(at);
            if (clicked == null) return InteractionResult.FAIL;
            Direction face = ctx.getClickedFace();
            onTop = face.getAxis() == Direction.Axis.Y && !(clicked.stack().getItem() instanceof BottleItem) && !(ctx.getItemInHand().getItem() instanceof BottleItem); // no towers of bottles
            // on top of it or right beside it, which can be in the next block
            double apart = (SnusCansBlockEntity.widthOf(clicked.stack()) + SnusCansBlockEntity.widthOf(ctx.getItemInHand())) / 2;
            x = pos.getX() + (clicked.x() + face.getStepX() * apart) / 16;
            z = pos.getZ() + (clicked.z() + face.getStepZ() * apart) / 16;
            pos = BlockPos.containing(x, pos.getY(), z);
        } else {
            BlockPlaceContext place = new BlockPlaceContext(ctx);
            if (!place.replacingClickedOnBlock() && ctx.getClickedFace() != Direction.UP) return InteractionResult.FAIL;
            pos = place.getClickedPos();
        }
        ItemStack stack = ctx.getItemInHand();
        BlockState state = ModBlocks.SNUS_CANS.get().defaultBlockState(), old = level.getBlockState(pos);
        boolean there = level.getBlockEntity(pos) instanceof SnusCansBlockEntity;
        if (!there && !(old.canBeReplaced() && old.getFluidState().isEmpty() && state.canSurvive(level, pos))) return InteractionResult.FAIL;
        SnusCansBlockEntity cans = there ? (SnusCansBlockEntity) level.getBlockEntity(pos) : new SnusCansBlockEntity(pos, state);
        Placed placed = cans.fit(stack, (x - pos.getX()) * 16, (z - pos.getZ()) * 16, Mth.wrapDegrees(180 - player.getYRot()), onTop);
        if (placed == null) return InteractionResult.FAIL;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        BlockPos target = pos;
        if (!there) level.setBlock(pos, state, Block.UPDATE_ALL);
        if (!(level.getBlockEntity(pos) instanceof SnusCansBlockEntity saved)) return InteractionResult.FAIL;
        saved.add(placed);
        boolean glass = stack.getItem() instanceof BottleItem;
        stack.consume(1, player);
        if (glass) Blocks.GLASS.defaultBlockState().getSounds(level).placeSound().ifPresent(sound -> level.playSound(null, target, sound.value(), SoundSource.BLOCKS, 0.6f, 1.2f));
        else level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 0.8f);
        return InteractionResult.SUCCESS;
    }

    // ---------------- Taking away ----------------
    /** An empty hand takes the one it points at. Breaking the block drops all of them. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof SnusCansBlockEntity cans)) return InteractionResult.PASS;
        Placed placed = cans.at(hit.getLocation());
        if (placed == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        cans.remove(placed);
        player.setItemInHand(InteractionHand.MAIN_HAND, placed.stack());
        if (cans.placed().isEmpty()) level.removeBlock(pos, false);
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8f, 0.9f);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) { return canSupportRigidBlock(level, pos.below()); }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos otherPos, BlockState other, RandomSource random) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, side, otherPos, other, random);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean withData) {
        return level.getBlockEntity(pos) instanceof SnusCansBlockEntity cans && !cans.placed().isEmpty() ? cans.placed().getFirst().stack().copy() : ItemStack.EMPTY;
    }

    // ---------------- Shape ----------------
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return level.getBlockEntity(pos) instanceof SnusCansBlockEntity cans && !cans.placed().isEmpty() ? cans.shape() : UNKNOWN;
    }

    /** Drawn by SnusCansRenderer. */
    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SnusCansBlockEntity(pos, state); }
}
