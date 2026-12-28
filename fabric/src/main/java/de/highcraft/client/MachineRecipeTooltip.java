package de.highcraft.client;

import de.highcraft.recipe.MachineRecipeDisplay;
import de.highcraft.recipe.SizedIngredient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import java.util.List;

/** Lines for a machine recipe in the recipe book: machine and time, then the ingredients. */
public final class MachineRecipeTooltip {
    private MachineRecipeTooltip() {}

    public static void add(MachineRecipeDisplay recipe, List<Component> lines) {
        Minecraft mc = Minecraft.getInstance();
        ItemStack station = recipe.craftingStation().resolveForFirstStack(SlotDisplayContext.fromLevel(mc.level));
        lines.add(Component.translatable("recipe_book.highcraft.machine", station.getHoverName(), recipe.time() / 20).withStyle(ChatFormatting.LIGHT_PURPLE));
        for (SizedIngredient i : recipe.ingredients()) {
            var items = i.ingredient().items().toList();
            if (items.isEmpty()) continue;
            // several possible items take turns, as in the crafting grid
            ItemStack stack = new ItemStack(items.get((int) (mc.level.getGameTime() / 30 % items.size())));
            lines.add(Component.translatable("recipe_book.highcraft.ingredient", i.count(), stack.getHoverName()).withStyle(ChatFormatting.GRAY));
        }
    }
}
