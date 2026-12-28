package de.highcraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.highcraft.HighCraft;
import de.highcraft.power.HangingCable;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** A square cable in 24 pieces along a parabola, lit piece by piece. */
public class HangingCableRenderer extends EntityRenderer<HangingCable, HangingCableRenderer.State> {
    private static final Identifier TEXTURE = HighCraft.id("textures/block/power_cable.png");
    private static final int PIECES = 24;
    private static final float HALF = 0.6f / 16;

    public static class State extends EntityRenderState {
        final Vector3f end = new Vector3f();
        float sag;
        final int[] light = new int[PIECES + 1];
    }

    public HangingCableRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    protected AABB getBoundingBoxForCulling(HangingCable cable, float partialTick) {
        Vector3fc end = cable.end();
        return new AABB(cable.position(), cable.position().add(end.x(), end.y(), end.z())).expandTowards(0, -HangingCable.sag(end), 0).inflate(0.1);
    }

    @Override
    public void extractRenderState(HangingCable cable, State state, float partialTick) {
        super.extractRenderState(cable, state, partialTick);
        state.end.set(cable.end());
        state.sag = HangingCable.sag(state.end);
        Vector3f p = new Vector3f();
        for (int i = 0; i <= PIECES; i++) {
            point(state, i, p);
            BlockPos at = BlockPos.containing(cable.getX() + p.x, cable.getY() + p.y, cable.getZ() + p.z);
            state.light[i] = LightCoordsUtil.pack(cable.level().getBrightness(LightLayer.BLOCK, at), cable.level().getBrightness(LightLayer.SKY, at));
        }
    }

    private static void point(State state, int i, Vector3f out) {
        float t = i / (float) PIECES;
        out.set(state.end).mul(t);
        out.y -= state.sag * 4 * t * (1 - t);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (p, out) -> {
            // across: level and at a right angle to the cable; for one that hangs straight down any direction will do
            Vector3f side = new Vector3f(-state.end.z, 0, state.end.x);
            if (side.lengthSquared() < 1e-4f) side.set(1, 0, 0);
            side.normalize();
            Vector3f a = new Vector3f(), b = new Vector3f(), along = new Vector3f(), up = new Vector3f();
            for (int i = 0; i < PIECES; i++) {
                point(state, i, a);
                point(state, i + 1, b);
                b.sub(a, along).normalize();
                side.cross(along, up).normalize();
                Vector3f s = new Vector3f(side).mul(HALF), u = new Vector3f(up).mul(HALF);
                face(p, out, state, i, a, b, s, u, up);
                face(p, out, state, i, a, b, new Vector3f(u).negate(), s, side);
                face(p, out, state, i, a, b, new Vector3f(s).negate(), new Vector3f(u).negate(), new Vector3f(up).negate());
                face(p, out, state, i, a, b, u, new Vector3f(s).negate(), new Vector3f(side).negate());
            }
        });
    }

    /** One long side: across is half its width, out its distance from the middle. */
    private static void face(PoseStack.Pose pose, VertexConsumer out, State state, int i, Vector3f a, Vector3f b, Vector3f across, Vector3f off, Vector3f normal) {
        float u0 = 0, u1 = 2 / 16f, v0 = i % 4 / 4f, v1 = v0 + 0.25f;
        vertex(pose, out, a, off, across, 1, u0, v0, state.light[i], normal);
        vertex(pose, out, b, off, across, 1, u0, v1, state.light[i + 1], normal);
        vertex(pose, out, b, off, across, -1, u1, v1, state.light[i + 1], normal);
        vertex(pose, out, a, off, across, -1, u1, v0, state.light[i], normal);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Vector3f at, Vector3f off, Vector3f across, int sign, float u, float v, int light, Vector3f normal) {
        out.addVertex(pose, at.x + off.x + sign * across.x, at.y + off.y + sign * across.y, at.z + off.z + sign * across.z).setColor(-1).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
    }
}
