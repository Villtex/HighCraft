package de.highcraft.block.entity;

import de.highcraft.geo.GeoMachine;
import de.highcraft.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Exhaust fan and fume hood: no data, only the running model. */
public class LabDeviceBlockEntity extends BlockEntity implements GeoMachine {
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public LabDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LAB_DEVICE.get(), pos, state);
    }

    @Override
    public boolean isRunning() { return true; }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }
}
