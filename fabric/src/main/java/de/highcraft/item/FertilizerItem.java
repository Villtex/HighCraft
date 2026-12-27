package de.highcraft.item;

import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;

import de.highcraft.block.HighCropBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;


/** Fertilizer - marks HighCraft crops as fertilized (+growth, +quality), otherwise works like bone meal. */
public class FertilizerItem extends Item {
    public FertilizerItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof HighCropBlock crop) {
            if (!level.isClientSide()) {
                if (crop.fertilize(level, pos, state)) {
                    ctx.getItemInHand().shrink(1);
                    level.levelEvent(1505, pos, 15); // growth particles
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (BoneMealItem.growCrop(ctx.getItemInHand(), level, pos)) {
            if (!level.isClientSide()) level.levelEvent(1505, pos, 15);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.highcraft.fertilizer").withStyle(ChatFormatting.GRAY));
    }
}
