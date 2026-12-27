package de.highcraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.highcraft.block.CannabisCropBlock;
import de.highcraft.block.GrowTentBlock;
import de.highcraft.block.MachineBlock;
import de.highcraft.block.entity.GrowTentBlockEntity;
import de.highcraft.client.geo.GeoMachineRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Grow tent model (GeckoLib, two blocks tall) and the growing plant inside - growth stage follows the progress.
 * The plant state is cached in the block entity, so a frame only renders the block model.
 */
public class GrowTentRenderer extends GeoMachineRenderer<GrowTentBlockEntity> {
    /** A mature cannabis plant (2 blocks) ends just below the lamp; narrower, so its leaves don't stick through the walls. */
    private static final float WIDTH = 0.66f, HEIGHT = 0.8f;
    /** Surface of the soil in the model. */
    private static final float SOIL = 1.45f / 16f;

    private final BlockRenderDispatcher blocks;

    public GrowTentRenderer(BlockEntityRendererProvider.Context ctx) {
        super("grow_tent");
        this.blocks = ctx.getBlockRenderDispatcher();
    }

    @Override
    public void render(GrowTentBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        if (be.getLevel() != null && !GrowTentBlock.hasUpperHalf(be.getLevel(), be.getBlockPos())) {
            pose.scale(1, 0.5f, 1); // old one-block tent without room for its upper half
        }
        super.render(be, partialTick, pose, buffers, light, overlay);
        BlockState plant = be.renderState();
        if (plant != null) renderPlant(plant, be.getBlockState().getValue(MachineBlock.LIT) ? LightTexture.FULL_BRIGHT : light, pose, buffers);
        pose.popPose();
    }

    private void renderPlant(BlockState state, int light, PoseStack pose, MultiBufferSource buffers) {
        pose.translate(0.5, SOIL, 8.25 / 16);
        pose.scale(WIDTH, HEIGHT, WIDTH);
        pose.translate(-0.5, 0, -0.5);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        if (state.getBlock() instanceof CannabisCropBlock && state.getValue(CannabisCropBlock.AGE) >= CannabisCropBlock.DOUBLE_AGE) {
            pose.translate(0, 1, 0);
            blocks.renderSingleBlock(state.setValue(CannabisCropBlock.HALF, DoubleBlockHalf.UPPER), pose, buffers, light,
                    OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        }
    }

    /** The tent reaches into the block above - don't cull it when only the upper half is on screen. */
    @Override
    public AABB getRenderBoundingBox(GrowTentBlockEntity be) {
        return super.getRenderBoundingBox(be).expandTowards(0, 1, 0);
    }
}
