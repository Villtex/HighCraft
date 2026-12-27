package de.highcraft.item;

import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;


/** Lab protective gear (gas mask, hazmat suit) with a short explanation in the tooltip. */
public class GearItem extends Item {
    private final String key;

    public GearItem(ArmorMaterial material, ArmorType type, Properties properties, String key) {
        super(properties.humanoidArmor(material, type));
        this.key = key;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.highcraft." + key).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.highcraft.hazmat_set").withStyle(ChatFormatting.DARK_GREEN));
    }
}
