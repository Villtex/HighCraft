package de.highcraft.item;

import de.highcraft.block.SnusCansBlock;
import de.highcraft.drug.DrugDose;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** A bottle to drink from; sneak + right-click puts it down like a snus can. Only in the Fabric version. */
public class BottleItem extends DrugItem {
    /** Standing around, in pixels: size compared with the item model (tools/bottles.py), and how much room it takes. */
    public static final float SCALE = 0.8f;
    public static final double WIDTH = 3;

    private final double height;

    /** @param modelHeight height of the item model, in pixels */
    public BottleItem(Properties properties, Supplier<DrugDose> dose, double modelHeight) {
        super(properties, dose, Style.DRINK, () -> Items.GLASS_BOTTLE);
        this.height = modelHeight * SCALE;
    }

    public double height() { return height; }

    @Override
    public InteractionResult useOn(UseOnContext ctx) { return SnusCansBlock.place(ctx); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        tooltip.accept(Component.translatable("tooltip.highcraft.snus_place").withStyle(ChatFormatting.DARK_GRAY));
    }
}
