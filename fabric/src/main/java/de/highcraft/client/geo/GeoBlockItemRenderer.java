package de.highcraft.client.geo;

import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import de.highcraft.geo.GeoBlockItem;
import net.minecraft.core.registries.BuiltInRegistries;

/** Block item in the inventory, hand or on the ground: the idle model, placed like a normal block model. */
public class GeoBlockItemRenderer extends GeoItemRenderer<GeoBlockItem> {
    public GeoBlockItemRenderer(GeoBlockItem item) {
        this(BuiltInRegistries.ITEM.getKey(item).getPath());
    }

    private GeoBlockItemRenderer(String name) {
        super(new HighGeoModel<>(name, i -> false));
        GeoLayers.add(this, name);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<GeoRenderState> info, BoneSnapshots bones) {
        HighGeoModel.showBones(info, bones);
    }

    @Override
    public void adjustRenderPose(RenderPassInfo<GeoRenderState> info) {
        super.adjustRenderPose(info);
        info.poseStack().translate(0, -0.51f, 0); // GeckoLib puts the model origin into the middle of the block
    }
}
