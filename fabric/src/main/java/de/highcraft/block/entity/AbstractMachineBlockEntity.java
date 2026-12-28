package de.highcraft.block.entity;

import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.util.GeckoLibUtil;
import de.highcraft.block.MachineBlock;
import de.highcraft.block.MachineType;
import de.highcraft.geo.GeoMachine;
import de.highcraft.menu.MachineMenu;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Shared base of all GUI machines: inventory, energy (FE), progress, ContainerData, saving.
 */
public abstract class AbstractMachineBlockEntity extends BlockEntity implements MenuProvider, GeoMachine {
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final Smoother smoother = new Smoother();
    protected final MachineType machine;
    protected final MachineInventory inventory;
    protected final MachineEnergyStorage energy;
    private final Storage<ItemVariant> itemStorage;

    protected int progress;
    protected int maxProgress = 1;
    /** Recipe the current progress belongs to; null after loading (the saved progress is kept). */
    @Nullable
    private ResourceKey<Recipe<?>> progressRecipe;
    protected int burnTime;
    protected int burnDuration;

    protected final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return getDataValue(index);
        }

        @Override
        public void set(int index, int value) {
            // The server is the source of truth
        }

        @Override
        public int getCount() {
            return MachineType.DATA_COUNT;
        }
    };

    protected AbstractMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, MachineType machine) {
        super(type, pos, state);
        this.machine = machine;
        this.inventory = new MachineInventory(machine.slotCount()) {
            @Override
            public void setChanged() {
                AbstractMachineBlockEntity.this.setChanged();
                onInventoryChanged();
            }

            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) { return isValidForSlot(slot, stack); }

            @Override
            protected boolean canAutomationInsert(int slot, ItemStack stack) { return AbstractMachineBlockEntity.this.canAutomationInsert(slot, stack); }

            @Override
            protected boolean canAutomationExtract(int slot) { return AbstractMachineBlockEntity.this.canAutomationExtract(slot); }
        };
        // Energy is not part of the comparator signal -> no neighbour updates needed
        this.energy = new MachineEnergyStorage(MachineType.ENERGY_CAPACITY, 400, this::markUnsaved);
        this.itemStorage = ContainerStorage.of(inventory, Direction.UP); // all sides are equal
    }

    /**
     * Marks the chunk for saving without {@link #setChanged()}'s neighbour updates. {@code setChanged()} also calls
     * {@code updateNeighbourForOutputSignal}, which makes comparators work. Use this for per-tick state (progress, energy, burn time);
     * inventory changes still go through {@code setChanged()} so comparators update.
     */
    protected void markUnsaved() {
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    public MachineType machine() { return machine; }

    @Override
    public boolean isRunning() {
        return smoother.update(this, getBlockState().hasProperty(MachineBlock.LIT) && getBlockState().getValue(MachineBlock.LIT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }

    public Container inventory() { return inventory; }
    /** What hoppers and pipes see. */
    public Storage<ItemVariant> itemStorage() { return itemStorage; }
    public MachineEnergyStorage energyStorage() { return energy; }

    protected int getDataValue(int index) {
        return switch (index) {
            case MachineType.DATA_PROGRESS -> progress;
            case MachineType.DATA_MAX_PROGRESS -> maxProgress;
            case MachineType.DATA_BURN -> burnTime;
            case MachineType.DATA_BURN_MAX -> burnDuration;
            case MachineType.DATA_ENERGY -> (int) energy.amount;
            default -> 0;
        };
    }

    /** Progress isn't transferable: swapping the ingredients for another recipe starts from zero. */
    protected void startRecipe(ResourceKey<Recipe<?>> recipe) {
        if (progressRecipe != null && !progressRecipe.equals(recipe) && progress > 0) {
            progress = 0;
            markUnsaved();
        }
        progressRecipe = recipe;
    }

    protected abstract boolean isValidForSlot(int slot, ItemStack stack);

    /** Whether hoppers and pipes may put the stack into this slot (on top of {@link #isValidForSlot}). */
    protected boolean canAutomationInsert(int slot, ItemStack stack) { return true; }

    protected boolean canAutomationExtract(int slot) {
        return machine.isOutput(slot);
    }

    /** Any slot changed. */
    protected void onInventoryChanged() {}

    public abstract void serverTick();

    protected void setLit(boolean lit) {
        if (level == null) return;
        BlockState state = getBlockState();
        if (state.hasProperty(MachineBlock.LIT) && state.getValue(MachineBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, lit), 3);
        }
    }

    /** True if the whole stack fits into the output slots. Allocation-free (called every tick). */
    protected boolean canFitOutput(ItemStack stack) {
        int remaining = stack.getCount();
        for (int s = machine.firstOutputSlot(); s < machine.slotCount() && remaining > 0; s++) {
            ItemStack existing = inventory.getItem(s);
            if (existing.isEmpty()) return true;
            if (ItemStack.isSameItemSameComponents(existing, stack)) {
                remaining -= Math.max(0, existing.getMaxStackSize() - existing.getCount());
            }
        }
        return remaining <= 0;
    }

    /**
     * Inserts a stack into the output slots (without slot validation).
     *
     * @return what did not fit (empty if everything was inserted) - callers must not drop it silently
     */
    protected ItemStack insertOutput(ItemStack stack) {
        ItemStack remaining = stack.copy();
        for (int s = machine.firstOutputSlot(); s < machine.slotCount() && !remaining.isEmpty(); s++) {
            ItemStack existing = inventory.getItem(s);
            if (existing.isEmpty()) {
                inventory.setItem(s, remaining);
                return ItemStack.EMPTY;
            }
            if (ItemStack.isSameItemSameComponents(existing, remaining)) {
                int move = Math.min(existing.getMaxStackSize() - existing.getCount(), remaining.getCount());
                if (move > 0) {
                    // Via setItem (not grow in place) so setChanged/comparators fire
                    inventory.setItem(s, existing.copyWithCount(existing.getCount() + move));
                    remaining.shrink(move);
                }
            }
        }
        return remaining;
    }

    /** Safety net for output that unexpectedly doesn't fit - spit it out instead of deleting it. */
    protected void dropOverflow(ItemStack stack) {
        if (level != null && !stack.isEmpty()) Block.popResource(level, worldPosition.above(), stack);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, inventory);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out.child("Inventory"), inventory.getItems());
        out.putInt("Energy", (int) energy.amount);
        out.putInt("Progress", progress);
        out.putInt("MaxProgress", maxProgress);
        out.putInt("BurnTime", burnTime);
        out.putInt("BurnDuration", burnDuration);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        in.child("Inventory").ifPresent(items -> {
            inventory.getItems().clear();
            ContainerHelper.loadAllItems(items, inventory.getItems());
            onInventoryChanged();
        });
        in.getInt("Energy").ifPresent(energy::setStored);
        progress = in.getIntOr("Progress", 0);
        maxProgress = Math.max(1, in.getIntOr("MaxProgress", 0));
        burnTime = in.getIntOr("BurnTime", 0);
        burnDuration = in.getIntOr("BurnDuration", 0);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.highcraft." + machine.id);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new MachineMenu(machine, id, playerInventory, inventory, data,
                ContainerLevelAccess.create(level, worldPosition));
    }
}
