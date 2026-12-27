package de.highcraft.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import de.highcraft.client.ClientGameEvents;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Swaying on drugs, at the place where NeoForge fires ComputeCameraAngles: before the camera moves back in third person. In a bed nothing sways.
 */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Unique private static final String SET_ROTATION = "Lnet/minecraft/client/Camera;setRotation(FF)V";

    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Unique private float highcraft$roll;

    /** The two calls that take over the view of the entity (in a minecart, everywhere else). */
    @WrapOperation(method = "alignWithEntity", at = {@At(value = "INVOKE", target = SET_ROTATION, ordinal = 0), @At(value = "INVOKE", target = SET_ROTATION, ordinal = 1)})
    private void highcraft$sway(Camera camera, float yRot, float xRot, Operation<Void> original, @Local(argsOnly = true) float partialTicks) {
        float[] sway = ClientGameEvents.cameraSway(partialTicks);
        highcraft$roll = sway == null ? 0 : sway[2];
        if (sway == null) {
            original.call(camera, yRot, xRot);
        } else {
            original.call(camera, yRot + sway[0], xRot + sway[1]);
            highcraft$roll(highcraft$roll);
        }
    }

    /** View from the front. */
    @WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = SET_ROTATION, ordinal = 2))
    private void highcraft$swayMirrored(Camera camera, float yRot, float xRot, Operation<Void> original) {
        original.call(camera, yRot, xRot);
        highcraft$roll(-highcraft$roll);
    }

    /** setRotation knows no roll. */
    @Unique
    private void highcraft$roll(float degrees) {
        if (degrees == 0) return;
        rotation.rotateZ(-degrees * Mth.DEG_TO_RAD);
        rotation.transform(0, 1, 0, up);
        rotation.transform(-1, 0, 0, left);
    }
}
