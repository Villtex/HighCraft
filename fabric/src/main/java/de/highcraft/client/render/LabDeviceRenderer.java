package de.highcraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.highcraft.block.entity.LabDeviceBlockEntity;
import de.highcraft.client.geo.GeoMachineRenderer;
import de.highcraft.registry.ModBlocks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Exhaust fan and fume hood share one block entity type but have different models. */
public class LabDeviceRenderer implements BlockEntityRenderer<LabDeviceBlockEntity, LabDeviceRenderer.State> {
    public static class State extends BlockEntityRenderState {
        boolean fan;
    }

    private final GeoMachineRenderer<LabDeviceBlockEntity> fan, hood;

    public LabDeviceRenderer(BlockEntityRendererProvider.Context ctx) {
        fan = new GeoMachineRenderer<>(ctx, "exhaust_fan");
        hood = new GeoMachineRenderer<>(ctx, "fume_hood");
    }

    private GeoMachineRenderer<LabDeviceBlockEntity> of(State state) { return state.fan ? fan : hood; }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(LabDeviceBlockEntity be, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        state.fan = be.getBlockState().is(ModBlocks.EXHAUST_FAN.get());
        of(state).extractRenderState(be, state, partialTick, camera, breaking);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        of(state).submit(state, pose, collector, camera);
    }

    @Override
    public int getViewDistance() { return fan.getViewDistance(); }
}
