package de.highcraft.client.geo;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.GeoRenderLayer;
import com.geckolib.util.RenderUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/**
 * Second pass for self-lit texels ({@code <name>_glow.png}) or glass ({@code <name>_glass.png}). The generator puts all boxes
 * with such texels into bones ending in {@value #SUFFIX}, everything else is skipped here.
 */
public class FxLayer<T extends GeoAnimatable, O, R extends GeoRenderState> extends GeoRenderLayer<T, O, R> {
    static final String SUFFIX = "_fx";
    private final boolean glow;

    public FxLayer(GeoRenderer<T, O, R> renderer, boolean glow) {
        super(renderer);
        this.glow = glow;
    }

    @Override
    public void submitRenderTask(RenderPassInfo<R> info, SubmitNodeCollector tasks) {
        if (!info.willRender() || glow && !HighGeoModel.isRunning(info.renderState())) return;
        Identifier texture = getTextureResource(info.renderState()).withPath(p -> p.replace(".png", glow ? "_glow.png" : "_glass.png"));
        RenderType type = glow ? RenderTypes.eyes(texture) : RenderTypes.entityTranslucent(texture);
        int light = glow ? LightCoordsUtil.FULL_BRIGHT : info.packedLight();
        tasks.order(glow ? 1 : 2).submitCustomGeometry(info.poseStack(), type, (pose, buffer) -> {
            PoseStack stack = info.poseStack();
            stack.pushPose();
            stack.last().set(pose);
            info.renderPosed(() -> {
                for (GeoBone bone : info.model().topLevelBones()) render(bone, info, stack, buffer, light);
            });
            stack.popPose();
        });
    }

    private static void render(GeoBone bone, RenderPassInfo<?> info, PoseStack pose, VertexConsumer buffer, int light) {
        pose.pushPose();
        RenderUtil.prepMatrixForBoneAndUpdateListeners(pose, bone, info);
        if (bone.name().endsWith(SUFFIX)) bone.render(info, pose, buffer, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        if (bone.frameSnapshot == null || !bone.frameSnapshot.areChildrenHidden()) {
            for (GeoBone child : bone.children()) render(child, info, pose, buffer, light);
        }
        pose.popPose();
    }
}
