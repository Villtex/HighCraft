package de.highcraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.highcraft.effect.HangoverEffect;
import de.highcraft.event.CommonEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Milk ends a high early, but not what follows it, and it does not cure a hangover. Not done with Fabric's ALLOW_EARLY_REMOVE: an effect kept that way loses its attribute
 * modifiers and the client is told that it is gone.
 */
@Mixin(ClearAllStatusEffectsConsumeEffect.class)
abstract class ClearAllStatusEffectsMixin {
    @WrapOperation(method = "apply", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;removeAllEffects()Z"))
    private boolean highcraft$keepHangover(LivingEntity user, Operation<Boolean> original) {
        List<MobEffectInstance> effects = List.copyOf(user.getActiveEffects());
        boolean removed = original.call(user);
        for (MobEffectInstance effect : effects) {
            if (effect.getEffect().value() instanceof HangoverEffect) user.addEffect(effect);
            else CommonEvents.queueHangover(user, effect);
        }
        return removed;
    }
}
