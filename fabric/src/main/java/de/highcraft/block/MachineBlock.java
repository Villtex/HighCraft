package de.highcraft.block;

import de.highcraft.block.entity.AbstractMachineBlockEntity;
import de.highcraft.block.entity.BreedingStationBlockEntity;
import de.highcraft.block.entity.GrowTentBlockEntity;
import de.highcraft.block.entity.ProcessingMachineBlockEntity;
import de.highcraft.config.HighCraftConfig;
import de.highcraft.registry.ModBlockEntities;
import de.highcraft.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Block of all GUI machines (grinder, extractor, chemistry lab, press, grow tent). */
public class MachineBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final MachineType machine;
    private final VoxelShape shape;

    public MachineBlock(Properties properties, MachineType machine) {
        super(properties);
        this.machine = machine;
        this.shape = switch (machine) {
            case GRINDER -> Shapes.or(Block.box(0.5, 0, 0.5, 15.5, 7, 15.5), Block.box(2, 7, 2.5, 14, 16, 14.5));
            case EXTRACTOR -> Shapes.or(Block.box(1, 0, 1, 15, 5, 15), Block.box(2, 5, 2, 14, 15, 14));
            case LAB -> Shapes.or(Block.box(0, 0, 0, 16, 10, 16), Block.box(1, 10, 1, 15, 16, 16));
            case PRESS -> Shapes.or(Block.box(0.5, 0, 0.5, 15.5, 5, 15.5), Block.box(1, 5, 1, 15, 16, 15));
            case REACTOR -> Shapes.or(Block.box(0.5, 0, 0.5, 15.5, 1.5, 15.5), Block.box(1.5, 1.5, 1.5, 14.5, 12, 14.5), Block.box(4, 12, 4, 12, 16, 12));
            case CRYSTALLIZER -> Block.box(0.5, 0, 0.5, 15.5, 11, 15.5);
            case PILL_PRESS -> Shapes.or(Block.box(1, 0, 1, 15, 14, 15), Block.box(5.5, 14, 5.5, 10.5, 16, 10.5));
            case ROSIN_PRESS -> Shapes.or(Block.box(0.5, 0, 0.5, 15.5, 4, 15.5), Block.box(0.75, 4, 5, 15.25, 16, 13));
            case BREW_KETTLE -> Shapes.or(Block.box(1, 0, 1, 15, 4, 15), Block.box(1.5, 4, 1.5, 14.5, 14, 14.5));
            case VAT -> Shapes.or(Block.box(2.5, 0, 2.5, 13.5, 4.75, 13.5), Block.box(2, 4.75, 2, 14, 13, 14), Block.box(7, 13, 7, 9, 16, 9));
            case STILL -> Shapes.or(Block.box(0.5, 0, 1, 15.5, 1, 15.5), Block.box(1, 1, 4, 10, 10.75, 13), Block.box(9.5, 1, 6.5, 15.5, 11.5, 12.5), Block.box(3.5, 10.75, 6.5, 13.5, 15.5, 10.5));
            case CASK -> Block.box(1.5, 0, 1.25, 14.5, 15.5, 15);
            case GROW_TENT, BREEDING_STATION -> Shapes.block();
        };
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public MachineType machine() { return machine; }


    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** Villagers go around it. Vanilla takes every block that is not a full cube for passable, then they walk against it for hours. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shape;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE; // GeckoLib model, see client.geo
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return switch (machine) {
            case GRINDER -> new ProcessingMachineBlockEntity(ModBlockEntities.GRINDER.get(), pos, state, machine);
            case EXTRACTOR -> new ProcessingMachineBlockEntity(ModBlockEntities.EXTRACTOR.get(), pos, state, machine);
            case LAB -> new ProcessingMachineBlockEntity(ModBlockEntities.LAB_STATION.get(), pos, state, machine);
            case PRESS -> new ProcessingMachineBlockEntity(ModBlockEntities.PRESS.get(), pos, state, machine);
            case REACTOR -> new ProcessingMachineBlockEntity(ModBlockEntities.CHEMICAL_REACTOR.get(), pos, state, machine);
            case CRYSTALLIZER -> new ProcessingMachineBlockEntity(ModBlockEntities.CRYSTALLIZER.get(), pos, state, machine);
            case PILL_PRESS -> new ProcessingMachineBlockEntity(ModBlockEntities.PILL_PRESS.get(), pos, state, machine);
            case ROSIN_PRESS -> new ProcessingMachineBlockEntity(ModBlockEntities.ROSIN_PRESS.get(), pos, state, machine);
            case BREW_KETTLE -> new ProcessingMachineBlockEntity(ModBlockEntities.BREW_KETTLE.get(), pos, state, machine);
            case VAT -> new ProcessingMachineBlockEntity(ModBlockEntities.FERMENTATION_VAT.get(), pos, state, machine);
            case STILL -> new ProcessingMachineBlockEntity(ModBlockEntities.POT_STILL.get(), pos, state, machine);
            case CASK -> new ProcessingMachineBlockEntity(ModBlockEntities.OAK_CASK.get(), pos, state, machine);
            case BREEDING_STATION -> new BreedingStationBlockEntity(pos, state);
            case GROW_TENT -> new GrowTentBlockEntity(pos, state);
        };
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof AbstractMachineBlockEntity machineBe) machineBe.serverTick();
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof AbstractMachineBlockEntity be) {
            sp.openMenu(be);
        }
        return InteractionResult.SUCCESS;
    }

    /** The contents drop in the block entity, here only the comparators hear of it. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction direction) {
        if (level.getBlockEntity(pos) instanceof AbstractMachineBlockEntity be) {
            return AbstractContainerMenu.getRedstoneSignalFromContainer(be.inventory());
        }
        return 0;
    }

    /** Position on the model (pixels, front = north) in the world. */
    public static Vec3 onModel(BlockState state, BlockPos pos, double x, double y, double z) {
        for (Direction d = Direction.NORTH; d != state.getValue(FACING); d = d.getClockWise()) {
            double nx = 16 - z;
            z = x;
            x = nx;
        }
        return new Vec3(pos.getX() + x / 16, pos.getY() + y / 16, pos.getZ() + z / 16);
    }

    private static void particle(Level level, ParticleOptions type, Vec3 at, RandomSource random, double spread, double speedY) {
        level.addParticle(type, at.x + random.nextGaussian() * spread, at.y, at.z + random.nextGaussian() * spread, 0, speedY, 0);
    }

    /** Client side machine sound, volume from the client config. */
    public static void hum(Level level, BlockPos pos, SoundEvent sound, float volume, RandomSource random) {
        float v = volume * HighCraftConfig.MACHINE_VOLUME.get().floatValue();
        if (v > 0) level.playLocalSound(pos, sound, SoundSource.BLOCKS, v, 0.95f + random.nextFloat() * 0.1f, false);
    }

    /** Smoke, steam and sounds - flames and bubbles are part of the animated models. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
        switch (machine) {
            case GRINDER -> {
                if (random.nextInt(3) == 0) particle(level, ParticleTypes.WHITE_ASH, onModel(state, pos, 8, 4, 0), random, 0.12, 0.02);
                if (random.nextInt(10) == 0) hum(level, pos, ModSounds.GRINDER.get(), 0.45f, random);
            }
            case EXTRACTOR -> {
                if (random.nextInt(4) == 0) particle(level, ParticleTypes.WHITE_SMOKE, onModel(state, pos, 13, 9, 3), random, 0.01, 0.01);
                if (random.nextInt(12) == 0) hum(level, pos, ModSounds.EXTRACTOR.get(), 0.45f, random);
            }
            case LAB -> {
                if (random.nextInt(6) == 0) particle(level, ParticleTypes.WITCH, onModel(state, pos, 11.5, 17, 8.5), random, 0.04, 0.05);
                if (random.nextInt(12) == 0) hum(level, pos, ModSounds.LAB_STATION.get(), 0.45f, random);
            }
            case PRESS -> {
                if (random.nextInt(4) == 0) particle(level, ParticleTypes.SMOKE, onModel(state, pos, 8, 7, 8), random, 0.15, 0.02);
                if (random.nextInt(12) == 0) hum(level, pos, ModSounds.PRESS.get(), 0.45f, random);
            }
            case REACTOR -> {
                if (random.nextInt(4) == 0) particle(level, ParticleTypes.WHITE_SMOKE, onModel(state, pos, 4, 15, 5), random, 0.01, 0.06);
                if (random.nextInt(8) == 0) particle(level, ParticleTypes.SMALL_FLAME, onModel(state, pos, 8, 2.5, 2.8), random, 0.1, 0.003);
                if (random.nextInt(12) == 0) hum(level, pos, ModSounds.CHEMICAL_REACTOR.get(), 0.55f, random);
            }
            case CRYSTALLIZER -> {
                if (random.nextInt(3) == 0) particle(level, ParticleTypes.SNOWFLAKE, onModel(state, pos, 8, 11.5, 8), random, 0.25, 0.01);
                if (random.nextInt(14) == 0) hum(level, pos, ModSounds.CRYSTALLIZER.get(), 0.45f, random);
            }
            case PILL_PRESS -> {
                if (random.nextInt(10) == 0) hum(level, pos, ModSounds.PILL_PRESS.get(), 0.4f, random);
                if (random.nextInt(6) == 0) particle(level, ParticleTypes.WHITE_ASH, onModel(state, pos, 8, 17, 8), random, 0.1, 0.02);
            }
            case ROSIN_PRESS -> {
                if (random.nextInt(5) == 0) particle(level, ParticleTypes.WHITE_SMOKE, onModel(state, pos, 8, 7, 5), random, 0.12, 0.02);
                if (random.nextInt(12) == 0) hum(level, pos, ModSounds.PRESS.get(), 0.4f, random);
            }
            case BREW_KETTLE -> {
                if (random.nextInt(3) == 0) particle(level, ParticleTypes.WHITE_SMOKE, onModel(state, pos, 11.5, 16, 11.5), random, 0.03, 0.06);
                if (random.nextInt(12) == 0) hum(level, pos, ModSounds.LAB_STATION.get(), 0.5f, random);
            }
            case VAT -> {
                if (random.nextInt(24) == 0) hum(level, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.5f, random);
            }
            case STILL -> {
                if (random.nextInt(8) == 0) particle(level, ParticleTypes.SMALL_FLAME, onModel(state, pos, 5.5, 2.5, 3.8), random, 0.05, 0.003);
                if (random.nextInt(6) == 0) particle(level, ParticleTypes.WHITE_SMOKE, onModel(state, pos, 12.5, 11.5, 9.5), random, 0.05, 0.02);
                if (random.nextInt(12) == 0) hum(level, pos, ModSounds.EXTRACTOR.get(), 0.4f, random);
            }
            case CASK -> {}
            case BREEDING_STATION -> {
                if (random.nextInt(8) == 0) particle(level, ParticleTypes.HAPPY_VILLAGER, onModel(state, pos, 8, 14, 9), random, 0.2, 0.02);
            }
            case GROW_TENT -> {
                if (random.nextInt(6) == 0) level.addParticle(ParticleTypes.HAPPY_VILLAGER, x + random.nextGaussian() * 0.25, y + 0.6, z + random.nextGaussian() * 0.25, 0, 0.02, 0);
            }
        }
    }
}
