package de.highcraft.item;

import de.highcraft.drug.PlayerDrugData;
import de.highcraft.effect.HangoverEffect;
import de.highcraft.registry.ModAttachments;
import de.highcraft.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Charcoal tablets, the cheap little brother of the detox tea: a third less of everything in the blood, what follows a high is half as long, and a withdrawal
 * is easier for three minutes. With a pause between two of them, or a handful would be better than the tea.
 */
public class CharcoalTabletsItem extends TooltipItem {
    public static final int RELIEF_SECONDS = 180, COOLDOWN = 600;
    private static final float LEFT_IN_BLOOD = 2 / 3f;

    public CharcoalTabletsItem(Properties properties) { super(properties, "charcoal_tablets"); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) { return ItemUtils.startUsingInstantly(level, player, hand); }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player)) return stack;
        if (!level.isClientSide()) {
            PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            data.scaleIntoxication(LEFT_IN_BLOOD);
            data.setRelief(Math.max(data.relief(), RELIEF_SECONDS));
            player.removeEffect(ModEffects.OVERDOSE.getDelegate());         // comes back at once if there is still too much
            for (MobEffectInstance e : List.copyOf(player.getActiveEffects())) {
                if (!(e.getEffect().value() instanceof HangoverEffect)) continue;
                player.removeEffect(e.getEffect());
                player.addEffect(new MobEffectInstance(e.getEffect(), Math.max(1, e.getDuration() / 2), e.getAmplifier(), e.isAmbient(), e.isVisible(), e.showIcon()));
            }
            player.sendOverlayMessage(Component.translatable("message.highcraft.charcoal_tablets").withStyle(ChatFormatting.AQUA));
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        stack.consume(1, player);
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return 24; }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.EAT; }
}
