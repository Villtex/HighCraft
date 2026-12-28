package de.highcraft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import de.highcraft.item.GunItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Players hold the Glock with both hands and aim where they look. */
@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
    @ModifyReturnValue(method = "getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
            at = @At("RETURN"))
    private static HumanoidModel.ArmPose highcraft$aim(HumanoidModel.ArmPose pose, Avatar avatar, ItemStack stack, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND && stack.getItem() instanceof GunItem ? HumanoidModel.ArmPose.BOW_AND_ARROW : pose;
    }
}
