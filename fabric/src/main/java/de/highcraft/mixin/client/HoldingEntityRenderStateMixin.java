package de.highcraft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import de.highcraft.item.GunItem;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Villagers show what they hold like an item on the ground. The Glock should point forward: it uses "head", which nothing else needs for it. */
@Mixin(HoldingEntityRenderState.class)
abstract class HoldingEntityRenderStateMixin {
    @ModifyExpressionValue(method = "extractHoldingEntityRenderState", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/item/ItemDisplayContext;GROUND:Lnet/minecraft/world/item/ItemDisplayContext;"))
    private static ItemDisplayContext highcraft$aim(ItemDisplayContext context, @Local(argsOnly = true) LivingEntity entity) {
        return entity.getMainHandItem().getItem() instanceof GunItem ? ItemDisplayContext.HEAD : context;
    }
}
