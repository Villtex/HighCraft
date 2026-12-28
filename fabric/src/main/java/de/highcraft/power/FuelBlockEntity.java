package de.highcraft.power;

import de.highcraft.HighCraft;
import de.highcraft.block.entity.MachineInventory;
import de.highcraft.block.entity.ProcessingMachineBlockEntity;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Generator (burns what a furnace burns) and biogas tank (rots leftovers of plants). Both rest while their buffer is full, nothing is wasted. */
public class FuelBlockEntity extends PowerBlockEntity {
    public static final int GENERATOR_RATE = 60, BIOGAS_RATE = 30, BIOGAS_TICKS = 200;
    public static final TagKey<Item> BIOGAS_FEED = TagKey.create(Registries.ITEM, HighCraft.id("biogas_feed"));

    private final MachineInventory inventory = new MachineInventory(1) {
        @Override
        public void setChanged() { FuelBlockEntity.this.setChanged(); }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) { return isFuel(stack); }

        @Override
        protected boolean canAutomationInsert(int slot, ItemStack stack) { return true; }

        /** Only the empty bucket. */
        @Override
        protected boolean canAutomationExtract(int slot) { return !isFuel(getItem(slot)); }
    };
    private final Storage<ItemVariant> itemStorage = ContainerStorage.of(inventory, Direction.UP);
    private int burnTime, burnDuration;
    private boolean resting;

    public FuelBlockEntity(PowerType type, BlockPos pos, BlockState state) { super(type, pos, state); }

    public Container inventory() { return inventory; }
    public Storage<ItemVariant> itemStorage() { return itemStorage; }
    public int burnTime() { return burnTime; }
    public int burnDuration() { return burnDuration; }

    public static boolean isFuel(PowerType type, ItemStack stack) {
        return type == PowerType.BIOGAS_TANK ? stack.is(BIOGAS_FEED) : stack.has(DataComponents.COOKING_FUEL);
    }

    private boolean isFuel(ItemStack stack) { return isFuel(type, stack); }

    @Override
    protected int produce(ServerLevel level) {
        int perTick = type == PowerType.BIOGAS_TANK ? BIOGAS_RATE : GENERATOR_RATE;
        // stops when it is full and starts again when a quarter is gone, or it would stutter
        if (room() < perTick) resting = true;
        else if (room() >= energy.capacity / 4) resting = false;
        if (!resting && burnTime <= 0) light(level);
        boolean runs = !resting && burnTime > 0;
        if (runs) burnTime--;
        setLit(runs);
        return runs ? perTick : 0;
    }

    private void light(ServerLevel level) {
        ItemStack fuel = inventory.getItem(0);
        int time = fuel.isEmpty() || !isFuel(fuel) ? 0 : type == PowerType.BIOGAS_TANK ? BIOGAS_TICKS : ProcessingMachineBlockEntity.burnTime(level, this, inventory, fuel);
        if (time <= 0) return;
        burnTime = burnDuration = time;
        ItemStackTemplate remainder = fuel.getCraftingRemainder();
        fuel.shrink(1);
        inventory.setItem(0, fuel.isEmpty() && remainder != null && type == PowerType.GENERATOR ? remainder.create() : fuel);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, inventory);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, inventory.getItems());
        out.putInt("BurnTime", burnTime);
        out.putInt("BurnDuration", burnDuration);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        inventory.getItems().clear();
        ContainerHelper.loadAllItems(in, inventory.getItems());
        burnTime = in.getIntOr("BurnTime", 0);
        burnDuration = in.getIntOr("BurnDuration", 0);
    }
}
