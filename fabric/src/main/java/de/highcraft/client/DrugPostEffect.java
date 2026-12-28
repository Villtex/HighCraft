package de.highcraft.client;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;

import java.util.List;

/**
 * Full-screen shader for drug states: the vanilla post effect post_effect/drugs.json, called by GameRendererMixin.
 * Vanilla applies it after the world including the hand and before the HUD. With Iris, the shader pack has already written its final
 * image at this point. If the effect cannot be loaded, vanilla logs it once and leaves it out until the next resource reload.
 */
public final class DrugPostEffect {
    private static final Identifier ID = HighCraft.id("drugs");
    private static final String UNIFORMS = "DrugsConfig";
    private static final int SIZE = size();

    /** Values of the current frame, in the order of DrugsConfig in the shader. */
    private static float[] values = {};

    private DrugPostEffect() {}

    /** Start of a frame: asks for the effect while a drug works. */
    public static void request(List<Identifier> postEffects, float partialTick) {
        if (!HighCraftConfig.ENABLE_SHADERS.get() || !DrugVisuals.anyActive()) return;
        if (IrisCompat.isShaderPackActive() && !HighCraftConfig.SHADERS_WITH_SHADERPACK.get()) return;
        float k = HighCraftConfig.SHADER_INTENSITY.get().floatValue();
        values = new float[]{
                DrugVisuals.time(partialTick),
                DrugVisuals.get(DrugVisuals.STONED, partialTick) * k,
                DrugVisuals.get(DrugVisuals.TRIP, partialTick) * k,
                (DrugVisuals.get(DrugVisuals.RUSH, partialTick) + DrugVisuals.get(DrugVisuals.NICOTINE, partialTick) * 0.25f) * k,
                DrugVisuals.get(DrugVisuals.SEDATED, partialTick) * k,
                (DrugVisuals.get(DrugVisuals.WITHDRAWAL, partialTick) + DrugVisuals.get(DrugVisuals.CRASH, partialTick) * 0.6f
                        + DrugVisuals.get(DrugVisuals.COMEDOWN, partialTick) * 0.7f + DrugVisuals.get(DrugVisuals.HANGOVER, partialTick) * 0.6f) * k,
                DrugVisuals.get(DrugVisuals.OVERDOSE, partialTick) * k,
                DrugVisuals.get(DrugVisuals.ACID, partialTick) * k,
                DrugVisuals.get(DrugVisuals.METH, partialTick) * k,
                DrugVisuals.get(DrugVisuals.ECSTASY, partialTick) * k,
                DrugVisuals.get(DrugVisuals.DRUNK, partialTick) * k};
        postEffects.add(ID);
    }

    /** Right before the effects are drawn: vanilla fills uniforms only once from the JSON, so the values are written here. */
    public static void upload(List<PostChain> applied) {
        for (PostChain chain : applied) {
            if (!chain.id().equals(ID)) continue;
            for (PostPass pass : chain.passes) {
                GpuBuffer buffer = pass.customUniforms.get(UNIFORMS);
                if (buffer != null) write(pass, buffer);
            }
        }
    }

    private static void write(PostPass pass, GpuBuffer buffer) {
        if ((buffer.usage() & GpuBuffer.USAGE_COPY_DST) == 0) {
            // the one of vanilla cannot be written; PostPass closes whatever is in the map
            buffer.close();
            buffer = RenderSystem.getDevice().createBuffer(() -> "HighCraft " + UNIFORMS, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
            pass.customUniforms.put(UNIFORMS, buffer);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder data = Std140Builder.onStack(stack, SIZE);
            for (float value : values) data.putFloat(value);
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data.get());
        }
    }

    private static int size() {
        Std140SizeCalculator size = new Std140SizeCalculator();
        for (int i = 0; i < 11; i++) size.putFloat();
        return size.get();
    }
}
