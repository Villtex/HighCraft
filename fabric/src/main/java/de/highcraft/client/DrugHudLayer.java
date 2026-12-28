package de.highcraft.client;

import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Coloured, pulsing vignette depending on the drug state (also works without shaders). */
public final class DrugHudLayer {
    private static final Identifier VIGNETTE = HighCraft.id("textures/misc/drug_vignette.png");

    private DrugHudLayer() {}

    public static void render(GuiGraphicsExtractor g) {
        if (!HighCraftConfig.ENABLE_HUD_OVERLAY.get() || !DrugVisuals.anyActive()) return;
        // With an active Iris shader pack and screen shaders turned off, the vignette stays on as a fallback
        float pt = g.partialTicks();
        float t = DrugVisuals.time(pt);
        int w = g.guiWidth(), h = g.guiHeight();

        float stoned = DrugVisuals.get(DrugVisuals.STONED, pt);
        float trip = DrugVisuals.shrooms(pt);
        float rush = DrugVisuals.get(DrugVisuals.RUSH, pt);
        float sedated = DrugVisuals.get(DrugVisuals.SEDATED, pt);
        float withdrawal = Math.max(DrugVisuals.get(DrugVisuals.WITHDRAWAL, pt),
                Math.max(Math.max(DrugVisuals.get(DrugVisuals.CRASH, pt), DrugVisuals.get(DrugVisuals.HANGOVER, pt)) * 0.6f, DrugVisuals.get(DrugVisuals.COMEDOWN, pt) * 0.7f));
        float overdose = DrugVisuals.get(DrugVisuals.OVERDOSE, pt);

        if (stoned > 0.01f) vignette(g, w, h, DrugVisuals.STONED_TINT, stoned * (0.28f + 0.06f * Mth.sin(t * 0.9f)));
        if (trip > 0.01f) {
            vignette(g, w, h, DrugVisuals.SHROOMS.color(0, pt), trip * 0.35f);
        }
        if (rush > 0.01f) {
            float beat = (float) Math.pow(Math.max(0, Mth.sin(t * 8f)), 8);
            vignette(g, w, h, DrugVisuals.RUSH_TINT, rush * 0.25f * beat);
        }
        float acid = DrugVisuals.lsd(pt);
        if (acid > 0.01f) {
            for (int i = 0; i < 3; i++) {
                vignette(g, w, h, DrugVisuals.LSD.color(i / 3f, pt), acid * 0.18f * (0.6f + 0.4f * Mth.sin(t * 2f + i * 2.1f)));
            }
        }
        float meth = DrugVisuals.get(DrugVisuals.METH, pt);
        if (meth > 0.01f) {
            float flicker = 0.5f + 0.5f * Mth.sin(t * 23f) * Mth.sin(t * 7.3f);
            vignette(g, w, h, DrugVisuals.METH_TINT, meth * (0.18f + 0.12f * flicker));
        }
        float ecstasy = DrugVisuals.get(DrugVisuals.ECSTASY, pt);
        if (ecstasy > 0.01f) {
            float beat = (float) Math.pow(Math.max(0, Mth.sin(t * 6.7f)), 6);
            vignette(g, w, h, DrugVisuals.ECSTASY_TINT, ecstasy * (0.22f + 0.2f * beat));
        }
        float drunk = DrugVisuals.get(DrugVisuals.DRUNK, pt);
        if (drunk > 0.01f) vignette(g, w, h, 0.6f, 0.35f, 0.05f, drunk * (0.3f + 0.06f * Mth.sin(t * 0.8f)));
        if (sedated > 0.01f) vignette(g, w, h, DrugVisuals.SEDATED_TINT, sedated * 0.5f);
        if (withdrawal > 0.01f) vignette(g, w, h, 0.2f, 0.25f, 0.35f, withdrawal * (0.35f + 0.1f * Mth.sin(t * 3f)));
        if (overdose > 0.01f) {
            float beat = (float) Math.pow(Math.max(0, Mth.sin(t * 5f)), 4);
            vignette(g, w, h, 0.7f, 0f, 0f, overdose * (0.45f + 0.35f * beat));
        }
    }

    private static void vignette(GuiGraphicsExtractor g, int w, int h, HighTint tint, float a) {
        vignette(g, w, h, tint.red(), tint.green(), tint.blue(), a);
    }

    private static void vignette(GuiGraphicsExtractor g, int w, int h, int color, float a) {
        vignette(g, w, h, ARGB.redFloat(color), ARGB.greenFloat(color), ARGB.blueFloat(color), a);
    }

    private static void vignette(GuiGraphicsExtractor g, int w, int h, float r, float gr, float b, float a) {
        g.blit(GuiPipeline.TEXTURED, VIGNETTE, 0, 0, 0, 0, w, h, w, h, ARGB.colorFromFloat(Math.clamp(a, 0f, 1f), r, gr, b));
    }
}
