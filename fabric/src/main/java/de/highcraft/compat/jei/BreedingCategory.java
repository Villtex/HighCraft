package de.highcraft.compat.jei;

import de.highcraft.block.entity.BreedingStationBlockEntity;
import de.highcraft.drug.Strain;
import de.highcraft.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Breeding station: seeds of both parents and fertilizer -> with some luck a seed of the cross. */
public class BreedingCategory extends AbstractRecipeCategory<Strain> {
    public BreedingCategory(IGuiHelper gui, IRecipeType<Strain> type) {
        super(type, Component.translatable("block.highcraft.breeding_station"), gui.createDrawableItemLike(ModItems.BREEDING_STATION.get()), 150, 40);
    }

    private static ItemStack seeds(Strain strain, int count) { return Strain.set(new ItemStack(ModItems.CANNABIS_SEEDS.get(), count), strain); }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Strain cross, IFocusGroup focuses) {
        builder.addInputSlot(4, 14).setStandardSlotBackground().add(seeds(cross.mother(), BreedingStationBlockEntity.SEEDS));
        builder.addInputSlot(24, 14).setStandardSlotBackground().add(seeds(cross.father(), BreedingStationBlockEntity.SEEDS));
        builder.addInputSlot(44, 14).setStandardSlotBackground().add(new ItemStack(ModItems.FERTILIZER.get()));
        builder.addOutputSlot(98, 14).setOutputSlotBackground().add(seeds(cross, 1));
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Strain cross, IFocusGroup focuses) {
        builder.addAnimatedRecipeArrowWidget(cross.breedingTicks()).setPosition(66, 14);
        builder.addText(Component.translatable("jei.highcraft.breeding", Component.translatable("strain.highcraft." + cross.getSerializedName()), cross.breedingChance()), 142, 10).setPosition(4, 1).setColor(0xFF606060);
        builder.addText(Component.translatable("report.highcraft.minutes", cross.breedingTicks() / 1200), 30, 10).setPosition(120, 18).setColor(0xFF606060);
    }

    @Override
    public net.minecraft.resources.Identifier getIdentifier(Strain cross) { return de.highcraft.HighCraft.id("breeding/" + cross.getSerializedName()); }
}
