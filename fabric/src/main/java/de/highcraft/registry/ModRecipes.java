package de.highcraft.registry;

import de.highcraft.HighCraft;
import de.highcraft.recipe.GrowingRecipe;
import de.highcraft.recipe.MachineRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeType;

/** Only the recipe types so far; the serializers follow in part 3. */
public final class ModRecipes {
    public static final Registrar<RecipeType<?>> RECIPE_TYPES = new Registrar<>(BuiltInRegistries.RECIPE_TYPE);

    public static final Reg<RecipeType<MachineRecipe>> DRYING = type("drying");
    public static final Reg<RecipeType<MachineRecipe>> GRINDING = type("grinding");
    public static final Reg<RecipeType<MachineRecipe>> EXTRACTING = type("extracting");
    public static final Reg<RecipeType<MachineRecipe>> LAB = type("lab");
    public static final Reg<RecipeType<MachineRecipe>> PRESSING = type("pressing");
    public static final Reg<RecipeType<GrowingRecipe>> GROWING = type("growing");
    public static final Reg<RecipeType<MachineRecipe>> REACTING = type("reacting");
    public static final Reg<RecipeType<MachineRecipe>> CRYSTALLIZING = type("crystallizing");
    public static final Reg<RecipeType<MachineRecipe>> PILL_PRESSING = type("pill_pressing");

    private static <T extends net.minecraft.world.item.crafting.Recipe<?>> Reg<RecipeType<T>> type(String name) {
        return RECIPE_TYPES.register(name, () -> new RecipeType<>() {
            @Override
            public String toString() { return HighCraft.id(name).toString(); }
        });
    }

    private ModRecipes() {}
}
