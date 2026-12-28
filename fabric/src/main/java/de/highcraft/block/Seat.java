package de.highcraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** What somebody on a {@link SeatBlock} rides: invisible, and gone as soon as nobody sits on it. Saved with the player, who still sits after logging in again. */
public class Seat extends Entity {
    public Seat(EntityType<? extends Seat> type, Level level) { super(type, level); }

    @Override
    public void tick() {
        if (!level().isClientSide() && (getPassengers().isEmpty() || !(level().getBlockState(blockPosition()).getBlock() instanceof SeatBlock))) discard();
    }

    /** In front of the furniture if there is room on the floor, else on the seat, away from the back. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        BlockState state = level().getBlockState(blockPosition());
        if (!(state.getBlock() instanceof SeatBlock)) return super.getDismountLocationForPassenger(passenger);
        Direction facing = state.getValue(SeatBlock.FACING);
        BlockPos front = blockPosition().relative(facing);
        Vec3 floor = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), front, true);
        return floor != null && floor.y < front.getY() + 0.25 ? floor : position().relative(facing, 0.15);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide() && getRemovalReason() == null) playSound(SoundEvents.CUSHION_GET_UP);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
