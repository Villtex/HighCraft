package de.highcraft.client.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Second pass for self-lit texels ({@code <name>_glow.png}) or glass ({@code <name>_glass.png}). The generator puts all boxes
 * with such texels into bones ending in {@value #SUFFIX}, everything else is skipped here.
 */
public class FxLayer<T extends GeoAnimatable> extends GeoRenderLayer<T> {
    static final String SUFFIX = "_fx";
    private final boolean glow;

    public FxLayer(GeoRenderer<T> renderer, boolean glow) {
        super(renderer);
        this.glow = glow;
    }

    @Override
    public void render(PoseStack pose, T animatable, BakedGeoModel model, @Nullable RenderType type, MultiBufferSource buffers,
                       @Nullable VertexConsumer buffer, float partialTick, int light, int overlay) {
        if (glow && getGeoModel() instanceof HighGeoModel<T> m && !m.isRunning(animatable)) return;
        ResourceLocation texture = getTextureResource(animatable).withPath(p -> p.replace(".png", glow ? "_glow.png" : "_glass.png"));
        RenderType fx = glow ? RenderType.eyes(texture) : RenderType.entityTranslucent(texture);

        List<GeoBone> skipped = new ArrayList<>();
        for (GeoBone bone : getGeoModel().getAnimationProcessor().getRegisteredBones()) {
            if (bone.isHidden() || bone.getName().endsWith(SUFFIX)) continue;
            bone.setHidden(true);            // only its own cubes ...
            bone.setChildrenHidden(false);   // ... the _fx child is still drawn
            skipped.add(bone);
        }
        getRenderer().reRender(model, pose, buffers, animatable, fx, buffers.getBuffer(fx), partialTick,
                glow ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        for (GeoBone bone : skipped) bone.setHidden(false);
    }
}
