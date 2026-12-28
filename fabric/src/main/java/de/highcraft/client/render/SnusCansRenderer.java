package de.highcraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.highcraft.block.entity.SnusCansBlockEntity;
import de.highcraft.item.BottleItem;
import de.highcraft.block.entity.SnusCansBlockEntity.Placed;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Draws the cans, rolls and bottles that stand around with their item models. */
public class SnusCansRenderer implements BlockEntityRenderer<SnusCansBlockEntity, SnusCansRenderer.State> {
    // tools/snus.py: scale that makes the models 5 pixels wide, and the height at which they begin
    private static final float CAN = 0.381f, ROLL = 0.9454f, ROLL_BOTTOM = -0.545f / 16;
    private static final float BOTTLE_BOTTOM = 1f / 16;   // tools/bottles.py

    private record Item(ItemStackRenderState model, float x, float y, float z, float yaw, float scale, float bottom) {}

    public static class State extends BlockEntityRenderState {
        final List<Item> items = new ArrayList<>();
    }

    private final ItemModelResolver itemModels;

    public SnusCansRenderer(BlockEntityRendererProvider.Context ctx) { this.itemModels = ctx.itemModelResolver(); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(SnusCansBlockEntity be, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, camera, breaking);
        state.items.clear();
        for (Placed one : be.placed()) {
            ItemStackRenderState model = new ItemStackRenderState();
            itemModels.updateForTopItem(model, one.stack(), ItemDisplayContext.NONE, be.getLevel(), null, 0);
            state.items.add(new Item(model, (float) one.x() / 16, (float) be.bottom(one) / 16, (float) one.z() / 16, one.yaw(),
                    one.stack().getItem() instanceof BottleItem ? BottleItem.SCALE : one.cans() > 1 ? ROLL : CAN,
                    one.stack().getItem() instanceof BottleItem ? BOTTLE_BOTTOM : one.cans() > 1 ? ROLL_BOTTOM : 0));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (Item item : state.items) {
            pose.pushPose();
            pose.translate(item.x, item.y, item.z);
            pose.rotateDegrees(Axis.YP, item.yaw);
            pose.scale(item.scale, item.scale, item.scale);
            pose.translate(0, 0.5f - item.bottom, 0);   // item models are drawn around their middle
            item.model.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
