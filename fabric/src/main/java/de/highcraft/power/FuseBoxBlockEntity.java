package de.highcraft.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Main switch and display of the grid it hangs in. When too much is drawn for two seconds the fuse blows. */
public class FuseBoxBlockEntity extends PowerBlockEntity {
    /** FE per tick that may flow to machines: 16 running ones, or 12 that charge at the same time. */
    public static final int LIMIT = 320;
    private static final int PATIENCE = 40;

    private boolean blown;
    private int overload;
    int made, used, percent;

    public FuseBoxBlockEntity(PowerType type, BlockPos pos, BlockState state) { super(type, pos, state); }

    public boolean isOn() { return getBlockState().getValue(BlockStateProperties.LIT); }
    public boolean isBlown() { return blown; }
    public int made() { return made; }
    public int used() { return used; }
    /** Charge of all batteries in the grid, -1 without one. */
    public int percent() { return percent; }

    public void flip() {
        blown = false;
        overload = 0;
        setLit(!isOn());
        markUnsaved();
        if (level != null) level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, isOn() ? 0.7f : 0.5f);
    }

    /** Called by the grid once per tick. */
    void measure(ServerLevel level, int made, int used, int percent) {
        this.made = made;
        this.used = used;
        this.percent = percent;
        overload = used > LIMIT ? overload + 1 : 0;
        if (overload < PATIENCE) return;
        flip();
        blown = true;
        Vec3 at = Vec3.atCenterOf(worldPosition);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 30, 0.25, 0.25, 0.25, 0.15);
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 12, 0.2, 0.2, 0.2, 0.01);
        level.playSound(null, worldPosition, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.7f, 1.6f);
    }

    @Override
    protected int produce(ServerLevel level) { return 0; }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("Blown", blown);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        blown = in.getBooleanOr("Blown", false);
    }
}
