package de.highcraft.client;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.List;

/** Colour and mood of one high of the drugs that are no trips. Rolled with every dose and slowly blended over from the last one. */
final class HighTint {
    private final int[] colors;
    private final float[] current = new float[4];
    private final float[] target = new float[4];
    private int last = -1;

    HighTint(int... colors) {
        this.colors = colors;
    }

    void dose(boolean sober, RandomSource random) {
        int next = last < 0 ? random.nextInt(colors.length) : (last + 1 + random.nextInt(colors.length - 1)) % colors.length;
        set(next, random.nextFloat());
        if (sober) System.arraycopy(target, 0, current, 0, 4);
    }

    private void set(int index, float mood) {
        last = index;
        target[0] = ARGB.redFloat(colors[index]);
        target[1] = ARGB.greenFloat(colors[index]);
        target[2] = ARGB.blueFloat(colors[index]);
        target[3] = mood;
    }

    void tick() {
        for (int i = 0; i < 4; i++) current[i] = Mth.approach(current[i], target[i], 0.01f);
    }

    float red() { return current[0]; }
    float green() { return current[1]; }
    float blue() { return current[2]; }

    void put(List<Float> out) {
        DrugPostEffect.vec4(out, current[0], current[1], current[2], current[3]);
    }
}
