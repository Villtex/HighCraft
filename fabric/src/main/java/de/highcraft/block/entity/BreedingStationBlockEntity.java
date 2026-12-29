package de.highcraft.block.entity;

import de.highcraft.block.MachineType;
import de.highcraft.drug.Strain;
import de.highcraft.registry.ModBlockEntities;
import de.highcraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Breeding station: seeds of two matching strains and fertilizer become a seed of their cross ({@link Strain#cross}) with the
 * chance of that strain ({@link Strain#breedingChance}). A failed try costs one seed of each and the fertilizer. The more exotic the cross, the longer it takes. Needs no power.
 */
public class BreedingStationBlockEntity extends AbstractMachineBlockEntity {
    public static final int SLOT_MOTHER = 0, SLOT_FATHER = 1, SLOT_FERTILIZER = 2, SLOT_RESULT = 3;
    /** Seeds of each parent for one cross. */
    public static final int SEEDS = 2;

    /** What the progress belongs to; null after loading (the saved progress is kept). */
    @Nullable
    private Strain crossing;
    private ItemStack result = ItemStack.EMPTY;
    /** The last try of this cross came to nothing. */
    private boolean failed;

    public BreedingStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BREEDING_STATION.get(), pos, state, MachineType.BREEDING_STATION);
    }

    @Override
    protected boolean isValidForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_MOTHER, SLOT_FATHER -> stack.is(ModItems.CANNABIS_SEEDS.get());
            case SLOT_FERTILIZER -> stack.is(ModItems.FERTILIZER.get());
            default -> false;
        };
    }

    /** Hoppers would fill both slots with the same seeds. */
    @Override
    protected boolean canAutomationInsert(int slot, ItemStack stack) {
        if (slot > SLOT_FATHER) return true;
        ItemStack other = inventory.getItem(SLOT_FATHER - slot);
        return other.isEmpty() || Strain.get(other) != Strain.get(stack);
    }

    @Override
    public void serverTick() {
        ItemStack mother = inventory.getItem(SLOT_MOTHER), father = inventory.getItem(SLOT_FATHER);
        Strain cross = Strain.cross(Strain.get(mother), Strain.get(father));
        boolean enough = cross != null && mother.getCount() >= SEEDS && father.getCount() >= SEEDS;
        if (!enough || crossing != null && cross != crossing) {
            if (progress > 0) markUnsaved();
            progress = 0;
        }
        if (cross != crossing) {
            crossing = cross;
            failed = false;
            result = cross == null ? ItemStack.EMPTY : Strain.set(new ItemStack(ModItems.CANNABIS_SEEDS.get()), cross);
        }
        boolean canRun = enough && !inventory.getItem(SLOT_FERTILIZER).isEmpty() && canFitOutput(result);
        if (canRun) {
            maxProgress = cross.breedingTicks();
            if (++progress >= maxProgress) {
                progress = 0;
                finish(level.getRandom().nextInt(100) < cross.breedingChance());
            }
            markUnsaved();
        }
        setLit(canRun);
    }

    private void finish(boolean success) {
        failed = !success;
        use(SLOT_MOTHER, success ? SEEDS : 1);
        use(SLOT_FATHER, success ? SEEDS : 1);
        use(SLOT_FERTILIZER, 1);
        if (success) dropOverflow(insertOutput(result));
        level.playSound(null, worldPosition, success ? SoundEvents.COMPOSTER_READY : SoundEvents.COMPOSTER_EMPTY, SoundSource.BLOCKS, 1f, 1f);
    }

    @Override
    protected int getDataValue(int index) {
        return switch (index) {
            case MachineType.DATA_STATUS -> crossing == null ? 0 : crossing.breedingChance();
            case MachineType.DATA_FERTILIZED -> failed ? 1 : 0;
            default -> super.getDataValue(index);
        };
    }

    private void use(int slot, int count) {
        ItemStack stack = inventory.getItem(slot);
        inventory.setItem(slot, stack.copyWithCount(stack.getCount() - count));
    }
}
