package de.highcraft.block.entity;

import de.highcraft.drug.Quality;
import de.highcraft.drug.Strain;
import de.highcraft.recipe.MachineRecipe;
import de.highcraft.recipe.MachineRecipeInput;
import de.highcraft.registry.ModBlockEntities;
import de.highcraft.registry.ModRecipes;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class DryingRackBlockEntity extends BlockEntity {
    public static final int SLOTS = 4;
    /** How often (ticks) the surroundings (sky, rain, biome) are re-checked. */
    private static final int SPEED_INTERVAL = 20;

    private final MachineInventory inventory = new MachineInventory(SLOTS) {
        @Override
        public int getMaxStackSize() { return 1; }

        @Override
        public void setChanged() {
            // Whatever hangs in a slot next starts from zero
            for (int i = 0; i < SLOTS; i++) if (getItem(i).isEmpty()) progress[i] = total[i] = 0;
            changed();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) { return canDry(stack); }

        @Override
        protected boolean canAutomationInsert(int slot, ItemStack stack) { return true; }

        @Override
        protected boolean canAutomationExtract(int slot) { return !isDrying(slot); }
    };
    private final Storage<ItemVariant> itemStorage = ContainerStorage.of(inventory, Direction.UP); // all sides are equal
    private final int[] progress = new int[SLOTS];
    private final int[] total = new int[SLOTS];

    // Per-slot recipe cache, keyed by the identity of the stack it was looked up for -
    // a replaced slot (or a /reload) automatically triggers a new lookup.
    @SuppressWarnings("unchecked")
    private final RecipeHolder<MachineRecipe>[] slotRecipes = new RecipeHolder[SLOTS];
    private final ItemStack[] slotRecipeKeys = new ItemStack[SLOTS];
    @Nullable
    private RecipeManager cachedRecipeManager;
    private int cachedSpeed;
    private int speedTimer;

    public DryingRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRYING_RACK.get(), pos, state);
    }

    /** What hoppers and pipes see: they take only what is dry. */
    public Storage<ItemVariant> itemStorage() { return itemStorage; }
    public NonNullList<ItemStack> items() { return inventory.getItems(); }

    public float progress(int slot) {
        return total[slot] <= 0 ? 0 : progress[slot] / (float) total[slot];
    }

    private Optional<RecipeHolder<MachineRecipe>> recipeFor(ItemStack stack) {
        if (level == null || stack.isEmpty()) return Optional.empty();
        MachineRecipeInput input = new MachineRecipeInput(List.of(stack));
        return level instanceof ServerLevel server ? server.recipeAccess().getRecipeFor(ModRecipes.DRYING.get(), input, level)
                : level.recipeAccess().getSynchronizedRecipes().getFirstMatch(ModRecipes.DRYING.get(), input, level);
    }

    /** Cached drying recipe of the item hanging in {@code slot} (null = empty or already dried). */
    @Nullable
    private RecipeHolder<MachineRecipe> slotRecipe(int slot) {
        if (!(level instanceof ServerLevel server)) return null;
        RecipeManager recipes = server.recipeAccess();
        if (recipes != cachedRecipeManager) {
            cachedRecipeManager = recipes;
            Arrays.fill(slotRecipeKeys, null);
        }
        ItemStack stack = inventory.getItem(slot);
        if (slotRecipeKeys[slot] != stack) {
            slotRecipeKeys[slot] = stack;
            slotRecipes[slot] = recipeFor(stack).orElse(null);
        }
        return slotRecipes[slot];
    }

    /** True if the item in the slot still needs drying. */
    private boolean isDrying(int slot) {
        return slotRecipe(slot) != null;
    }

    public boolean canDry(ItemStack stack) {
        return recipeFor(stack).isPresent();
    }

    public boolean addItem(ItemStack stack) {
        for (int i = 0; i < SLOTS; i++) {
            if (inventory.getItem(i).isEmpty()) {
                inventory.setItem(i, stack.split(1));
                if (level != null) level.playSound(null, worldPosition, SoundEvents.AZALEA_LEAVES.placeSound().orElseThrow().value(), SoundSource.BLOCKS, 0.8f, 1.1f);
                return true;
            }
        }
        return false;
    }

    /** Prefers finished dried goods, otherwise takes the most recently hung part. */
    public ItemStack takeItem() {
        for (int i = 0; i < SLOTS; i++) {
            if (!inventory.getItem(i).isEmpty() && !isDrying(i)) return remove(i);
        }
        for (int i = SLOTS - 1; i >= 0; i--) {
            if (!inventory.getItem(i).isEmpty()) return remove(i);
        }
        return ItemStack.EMPTY;
    }

    private ItemStack remove(int i) {
        ItemStack s = inventory.getItem(i);
        inventory.setItem(i, ItemStack.EMPTY);
        return s;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, inventory);
    }

    /** Drying speed depending on the surroundings. */
    private int speed() {
        if (level == null) return 1;
        boolean sky = level.canSeeSky(worldPosition.above());
        if (sky && level.isRainingAt(worldPosition.above())) return 0;
        float temp = level.getBiome(worldPosition).value().getBaseTemperature();
        int s = 2;
        if (temp >= 1.0f) s += 1;               // desert, savanna, nether
        if (sky && level.isBrightOutside()) s += 1;
        if (temp < 0.2f) s -= 1;
        return Math.max(1, s);
    }

    public void serverTick() {
        if (level == null || level.getGameTime() % 2 != 0 || inventory.isEmpty()) return;
        if (--speedTimer <= 0) {
            speedTimer = SPEED_INTERVAL / 2; // serverTick only runs every 2nd tick
            cachedSpeed = speed();
        }
        int speed = cachedSpeed;
        if (speed == 0) return;
        boolean dirty = false;
        boolean progressed = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            RecipeHolder<MachineRecipe> r = slotRecipe(i);
            if (r == null) continue;
            total[i] = r.value().processingTime();
            progress[i] += speed;
            progressed = true;
            if (progress[i] >= total[i]) {
                ItemStack result = r.value().result().create();
                int q = Quality.get(stack);
                if (q > 0) Quality.set(result, q);
                Strain.set(result, Strain.get(stack));
                progress[i] = 0;
                total[i] = 0;
                inventory.setItem(i, result);
                dirty = true;
            }
        }
        if (dirty) {
            level.playSound(null, worldPosition, SoundEvents.GRASS.breakSound().orElseThrow().value(), SoundSource.BLOCKS, 0.4f, 1.6f);
        } else if (progressed) {
            // Progress only: mark for saving without neighbour updates (see AbstractMachineBlockEntity#markUnsaved)
            level.blockEntityChanged(worldPosition);
        }
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, inventory.getItems(), true);
        out.putIntArray("Progress", progress);
        out.putIntArray("Total", total);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        inventory.getItems().clear();
        ContainerHelper.loadAllItems(in, inventory.getItems());
        int[] p = in.getIntArray("Progress").orElse(new int[SLOTS]);
        int[] t = in.getIntArray("Total").orElse(new int[SLOTS]);
        for (int i = 0; i < SLOTS; i++) {
            progress[i] = i < p.length ? p[i] : 0;
            total[i] = i < t.length ? t[i] : 0;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) { return saveCustomOnly(registries); }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
