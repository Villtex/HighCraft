package de.highcraft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import de.highcraft.client.ClientGameEvents;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The field of view pulses on drugs. Only the last return: the spyglass keeps its zoom. */
@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
    @ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("TAIL"))
    private float highcraft$pulse(float modifier) {
        return modifier * ClientGameEvents.fovFactor();
    }
}
