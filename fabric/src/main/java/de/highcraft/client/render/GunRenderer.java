package de.highcraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.highcraft.HighCraft;
import de.highcraft.client.GunClient;
import de.highcraft.client.Inspect;
import de.highcraft.item.GunItem;
import de.highcraft.registry.ModDataComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Draws parts of the mesh gun/glock.obj (tools/glock.py, millimetres, x forward, y up, z right) and moves them: the slide at every shot, trigger, muzzle
 * flash, flying case, magazine while reloading. Item definitions choose parts and texture ({@code "type": "highcraft:gun"}).
 */
public final class GunRenderer implements SpecialModelRenderer<GunRenderer.State> {
    private static final Identifier MESH = HighCraft.id("gun/glock.obj"), FLASH = HighCraft.id("textures/gun/flash.png");
    private static final float SCALE = 1 / 230f;         // the pistol is a little shorter than a block
    private static final float SLIDE_TRAVEL = 36;
    private static final float NEVER = 1e6f;
    /** The grip leans back: the way of the magazine, per millimetre down. */
    private static final float GRIP_X = -0.37f, GRIP_Y = -0.93f;

    /** Ages in milliseconds. */
    public record State(boolean automatic, boolean empty, float shot, float reload, float inspect, float aim) {}

    /**
     * Looking at the pistol: milliseconds, then forward, up, right in millimetres, then turn, muzzle up and roll in degrees. It turns in the hand: the
     * lower end of the grip is the fixed point and stays at the edge of the screen. First the left side, then the right one.
     */
    private static final float[][] INSPECT = {
            {0, 0, 0, 0, 0, 0, 0}, {600, 0, -9, -14, 34, 20, 20}, {1500, 0, -9, -16, 40, 17, 26}, {2200, 0, 0, -26, -40, 24, -12},
            {3100, 0, 0, -30, -48, 20, -18}, {3900, 0, 0, 0, 0, 0, 0}};
    private static final Vector3f HELD = new Vector3f(0.46f, -0.3075f, -0.81375f);
    private static final float HELD_SCALE = 0.62f, HELD_TURN = 5, AIMED_Z = -0.72f;
    /** Height of the line over both sights, in millimetres. */
    private static final float SIGHTS = 30.05f;
    private static final float GRIP_END_X = 8, GRIP_END_Y = -95;

    private final Map<String, float[]> mesh;
    private final List<String> parts;
    private final Identifier texture;
    private final boolean animated, firstPerson;
    private final Vector3f center;

    private GunRenderer(Map<String, float[]> mesh, Unbaked u) {
        this.mesh = mesh;
        this.parts = u.parts;
        this.texture = u.texture;
        this.animated = u.animated;
        this.firstPerson = u.firstPerson;
        // what is held in the hand turns around the grip, everything else around its middle
        Vector3f min = new Vector3f(Float.MAX_VALUE), max = new Vector3f(-Float.MAX_VALUE);
        forEachVertex(v -> { min.min(v); max.max(v); });
        this.center = u.animated ? new Vector3f(45, -25, 0) : min.add(max).mul(0.5f);
    }

    private void forEachVertex(Consumer<Vector3fc> out) {
        for (String part : parts) {
            float[] m = mesh.get(part);
            for (int i = 0; i < m.length; i += 8) out.accept(new Vector3f(m[i], m[i + 1], m[i + 2]));
        }
    }

    /** Small things (switch, rounds) are enlarged to the size of the pistol. */
    private float scale() {
        return parts.contains("frame") ? SCALE : SCALE * 5.5f;
    }

    @Override
    public State extractArgument(ItemStack stack) {
        if (!(stack.getItem() instanceof GunItem)) return null;
        return new State(GunItem.isAutomatic(stack), GunItem.ammo(stack) == 0,
                animated ? GunClient.age(stack.get(ModDataComponents.LAST_SHOT.get()), false) : NEVER,
                animated ? GunClient.age(stack.get(ModDataComponents.RELOAD_START.get()), true) : NEVER,
                firstPerson ? Inspect.age() : NEVER, firstPerson ? GunClient.aim() : 0);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        pose.pushPose();
        place(pose);
        if (state == null) {
            for (String part : parts) draw(part, pose, collector, light, overlay);
        } else {
            gun(state, pose, collector, light, overlay);
        }
        pose.popPose();
    }

    private void place(PoseStack pose) {
        float s = scale();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.rotateDegrees(Axis.YP, 90);
        pose.scale(s, s, s);
        pose.translate(-center.x, -center.y, -center.z);
    }

