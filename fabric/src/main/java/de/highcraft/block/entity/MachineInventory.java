package de.highcraft.block.entity;

import net.minecraft.core.Direction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;

import java.util.stream.IntStream;

/**
 * Slots of a machine or drying rack. {@link #canPlaceItem} holds for everybody (the menu asks it too), the rules "through a face" only
 * for hoppers and pipes; all sides are equal.
 */
public abstract class MachineInventory extends SimpleContainer implements WorldlyContainer {
    private final int[] slots;

    protected MachineInventory(int size) {
        super(size);
        slots = IntStream.range(0, size).toArray();
    }

    @Override
    public abstract void setChanged();

    @Override
    public abstract boolean canPlaceItem(int slot, ItemStack stack);

    /** Whether hoppers and pipes may put the stack into this slot (on top of {@link #canPlaceItem}). */
    protected abstract boolean canAutomationInsert(int slot, ItemStack stack);

    protected abstract boolean canAutomationExtract(int slot);

    @Override
    public int[] getSlotsForFace(Direction side) { return slots; }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return canAutomationInsert(slot, stack); }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return canAutomationExtract(slot); }
}
