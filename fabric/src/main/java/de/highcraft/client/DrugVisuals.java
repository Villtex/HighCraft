package de.highcraft.client;

import de.highcraft.registry.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Computes the smoothed intensities (0..1) of all drug states of the local player every client tick.
 * Shaders, camera, HUD and particles only read these values.
 */
public final class DrugVisuals {
    public static final int STONED = 0, TRIP = 1, RUSH = 2, SEDATED = 3, WITHDRAWAL = 4, OVERDOSE = 5, NICOTINE = 6, CRASH = 7, ACID = 8,
            METH = 9, ECSTASY = 10, COMEDOWN = 11, DRUNK = 12, HANGOVER = 13;
    private static final int N = 14;

    private static final float[] current = new float[N];
    private static final float[] previous = new float[N];
    private static float time;
    private static float prevTime;
    /** Cached once per tick - queried several times per frame (camera, FOV, shader, HUD). */
    private static boolean active;

    /** What the current trips look like. */
    public static final TripStyle SHROOMS = new TripStyle(), LSD = new TripStyle();
    static final HighTint STONED_TINT = new HighTint(0x59BF40, 0xE0A83C, 0x9A5CC8, 0x46B8B0, 0xE07A8C);
    static final HighTint RUSH_TINT = new HighTint(0xD8ECFF, 0xFFE9B8, 0xB8F4FF, 0xF0DCFF);
    static final HighTint SEDATED_TINT = new HighTint(0x5A2A66, 0xA8662A, 0x3A4A72, 0x8C3A4C);
    static final HighTint METH_TINT = new HighTint(0x8CF2FF, 0xB4FFA0, 0xC4B0FF, 0xF4F4D8);
    static final HighTint ECSTASY_TINT = new HighTint(0xFF73CC, 0xFF9A5C, 0xB878FF, 0xFF6E7E);
    private static final RandomSource random = RandomSource.create();
    /** Duration and level of the effects one tick ago, to notice a new dose. */
    private static final int[] lastDuration = new int[N], lastAmplifier = new int[N];

    private DrugVisuals() {}

    public static void tick() {
        Player player = Minecraft.getInstance().player;
        System.arraycopy(current, 0, previous, 0, N);
        prevTime = time;
        time += 0.05f;
        if (time > 3600f) { time -= 3600f; prevTime -= 3600f; }
        boolean clear = player != null && player.hasEffect(ModEffects.CLEAR_EYES.getDelegate());
        boolean any = false;
        for (int i = 0; i < N; i++) {
            MobEffectInstance inst = player == null ? null : player.getEffect(effectFor(i));
            noticeDose(i, inst);
            float target = inst == null || clear ? 0 : target(inst);
            float rate = target > current[i] ? 0.015f : clear ? 0.05f : 0.008f; // fade in slowly, fade out even more slowly, except with eye drops
            current[i] = Mth.approach(current[i], target, rate);
            if (current[i] > 0.001f || previous[i] > 0.001f) any = true;
        }
        active = any;
        if (!any) return;
        SHROOMS.tick();
        LSD.tick();
        for (HighTint tint : List.of(STONED_TINT, RUSH_TINT, SEDATED_TINT, METH_TINT, ECSTASY_TINT)) tint.tick();
    }

    /** Every dose looks different: a new effect, a stronger one, or one that suddenly lasts longer. */
    private static void noticeDose(int i, @Nullable MobEffectInstance inst) {
        int duration = inst == null ? 0 : inst.isInfiniteDuration() ? Integer.MAX_VALUE : inst.getDuration();
        int amplifier = inst == null ? -1 : inst.getAmplifier();
        boolean dose = inst != null && (lastDuration[i] == 0 || amplifier > lastAmplifier[i]
                || amplifier == lastAmplifier[i] && duration - 40 > lastDuration[i]);
        lastDuration[i] = duration;
        lastAmplifier[i] = amplifier;
        if (!dose) return;
        boolean sober = current[i] < 0.001f;
        switch (i) {
            case TRIP -> SHROOMS.dose(sober);
            case ACID -> LSD.dose(sober);
            case STONED -> STONED_TINT.dose(sober, random);
            case RUSH, NICOTINE -> RUSH_TINT.dose(current[RUSH] < 0.001f && current[NICOTINE] < 0.001f, random);
            case SEDATED -> SEDATED_TINT.dose(sober, random);
            case METH -> METH_TINT.dose(sober, random);
            case ECSTASY -> ECSTASY_TINT.dose(sober, random);
            default -> {}
        }
    }

    private static Holder<MobEffect> effectFor(int i) {
        return switch (i) {
            case STONED -> ModEffects.STONED.getDelegate();
            case TRIP -> ModEffects.TRIP.getDelegate();
            case RUSH -> ModEffects.RUSH.getDelegate();
            case SEDATED -> ModEffects.SEDATED.getDelegate();
            case WITHDRAWAL -> ModEffects.WITHDRAWAL.getDelegate();
            case OVERDOSE -> ModEffects.OVERDOSE.getDelegate();
            case NICOTINE -> ModEffects.NICOTINE_BUZZ.getDelegate();
            case ACID -> ModEffects.ACID.getDelegate();
            case METH -> ModEffects.METH_HIGH.getDelegate();
            case ECSTASY -> ModEffects.EUPHORIA.getDelegate();
            case COMEDOWN -> ModEffects.COMEDOWN.getDelegate();
            case DRUNK -> ModEffects.DRUNK.getDelegate();
            case HANGOVER -> ModEffects.HANGOVER.getDelegate();
            default -> ModEffects.CRASH.getDelegate();
        };
    }

    private static float target(MobEffectInstance inst) {
        float strength = 0.6f + 0.2f * Math.min(2, inst.getAmplifier());
        // Last 10 seconds: fade out
        float fade = inst.isInfiniteDuration() ? 1f : Math.clamp(inst.getDuration() / 200f, 0f, 1f);
        return strength * fade;
    }

    public static float get(int index, float partialTick) {
        return Mth.lerp(partialTick, previous[index], current[index]);
    }

    /** Strength of the mushroom trip as it is seen: in waves, and behind LSD, which brings a weak one with it. */
    static float shrooms(float partialTick) {
        return get(TRIP, partialTick) * SHROOMS.strength() * (1 - 0.5f * get(ACID, partialTick));
    }

    static float lsd(float partialTick) {
        return get(ACID, partialTick) * LSD.strength();
    }

    public static float time(float partialTick) {
        return Mth.lerp(partialTick, prevTime, time);
    }

    public static boolean anyActive() {
        return active;
    }

    public static void reset() {
        java.util.Arrays.fill(current, 0);
        java.util.Arrays.fill(previous, 0);
        java.util.Arrays.fill(lastDuration, 0);
        active = false;
    }
}
