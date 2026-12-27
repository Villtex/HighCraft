package de.highcraft.menu;

import de.highcraft.block.MachineType;
import de.highcraft.registry.ModMenus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

// placeholder until part 3
public class MachineMenu extends AbstractContainerMenu {
    private MachineMenu(MachineType machine, int id) { super(ModMenus.get(machine), id); }

    public static MachineMenu client(MachineType machine, int id, Inventory inv) { return new MachineMenu(machine, id); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return false; }
}
