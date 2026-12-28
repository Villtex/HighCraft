package de.highcraft.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;

import java.util.Collections;
import java.util.List;

/**
 * How the recipe book shows what a machine makes (tab "Machines", RecipeButtonMixin). Only to look at: nothing can be laid into a
 * crafting grid, the recipes stay "special" for vanilla.
 */
public record MachineRecipeDisplay(List<SizedIngredient> ingredients, SlotDisplay result, SlotDisplay craftingStation, int time) implements RecipeDisplay {
    public static final Type<MachineRecipeDisplay> TYPE = new Type<>(
            RecordCodecBuilder.<MachineRecipeDisplay>mapCodec(i -> i.group(
                    SizedIngredient.CODEC.listOf().fieldOf("ingredients").forGetter(MachineRecipeDisplay::ingredients),
                    SlotDisplay.CODEC.fieldOf("result").forGetter(MachineRecipeDisplay::result),
                    SlotDisplay.CODEC.fieldOf("crafting_station").forGetter(MachineRecipeDisplay::craftingStation),
                    Codec.INT.fieldOf("time").forGetter(MachineRecipeDisplay::time)
            ).apply(i, MachineRecipeDisplay::new)),
            StreamCodec.composite(
                    SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), MachineRecipeDisplay::ingredients,
                    SlotDisplay.STREAM_CODEC, MachineRecipeDisplay::result,
                    SlotDisplay.STREAM_CODEC, MachineRecipeDisplay::craftingStation,
                    ByteBufCodecs.VAR_INT, MachineRecipeDisplay::time,
                    MachineRecipeDisplay::new));

    static List<RecipeDisplay> of(List<SizedIngredient> ingredients, ItemStackTemplate result, Item station, int time) {
        return List.of(new MachineRecipeDisplay(ingredients, new SlotDisplay.ItemStackSlotDisplay(result), new SlotDisplay.ItemSlotDisplay(station), time));
    }

    /** Everything that is needed is in the inventory: the book draws the recipe white instead of red. */
    public boolean canMake(StackedItemContents contents) {
        List<Ingredient> all = ingredients.stream().flatMap(i -> Collections.nCopies(i.count(), i.ingredient()).stream()).toList();
        return contents.canCraft(all, null);
    }

    @Override
    public Type<MachineRecipeDisplay> type() { return TYPE; }
}
