package de.highcraft.client.geo;

import de.highcraft.HighCraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

import java.util.function.Predicate;

/** Paths of a generated model (tools/geo.py) and the visibility of its lit_* / idle_* bones. */
public class HighGeoModel<T extends GeoAnimatable> extends GeoModel<T> {
    private final ResourceLocation model, texture, animation;
    private final Predicate<T> running;

    public HighGeoModel(String name, Predicate<T> running) {
        this.model = HighCraft.id("geo/block/" + name + ".geo.json");
        this.texture = HighCraft.id("textures/geo/" + name + ".png");
        this.animation = HighCraft.id("animations/block/" + name + ".animation.json");
        this.running = running;
    }

    @Override
    public ResourceLocation getModelResource(T animatable) { return model; }

    @Override
    public ResourceLocation getTextureResource(T animatable) { return texture; }

    @Override
    public ResourceLocation getAnimationResource(T animatable) { return animation; }

    @Override
    public RenderType getRenderType(T animatable, ResourceLocation texture) { return RenderType.entityCutout(texture); }

    @Override
    public void setCustomAnimations(T animatable, long instanceId, AnimationState<T> state) {
        boolean on = running.test(animatable);
        for (GeoBone bone : getAnimationProcessor().getRegisteredBones()) {
            if (bone.getName().endsWith(FxLayer.SUFFIX)) continue;
            if (bone.getName().startsWith("lit_")) bone.setHidden(!on);
            else if (bone.getName().startsWith("idle_")) bone.setHidden(on);
        }
    }

    boolean isRunning(T animatable) { return running.test(animatable); }
}
