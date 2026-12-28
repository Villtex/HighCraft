package de.highcraft.block.entity;

import de.highcraft.block.CannabisCropBlock;
import de.highcraft.block.CropQuality;
import de.highcraft.block.GrowTentBlock;
import de.highcraft.block.MachineType;
import de.highcraft.drug.Quality;
import de.highcraft.drug.Strain;
import de.highcraft.recipe.GrowingRecipe;
import de.highcraft.recipe.MachineRecipeInput;
import de.highcraft.registry.ModBlockEntities;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModRecipes;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.FilteringStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Grow tent (2 blocks tall, the block entity sits in the lower half): grows plants regardless of weather/season.
 * <ul>
 *     <li>Slot 0: seeds · slot 1: fertilizer (optional, +50 % speed, +1 quality) · slot 2: water bucket</li>
 *     <li>Light: FE power (lamp in the tent), a grow lamp nearby or open sky during the day</li>
 * </ul>
 */
public class GrowTentBlockEntity extends AbstractMachineBlockEntity {
    public static final int SLOT_SEED = 0, SLOT_FERTILIZER = 1, SLOT_WATER = 2;
    public static final int LIGHT_NONE = 0, LIGHT_SUN = 1, LIGHT_LAMP = 2, LIGHT_POWER = 3;
    private static final int ENERGY_PER_TICK = 15;
    private static final long DROPLETS_PER_MB = FluidConstants.BUCKET / 1000;
    /** How often (ticks) the surroundings (grow lamp, daylight through the roof) are re-checked. */
    private static final int ENV_INTERVAL = 40;

    /** Counts in droplets like all of Fabric; the game rules, the menu and the recipes use mB. */
    private final SingleFluidStorage tank = new SingleFluidStorage() {
        @Override
        protected long getCapacity(FluidVariant variant) { return MachineType.WATER_CAPACITY * DROPLETS_PER_MB; }

        @Override
        protected boolean canInsert(FluidVariant variant) { return variant.isOf(Fluids.WATER); }

        @Override
        protected void onFinalCommit() { markUnsaved(); }
    };
    private final Storage<FluidVariant> waterStorage = FilteringStorage.insertOnlyOf(tank);
    private int lightState;
    private boolean fertilizedCycle;
    @Nullable
    private RecipeHolder<GrowingRecipe> cachedRecipe;
    @Nullable
    private RecipeManager cachedRecipeManager;
    private boolean recipeDirty = true;
    private boolean cachedLamp;
    private boolean cachedSky;
    private int envTimer;
    /** Tents from before 1.2.1 were one block tall - their upper half is added on the first tick, or as soon as there is room. */
    private int upperHalfTimer;

    // Client rendering
    private Block displayBlock = Blocks.AIR;
    /** Strain of the plant in the tent, also what the progress belongs to. */
    private Strain strain = Strain.HEMP;
    private float displayProgress;
    @Nullable
    private BlockState renderState;
    @Nullable
    private Block renderBlock;
    private Strain renderStrain = Strain.HEMP;
    private float renderProgress = -1f;

