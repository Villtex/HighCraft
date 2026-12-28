package de.highcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import de.highcraft.recipe.MachineRecipeDisplay;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Machine recipes in the recipe book know themselves whether the ingredients are there. */
@Mixin(RecipeDisplayEntry.class)
abstract class RecipeDisplayEntryMixin {
    @Shadow @Final private RecipeDisplay display;

    @ModifyReturnValue(method = "canCraft", at = @At("RETURN"))
    private boolean highcraft$machine(boolean can, StackedItemContents contents) {
        return display instanceof MachineRecipeDisplay machine ? machine.canMake(contents) : can;
    }
}
