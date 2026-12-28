package de.highcraft.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.highcraft.client.Inspect;
import de.highcraft.client.SmokingHands;
import de.highcraft.item.Smokable;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Swords that are looked at with Ctrl+F, and smoking. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsAndItemsRendererMixin {
    /** The first call belongs to the crossbow, the second one to every item that is just held. */
    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", ordinal = 1, shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;applyItemSwingAnimation(Lnet/minecraft/world/InteractionHand;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/LivingEntity$SwingDescription;ILnet/minecraft/world/entity/HumanoidArm;)V"))
    private void highcraft$inspect(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot, InteractionHand hand, float attack,
                                   ItemStack stack, float inverseArmHeight, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
        if (hand == InteractionHand.MAIN_HAND) Inspect.sword(pose, stack, player.avatarRenderState.mainArm == HumanoidArm.RIGHT ? 1 : -1);
    }

    /** The first call belongs to the crossbow, the second one to all other items. */
    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void highcraft$smoke(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot, InteractionHand hand, float attack,
                                 ItemStack stack, float inverseArmHeight, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
        if (!highcraft$uses(player, state, hand) || !Smokable.is(stack)) return;
        boolean right = (player.avatarRenderState.mainArm == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
        SmokingHands.smoke(pose, collector, stack, right ? 1 : -1, highcraft$age(state, partialTicks), light);
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void highcraft$hideLighter(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot, InteractionHand hand, float attack,
                                       ItemStack stack, float inverseArmHeight, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
        boolean main = hand == InteractionHand.MAIN_HAND;
        if (highcraft$uses(player, state, main ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND)
                && SmokingHands.hidesOther(main ? state.offHandItem : state.mainHandItem, stack, highcraft$age(state, partialTicks))) info.cancel();
    }

    @Unique
    private static boolean highcraft$uses(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, InteractionHand hand) {
        return player.avatarRenderState != null && player.avatarRenderState.isUsingItem && state.useItemRemainingTicks > 0 && player.avatarRenderState.useItemHand == hand;
    }

    /** Ticks since the player began to use the item. */
    @Unique
    private static float highcraft$age(FirstPersonHandsAndItemsRenderState state, float partialTicks) {
        return Smokable.END - (state.useItemRemainingTicks - partialTicks + 1);
    }
}
