package de.highcraft.block.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.highcraft.registry.ModBlockEntities;
import de.highcraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The cans and rolls of a {@link de.highcraft.block.SnusCansBlock}. Those with the same x and z stand on each other, in the order of the list. */
public class SnusCansBlockEntity extends BlockEntity {
    /** In pixels. A roll is ten cans high, a full block. */
    public static final double WIDTH = 5, CAN_HEIGHT = 1.6;
    private static final int MAX_CANS = 10;

    /** @param x middle, in pixels; yaw = turned around the vertical axis, in degrees */
    public record Placed(ItemStack stack, double x, double z, float yaw) {
        static final Codec<Placed> CODEC = RecordCodecBuilder.create(i -> i.group(ItemStack.CODEC.fieldOf("item").forGetter(Placed::stack),
                Codec.DOUBLE.fieldOf("x").forGetter(Placed::x), Codec.DOUBLE.fieldOf("z").forGetter(Placed::z),
                Codec.FLOAT.optionalFieldOf("yaw", 0f).forGetter(Placed::yaw)).apply(i, Placed::new));

        /** Height in cans. */
        public int cans() { return cansHigh(stack); }

        boolean sameSpot(Placed other) { return x == other.x && z == other.z; }
    }

    private static int cansHigh(ItemStack stack) { return stack.is(ModItems.SNUS_ROLL.get()) ? MAX_CANS : 1; }

    private final List<Placed> placed = new ArrayList<>();
    private VoxelShape shape = Shapes.empty();

    public SnusCansBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.SNUS_CANS.get(), pos, state); }

    public List<Placed> placed() { return Collections.unmodifiableList(placed); }
    public VoxelShape shape() { return shape; }

    /** Lower edge in pixels. */
    public double bottom(Placed one) {
        int cans = 0;
        for (Placed other : placed) {
            if (other == one) break;
            if (other.sameSpot(one)) cans += other.cans();
        }
        return cans * CAN_HEIGHT;
    }

    private AABB box(Placed one) {
        double y = bottom(one), r = WIDTH / 2;
        return new AABB((one.x - r) / 16, y / 16, (one.z - r) / 16, (one.x + r) / 16, (y + one.cans() * CAN_HEIGHT) / 16, (one.z + r) / 16);
    }

    /** The one at this point of the world, or the nearest. */
    public @Nullable Placed at(Vec3 point) {
        Vec3 local = point.subtract(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        Placed best = null;
        for (Placed one : placed) if (best == null || box(one).distanceToSqr(local) < box(best).distanceToSqr(local)) best = one;
        return best;
    }

    /**
     * Where the item can stand near x/z (pixels in this block): what is in the way moves it aside, with onTop it goes onto the column there.
     * Null if there is no room.
     */
    public @Nullable Placed fit(ItemStack stack, double x, double z, float yaw, boolean onTop) {
        if (!onTop) {
            x = inside(x);
            z = inside(z);
            for (int i = 0; i < 4; i++) {
                Placed other = inTheWay(x, z);
                if (other == null) break;
                double dx = x - other.x, dz = z - other.z;
                if (Math.abs(dx) >= Math.abs(dz)) x = inside(other.x + (dx < 0 ? -WIDTH : WIDTH));
                else z = inside(other.z + (dz < 0 ? -WIDTH : WIDTH));
            }
            if (inTheWay(x, z) != null) return null;
        }
        Placed one = new Placed(stack.copyWithCount(1), x, z, yaw);
        int below = placed.stream().filter(one::sameSpot).mapToInt(Placed::cans).sum();
        return below + one.cans() > MAX_CANS ? null : one;
    }

    private static double inside(double v) { return Math.clamp(Math.round(v * 2) / 2.0, WIDTH / 2, 16 - WIDTH / 2); }

    private @Nullable Placed inTheWay(double x, double z) {
        for (Placed one : placed) if (Math.abs(one.x - x) < WIDTH && Math.abs(one.z - z) < WIDTH) return one;
        return null;
    }

    public void add(Placed one) {
        placed.add(one);
        changed();
    }

    /** Whatever stood on it comes down. */
    public void remove(Placed one) {
        placed.remove(one);
        changed();
    }

    private void changed() {
        reshape();
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    private void reshape() {
        shape = placed.stream().map(one -> Shapes.create(box(one))).reduce(Shapes.empty(), Shapes::or);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) placed.forEach(one -> Block.popResource(level, pos, one.stack()));
        placed.clear();
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("Cans", Placed.CODEC.listOf(), placed);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        placed.clear();
        placed.addAll(in.read("Cans", Placed.CODEC.listOf()).orElse(List.of()));
        reshape();
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) { return saveCustomOnly(registries); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
