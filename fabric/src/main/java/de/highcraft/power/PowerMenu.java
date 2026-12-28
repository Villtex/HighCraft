package de.highcraft.power;

import de.highcraft.registry.ModMenus;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Generator and biogas tank (one slot) and fuse box (a switch and the numbers of the grid). */
public class PowerMenu extends AbstractContainerMenu {
    public static final int SLOT_X = 80, SLOT_Y = 44;
    // a value has 16 bits: energy counts in tens
    public static final int ENERGY = 0, RATE = 1, BURN = 2, BURN_MAX = 3, USED = 4, PERCENT = 5, STATE = 6, DATA_COUNT = 7;
    public static final int OFF = 0, ON = 1, BLOWN = 2;

    private final PowerType type;
    private final ContainerData data;
    @Nullable
    private final PowerBlockEntity be;

    public static PowerMenu client(PowerType type, int id, Inventory inv) {
        return new PowerMenu(type, id, inv, null, new SimpleContainer(1) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) { return FuelBlockEntity.isFuel(type, stack); }
        }, new SimpleContainerData(DATA_COUNT));
    }

    public static MenuProvider provider(PowerBlockEntity be) {
        return new SimpleMenuProvider((id, inv, player) -> new PowerMenu(be.powerType(), id, inv, be, be instanceof FuelBlockEntity fuel ? fuel.inventory() : new SimpleContainer(1), values(be)),
                Component.translatable("block.highcraft." + be.powerType().id));
    }

    private static ContainerData values(PowerBlockEntity be) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (be instanceof FuelBlockEntity fuel) {
                    return switch (index) {
                        case ENERGY -> (int) (fuel.stored() / 10);
                        case RATE -> fuel.rate();
                        case BURN -> fuel.burnTime();
                        case BURN_MAX -> fuel.burnDuration();
                        default -> 0;
                    };
                }
                if (!(be instanceof FuseBoxBlockEntity fuse)) return 0;
                return switch (index) {
                    case RATE -> fuse.made();
                    case USED -> fuse.used();
                    case PERCENT -> fuse.percent();
                    case STATE -> fuse.isOn() ? ON : fuse.isBlown() ? BLOWN : OFF;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() { return DATA_COUNT; }
        };
    }

    private PowerMenu(PowerType type, int id, Inventory inv, @Nullable PowerBlockEntity be, Container container, ContainerData data) {
        super(ModMenus.POWER.get(type).get(), id);
        this.type = type;
        this.be = be;
        this.data = data;
        if (type.hasFuel()) {
            addSlot(new Slot(container, 0, SLOT_X, SLOT_Y, Slot.Section.FUEL) {
                @Override
                public boolean mayPlace(ItemStack stack) { return container.canPlaceItem(0, stack); }
            });
        }
        addStandardInventorySlots(inv, 8, 84);
        addDataSlots(data);
    }

    public PowerType type() { return type; }
    public int data(int index) { return data.get(index); }

    /** The switch of the fuse box. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(be instanceof FuseBoxBlockEntity fuse) || button != 0) return false;
        fuse.flip();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), copy = stack.copy();
        int first = type.hasFuel() ? 1 : 0, end = slots.size();
        boolean moved = index < first ? moveItemStackTo(stack, first, end, true)
                : first == 1 && slots.getFirst().mayPlace(stack) && moveItemStackTo(stack, 0, 1, false)
                || (index < end - 9 ? moveItemStackTo(stack, end - 9, end, false) : moveItemStackTo(stack, first, end - 9, false));
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return be == null || !be.isRemoved() && player.isWithinBlockInteractionRange(be.getBlockPos(), 4);
    }
}
