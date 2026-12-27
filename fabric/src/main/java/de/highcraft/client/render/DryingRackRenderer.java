package de.highcraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.highcraft.block.DryingRackBlock;
import de.highcraft.block.entity.DryingRackBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the plant parts hanging on the drying rack (gently swinging). */
public class DryingRackRenderer implements BlockEntityRenderer<DryingRackBlockEntity, DryingRackRenderer.State> {
    private static final float[] OFFSETS = {-0.29f, -0.097f, 0.097f, 0.29f};

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState[] items = new ItemStackRenderState[DryingRackBlockEntity.SLOTS];
        Direction facing = Direction.NORTH;
        float time;
    }

    private final ItemModelResolver itemModels;

    public DryingRackRenderer(BlockEntityRendererProvider.Context ctx) {
        this.itemModels = ctx.itemModelResolver();
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(DryingRackBlockEntity be, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, camera, breaking);
        state.facing = be.getBlockState().getValue(DryingRackBlock.FACING);
        state.time = be.getLevel() == null ? 0 : (be.getLevel().getGameTime() + partialTick) * 0.05f;
        for (int i = 0; i < state.items.length; i++) {
            state.items[i] = new ItemStackRenderState();
            itemModels.updateForTopItem(state.items[i], be.items().get(i), ItemDisplayContext.FIXED, be.getLevel(), null, (int) be.getBlockPos().asLong() + i);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.items.length; i++) {
            if (state.items[i].isEmpty()) continue;
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.rotateDegrees(Axis.YP, -state.facing.toYRot());
            pose.translate(OFFSETS[i], 0.84, 0);
            // Swing on the rod
            pose.rotateDegrees(Axis.XP, Mth.sin(state.time + i * 1.7f) * 4f);
            pose.translate(0, -0.24, 0);
            pose.rotateDegrees(Axis.ZP, 180); // hang upside down
            pose.scale(0.42f, 0.42f, 0.42f);
            state.items[i].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
