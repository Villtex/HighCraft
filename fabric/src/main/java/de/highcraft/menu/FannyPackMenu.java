package de.highcraft.menu;

import de.highcraft.HighCraft;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModMenus;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Two rows that live in the item. Every change is written into the pack at once, and the pack cannot leave the hand while it is
 * open: otherwise its contents could be taken out twice.
 */
public class FannyPackMenu extends AbstractContainerMenu {
    public static final int ROWS = 2, SIZE = ROWS * 9;

    private final ItemStack pack;
    private final Inventory inventory;

    /** Client constructor. The main hand is asked first when an item is used. */
    public FannyPackMenu(int id, Inventory inv) {
        this(id, inv, isPack(inv.player.getMainHandItem()) ? inv.player.getMainHandItem() : inv.player.getOffhandItem());
    }

    public FannyPackMenu(int id, Inventory inv, ItemStack pack) {
        super(ModMenus.FANNY_PACK.get(), id);
        this.pack = pack;
        this.inventory = inv;
        NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        pack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        SimpleContainer content = new SimpleContainer(items.toArray(ItemStack[]::new)) {
            @Override
            public void setChanged() {
                super.setChanged();
                if (!inv.player.level().isClientSide()) pack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(getItems()));
            }
        };
        for (int i = 0; i < SIZE; i++) {
            addSlot(new Slot(content, i, 8 + i % 9 * 18, 18 + i / 9 * 18, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) { return fits(stack); }
            });
        }
        addStandardInventorySlots(inv, 8, 31 + ROWS * 18);
    }

    private static boolean isPack(ItemStack stack) { return stack.is(ModItems.FANNY_PACK.get()); }

    /** Only things of this mod, and no pack in a pack. */
    public static boolean fits(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(HighCraft.MODID) && !isPack(stack);
    }

    /** Index of the pack in the inventory of the player, -1 = it is gone. */
    private int packIndex() {
        if (inventory.player.getMainHandItem() == pack) return inventory.getSelectedSlot();
        return inventory.player.getOffhandItem() == pack ? Inventory.SLOT_OFFHAND : -1;
    }

    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        int held = packIndex();
        if (slotIndex >= 0 && slots.get(slotIndex).container == inventory && slots.get(slotIndex).getContainerSlot() == held) return;
        if (input == ContainerInput.SWAP && button == held) return;
        super.clicked(slotIndex, button, input, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        if (index < SIZE ? !moveItemStackTo(stack, SIZE, slots.size(), true) : !fits(stack) || !moveItemStackTo(stack, 0, SIZE, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) { return player.level().isClientSide() || packIndex() >= 0; }
}
