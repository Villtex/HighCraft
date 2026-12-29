package de.highcraft.client.geo;

import com.geckolib.renderer.GeoBlockRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import de.highcraft.geo.GeoMachine;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Draws a {@link GeoMachine}: model, glowing parts while it runs, then the glass. */
public class GeoMachineRenderer<T extends BlockEntity & GeoMachine> extends GeoBlockRenderer<T, BlockEntityRenderState> {
    private final boolean bigger;

    public GeoMachineRenderer(BlockEntityRendererProvider.Context ctx, String name) {
        super(ctx, new HighGeoModel<>(name, GeoMachine::isRunning));
        GeoLayers.add(this, name);
        bigger = name.equals("wind_turbine") || name.equals("lightning_catcher") || name.equals("breeding_station");
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<BlockEntityRenderState> info, BoneSnapshots bones) {
        HighGeoModel.showBones(info, bones);
    }

    /** Wind turbine, lightning catcher and breeding station are bigger than their block. */
    @Override
    public boolean shouldRenderOffScreen() { return bigger; }

    @Override
    public int getViewDistance() { return 96; }
}
