package de.highcraft.mixin.client;

import de.highcraft.client.DrugPostEffect;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** The drug shader joins the vanilla post effects. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow @Final private List<Identifier> requestedPostEffects;
    @Shadow @Final private Camera mainCamera;
    @Shadow @Final private List<PostChain> appliedPostEffects;

    @Inject(method = "update", at = @At("TAIL"))
    private void highcraft$requestDrugs(DeltaTracker delta, CallbackInfo ci) {
        DrugPostEffect.request(requestedPostEffects, mainCamera, delta.getGameTimeDeltaPartialTick(false));
    }

    @Inject(method = "applyPostEffects", at = @At("HEAD"))
    private void highcraft$uploadDrugs(CallbackInfo ci) {
        DrugPostEffect.upload(appliedPostEffects);
    }
}
