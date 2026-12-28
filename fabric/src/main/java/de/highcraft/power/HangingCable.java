package de.highcraft.power;

import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModEntities;
import de.highcraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Cable that hangs freely between two plugs. The entity stands in the block of the first one and knows the other by its distance, so it can be part of a
 * structure (tools/gen_structures.py hang). {@link PowerGrid} learns of it when it is loaded.
 */
public class HangingCable extends Entity {
    public static final double MAX_LENGTH = 16;
    private static final EntityDataAccessor<Vector3fc> END = SynchedEntityData.defineId(HangingCable.class, EntityDataSerializers.VECTOR3);

    private BlockPos distance = BlockPos.ZERO;
    /** How the structure it comes with was turned, until it is placed. */
    private Rotation turned = Rotation.NONE;

    public HangingCable(EntityType<? extends HangingCable> type, Level level) { super(type, level); }

    public static HangingCable between(Level level, BlockPos from, BlockPos to) {
        HangingCable cable = new HangingCable(ModEntities.HANGING_CABLE.get(), level);
        cable.distance = to.subtract(from);
        Vec3 a = anchor(level, from), b = anchor(level, to);
        cable.snapTo(a.x, a.y, a.z, 0, 0);
        cable.entityData.set(END, b.subtract(a).toVector3f());
        return cable;
    }

    /** Where the cable is plugged in: on top of the block or halfway up a tall one; below a fuse box and what has something else above it (a lamp at the ceiling). */
    public static Vec3 anchor(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        var shape = state.getShape(level, pos);
        AABB box = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
        Vec3 middle = box.getCenter();
        BlockState above = level.getBlockState(pos.above());
        double y = state.getBlock() instanceof PowerCableBlock ? middle.y : !state.is(ModBlocks.FUSE_BOX.get()) && (above.isAir() || above.is(state.getBlock())) ? box.maxY - 0.03 : box.minY + 0.03;
        return new Vec3(pos.getX() + middle.x, pos.getY() + y, pos.getZ() + middle.z);
    }

    public BlockPos from() { return blockPosition(); }
    public BlockPos to() { return blockPosition().offset(distance); }
    public BlockPos other(BlockPos end) { return end.equals(from()) ? to() : from(); }

    // ---------------- Turning with a structure ----------------
    private void turn(Rotation rotation) {
        distance = distance.rotate(rotation);
        Vec3 end = new Vec3(end()).yRot(switch (rotation) {
            case NONE -> 0;
            case CLOCKWISE_90 -> -Mth.HALF_PI;
            case CLOCKWISE_180 -> Mth.PI;
            case COUNTERCLOCKWISE_90 -> Mth.HALF_PI;
        });
        entityData.set(END, end.toVector3f());
    }

    @Override
    public float rotate(Rotation rotation) {
        turn(rotation);
        turned = rotation;
        return super.rotate(rotation);
    }

    /** The game mirrors a structure before it turns it, but asks its entities the other way round. */
    @Override
    public float mirror(Mirror mirror) {
        for (int i = 0; i < 3; i++) turn(turned);       // back
        int x = mirror == Mirror.FRONT_BACK ? -1 : 1, z = mirror == Mirror.LEFT_RIGHT ? -1 : 1;
        distance = new BlockPos(distance.getX() * x, distance.getY(), distance.getZ() * z);
        entityData.set(END, new Vector3f(end().x() * x, end().y(), end().z() * z));
        turn(turned);
        return super.mirror(mirror);
    }

    /** The other end, seen from the entity. */
    public Vector3fc end() { return entityData.get(END); }

    /** How far the middle hangs below the straight line. */
    public static float sag(Vector3fc end) { return Math.min(1.4f, 0.12f + 0.075f * end.length()); }

    @Override
    public void tick() {
        if (!(level() instanceof ServerLevel server) || tickCount % 10 != 0) return;
        for (BlockPos end : new BlockPos[]{from(), to()}) {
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
        distance = in.read("distance", BlockPos.CODEC).orElse(BlockPos.ZERO);
        entityData.set(END, new Vector3f(in.getFloatOr("end_x", 0), in.getFloatOr("end_y", 0), in.getFloatOr("end_z", 0)));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        out.store("distance", BlockPos.CODEC, distance);
        out.putFloat("end_x", end().x());
        out.putFloat("end_y", end().y());
        out.putFloat("end_z", end().z());
    }
}
