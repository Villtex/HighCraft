package de.highcraft.drug;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * The mod's substance classes. Each class has its own addiction, tolerance and withdrawal values.
 */
public enum DrugType {
    //          id            colour                   family              addiction  tolerance  sober until craving  withdrawal: minutes, strength
    CANNABIS("cannabis", ChatFormatting.GREEN, Family.CANNABIS, 0.45f, 0.06f, 14, 15, 0.6f),
    NICOTINE("nicotine", ChatFormatting.GOLD, Family.NICOTINE, 1.20f, 0.03f, 6, 12, 0.65f),
    COCAINE("cocaine", ChatFormatting.WHITE, Family.STIMULANT, 1.60f, 0.10f, 8, 15, 0.8f),
    OPIATES("opiates", ChatFormatting.DARK_RED, Family.OPIATE, 2.00f, 0.12f, 7, 25, 1.0f),
    PSILOCYBIN("psilocybin", ChatFormatting.LIGHT_PURPLE, Family.PSYCHEDELIC, 0.05f, 0.25f, 20, 0, 0f),
    LSD("lsd", ChatFormatting.AQUA, Family.PSYCHEDELIC, 0.05f, 0.35f, 20, 0, 0f),
    METH("meth", ChatFormatting.DARK_AQUA, Family.STIMULANT, 2.40f, 0.14f, 5, 25, 0.9f),
    MDMA("mdma", ChatFormatting.YELLOW, Family.STIMULANT, 0.60f, 0.30f, 20, 10, 0.5f),
    /** Only in the Fabric version. */
    ALCOHOL("alcohol", ChatFormatting.BLUE, Family.ALCOHOL, 0.90f, 0.05f, 10, 20, 0.9f);

    /** Substances of one family share a part of their tolerance, and they add up to an overdose. */
    public enum Family {
        CANNABIS, NICOTINE, STIMULANT, OPIATE, PSYCHEDELIC, ALCOHOL;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    private final String id;
    private final ChatFormatting color;
    private final Family family;
    private final float addictiveness;
    private final float toleranceGain;
    private final int cravingDelay;
    private final int withdrawalLength;
    private final float withdrawalStrength;

    DrugType(String id, ChatFormatting color, Family family, float addictiveness, float toleranceGain, int delayMinutes, int lengthMinutes, float withdrawalStrength) {
        this.id = id;
        this.color = color;
        this.family = family;
        this.addictiveness = addictiveness;
        this.toleranceGain = toleranceGain;
        this.cravingDelay = delayMinutes * 60;
        this.withdrawalLength = lengthMinutes * 60;
        this.withdrawalStrength = withdrawalStrength;
    }

    public String id() { return id; }
    public ChatFormatting color() { return color; }
    public Family family() { return family; }
    /** How strongly a dose raises addiction (the base value is multiplied by this factor). */
    public float addictiveness() { return addictiveness; }
    /** Tolerance gain per use (0..1). */
    public float toleranceGain() { return toleranceGain; }
    /** After how many seconds without use an addicted player goes into withdrawal. */
    public int cravingDelay() { return cravingDelay; }
    /** How many seconds the withdrawal lasts, 0 = there is none. */
    public int withdrawalLength() { return withdrawalLength; }
    /** How bad the withdrawal gets at worst (0..1). */
    public float withdrawalStrength() { return withdrawalStrength; }

    public Component displayName() {
        return Component.translatable("drug.highcraft." + id).withStyle(color);
    }

    public static DrugType byId(String id) {
        for (DrugType t : values()) if (t.id.equals(id)) return t;
        return null;
    }
}
