package de.highcraft.client.geo;

import de.highcraft.geo.GeoMachine;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/** Draws a {@link GeoMachine}: model, glowing parts while it runs, then the glass. */
public class GeoMachineRenderer<T extends BlockEntity & GeoMachine> extends GeoBlockRenderer<T> {
    public GeoMachineRenderer(String name) {
        super(new HighGeoModel<>(name, GeoMachine::isRunning));
        GeoLayers.add(this, name);
    }

    @Override
    public AABB getRenderBoundingBox(T be) {
        return new AABB(be.getBlockPos()).inflate(0.25);
    }

    @Override
    public int getViewDistance() { return 96; }
}
