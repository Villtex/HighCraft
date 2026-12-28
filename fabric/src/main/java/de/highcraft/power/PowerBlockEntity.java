package de.highcraft.power;

import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.util.GeckoLibUtil;
import de.highcraft.geo.GeoMachine;
import de.highcraft.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/** A source, battery or fuse box. It keeps {@link PowerGrid} running, which takes the energy out and hands it on. */
public abstract class PowerBlockEntity extends BlockEntity implements GeoMachine {
    /** What a battery takes and gives per tick, and what other mods may take out of a source. */
    public static final int THROUGHPUT = 400;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final Smoother smoother = new Smoother();
    protected final PowerType type;
    protected final SimpleEnergyStorage energy;
    /** FE made in the last tick. */
    protected int rate;

    protected PowerBlockEntity(PowerType type, BlockPos pos, BlockState state) {
        super(ModBlockEntities.POWER.get(type).get(), pos, state);
        this.type = type;
        this.energy = new SimpleEnergyStorage(type.capacity, type.isBattery() ? THROUGHPUT : 0, type.capacity == 0 ? 0 : THROUGHPUT) {
            @Override
            protected void onFinalCommit() { markUnsaved(); }
        };
    }

    public PowerType powerType() { return type; }
    public SimpleEnergyStorage energyStorage() { return energy; }
    public long stored() { return energy.amount; }
    public int rate() { return rate; }

    public void setStored(long value) {
        energy.amount = Math.clamp(value, 0, energy.capacity);
        markUnsaved();
    }

    protected long room() { return energy.capacity - energy.amount; }

    /** FE this source makes in this tick. */
    protected abstract int produce(ServerLevel level);

    public final void serverTick() {
        if (!(level instanceof ServerLevel server)) return;
        rate = produce(server);
        if (rate > 0 && room() > 0) setStored(energy.amount + rate);
        PowerGrid.of(server).tick(this);
    }

    /** The line for the action bar. */
    public Component status() { return Component.translatable("message.highcraft.power.source", rate, number(energy.amount), number(energy.capacity)); }

    public static String number(long n) { return String.format(java.util.Locale.ROOT, "%,d", n); }

    protected void markUnsaved() {
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    protected void setLit(boolean lit) {
        BlockState state = getBlockState();
        if (level != null && state.getValue(BlockStateProperties.LIT) != lit) level.setBlockAndUpdate(worldPosition, state.setValue(BlockStateProperties.LIT, lit));
    }

    @Override
    public boolean isRunning() {
        return smoother.update(this, getBlockState().hasProperty(BlockStateProperties.LIT) && getBlockState().getValue(BlockStateProperties.LIT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("Energy", (int) energy.amount);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        energy.amount = Math.clamp(in.getIntOr("Energy", 0), 0, energy.capacity);
    }
}
