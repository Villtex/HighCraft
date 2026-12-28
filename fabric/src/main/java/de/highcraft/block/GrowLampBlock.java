package de.highcraft.block;

import de.highcraft.block.entity.MachineEnergyStorage;
import de.highcraft.geo.GeoMachine;
import de.highcraft.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;

/**
 * Grow lamp (full-spectrum LED). Other than in 1.21.1 it needs power ({@link GrowLampBlockEntity#USE} FE per tick). Then it emits light level 15 and speeds up crops in a
 * 5x5 area up to 5 blocks below. Also counts as "plenty of light" for harvest quality.
 */
public class GrowLampBlock extends BaseEntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 11.5, 1, 15, 14, 15), Block.box(5, 14, 6, 11, 16, 10));

    private static final DustParticleOptions LAMP_DUST = new DustParticleOptions(net.minecraft.util.ARGB.colorFromFloat(1f, 0.85f, 0.35f, 1.0f) & 0xFFFFFF, 0.5f);

    public GrowLampBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(LIT); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GrowLampBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.GROW_LAMP.get(), (l, p, s, be) -> be.serverTick((ServerLevel) l));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT) && random.nextInt(5) == 0) {
            level.addParticle(LAMP_DUST,
                    pos.getX() + 0.15 + random.nextDouble() * 0.7, pos.getY() + 0.7, pos.getZ() + 0.15 + random.nextDouble() * 0.7, 0, -0.02, 0);
        }
    }

    public static class GrowLampBlockEntity extends BlockEntity implements GeoMachine {
        public static final int USE = 5;
        private static final int CAPACITY = 1000, START = 20 * USE;

        private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, 400, () -> { if (getLevel() != null) getLevel().blockEntityChanged(getBlockPos()); });
        private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

        public GrowLampBlockEntity(BlockPos pos, BlockState state) {
            super(ModBlockEntities.GROW_LAMP.get(), pos, state);
        }

        @Override
        public boolean isRunning() { return getBlockState().getValue(LIT); }

        public MachineEnergyStorage energyStorage() { return energy; }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            out.putInt("Energy", (int) energy.amount);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            energy.setStored(in.getIntOr("Energy", 0));
        }

        /** Nothing moves. */
        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }

        public void serverTick(ServerLevel level) {
            // comes on with a second of reserve, or it would flicker when there is too little power
            boolean lit = getBlockState().getValue(LIT), on = energy.amount >= (lit ? USE : START) && energy.consume(USE);
            if (on != lit) level.setBlockAndUpdate(worldPosition, getBlockState().setValue(LIT, on));
            if (!on) return;
            if (level.getGameTime() % 20 != (worldPosition.asLong() & 15)) return;
            RandomSource random = level.getRandom();
            for (int i = 0; i < 4; i++) {
                BlockPos p = worldPosition.offset(random.nextInt(5) - 2, -1 - random.nextInt(5), random.nextInt(5) - 2);
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof BonemealableBlock && s.isRandomlyTicking() && random.nextFloat() < 0.5f) {
                    s.randomTick(level, p, random);
                }
            }
        }
    }
}