    private void gun(State s, PoseStack pose, SubmitNodeCollector collector, int light, int overlay) {
        float reload = s.reload / (GunItem.RELOAD_TICKS * 50f);                             // 0 to 1
        boolean reloading = reload < 1;
        aim(s.aim, pose);
        float look = inspect(s.inspect, pose);
        // kick: up and back at once, slowly down again
        float kick = s.shot < 220 ? (s.shot < 18 ? s.shot / 18 : 1 - Mth.smoothstep((s.shot - 18) / 202)) : 0;
        pose.translate(-9 * kick, 3 * kick, 0);
        pose.rotateDegrees(Axis.ZP, 7 * kick);
        if (reloading) {
            float tilt = ramp(reload, 0, 0.14f) - ramp(reload, 0.86f, 1);
            pose.rotateDegrees(Axis.ZP, 16 * tilt);
            pose.rotateDegrees(Axis.XP, -28 * tilt);
        }

        // 45 ms for the way back and forth: with the switch the next shot follows after 50
        float back = s.shot < 14 ? s.shot / 14 : s.shot < 45 ? 1 - (s.shot - 14) / 31 : 0;
        back = Math.max(back, look);
        // an empty pistol stays open until the new magazine is in
        if (reloading ? s.empty && reload < 0.82f : s.empty && s.shot < NEVER && s.shot >= 14) back = 1;
        pose.pushPose();
        pose.translate(-SLIDE_TRAVEL * back, 0, 0);
        draw("slide", pose, collector, light, overlay);
        if (s.automatic) draw("switch", pose, collector, light, overlay);
        pose.popPose();

        pose.pushPose();                                                                    // the barrel tips down behind while the slide is open
        pose.translate(190, 15, 0);
        pose.rotateDegrees(Axis.ZP, 1.2f * back);
        pose.translate(-190, -15, 0);
        draw("barrel", pose, collector, light, overlay);
        pose.popPose();
        draw("frame", pose, collector, light, overlay);

        pose.pushPose();
        pose.translate(85, -11, 0);
        pose.rotateDegrees(Axis.ZP, s.shot < 110 ? -13 : 0);
        pose.translate(-85, 11, 0);
        draw("trigger", pose, collector, light, overlay);
        pose.popPose();

        float out = reloading ? ramp(reload, 0.10f, 0.28f) - ramp(reload, 0.42f, 0.60f) : 0;
        if (out < 1) {
            pose.pushPose();
            pose.translate(GRIP_X * 170 * out, GRIP_Y * 170 * out, 0);
            draw("magazine", pose, collector, light, overlay);
            pose.popPose();
        }

        if (s.shot < 45) flash(pose, collector, s.shot);
        if (s.shot < 450) {
            float t = s.shot / 1000;
            pose.pushPose();
            pose.translate(-260 * t, 620 * t - 2600 * t * t, 8 + 900 * t);
            pose.translate(88, 16, 0);
            pose.rotateDegrees(Axis.YP, 1500 * t);
            pose.rotateDegrees(Axis.ZP, 900 * t);
            pose.translate(-88, -16, 0);
            draw("casing", pose, collector, light, overlay);
            pose.popPose();
        }
    }

    /**
     * Brings the sights in front of the eye. HELD: where the middle of the pistol is in the first person, in blocks from the eye (hand of vanilla: 0.56, -0.52,
     * -0.72, and the display values of tools/glock.py), and its turn.
     */
    private void aim(float t, PoseStack pose) {
        if (t == 0) return;
        int side = Minecraft.getInstance().player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        float s = HELD_SCALE * SCALE, dx = -side * HELD.x, dy = -s * (SIGHTS - center.y) - HELD.y, dz = AIMED_Z - HELD.z, turn = side * HELD_TURN * Mth.DEG_TO_RAD;
        // from the axes of the eye into those of the pistol: forward, up, right
        float x = dx * Mth.cos(turn) - dz * Mth.sin(turn), z = dx * Mth.sin(turn) + dz * Mth.cos(turn);
        pose.translate(-z / s * t, dy / s * t, x / s * t);
        pose.translate(center.x, center.y, center.z);
        pose.rotateDegrees(Axis.YP, -side * HELD_TURN * t);
        pose.translate(-center.x, -center.y, -center.z);
    }

    /** Moves the whole pistol; returns how far the slide is pulled back for a look into the chamber. */
    private static float inspect(float age, PoseStack pose) {
        float[] v = Inspect.at(INSPECT, age);
        if (v == null) return 0;
        pose.translate(GRIP_END_X + v[1], GRIP_END_Y + v[2], v[3]);
        pose.rotateDegrees(Axis.YP, v[4]);
        pose.rotateDegrees(Axis.ZP, v[5]);
        pose.rotateDegrees(Axis.XP, v[6]);
        pose.translate(-GRIP_END_X, -GRIP_END_Y, 0);
        return 0.5f * (ramp(age, 2350, 2650) - ramp(age, 2950, 3050));
    }