    public GrowTentBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GROW_TENT.get(), pos, state, MachineType.GROW_TENT);
        maxProgress = 2400;
    }

    @Override
    protected boolean isValidForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_SEED -> {
                if (!(level instanceof ServerLevel server)) yield true;
                for (RecipeHolder<GrowingRecipe> r : server.recipeAccess().getAllOfType(ModRecipes.GROWING.get())) {
                    if (r.value().seed().test(stack)) yield true;
                }
                yield false;
            }
            case SLOT_FERTILIZER -> stack.is(ModItems.FERTILIZER.get()) || stack.is(Items.BONE_MEAL);
            case SLOT_WATER -> stack.is(Items.WATER_BUCKET);
            default -> false;
        };
    }

    /** Water connection for pipes and pumps (fill only). */
    public Storage<FluidVariant> waterStorage() { return waterStorage; }

    /** Water in mB. */
    public int water() { return (int) (tank.amount / DROPLETS_PER_MB); }

    private void addWater(int mb) {
        tank.amount += mb * DROPLETS_PER_MB;
        tank.variant = tank.amount > 0 ? FluidVariant.of(Fluids.WATER) : FluidVariant.blank();
    }

    @Override
    protected boolean canAutomationExtract(int slot) {
        return machine.isOutput(slot) || (slot == SLOT_WATER && inventory.getItem(slot).is(Items.BUCKET));
    }

    @Override
    protected void onInventoryChanged() {
        recipeDirty = true;
    }

    @Override
    protected int getDataValue(int index) {
        return switch (index) {
            case MachineType.DATA_WATER -> water();
            case MachineType.DATA_LIGHT -> lightState;
            case MachineType.DATA_FERTILIZED -> fertilizedCycle ? 1 : 0;
            case MachineType.DATA_MAX_PROGRESS -> maxProgress * 2;
            default -> super.getDataValue(index);
        };
    }

    @Nullable
    private RecipeHolder<GrowingRecipe> findRecipe(ServerLevel level) {
        RecipeManager recipes = level.recipeAccess();
        if (recipes != cachedRecipeManager) {
            // /reload creates a new RecipeManager - the cached holder may be outdated
            cachedRecipeManager = recipes;
            cachedRecipe = null;
            recipeDirty = true;
        }
        if (recipeDirty) {
            MachineRecipeInput input = new MachineRecipeInput(List.of(inventory.getItem(SLOT_SEED)));
            cachedRecipe = recipes.getRecipeFor(ModRecipes.GROWING.get(), input, level, cachedRecipe).orElse(null);
            recipeDirty = false;
            if (cachedRecipe != null) startRecipe(cachedRecipe.id()); // other seeds start from zero
        }
        return cachedRecipe;
    }

    private int computeLight(ServerLevel level) {
        if (energy.amount >= ENERGY_PER_TICK) return LIGHT_POWER;
        if (--envTimer <= 0) {
            envTimer = ENV_INTERVAL;
            cachedLamp = CropQuality.hasGrowLampNearby(level, worldPosition.below(2));
            // Daylight has to reach the roof: above the upper half (or above a legacy one-block tent)
            cachedSky = level.canSeeSky(worldPosition.above(GrowTentBlock.hasUpperHalf(level, worldPosition) ? 2 : 1));
        }
        if (cachedLamp) return LIGHT_LAMP;
        if (cachedSky && level.isBrightOutside()) return LIGHT_SUN;
        return LIGHT_NONE;
    }

    @Override
    public void serverTick() {
        if (!(level instanceof ServerLevel server)) return;
        if (--upperHalfTimer <= 0) {
            upperHalfTimer = ENV_INTERVAL;
            GrowTentBlock.restoreUpperHalf(level, worldPosition, getBlockState());
        }
        // Water bucket -> tank
        ItemStack bucket = inventory.getItem(SLOT_WATER);
        if (bucket.is(Items.WATER_BUCKET) && water() + 1000 <= MachineType.WATER_CAPACITY) {
            addWater(1000);
            inventory.setItem(SLOT_WATER, new ItemStack(Items.BUCKET));
        }

        RecipeHolder<GrowingRecipe> holder = findRecipe(server);
        int newLight = computeLight(server);
        if (newLight != lightState) {
            lightState = newLight;
            markUnsaved();
        }
        boolean newStrain = false;
        if (holder != null && strain != Strain.get(inventory.getItem(SLOT_SEED))) {
            strain = Strain.get(inventory.getItem(SLOT_SEED));
            progress = 0;                                       // like other seeds: from zero
            newStrain = true;
            markUnsaved();
        }
        Block newDisplay = holder == null ? Blocks.AIR : holder.value().displayBlock();

        boolean canRun = holder != null && lightState != LIGHT_NONE && water() >= holder.value().water()
                && hasOutputSpace(holder.value());
        if (canRun) {
            GrowingRecipe recipe = holder.value();
            maxProgress = Math.max(20, Math.round(recipe.growthTime() / strain.growth()));
            if (progress == 0) {
                ItemStack fert = inventory.getItem(SLOT_FERTILIZER);
                fertilizedCycle = !fert.isEmpty();
                if (fertilizedCycle) {
                    fert = fert.copy();
                    fert.shrink(1);
                    inventory.setItem(SLOT_FERTILIZER, fert);
                }
            }
            if (lightState == LIGHT_POWER) energy.consume(ENERGY_PER_TICK);
            int step = fertilizedCycle ? 3 : 2;            // fertilizer: +50 %
            if (lightState == LIGHT_SUN) step = Math.max(1, step - 1); // sun in the tent: slower
            progress += step;
            if (progress >= maxProgress * 2) {
                harvest(recipe);
                progress = 0;
                fertilizedCycle = false;
            }
            markUnsaved();
        }
        float shown = holder == null ? 0f : Math.min(1f, progress / (float) (maxProgress * 2));
        // Only send to clients on a visible change (8 stages)
        if (newStrain || newDisplay != displayBlock || (int) (shown * 8) != (int) (displayProgress * 8)) {
            displayBlock = newDisplay;
            displayProgress = shown;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        setLit(canRun && lightState == LIGHT_POWER);
    }

    /** Whether every output has a free or stackable slot. Allocation-free (called every tick). */
    private boolean hasOutputSpace(GrowingRecipe recipe) {
        for (GrowingRecipe.Output o : recipe.outputs()) {
            ItemStackTemplate out = o.stack();
            boolean fits = false;
            for (int s = machine.firstOutputSlot(); s < machine.slotCount() && !fits; s++) {
                ItemStack existing = inventory.getItem(s);
                fits = existing.isEmpty() || existing.is(out.item()) && existing.getCount() + out.count() + extraBuds(existing) <= existing.getMaxStackSize()
                        && (!existing.is(Strain.GOODS) || Strain.get(existing) == strain);
            }
            if (!fits) return false;
        }
        return true;
    }

    private int extraBuds(ItemStack stack) { return stack.is(ModItems.CANNABIS_BUD.get()) ? strain.extraBuds() : 0; }

    private void harvest(GrowingRecipe recipe) {
        addWater(-recipe.water());
        ItemStack seed = inventory.getItem(SLOT_SEED).copy();
        seed.shrink(1);
        inventory.setItem(SLOT_SEED, seed);

        int quality = 1;
        if (fertilizedCycle) quality++;
        if (lightState == LIGHT_POWER || lightState == LIGHT_LAMP) quality++;
        if (water() >= MachineType.WATER_CAPACITY / 2) quality++;
        if (level.getRandom().nextFloat() < 0.3f) quality++;

        for (GrowingRecipe.Output o : recipe.outputs()) {
            if (level.getRandom().nextFloat() <= o.chance()) {
                ItemStack out = o.stack().create();
                out.grow(extraBuds(out));
                Strain.set(out, strain);
                if (!out.is(ItemTags.VILLAGER_PLANTABLE_SEEDS) && !isSeed(out)) Quality.set(out, quality);
                // hasOutputSpace can't know the rolled quality (different qualities don't stack) - never delete the rest
                dropOverflow(insertOutput(out));
            }
        }
    }

    private static boolean isSeed(ItemStack stack) {
        return stack.is(ModItems.CANNABIS_SEEDS.get()) || stack.is(ModItems.TOBACCO_SEEDS.get())
                || stack.is(ModItems.COCA_SEEDS.get()) || stack.is(ModItems.POPPY_SEEDS.get())
                || stack.is(ModItems.MUSHROOM_SPORES.get()) || stack.is(ModItems.HOP_RHIZOME.get()) || stack.is(ModItems.VINE_CUTTING.get());
    }

    public Block displayBlock() { return displayBlock; }
    public float displayProgress() { return displayProgress; }

    /**
     * Block state of the plant shown in the tent, or {@code null} if empty. Cached for the renderer -
     * it only changes with the synced display values (8 growth stages).
     */
    @Nullable
    public BlockState renderState() {
        if (displayBlock == Blocks.AIR) return null;
        if (renderBlock != displayBlock || renderStrain != strain || renderProgress != displayProgress) {
            renderBlock = displayBlock;
            renderStrain = strain;
            renderProgress = displayProgress;
            BlockState state = displayBlock.defaultBlockState();
            if (displayBlock.getStateDefinition().getProperty("age") instanceof IntegerProperty age) {
                int max = 0;
                for (int v : age.getPossibleValues()) max = Math.max(max, v);
                state = state.setValue(age, Math.min(max, (int) Math.floor(displayProgress * (max + 1))));
            }
            if (state.hasProperty(CannabisCropBlock.STRAIN)) state = state.setValue(CannabisCropBlock.STRAIN, strain);
            renderState = state;
        }
        return renderState;
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("Water", water());
        out.putBoolean("Fertilized", fertilizedCycle);
        out.putString("Display", BuiltInRegistries.BLOCK.getKey(displayBlock).toString());
        out.putFloat("DisplayProgress", displayProgress);
        out.store("Strain", Strain.CODEC, strain);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        tank.amount = 0;
        addWater(Math.clamp(in.getIntOr("Water", 0), 0, MachineType.WATER_CAPACITY));
        fertilizedCycle = in.getBooleanOr("Fertilized", false);
        Identifier id = Identifier.tryParse(in.getStringOr("Display", ""));
        displayBlock = id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.getValue(id);
        displayProgress = in.getFloatOr("DisplayProgress", 0);
        strain = in.read("Strain", Strain.CODEC).orElse(Strain.HEMP);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Display", BuiltInRegistries.BLOCK.getKey(displayBlock).toString());
        tag.putFloat("DisplayProgress", displayProgress);
        tag.putString("Strain", strain.getSerializedName());
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
