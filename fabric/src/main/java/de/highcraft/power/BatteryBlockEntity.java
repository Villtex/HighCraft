package de.highcraft.power;

import de.highcraft.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueOutput;

/** Battery block and car battery. The charge stays in the item when they are picked up. */
public class BatteryBlockEntity extends PowerBlockEntity {
    public BatteryBlockEntity(PowerType type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** Lamps on the front: 0 only when it is empty, 5 only when it is almost full. */
    public static int lamps(long stored, long capacity) { return stored <= 0 ? 0 : (int) Math.max(1, Math.min(5, stored * 100 / capacity / 19)); }

    @Override
    protected int produce(ServerLevel level) {
        if (level.getGameTime() % 10 == 0) {
            int lamps = lamps(energy.amount, energy.capacity);
            if (getBlockState().getValue(BatteryBlock.CHARGE) != lamps) level.setBlockAndUpdate(worldPosition, getBlockState().setValue(BatteryBlock.CHARGE, lamps));
        }
        return 0;
    }

    @Override
    public Component status() { return Component.translatable("message.highcraft.power.battery", number(energy.amount), number(energy.capacity)); }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        energy.amount = Math.min(energy.capacity, components.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (energy.amount > 0) components.set(ModDataComponents.STORED_ENERGY.get(), (int) energy.amount); // empty ones stack
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(ValueOutput output) { output.discard("Energy"); }
}
