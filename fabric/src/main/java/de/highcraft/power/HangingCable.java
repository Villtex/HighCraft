package de.highcraft.power;

import de.highcraft.registry.ModEntities;
import de.highcraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Cable that hangs freely between two plugs. The entity stands at the first one; {@link PowerGrid} learns of it when it is loaded. */
public class HangingCable extends Entity {
    public static final double MAX_LENGTH = 16;
    private static final EntityDataAccessor<Vector3fc> END = SynchedEntityData.defineId(HangingCable.class, EntityDataSerializers.VECTOR3);

    private BlockPos from = BlockPos.ZERO, to = BlockPos.ZERO;

    public HangingCable(EntityType<? extends HangingCable> type, Level level) { super(type, level); }

    public static HangingCable between(Level level, BlockPos from, BlockPos to) {
        HangingCable cable = new HangingCable(ModEntities.HANGING_CABLE.get(), level);
        cable.from = from.immutable();
        cable.to = to.immutable();
        Vec3 a = anchor(level, from), b = anchor(level, to);
        cable.snapTo(a.x, a.y, a.z, 0, 0);
        cable.entityData.set(END, b.subtract(a).toVector3f());
        return cable;
    }

    /** Where the cable is plugged in: on top of the block or halfway up a tall one, below it when something else is above (a lamp at the ceiling). */
    public static Vec3 anchor(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        var shape = state.getShape(level, pos);
        AABB box = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
        Vec3 middle = box.getCenter();
        BlockState above = level.getBlockState(pos.above());
        double y = state.getBlock() instanceof PowerCableBlock ? middle.y : above.isAir() || above.is(state.getBlock()) ? box.maxY - 0.03 : box.minY + 0.03;
        return new Vec3(pos.getX() + middle.x, pos.getY() + y, pos.getZ() + middle.z);
    }

    public BlockPos from() { return from; }
    public BlockPos to() { return to; }
    public BlockPos other(BlockPos end) { return end.equals(from) ? to : from; }

    /** The other end, seen from the entity. */
    public Vector3fc end() { return entityData.get(END); }

    /** How far the middle hangs below the straight line. */
    public static float sag(Vector3fc end) { return Math.min(1.4f, 0.12f + 0.075f * end.length()); }

    @Override
    public void tick() {
        if (!(level() instanceof ServerLevel server) || tickCount % 10 != 0) return;
        for (BlockPos end : new BlockPos[]{from, to}) {
            if (server.isLoaded(end) && !PowerGrid.isPlug(server, end)) {
                Block.popResource(server, end, new ItemStack(ModItems.HANGING_CABLE.get()));
                discard();
                return;
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(END, new Vector3f()); }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return distance < 96 * 96; }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }

    @Override
    protected boolean repositionEntityAfterLoad() { return false; }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        from = in.read("from", BlockPos.CODEC).orElse(blockPosition());
        to = in.read("to", BlockPos.CODEC).orElse(blockPosition());
        entityData.set(END, new Vector3f(in.getFloatOr("end_x", 0), in.getFloatOr("end_y", 0), in.getFloatOr("end_z", 0)));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        out.store("from", BlockPos.CODEC, from);
        out.store("to", BlockPos.CODEC, to);
        out.putFloat("end_x", end().x());
        out.putFloat("end_y", end().y());
        out.putFloat("end_z", end().z());
    }
}
