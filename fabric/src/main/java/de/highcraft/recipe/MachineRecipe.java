package de.highcraft.recipe;

import net.minecraft.world.item.crafting.Recipe;

// placeholder until part 3
public abstract class MachineRecipe implements Recipe<MachineRecipeInput> {
    public enum Kind {
        DRYING(1200, 1), GRINDING(160, 1), EXTRACTING(240, 2), LAB(320, 3), PRESSING(200, 1),
        REACTING(400, 3), CRYSTALLIZING(600, 1), PILL_PRESSING(120, 3);

        public final int defaultTime;
        public final int maxIngredients;

        Kind(int defaultTime, int maxIngredients) {
            this.defaultTime = defaultTime;
            this.maxIngredients = maxIngredients;
        }
    }
}
