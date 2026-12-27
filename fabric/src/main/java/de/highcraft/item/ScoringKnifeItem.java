package de.highcraft.item;

import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;


/** Scoring knife - for scoring ripe poppy pods (see PoppyCropBlock). */
public class ScoringKnifeItem extends Item {
    public ScoringKnifeItem(Properties properties) { super(properties); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.highcraft.scoring_knife").withStyle(ChatFormatting.GRAY));
    }
}
