package de.highcraft.item;

import de.highcraft.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Clears the view for a minute: the high goes on, only its pictures are gone (DrugVisuals). */
public class EyeDropsItem extends TooltipItem {
    public static final int DURATION = 1200;

    public EyeDropsItem(Properties properties) { super(properties, "eye_drops"); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            player.addEffect(new MobEffectInstance(ModEffects.CLEAR_EYES.getDelegate(), DURATION, 0, false, false, true));
            player.sendOverlayMessage(Component.translatable("message.highcraft.eye_drops").withStyle(ChatFormatting.AQUA));
            level.playSound(null, player.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.5f, 1.8f);
            player.getCooldowns().addCooldown(stack, 20);
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }
}
