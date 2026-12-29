package de.highcraft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import de.highcraft.client.ClientGameEvents;
import de.highcraft.client.GunClient;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The field of view pulses on drugs and gets smaller when the Glock is aimed. Only the last return: the spyglass keeps its zoom. */
@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
    @ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("TAIL"))
    private float highcraft$pulse(float modifier) {
        return modifier * ClientGameEvents.fovFactor() * GunClient.zoom();
    }
}
