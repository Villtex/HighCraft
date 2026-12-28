package de.highcraft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import de.highcraft.registry.ModRecipes;
import net.minecraft.client.gui.screens.recipebook.SearchRecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/** The first tab with the search finds machine recipes as well. */
@Mixin(SearchRecipeBookCategory.class)
abstract class SearchRecipeBookCategoryMixin {
    @ModifyReturnValue(method = "includedCategories", at = @At("RETURN"))
    private List<RecipeBookCategory> highcraft$machines(List<RecipeBookCategory> categories) {
        if ((Object) this != SearchRecipeBookCategory.CRAFTING) return categories;
        List<RecipeBookCategory> all = new ArrayList<>(categories);
        all.add(ModRecipes.MACHINES.get());
        return all;
    }
}
