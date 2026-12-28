package de.highcraft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import de.highcraft.recipe.MachineRecipeDisplay;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModRecipes;
import net.minecraft.client.gui.screens.recipebook.CraftingRecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.ArrayList;
import java.util.List;

/** One more tab in the recipe book of inventory and crafting table: what the machines make. */
@Mixin(CraftingRecipeBookComponent.class)
abstract class CraftingRecipeBookComponentMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;<init>(Lnet/minecraft/world/inventory/RecipeBookMenu;Ljava/util/List;)V"))
    private static List<RecipeBookComponent.TabInfo> highcraft$machineTab(List<RecipeBookComponent.TabInfo> tabs) {
        List<RecipeBookComponent.TabInfo> all = new ArrayList<>(tabs);
        all.add(new RecipeBookComponent.TabInfo(ModItems.LAB_STATION.get(), ModRecipes.MACHINES.get()));
        return all;
    }

    @ModifyReturnValue(method = "canDisplay", at = @At("RETURN"))
    private boolean highcraft$showMachines(boolean can, RecipeDisplay display) { return can || display instanceof MachineRecipeDisplay; }
}
