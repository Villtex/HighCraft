package de.highcraft.mixin.client;

import de.highcraft.recipe.MachineRecipeDisplay;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A click on a machine recipe does nothing: it does not belong into a crafting grid (the server would refuse it anyway). */
@Mixin(RecipeBookComponent.class)
abstract class RecipeBookComponentMixin {
    @Inject(method = "tryPlaceRecipe", at = @At("HEAD"), cancellable = true)
    private void highcraft$onlyToLookAt(RecipeCollection collection, RecipeDisplayId recipe, boolean useMaxItems, CallbackInfo ci) {
        if (collection.getRecipes().stream().anyMatch(e -> e.id().equals(recipe) && e.display() instanceof MachineRecipeDisplay)) ci.cancel();
    }
}
