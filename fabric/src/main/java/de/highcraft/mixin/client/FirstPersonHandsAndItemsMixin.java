package de.highcraft.mixin.client;

import de.highcraft.item.GunItem;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The hand goes down after every use of an item; the Glock stays where it is and has its own recoil. */
@Mixin(FirstPersonHandsAndItems.class)
abstract class FirstPersonHandsAndItemsMixin {
    @Shadow private ItemStack mainHandItem;

    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void highcraft$steady(InteractionHand hand, CallbackInfo info) {
        if (hand == InteractionHand.MAIN_HAND && mainHandItem.getItem() instanceof GunItem) info.cancel();
    }
}
