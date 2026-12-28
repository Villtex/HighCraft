package de.highcraft.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModRecipes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * Grow tent recipe: seeds -> harvest (with chances).
 * {@code display_block} decides which plant is rendered inside the tent.
 */
public class GrowingRecipe implements Recipe<MachineRecipeInput> {

    public record Output(ItemStackTemplate stack, float chance) {
        public static final Codec<Output> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStackTemplate.CODEC.fieldOf("item").forGetter(Output::stack),
                Codec.floatRange(0f, 1f).optionalFieldOf("chance", 1f).forGetter(Output::chance)
        ).apply(i, Output::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Output> STREAM_CODEC = StreamCodec.composite(
                ItemStackTemplate.STREAM_CODEC, Output::stack,
                ByteBufCodecs.FLOAT, Output::chance,
                Output::new);
    }

    private final Ingredient seed;
    private final List<Output> outputs;
    private final int growthTime;
    private final int water;
    private final Block displayBlock;

    public GrowingRecipe(Ingredient seed, List<Output> outputs, int growthTime, int water, Block displayBlock) {
        this.seed = seed;
        this.outputs = List.copyOf(outputs);
        this.growthTime = growthTime;
        this.water = water;
        this.displayBlock = displayBlock;
    }

    public Ingredient seed() { return seed; }
    public List<Output> outputs() { return outputs; }
    public int growthTime() { return growthTime; }
    public int water() { return water; }
    public Block displayBlock() { return displayBlock; }

    @Override
    public boolean matches(MachineRecipeInput input, Level level) {
        return !input.getItem(0).isEmpty() && seed.test(input.getItem(0));
    }

    @Override
    public ItemStack assemble(MachineRecipeInput input) {
        return outputs.isEmpty() ? ItemStack.EMPTY : outputs.get(0).stack().create();
    }

    @Override
    public boolean isSpecial() { return true; }

    @Override
    public boolean showNotification() { return false; }

    @Override
    public String group() { return ""; }

    @Override
    public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }

    @Override
    public RecipeBookCategory recipeBookCategory() { return ModRecipes.MACHINES.get(); }

    /** The book shows the main harvest. */
    @Override
    public List<RecipeDisplay> display() {
        return outputs.isEmpty() ? List.of()
                : MachineRecipeDisplay.of(List.of(new SizedIngredient(seed, 1)), outputs.getFirst().stack(), ModItems.GROW_TENT.get(), growthTime);
    }

    @Override
    public RecipeSerializer<GrowingRecipe> getSerializer() { return ModRecipes.GROWING_SERIALIZER.get(); }

    @Override
    public RecipeType<GrowingRecipe> getType() { return ModRecipes.GROWING.get(); }

    public static final RecipeSerializer<GrowingRecipe> SERIALIZER = new RecipeSerializer<>(
            RecordCodecBuilder.mapCodec(i -> i.group(
                    Ingredient.CODEC.fieldOf("seed").forGetter(GrowingRecipe::seed),
                    Output.CODEC.listOf().fieldOf("outputs").forGetter(GrowingRecipe::outputs),
                    Codec.INT.optionalFieldOf("growth_time", 2400).forGetter(GrowingRecipe::growthTime),
                    Codec.INT.optionalFieldOf("water", 250).forGetter(GrowingRecipe::water),
                    BuiltInRegistries.BLOCK.byNameCodec().fieldOf("display_block").forGetter(GrowingRecipe::displayBlock)
            ).apply(i, GrowingRecipe::new)),
            StreamCodec.composite(
                    Ingredient.CONTENTS_STREAM_CODEC, GrowingRecipe::seed,
                    Output.STREAM_CODEC.apply(ByteBufCodecs.list()), GrowingRecipe::outputs,
                    ByteBufCodecs.VAR_INT, GrowingRecipe::growthTime,
                    ByteBufCodecs.VAR_INT, GrowingRecipe::water,
                    ByteBufCodecs.registry(Registries.BLOCK), GrowingRecipe::displayBlock,
                    GrowingRecipe::new));
}
