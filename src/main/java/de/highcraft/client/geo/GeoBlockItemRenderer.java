package de.highcraft.client.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.highcraft.geo.GeoBlockItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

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
    public void preRender(PoseStack pose, GeoBlockItem item, BakedGeoModel model, @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer,
                          boolean isReRender, float partialTick, int light, int overlay, int colour) {
        super.preRender(pose, item, model, buffers, buffer, isReRender, partialTick, light, overlay, colour);
        if (!isReRender) pose.translate(0, -0.51f, 0); // GeckoLib puts the model origin into the middle of the block
    }
}
