package de.highcraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.highcraft.block.entity.LabDeviceBlockEntity;
import de.highcraft.client.geo.GeoMachineRenderer;
import de.highcraft.registry.ModBlocks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Exhaust fan and fume hood share one block entity type but have different models. */
public class LabDeviceRenderer implements BlockEntityRenderer<LabDeviceBlockEntity> {
    private final GeoMachineRenderer<LabDeviceBlockEntity> fan = new GeoMachineRenderer<>("exhaust_fan");
    private final GeoMachineRenderer<LabDeviceBlockEntity> hood = new GeoMachineRenderer<>("fume_hood");

    public LabDeviceRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(LabDeviceBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        (be.getBlockState().is(ModBlocks.EXHAUST_FAN.get()) ? fan : hood).render(be, partialTick, pose, buffers, light, overlay);
    }

    @Override
    public AABB getRenderBoundingBox(LabDeviceBlockEntity be) { return fan.getRenderBoundingBox(be); }

    @Override
    public int getViewDistance() { return fan.getViewDistance(); }
}
