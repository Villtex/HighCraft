package de.highcraft.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModRecipes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Shared recipe class of all processing machines (drying rack, grinder, extractor, lab, press).
 * Ingredients are shapeless (order doesn't matter) and can require amounts.
 *
 * <pre>
 * {
 *   "type": "highcraft:grinding",
 *   "ingredients": [ { "ingredient": "highcraft:dried_cannabis_bud", "count": 1 } ],
 *   "result": { "id": "highcraft:ground_cannabis", "count": 2 },
 *   "processing_time": 160
 * }
 * </pre>
 */
public class MachineRecipe implements Recipe<MachineRecipeInput> {

    public enum Kind {
        DRYING(1200, 1), GRINDING(160, 1), EXTRACTING(240, 2), LAB(320, 3), PRESSING(200, 1),
        REACTING(400, 3), CRYSTALLIZING(600, 1), PILL_PRESSING(120, 3), ROSIN_PRESSING(240, 2),
        BREWING(400, 3), FERMENTING(2400, 2), DISTILLING(400, 2), AGING(2400, 2);

        public final int defaultTime;
        public final int maxIngredients;

        Kind(int defaultTime, int maxIngredients) {
            this.defaultTime = defaultTime;
            this.maxIngredients = maxIngredients;
        }

        public RecipeType<MachineRecipe> type() {
            return switch (this) {
                case DRYING -> ModRecipes.DRYING.get();
                case GRINDING -> ModRecipes.GRINDING.get();
                case EXTRACTING -> ModRecipes.EXTRACTING.get();
                case LAB -> ModRecipes.LAB.get();
                case PRESSING -> ModRecipes.PRESSING.get();
                case REACTING -> ModRecipes.REACTING.get();
                case CRYSTALLIZING -> ModRecipes.CRYSTALLIZING.get();
                case PILL_PRESSING -> ModRecipes.PILL_PRESSING.get();
                case ROSIN_PRESSING -> ModRecipes.ROSIN_PRESSING.get();
                case BREWING -> ModRecipes.BREWING.get();
                case FERMENTING -> ModRecipes.FERMENTING.get();
                case DISTILLING -> ModRecipes.DISTILLING.get();
                case AGING -> ModRecipes.AGING.get();
            };
        }

        /** Item of the block that works with it. */
        public Item station() {
            return switch (this) {
                case DRYING -> ModItems.DRYING_RACK.get();
                case GRINDING -> ModItems.GRINDER.get();
                case EXTRACTING -> ModItems.EXTRACTOR.get();
                case LAB -> ModItems.LAB_STATION.get();
                case PRESSING -> ModItems.PRESS.get();
                case REACTING -> ModItems.CHEMICAL_REACTOR.get();
                case CRYSTALLIZING -> ModItems.CRYSTALLIZER.get();
                case PILL_PRESSING -> ModItems.PILL_PRESS.get();
                case ROSIN_PRESSING -> ModItems.ROSIN_PRESS.get();
                case BREWING -> ModItems.BREW_KETTLE.get();
                case FERMENTING -> ModItems.FERMENTATION_VAT.get();
                case DISTILLING -> ModItems.POT_STILL.get();
                case AGING -> ModItems.OAK_CASK.get();
            };
        }

        public RecipeSerializer<MachineRecipe> serializer() {
            return switch (this) {
                case DRYING -> ModRecipes.DRYING_SERIALIZER.get();
                case GRINDING -> ModRecipes.GRINDING_SERIALIZER.get();
                case EXTRACTING -> ModRecipes.EXTRACTING_SERIALIZER.get();
                case LAB -> ModRecipes.LAB_SERIALIZER.get();
                case PRESSING -> ModRecipes.PRESSING_SERIALIZER.get();
                case REACTING -> ModRecipes.REACTING_SERIALIZER.get();
                case CRYSTALLIZING -> ModRecipes.CRYSTALLIZING_SERIALIZER.get();
                case PILL_PRESSING -> ModRecipes.PILL_PRESSING_SERIALIZER.get();
                case ROSIN_PRESSING -> ModRecipes.ROSIN_PRESSING_SERIALIZER.get();
                case BREWING -> ModRecipes.BREWING_SERIALIZER.get();
                case FERMENTING -> ModRecipes.FERMENTING_SERIALIZER.get();
                case DISTILLING -> ModRecipes.DISTILLING_SERIALIZER.get();
                case AGING -> ModRecipes.AGING_SERIALIZER.get();
            };
        }
    }

    private final Kind kind;
    private final List<SizedIngredient> ingredients;
    private final ItemStackTemplate result;
    private final int processingTime;

    public MachineRecipe(Kind kind, List<SizedIngredient> ingredients, ItemStackTemplate result, int processingTime) {
        this.kind = kind;
        this.ingredients = List.copyOf(ingredients);
        this.result = result;
        this.processingTime = processingTime;
    }

    public Kind kind() { return kind; }
    public List<SizedIngredient> sizedIngredients() { return ingredients; }
    public ItemStackTemplate result() { return result; }
    public int processingTime() { return processingTime; }

    @Override
    public boolean matches(MachineRecipeInput input, Level level) {
        return match(input.items()) != null;
    }

    /**
     * Assigns every ingredient its own input slot.
     *
     * @return array {@code slotFor[ingredientIndex]} or {@code null} if it doesn't match.
     */
    public int[] match(List<ItemStack> inputs) {
        int[] assignment = new int[ingredients.size()];
        boolean[] used = new boolean[inputs.size()];
        if (!assign(0, inputs, used, assignment)) return null;
        // All unassigned slots must be empty
        for (int i = 0; i < inputs.size(); i++) {
            if (!used[i] && !inputs.get(i).isEmpty()) return null;
        }
        return assignment;
    }

    private boolean assign(int idx, List<ItemStack> inputs, boolean[] used, int[] assignment) {
        if (idx == ingredients.size()) return true;
        SizedIngredient ing = ingredients.get(idx);
        for (int s = 0; s < inputs.size(); s++) {
            if (used[s]) continue;
            ItemStack stack = inputs.get(s);
            if (!stack.isEmpty() && ing.test(stack)) {
                used[s] = true;
                assignment[idx] = s;
                if (assign(idx + 1, inputs, used, assignment)) return true;
                used[s] = false;
            }
        }
        return false;
    }

    /** Whether every stack can be a different ingredient of this recipe - amounts and missing ingredients don't matter. */
    public boolean canContain(List<ItemStack> stacks) {
        return canContain(0, stacks, new boolean[ingredients.size()]);
    }

    private boolean canContain(int idx, List<ItemStack> stacks, boolean[] used) {
        if (idx == stacks.size()) return true;
        ItemStack stack = stacks.get(idx);
        if (stack.isEmpty()) return canContain(idx + 1, stacks, used);
        for (int i = 0; i < used.length; i++) {
            if (used[i] || !ingredients.get(i).ingredient().test(stack)) continue;
            used[i] = true;
            if (canContain(idx + 1, stacks, used)) return true;
            used[i] = false;
        }
        return false;
    }

    /** Whether the stack matches any ingredient (for slot validation/automation). */
    public boolean isIngredient(ItemStack stack) {
        for (SizedIngredient ing : ingredients) if (ing.ingredient().test(stack)) return true;
        return false;
    }

    @Override
    public ItemStack assemble(MachineRecipeInput input) {
        return result.create();
    }

    @Override
    public boolean isSpecial() { return true; } // never in a crafting grid; DrugHandler puts it into the recipe book

    @Override
    public boolean showNotification() { return false; }

    @Override
    public String group() { return ""; }

    @Override
    public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }

    @Override
    public RecipeBookCategory recipeBookCategory() { return ModRecipes.MACHINES.get(); }

    @Override
    public List<RecipeDisplay> display() { return MachineRecipeDisplay.of(ingredients, result, kind.station(), processingTime); }

    @Override
    public RecipeSerializer<MachineRecipe> getSerializer() { return kind.serializer(); }

    @Override
    public RecipeType<MachineRecipe> getType() { return kind.type(); }

    // ------------------------------------------------------------------

    public static RecipeSerializer<MachineRecipe> createSerializer(Kind kind) {
        Codec<List<SizedIngredient>> list = SizedIngredient.CODEC.listOf().validate(l ->
                l.isEmpty() || l.size() > kind.maxIngredients
                        ? DataResult.error(() -> "Expected 1.." + kind.maxIngredients + " ingredients, got " + l.size())
                        : DataResult.success(l));
        return new RecipeSerializer<>(
                RecordCodecBuilder.mapCodec(i -> i.group(
                        list.fieldOf("ingredients").forGetter(MachineRecipe::sizedIngredients),
                        ItemStackTemplate.CODEC.fieldOf("result").forGetter(MachineRecipe::result),
                        Codec.INT.optionalFieldOf("processing_time", kind.defaultTime).forGetter(MachineRecipe::processingTime)
                ).apply(i, (ing, res, time) -> new MachineRecipe(kind, ing, res, time))),
                StreamCodec.composite(
                        SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), MachineRecipe::sizedIngredients,
                        ItemStackTemplate.STREAM_CODEC, MachineRecipe::result,
                        ByteBufCodecs.VAR_INT, MachineRecipe::processingTime,
                        (ing, res, time) -> new MachineRecipe(kind, ing, res, time)));
    }
}
