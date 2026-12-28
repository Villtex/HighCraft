package de.highcraft.drug;

import net.minecraft.util.Mth;

/**
 * The course of an addiction without the drug: first a craving, then a withdrawal that rises quickly to its worst point and slowly fades.
 * Only maths on {@link PlayerDrugData}, used by the server and by the test report on the client.
 */
public final class Withdrawal {
    /** Below this nobody misses the drug. */
    public static final float MIN_ADDICTION = 25f;
    /** Points of addiction lost per second: abstinent, and faster during the withdrawal. While still using, nothing is lost. */
    public static final float DECAY = 0.01f, DECAY_WITHDRAWAL = 0.03f;
    /** Detox tea: the withdrawal is half as strong and the addiction falls twice as fast. */
    public static final float RELIEF = 0.5f;
    private static final float CRAVING_FROM = 0.7f, WORST_AT = 0.3f;

    public enum Phase {
        /** Not addicted. */ NONE,
        /** Addicted, the last dose is still enough. */ SATISFIED,
        CRAVING, RISING, WORST, FADING,
        /** Survived, but still addicted. */ OVER;

        public boolean isWithdrawal() { return this == RISING || this == WORST || this == FADING; }
    }

    private Withdrawal() {}

    /** Strength over time: 0 to 1 is the whole withdrawal. */
    public static float curve(float progress) {
        if (progress < 0 || progress >= 1) return 0;
        return progress < WORST_AT ? Mth.lerp(progress / WORST_AT, 0.35f, 1f) : (1 - progress) / (1 - WORST_AT);
    }

    /** Below 0 before the withdrawal, from 1 on it is over. */
    public static float progress(PlayerDrugData data, DrugType t) {
        return (data.sober(t) - t.cravingDelay()) / (float) t.withdrawalLength();
    }

    public static Phase phase(PlayerDrugData data, DrugType t) {
        if (data.addiction(t) < MIN_ADDICTION || t.withdrawalLength() == 0) return Phase.NONE;
        float p = progress(data, t);
        if (p >= 1) return Phase.OVER;
        if (p >= 0.45f) return Phase.FADING;
        if (p >= 0.2f) return Phase.WORST;
        if (p >= 0) return Phase.RISING;
        return data.sober(t) >= t.cravingDelay() * CRAVING_FROM ? Phase.CRAVING : Phase.SATISFIED;
    }

    /** How bad the withdrawal is right now (0..1). */
    public static float severity(PlayerDrugData data, DrugType t) {
        if (!phase(data, t).isWithdrawal()) return 0;
        return curve(progress(data, t)) * t.withdrawalStrength() * data.addiction(t) / 100f * (data.relief() > 0 ? RELIEF : 1);
    }

    /** How much the player longs for the drug before the withdrawal (0..1). */
    public static float craving(PlayerDrugData data, DrugType t) {
        if (phase(data, t) != Phase.CRAVING) return 0;
        return (data.sober(t) / (float) t.cravingDelay() - CRAVING_FROM) / (1 - CRAVING_FROM);
    }

    /** Points of addiction lost in the current second. */
    public static float decay(PlayerDrugData data, DrugType t) {
        if (data.sober(t) < t.cravingDelay()) return 0;
        return (phase(data, t).isWithdrawal() ? DECAY_WITHDRAWAL : DECAY) * (data.relief() > 0 ? 1 / RELIEF : 1);
    }

    /** Seconds until the withdrawal is over: at its end, or as soon as the addiction is gone. */
    public static int remaining(PlayerDrugData data, DrugType t) {
        int byTime = t.cravingDelay() + t.withdrawalLength() - data.sober(t);
        int byAddiction = Math.round((data.addiction(t) - MIN_ADDICTION) / DECAY_WITHDRAWAL);
        return Math.max(0, Math.min(byTime, byAddiction));
    }

    /** 0 to 2, for the effect "Withdrawal". */
    public static int amplifier(float severity) {
        return severity >= 0.6f ? 2 : severity >= 0.3f ? 1 : 0;
    }
}
