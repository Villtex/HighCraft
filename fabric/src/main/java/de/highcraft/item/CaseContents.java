package de.highcraft.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * What a can or pack for one kind of goods holds: up to {@code size} pieces of any quality in the component minecraft:container.
 * Filled and emptied by right-click in the inventory, like a bundle.
 */
public record CaseContents(Supplier<? extends Item> goods, int size) {
    private static List<ItemStack> contents(ItemStack box) {
        return new ArrayList<>(box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList());
    }

    private static void store(ItemStack box, List<ItemStack> contents) {
        contents.removeIf(ItemStack::isEmpty);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
    }

    /** The empty box, filled up. */
    public ItemStack full(ItemStack box) {
        ItemStack pieces = new ItemStack(goods.get());
        // stack by stack: contents above the stack size are invalid and read as empty
        for (int left = size; left > 0; left -= pieces.getMaxStackSize()) fill(box, pieces.copyWithCount(Math.min(left, pieces.getMaxStackSize())));
        return box;
    }

    public static int count(ItemStack box) {
        int sum = 0;
        for (var piece : box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems()) sum += piece.count();
        return sum;
    }

    /** Moves as many pieces as fit into the box. False if none did. */
    public boolean fill(ItemStack box, ItemStack pieces) {
        int left = Math.min(size - count(box), pieces.getCount());
        if (!pieces.is(goods.get()) || left <= 0) return false;
        List<ItemStack> contents = contents(box);
        for (ItemStack stack : contents) {
            if (!ItemStack.isSameItemSameComponents(stack, pieces)) continue;
            int n = Math.min(left, stack.getMaxStackSize() - stack.getCount());
            stack.grow(n);
            pieces.shrink(n);
            left -= n;
        }
        if (left > 0) contents.add(pieces.split(left));
        store(box, contents);
        return true;
    }

    /** The pieces put in last, at most max of them. */
    public static ItemStack take(ItemStack box, int max) {
        List<ItemStack> contents = contents(box);
        if (contents.isEmpty()) return ItemStack.EMPTY;
        ItemStack taken = contents.getLast().split(max);
        store(box, contents);
        return taken;
    }

    /** {@code overrideOtherStackedOnMe}. The box lies in the slot: right-click with goods fills it, with an empty cursor takes a stack out. */
    public boolean clicked(ItemStack box, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        if (other.isEmpty()) {
            ItemStack taken = take(box, Item.ABSOLUTE_MAX_STACK_SIZE);
            if (taken.isEmpty()) return false;
            carried.set(taken);
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 1.2f);
            return true;
        }
        if (!fill(box, other)) return false;
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.2f);
        return true;
    }

    /** {@code overrideStackedOnOther}. The box is on the cursor: right-click on goods collects them. */
    public boolean collect(ItemStack box, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player) || !fill(box, slot.getItem())) return false;
        slot.setChanged();
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.2f);
        return true;
    }

    /** Burnt or blown up: the goods fall out, as from a bundle. */
    public static void spill(ItemEntity entity) {
        List<ItemStack> contents = contents(entity.getItem());
        entity.getItem().set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        ItemUtils.onContainerDestroyed(entity, contents.stream());
    }

    public int barWidth(ItemStack box) { return Math.max(1, Math.round(13f * count(box) / size)); }
}
