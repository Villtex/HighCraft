package de.highcraft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.highcraft.client.MachineRecipeTooltip;
import de.highcraft.recipe.MachineRecipeDisplay;
import net.minecraft.client.gui.screens.recipebook.RecipeButton;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;

/** Machine recipes tell in their tooltip which machine makes them and out of what. */
@Mixin(RecipeButton.class)
abstract class RecipeButtonMixin {
    @Shadow private RecipeCollection collection;

    @Shadow public abstract RecipeDisplayId getCurrentRecipe();

    @ModifyExpressionValue(method = "createTooltip", at = @At(value = "NEW", target = "(Ljava/util/Collection;)Ljava/util/ArrayList;"))
    private ArrayList<Component> highcraft$machine(ArrayList<Component> lines) {
        RecipeDisplayId current = getCurrentRecipe();
        collection.getRecipes().stream().filter(e -> e.id().equals(current)).findFirst().ifPresent(e -> {
            if (e.display() instanceof MachineRecipeDisplay machine) MachineRecipeTooltip.add(machine, lines);
        });
        return lines;
    }
}
