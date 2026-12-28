package de.highcraft.recipe;

import de.highcraft.drug.Quality;
import de.highcraft.drug.Strain;
import de.highcraft.registry.ModRecipes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * Shapeless crafting recipe that carries the average quality and the common strain of the ingredients over to the result.
 * Same JSON format as {@code minecraft:crafting_shapeless}, type {@code highcraft:quality_shapeless}.
 */
public class QualityShapelessRecipe extends ShapelessRecipe {
    private QualityShapelessRecipe(ShapelessRecipe base) {
        super(base.commonInfo, base.bookInfo, base.result, base.ingredients);
    }

    /** Typed as its base class, because that is what {@link ShapelessRecipe#getSerializer} demands. */
    public static RecipeSerializer<ShapelessRecipe> serializer() {
        return new RecipeSerializer<>(ShapelessRecipe.MAP_CODEC.xmap(QualityShapelessRecipe::new, r -> r),
                ShapelessRecipe.STREAM_CODEC.map(QualityShapelessRecipe::new, r -> r));
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack out = Strain.set(super.assemble(input), Strain.common(input.items()));
        int q = Quality.average(input.items());
        return q > 0 ? Quality.set(out, q) : out;
    }

    @Override
    public RecipeSerializer<ShapelessRecipe> getSerializer() { return ModRecipes.QUALITY_SHAPELESS.get(); }
}
