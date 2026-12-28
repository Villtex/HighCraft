package de.highcraft.registry;

import de.highcraft.HighCraft;
import de.highcraft.recipe.GrowingRecipe;
import de.highcraft.recipe.MachineRecipe;
import de.highcraft.recipe.MachineRecipeDisplay;
import de.highcraft.recipe.QualityShapelessRecipe;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import java.util.function.Supplier;

public final class ModRecipes {
    public static final Registrar<RecipeType<?>> RECIPE_TYPES = new Registrar<>(BuiltInRegistries.RECIPE_TYPE);
    public static final Registrar<RecipeSerializer<?>> RECIPE_SERIALIZERS = new Registrar<>(BuiltInRegistries.RECIPE_SERIALIZER);

    public static final Reg<RecipeType<MachineRecipe>> DRYING = type("drying");
    public static final Reg<RecipeType<MachineRecipe>> GRINDING = type("grinding");
    public static final Reg<RecipeType<MachineRecipe>> EXTRACTING = type("extracting");
    public static final Reg<RecipeType<MachineRecipe>> LAB = type("lab");
    public static final Reg<RecipeType<MachineRecipe>> PRESSING = type("pressing");
    public static final Reg<RecipeType<GrowingRecipe>> GROWING = type("growing");
    public static final Reg<RecipeType<MachineRecipe>> REACTING = type("reacting");
    public static final Reg<RecipeType<MachineRecipe>> CRYSTALLIZING = type("crystallizing");
    public static final Reg<RecipeType<MachineRecipe>> PILL_PRESSING = type("pill_pressing");
    public static final Reg<RecipeType<MachineRecipe>> ROSIN_PRESSING = type("rosin_pressing");
    public static final Reg<RecipeType<MachineRecipe>> BREWING = type("brewing");
    public static final Reg<RecipeType<MachineRecipe>> FERMENTING = type("fermenting");
    public static final Reg<RecipeType<MachineRecipe>> DISTILLING = type("distilling");
    public static final Reg<RecipeType<MachineRecipe>> AGING = type("aging");

    public static final Reg<RecipeSerializer<MachineRecipe>> DRYING_SERIALIZER = serializer("drying", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.DRYING));
    public static final Reg<RecipeSerializer<MachineRecipe>> GRINDING_SERIALIZER = serializer("grinding", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.GRINDING));
    public static final Reg<RecipeSerializer<MachineRecipe>> EXTRACTING_SERIALIZER = serializer("extracting", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.EXTRACTING));
    public static final Reg<RecipeSerializer<MachineRecipe>> LAB_SERIALIZER = serializer("lab", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.LAB));
    public static final Reg<RecipeSerializer<MachineRecipe>> PRESSING_SERIALIZER = serializer("pressing", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.PRESSING));
    public static final Reg<RecipeSerializer<MachineRecipe>> REACTING_SERIALIZER = serializer("reacting", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.REACTING));
    public static final Reg<RecipeSerializer<MachineRecipe>> CRYSTALLIZING_SERIALIZER = serializer("crystallizing", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.CRYSTALLIZING));
    public static final Reg<RecipeSerializer<MachineRecipe>> PILL_PRESSING_SERIALIZER = serializer("pill_pressing", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.PILL_PRESSING));
    public static final Reg<RecipeSerializer<MachineRecipe>> ROSIN_PRESSING_SERIALIZER = serializer("rosin_pressing", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.ROSIN_PRESSING));
    public static final Reg<RecipeSerializer<MachineRecipe>> BREWING_SERIALIZER = serializer("brewing", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.BREWING));
    public static final Reg<RecipeSerializer<MachineRecipe>> FERMENTING_SERIALIZER = serializer("fermenting", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.FERMENTING));
    public static final Reg<RecipeSerializer<MachineRecipe>> DISTILLING_SERIALIZER = serializer("distilling", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.DISTILLING));
    public static final Reg<RecipeSerializer<MachineRecipe>> AGING_SERIALIZER = serializer("aging", () -> MachineRecipe.createSerializer(MachineRecipe.Kind.AGING));
    public static final Reg<RecipeSerializer<GrowingRecipe>> GROWING_SERIALIZER = serializer("growing", () -> GrowingRecipe.SERIALIZER);
    public static final Reg<RecipeSerializer<ShapelessRecipe>> QUALITY_SHAPELESS = serializer("quality_shapeless", QualityShapelessRecipe::serializer);

    /** Tab of the recipe book for everything the machines make. Only in the Fabric version. */
    public static final Reg<RecipeBookCategory> MACHINES = new Registrar<>(BuiltInRegistries.RECIPE_BOOK_CATEGORY).register("machines", RecipeBookCategory::new);

    static {
        new Registrar<>(BuiltInRegistries.RECIPE_DISPLAY).register("machine", () -> MachineRecipeDisplay.TYPE);
    }

    /** All of them are sent to the client: the drying rack asks there what it can dry, and JEI shows the recipes. */
    private static <T extends Recipe<?>> Reg<RecipeSerializer<T>> serializer(String name, Supplier<RecipeSerializer<T>> factory) {
        Reg<RecipeSerializer<T>> serializer = RECIPE_SERIALIZERS.register(name, factory);
        RecipeSynchronization.synchronizeRecipeSerializer(serializer.get());
        return serializer;
    }

    private static <T extends Recipe<?>> Reg<RecipeType<T>> type(String name) {
        return RECIPE_TYPES.register(name, () -> new RecipeType<>() {
            @Override
            public String toString() { return HighCraft.id(name).toString(); }
        });
    }

    private ModRecipes() {}
}
