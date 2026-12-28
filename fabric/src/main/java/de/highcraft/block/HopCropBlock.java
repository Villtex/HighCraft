package de.highcraft.block;

import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Hops, only in the Fabric version. The foot stands on farmland with a pole of its own. Once it is big enough it climbs into a {@link HopTrellisBlock}
 * above, and from there into the next one. Every block of the plant ripens and is picked by itself (right-click).
 */
public class HopCropBlock extends HighCropBlock {
    /** Further up on a trellis; false: the foot of the plant. */
    public static final BooleanProperty CLIMBING = BooleanProperty.create("climbing");
    /** How high a plant gets, in blocks. */
    public static final int MAX_HEIGHT = 8;
    private static final int CLIMB_AGE = 5;
    private static final VoxelShape ON_TRELLIS = Block.box(2, 0, 2, 14, 16, 14);

    public HopCropBlock(Properties properties) {
        super(properties, () -> ModItems.HOP_RHIZOME.get());
        registerDefaultState(defaultBlockState().setValue(CLIMBING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CLIMBING);
    }

    @Override
    protected int getRegrowAge() { return 4; }

    @Override
    protected List<ItemStack> getHarvestDrops(BlockState state, RandomSource random) {
        return List.of(new ItemStack(ModItems.HOPS.get(), 2 + random.nextInt(3)));
    }

    /** Soil and water of the foot count for the whole plant. */
    @Override
    public BlockPos rootPos(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos root = pos;
        while (state.is(this) && state.getValue(CLIMBING) && pos.getY() - root.getY() < MAX_HEIGHT) {
            root = root.below();
            state = level.getBlockState(root);
        }
        return root;
    }

    /** A ripe plant can still climb when a trellis is added later. */
    @Override
    protected boolean isRandomlyTicking(BlockState state) { return true; }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        BlockState now = level.getBlockState(pos);
        if (now.is(this) && getAge(now) >= CLIMB_AGE && random.nextInt(4) == 0) climb(now, level, pos);
    }

    private void climb(BlockState state, ServerLevel level, BlockPos pos) {
        BlockPos above = pos.above();
        if (!level.getBlockState(above).is(ModBlocks.HOP_TRELLIS.get()) || above.getY() - rootPos(level, pos, state).getY() >= MAX_HEIGHT) return;
        level.setBlock(above, defaultBlockState().setValue(CLIMBING, true).setValue(FERTILIZED, state.getValue(FERTILIZED)), 3);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(CLIMBING) ? level.getBlockState(pos.below()).is(this) : super.canSurvive(state, level, pos);
    }

    /** Cut off from its root the bine is gone, the trellis stays if something still holds it. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess tickAccess, BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (state.getValue(CLIMBING) && !canSurvive(state, level, pos)) {
            BlockState trellis = ModBlocks.HOP_TRELLIS.get().defaultBlockState();
            if (trellis.canSurvive(level, pos)) return trellis;
        }
        return super.updateShape(state, level, tickAccess, pos, dir, neighborPos, neighbor, random);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ModItems.HOP_TRELLIS.get())) return HopTrellisBlock.stack(stack, level, pos, player);
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(CLIMBING) ? ON_TRELLIS : super.getShape(state, level, pos, context);
    }
}
