package de.highcraft.client;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Full-screen shader for drug states: the vanilla post effect post_effect/drugs.json, called by GameRendererMixin.
 * Vanilla applies it after the world including the hand and before the HUD. With Iris, the shader pack has already written its final
 * image at this point. If the effect cannot be loaded, vanilla logs it once and leaves it out until the next resource reload.
 */
public final class DrugPostEffect {
    private static final Identifier ID = HighCraft.id("drugs");
    /** Values of the current frame for each uniform block, in the order of the shaders and of post_effect/drugs.json. */
    private static final Map<String, float[]> values = new HashMap<>();
    private static long lastFrame;

    private DrugPostEffect() {}

    /** Start of a frame, the camera is ready: asks for the effect while a drug works. */
    public static void request(List<Identifier> postEffects, Camera camera, float partialTick) {
        if (!HighCraftConfig.ENABLE_SHADERS.get() || !DrugVisuals.anyActive()) return;
        if (IrisCompat.isShaderPackActive() && !HighCraftConfig.SHADERS_WITH_SHADERPACK.get()) return;
        float k = HighCraftConfig.SHADER_INTENSITY.get().floatValue();
        TripStyle shrooms = DrugVisuals.SHROOMS, lsd = DrugVisuals.LSD;
        float trip = DrugVisuals.shrooms(partialTick) * k, acid = DrugVisuals.lsd(partialTick) * k;
        float stoned = DrugVisuals.get(DrugVisuals.STONED, partialTick) * k, sedated = DrugVisuals.get(DrugVisuals.SEDATED, partialTick) * k,
                overdose = DrugVisuals.get(DrugVisuals.OVERDOSE, partialTick) * k, ecstasy = DrugVisuals.get(DrugVisuals.ECSTASY, partialTick) * k;

        List<Float> out = new ArrayList<>();
        vec4(out, DrugVisuals.time(partialTick), stoned, trip,
                (DrugVisuals.get(DrugVisuals.RUSH, partialTick) + DrugVisuals.get(DrugVisuals.NICOTINE, partialTick) * 0.25f) * k);
        float withdrawal = DrugVisuals.get(DrugVisuals.WITHDRAWAL, partialTick), crash = (DrugVisuals.get(DrugVisuals.CRASH, partialTick) + DrugVisuals.get(DrugVisuals.HANGOVER, partialTick)) * 0.6f,
                comedown = DrugVisuals.get(DrugVisuals.COMEDOWN, partialTick) * 0.7f, gloom = withdrawal + crash + comedown;
        vec4(out, sedated, gloom * k, overdose, acid);
        vec4(out, DrugVisuals.get(DrugVisuals.METH, partialTick) * k, ecstasy, shrooms.clock(partialTick), lsd.clock(partialTick));
        // The view in heights of the screen: patterns that are moved by it stay where they are in the world
        vec4(out, camera.yRot() / camera.getFov(), -camera.xRot() / camera.getFov(), DrugVisuals.get(DrugVisuals.DRUNK, partialTick) * k, 0);
        vec4(out, shrooms.weight(0), shrooms.weight(1), shrooms.weight(2), shrooms.weight(3));
        vec4(out, shrooms.weight(4), shrooms.weight(5), lsd.weight(4), lsd.weight(5));
        vec4(out, lsd.weight(0), lsd.weight(1), lsd.weight(2), lsd.weight(3));
        shrooms.put(out);
        lsd.put(out);
        for (HighTint tint : List.of(DrugVisuals.STONED_TINT, DrugVisuals.RUSH_TINT, DrugVisuals.SEDATED_TINT, DrugVisuals.METH_TINT, DrugVisuals.ECSTASY_TINT)) tint.put(out);
        // withdrawal sickly pale green, crash dusty brown, comedown blue
        float all = Math.max(gloom, 0.001f);
        vec4(out, (withdrawal * 0.5f + crash * 0.72f + comedown * 0.36f) / all, (withdrawal * 0.66f + crash * 0.58f + comedown * 0.46f) / all,
                (withdrawal * 0.46f + crash * 0.44f + comedown * 0.86f) / all, 0);
        values.put("DrugsConfig", array(out));

        // Things leave a trail behind them. How long it lasts must not depend on the frame rate; after a pause nothing is left of the old picture.
        float trail = Math.min(1, trip * 0.45f + acid * (0.5f + 0.5f * lsd.weight(5)) + sedated * 0.5f + overdose * 0.5f + ecstasy * 0.4f + stoned * 0.25f);
        long now = System.nanoTime();
        float seconds = (now - lastFrame) / 1e9f;
        lastFrame = now;
        out.clear();
        vec4(out, trail, seconds > 0.5f ? 0 : (float) Math.exp(-seconds / (0.05f + 0.3f * trail)), 0, 0);
        values.put("TrailConfig", array(out));
        postEffects.add(ID);
    }

    static void vec4(List<Float> out, float x, float y, float z, float w) {
        Collections.addAll(out, x, y, z, w);
    }

    private static float[] array(List<Float> list) {
        float[] array = new float[list.size()];
        for (int i = 0; i < array.length; i++) array[i] = list.get(i);
        return array;
    }

    /** Right before the effects are drawn: vanilla fills uniforms only once from the JSON, so the values are written here. */
    public static void upload(List<PostChain> applied) {
        for (PostChain chain : applied) {
            if (!chain.id().equals(ID)) continue;
            for (PostPass pass : chain.passes) {
                values.forEach((name, data) -> {
                    GpuBuffer buffer = pass.customUniforms.get(name);
                    if (buffer != null) write(pass, name, buffer, data);
                });
            }
        }
    }

    private static void write(PostPass pass, String name, GpuBuffer buffer, float[] values) {
        int size = values.length * Float.BYTES; // only whole vec4, so std140 has no gaps
        if ((buffer.usage() & GpuBuffer.USAGE_COPY_DST) == 0) {
            // the one of vanilla cannot be written; PostPass closes whatever is in the map
            buffer.close();
            buffer = RenderSystem.getDevice().createBuffer(() -> "HighCraft " + name, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, size);
            pass.customUniforms.put(name, buffer);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder data = Std140Builder.onStack(stack, size);
            for (float value : values) data.putFloat(value);
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data.get());
        }
    }
}
