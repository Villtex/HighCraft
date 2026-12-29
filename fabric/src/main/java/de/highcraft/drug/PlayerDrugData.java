package de.highcraft.drug;

import com.mojang.serialization.Codec;
import de.highcraft.drug.DrugType.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;

/**
 * Per-player state: addiction (0..100), tolerance (0..0.85), time since the last use and intoxication level.
 * The intoxication is counted for each family of substances: what has nothing to do with each other does not add up to an overdose.
 * Time only counts while the player is there, nobody gets clean by logging out.
 */
public class PlayerDrugData {
    public static final Codec<PlayerDrugData> CODEC = CompoundTag.CODEC.xmap(PlayerDrugData::load, PlayerDrugData::save);
    public static final float MAX_TOLERANCE = 0.85f;

    private final float[] addiction = new float[DrugType.values().length];
    private final float[] tolerance = new float[DrugType.values().length];
    /** Highest addiction so far, forgotten very slowly: whoever was addicted once gets there faster again. */
    private final float[] peak = new float[DrugType.values().length];
    private final int[] sober = new int[DrugType.values().length];
    private final int[] doses = new int[DrugType.values().length];
    private final float[] intoxication = new float[Family.values().length];
    private int pendingCrash;
    private int pendingComedown;
    private int pendingHangover;
    private int relief;
    private long lastMessageTick;
    /** What the display of the client shows, only kept to send changes. */
    DrugPayloads.Craving shown = DrugPayloads.Craving.NONE;
    /** Exhaling right now ({@link Breath}): ticks left and at all, and whether it is rings. Not saved. */
    int breath, fullBreath;
    boolean rings;
    /** The hit from a bong the player is taking (BongBlock). Not saved. */
    public @Nullable BlockPos bong;
    public int bongTicks;

    public float addiction(DrugType t) { return addiction[t.ordinal()]; }
    public void setAddiction(DrugType t, float v) {
        addiction[t.ordinal()] = Math.clamp(v, 0f, 100f);
        peak[t.ordinal()] = Math.max(peak[t.ordinal()], addiction[t.ordinal()]);
    }

    public float peak(DrugType t) { return peak[t.ordinal()]; }

    public float tolerance(DrugType t) { return tolerance[t.ordinal()]; }
    public void setTolerance(DrugType t, float v) { tolerance[t.ordinal()] = Math.clamp(v, 0f, MAX_TOLERANCE); }
    /** Own tolerance or half of that of a related substance. */
    public float effectiveTolerance(DrugType t) {
        float value = tolerance(t);
        for (DrugType other : DrugType.values()) if (other.family() == t.family()) value = Math.max(value, tolerance(other) * 0.5f);
        return value;
    }

    /** Seconds without this substance, while the player was there. */
    public int sober(DrugType t) { return sober[t.ordinal()]; }
    public void setSober(DrugType t, int seconds) { sober[t.ordinal()] = seconds; }

    /** Seconds the detox tea still helps. */
    public int relief() { return relief; }
    public void setRelief(int seconds) { relief = seconds; }

    /** One second passes. */
    void tick() {
        for (Family f : Family.values()) setIntoxication(f, intoxication(f) - 0.5f);
        for (DrugType t : DrugType.values()) {
            int i = t.ordinal();
            sober[i]++;
            setTolerance(t, tolerance[i] - 0.0005f);
            addiction[i] = Math.max(0, addiction[i] - Withdrawal.decay(this, t));
            peak[i] = Math.max(addiction[i], peak[i] - 0.002f);
        }
        if (relief > 0) relief--;
    }


    public int doses(DrugType t) { return doses[t.ordinal()]; }
    public void addDose(DrugType t) { doses[t.ordinal()]++; }

    public float intoxication(Family f) { return intoxication[f.ordinal()]; }
    public void setIntoxication(Family f, float v) { intoxication[f.ordinal()] = Math.clamp(v, 0f, 250f); }
    /** The family there is most of in the blood; only that one decides about an overdose. */
    public Family strongest() {
        Family strongest = Family.CANNABIS;
        for (Family f : Family.values()) if (intoxication(f) > intoxication(strongest)) strongest = f;
        return strongest;
    }
    public void scaleIntoxication(float factor) { for (Family f : Family.values()) setIntoxication(f, intoxication(f) * factor); }

    public int pendingCrash() { return pendingCrash; }
    public void setPendingCrash(int amplifierPlusOne) { pendingCrash = amplifierPlusOne; }

    public int pendingComedown() { return pendingComedown; }
    public void setPendingComedown(int amplifierPlusOne) { pendingComedown = Math.max(pendingComedown, amplifierPlusOne); }
    public void clearPendingComedown() { pendingComedown = 0; }

    public int pendingHangover() { return pendingHangover; }
    public void setPendingHangover(int amplifierPlusOne) { pendingHangover = amplifierPlusOne; }

    public long lastMessageTick() { return lastMessageTick; }
    public void setLastMessageTick(long t) { lastMessageTick = t; }

    public void reset() {
        for (DrugType t : DrugType.values()) {
            addiction[t.ordinal()] = 0;
            tolerance[t.ordinal()] = 0;
            peak[t.ordinal()] = 0;
            sober[t.ordinal()] = 0;
            doses[t.ordinal()] = 0;
        }
        scaleIntoxication(0);
        pendingCrash = 0;
        pendingComedown = 0;
        pendingHangover = 0;
        relief = 0;
    }

    /** For the client: in single player a packet carries the object itself. */
    public PlayerDrugData copy() { return load(save()); }

    private CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        for (DrugType t : DrugType.values()) {
            CompoundTag d = new CompoundTag();
            d.putFloat("addiction", addiction[t.ordinal()]);
            d.putFloat("tolerance", tolerance[t.ordinal()]);
            d.putFloat("peak", peak[t.ordinal()]);
            d.putInt("sober", sober[t.ordinal()]);
            d.putInt("doses", doses[t.ordinal()]);
            tag.put(t.id(), d);
        }
        CompoundTag blood = new CompoundTag();
        for (Family f : Family.values()) blood.putFloat(f.id(), intoxication(f));
        tag.put("blood", blood);
        tag.putInt("pendingCrash", pendingCrash);
        tag.putInt("pendingComedown", pendingComedown);
        tag.putInt("pendingHangover", pendingHangover);
        tag.putInt("relief", relief);
        return tag;
    }

    private static PlayerDrugData load(CompoundTag tag) {
        PlayerDrugData data = new PlayerDrugData();
        for (DrugType t : DrugType.values()) {
            CompoundTag d = tag.getCompoundOrEmpty(t.id());
            data.addiction[t.ordinal()] = d.getFloatOr("addiction", 0);
            data.tolerance[t.ordinal()] = d.getFloatOr("tolerance", 0);
            data.peak[t.ordinal()] = d.getFloatOr("peak", data.addiction[t.ordinal()]);
            data.sober[t.ordinal()] = d.getIntOr("sober", 0);
            data.doses[t.ordinal()] = d.getIntOr("doses", 0);
        }
        // before 1.7.1 there was one number for everything ("intoxication"): it is over after some minutes anyway and left out
        CompoundTag blood = tag.getCompoundOrEmpty("blood");
        for (Family f : Family.values()) data.setIntoxication(f, blood.getFloatOr(f.id(), 0));
        data.pendingCrash = tag.getIntOr("pendingCrash", 0);
        data.pendingComedown = tag.getIntOr("pendingComedown", 0);
        data.pendingHangover = tag.getIntOr("pendingHangover", 0);
        data.relief = tag.getIntOr("relief", 0);
        return data;
    }
}
