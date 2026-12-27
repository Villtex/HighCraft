package de.highcraft.client.geo;

import com.geckolib.cache.model.GeoBone;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import de.highcraft.HighCraft;
import de.highcraft.geo.GeoBlockItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Block item in the inventory, hand or on the ground: the idle model. */
// placeholder until part 5: no glass and glow layers
public class GeoBlockItemRenderer extends GeoItemRenderer<GeoBlockItem> {
    public GeoBlockItemRenderer(GeoBlockItem item) { super(new Model(BuiltInRegistries.ITEM.getKey(item).getPath())); }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<GeoRenderState> info, BoneSnapshots bones) {
        for (GeoBone bone : info.model().topLevelBones()) hide(bone, bones);
    }

    @Override
    public void adjustRenderPose(RenderPassInfo<GeoRenderState> info) {
        super.adjustRenderPose(info);
        info.poseStack().translate(0, -0.51f, 0); // GeckoLib puts the model origin into the middle of the block
    }

    private static void hide(GeoBone bone, BoneSnapshots bones) {
        if (bone.name().startsWith("lit_") || bone.name().endsWith("_fx")) {
            bones.ifPresent(bone.name(), b -> b.skipRender(true).skipChildrenRender(true));
        }
        for (GeoBone child : bone.children()) hide(child, bones);
    }

    private static class Model extends GeoModel<GeoBlockItem> {
        private final Identifier model, texture;

        Model(String name) {
            model = HighCraft.id("block/" + name);
            texture = HighCraft.id("textures/geo/" + name + ".png");
        }

        @Override
        public Identifier getModelResource(GeoRenderState state) { return model; }

        @Override
        public Identifier getTextureResource(GeoRenderState state) { return texture; }

        @Override
        public Identifier getAnimationResource(GeoBlockItem item) { return model; }
    }
}
