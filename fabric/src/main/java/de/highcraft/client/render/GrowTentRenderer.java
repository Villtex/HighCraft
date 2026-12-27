package de.highcraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.highcraft.block.CannabisCropBlock;
import de.highcraft.block.GrowTentBlock;
import de.highcraft.block.MachineBlock;
import de.highcraft.block.entity.GrowTentBlockEntity;
import de.highcraft.client.geo.GeoMachineRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Grow tent model (GeckoLib, two blocks tall) and the growing plant inside - growth stage follows the progress.
 */
public class GrowTentRenderer extends GeoMachineRenderer<GrowTentBlockEntity> {
    /** A mature cannabis plant (2 blocks) ends just below the lamp; narrower, so its leaves don't stick through the walls. */
    private static final float WIDTH = 0.66f, HEIGHT = 0.8f;
    /** Surface of the soil in the model. */
    private static final float SOIL = 1.45f / 16f;
    private static final BlockDisplayContext IN_TENT = BlockDisplayContext.create();

    private static class State extends BlockEntityRenderState {
        final BlockModelRenderState plant = new BlockModelRenderState(), plantTop = new BlockModelRenderState();
        int plantLight;
        boolean half;
    }

    private final BlockModelResolver blocks;

    public GrowTentRenderer(BlockEntityRendererProvider.Context ctx) {
        super(ctx, "grow_tent");
        this.blocks = ctx.blockModelResolver();
    }

    @Override
    public BlockEntityRenderState createRenderState() { return new State(); }

    @Override
    public void extractRenderState(GrowTentBlockEntity be, BlockEntityRenderState renderState, float partialTick, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(be, renderState, partialTick, camera, breaking);
        State state = (State) renderState;
        state.half = be.getLevel() != null && !GrowTentBlock.hasUpperHalf(be.getLevel(), be.getBlockPos());
        state.plantLight = be.getBlockState().getValue(MachineBlock.LIT) ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords;
        BlockState plant = be.renderState();
        if (plant == null) return;
        blocks.update(state.plant, plant, IN_TENT);
        if (plant.getBlock() instanceof CannabisCropBlock && plant.getValue(CannabisCropBlock.AGE) >= CannabisCropBlock.DOUBLE_AGE) {
            blocks.update(state.plantTop, plant.setValue(CannabisCropBlock.HALF, DoubleBlockHalf.UPPER), IN_TENT);
        }
    }

    @Override
    public void submit(BlockEntityRenderState renderState, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        State state = (State) renderState;
        pose.pushPose();
        if (state.half) pose.scale(1, 0.5f, 1); // one-block tent without its upper half
        super.submit(state, pose, collector, camera);
        pose.translate(0.5, SOIL, 8.25 / 16);
        pose.scale(WIDTH, HEIGHT, WIDTH);
        pose.translate(-0.5, 0, -0.5);
        state.plant.submit(pose, collector, state.plantLight, OverlayTexture.NO_OVERLAY, 0);
        pose.translate(0, 1, 0);
        state.plantTop.submit(pose, collector, state.plantLight, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** The tent reaches into the block above - don't cull it when only the section of the upper half is on screen. */
    @Override
    public boolean shouldRenderOffScreen() { return true; }
}