    private static float ramp(float x, float from, float to) { return Mth.smoothstep(Math.clamp((x - from) / (to - from), 0f, 1f)); }

    private void draw(String part, PoseStack pose, SubmitNodeCollector collector, int light, int overlay) {
        float[] m = mesh.get(part);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (p, out) -> {
            for (int i = 0; i < m.length; i += 8) {
                out.addVertex(p, m[i], m[i + 1], m[i + 2]).setColor(-1).setUv(m[i + 3], m[i + 4]).setOverlay(overlay).setLight(light)
                        .setNormal(p, m[i + 5], m[i + 6], m[i + 7]);
            }
        });
    }

    /** One star across the barrel, two along it. */
    private static void flash(PoseStack pose, SubmitNodeCollector collector, float age) {
        float size = 34 + age * 0.5f;
        int c = (int) (255 * (1 - age / 60)) << 24 | 0xFFFFFF;
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(FLASH), (p, out) -> {
            for (int plane = 0; plane < 3; plane++) {
                for (int side = 0; side < 2; side++) {
                    for (int k = 0; k < 4; k++) {
                        int corner = side == 0 ? k : 3 - k;                                 // both sides: the back may be left out
                        float u = corner == 0 || corner == 3 ? 0 : 1, v = corner < 2 ? 0 : 1;
                        float a = (u * 2 - 1) * size, b = (v * 2 - 1) * size;
                        float x = plane == 0 ? 196 : 188 + (a + size) * 1.1f;
                        out.addVertex(p, x, 15.6f + (plane == 2 ? 0 : b), plane == 0 ? a : plane == 1 ? 0 : b)
                                .setColor(c).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
                    }
                }
            }
        });
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        PoseStack pose = new PoseStack();
        place(pose);
        forEachVertex(v -> output.accept(pose.last().pose().transformPosition(v, new Vector3f())));
    }

    public record Unbaked(List<String> parts, Identifier texture, boolean animated, boolean firstPerson) implements SpecialModelRenderer.Unbaked<State> {
        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.listOf().fieldOf("parts").forGetter(Unbaked::parts),
                Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture),
                Codec.BOOL.optionalFieldOf("animated", false).forGetter(Unbaked::animated),
                Codec.BOOL.optionalFieldOf("first_person", false).forGetter(Unbaked::firstPerson)).apply(i, Unbaked::new));

        @Override
        public SpecialModelRenderer<State> bake(BakingContext context) { return new GunRenderer(load(), this); }

        @Override
        public MapCodec<Unbaked> type() { return CODEC; }
    }

    /** Part -> quads, 8 numbers per corner (position, texture, normal). A triangle repeats its last corner. */
    private static Map<String, float[]> load() {
        List<float[]> v = new ArrayList<>(), vt = new ArrayList<>(), vn = new ArrayList<>();
        Map<String, List<float[]>> parts = new HashMap<>();
        List<float[]> part = null;
        try (BufferedReader in = Minecraft.getInstance().getResourceManager().openAsReader(MESH)) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] w = line.split(" ");
                switch (w[0]) {
                    case "v" -> v.add(numbers(w));
                    case "vt" -> vt.add(numbers(w));
                    case "vn" -> vn.add(numbers(w));
                    case "g" -> part = parts.computeIfAbsent(w[1], k -> new ArrayList<>());
                    case "f" -> {
                        for (int k = 1; k <= 4; k++) {
                            String[] ref = w[Math.min(k, w.length - 1)].split("/");
                            float[] a = v.get(Integer.parseInt(ref[0]) - 1), t = vt.get(Integer.parseInt(ref[1]) - 1), n = vn.get(Integer.parseInt(ref[2]) - 1);
                            part.add(new float[] {a[0], a[1], a[2], t[0], 1 - t[1], n[0], n[1], n[2]});
                        }
                    }
                    default -> {}
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, float[]> out = new HashMap<>();
        parts.forEach((name, corners) -> {
            float[] all = new float[corners.size() * 8];
            for (int i = 0; i < corners.size(); i++) System.arraycopy(corners.get(i), 0, all, i * 8, 8);
            out.put(name, all);
        });
        return out;
    }

    private static float[] numbers(String[] w) {
        float[] out = new float[w.length - 1];
        for (int i = 0; i < out.length; i++) out[i] = Float.parseFloat(w[i + 1]);
        return out;
    }
}
