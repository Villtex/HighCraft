package de.highcraft.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HighCraftConfig {
    public static final ModConfigSpec COMMON_SPEC;
    public static final ModConfigSpec CLIENT_SPEC;

    // ---- Common ----
    public static final ModConfigSpec.BooleanValue ENABLE_ADDICTION;
    public static final ModConfigSpec.BooleanValue ENABLE_WITHDRAWAL;
    public static final ModConfigSpec.BooleanValue ENABLE_OVERDOSE;
    public static final ModConfigSpec.DoubleValue ADDICTION_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue EFFECT_DURATION_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue CROP_GROWTH_MULTIPLIER;
    public static final ModConfigSpec.IntValue MACHINE_ENERGY_PER_TICK;
    public static final ModConfigSpec.BooleanValue GRASS_DROPS_SEEDS;
    public static final ModConfigSpec.DoubleValue WILD_STRAIN_CHANCE;
    public static final ModConfigSpec.DoubleValue BREEDING_CHANCE_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue JUNKIE_HANDBOOK_CHANCE;
    public static final ModConfigSpec.BooleanValue LAB_FUMES;
    public static final ModConfigSpec.BooleanValue LAB_ACCIDENTS;
    public static final ModConfigSpec.IntValue VILLAGE_LAB_WEIGHT;
    public static final ModConfigSpec.DoubleValue NPC_GLOCK_CHANCE;
    public static final ModConfigSpec.DoubleValue JUNKIE_ROBBERY_CHANCE;

    public static final ModConfigSpec.BooleanValue PHONE_MESSAGES;
    public static final ModConfigSpec.BooleanValue DEALER_MESSAGES;
    public static final ModConfigSpec.BooleanValue CUSTOMER_MESSAGES;

    // ---- Client ----
    public static final ModConfigSpec.BooleanValue ENABLE_SHADERS;
    public static final ModConfigSpec.DoubleValue SHADER_INTENSITY;
    public static final ModConfigSpec.BooleanValue ENABLE_CAMERA_EFFECTS;
    public static final ModConfigSpec.BooleanValue ENABLE_HUD_OVERLAY;
    public static final ModConfigSpec.BooleanValue CRAVING_DISPLAY;
    public static final ModConfigSpec.BooleanValue ENABLE_PARTICLES;
    public static final ModConfigSpec.BooleanValue SHADERS_WITH_SHADERPACK;
    public static final ModConfigSpec.DoubleValue MACHINE_VOLUME;
    public static final ModConfigSpec.BooleanValue AUTO_UPDATE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("HighCraft gameplay settings").push("gameplay");
        ENABLE_ADDICTION = b.comment("Enable the addiction system").define("enableAddiction", true);
        ENABLE_WITHDRAWAL = b.comment("Enable withdrawal symptoms when addicted").define("enableWithdrawal", true);
        ENABLE_OVERDOSE = b.comment("Enable overdose (damage/death) when the intoxication level gets too high").define("enableOverdose", true);
        ADDICTION_MULTIPLIER = b.comment("Multiplier for addiction gain").defineInRange("addictionMultiplier", 1.0, 0.0, 10.0);
        EFFECT_DURATION_MULTIPLIER = b.comment("Multiplier for effect duration").defineInRange("effectDurationMultiplier", 1.0, 0.1, 10.0);
        CROP_GROWTH_MULTIPLIER = b.comment("Multiplier for crop growth").defineInRange("cropGrowthMultiplier", 1.0, 0.1, 10.0);
        MACHINE_ENERGY_PER_TICK = b.comment("FE used by machines per tick (instead of fuel)").defineInRange("machineEnergyPerTick", 20, 1, 10000);
        GRASS_DROPS_SEEDS = b.comment("Grass and tall grass sometimes drop cannabis, tobacco, poppy and coca seeds").define("grassDropsSeeds", true);
        WILD_STRAIN_CHANCE = b.comment("Chance that cannabis seeds from wild plants and grass are of the strain that belongs to the biome")
                .defineInRange("wildStrainChance", 0.5, 0.0, 1.0);
        BREEDING_CHANCE_MULTIPLIER = b.comment("Multiplier for the chance that a cross in the breeding station works; without it 64 % for simple strains down to 9 % for the rarest")
                .defineInRange("breedingChanceMultiplier", 1.0, 0.0, 100.0);
        JUNKIE_HANDBOOK_CHANCE = b.comment("Chance to find the Junkie's Handbook in a chest of mineshafts, dungeons, camps, temples, village labs and other structures (0 = never)")
                .defineInRange("junkieHandbookChance", 0.15, 0.0, 1.0);
        b.pop();
        b.comment("Drug labs (chemical reactor, crystallizer, pill press)").push("labs");
        LAB_FUMES = b.comment("An unventilated chemical reactor poisons nearby players and mobs without a gas mask (toxic fumes)").define("labFumes", true);
        LAB_ACCIDENTS = b.comment("An unventilated chemical reactor can have small accidents (explosion without block damage)").define("labAccidents", true);
        VILLAGE_LAB_WEIGHT = b.comment("Weight of drug labs in the village house pools (vanilla houses use 1-5; 0 = no village labs). Needs a world restart.")
                .defineInRange("villageLabWeight", 2, 0, 50);
        b.pop();
        b.comment("Glock").push("glock");
        NPC_GLOCK_CHANCE = b.comment("Share of dealers, growers and chemists who carry a Glock and defend themselves with it (0 = none, then the guards of the cartel villa have crossbows only)")
                .defineInRange("npcGlockChance", 0.25, 0.0, 1.0);
        JUNKIE_ROBBERY_CHANCE = b.comment("Share of the meetings with a junkie (dealer phone) that are a robbery: he draws a Glock and shoots (0 = never)")
                .defineInRange("junkieRobberyChance", 0.03, 0.0, 1.0);
        b.pop();
        b.comment("Dealer phone").push("phone");
        PHONE_MESSAGES = b.comment("Players can add each other as contacts and write messages with the dealer phone").define("phoneMessages", true);
        DEALER_MESSAGES = b.comment("Dealers write now and then: what those nearby want to buy, or what one sells at a meeting point").define("dealerMessages", true);
        CUSTOMER_MESSAGES = b.comment("Junkies and unemployed villagers write now and then what they want to buy from you, at a meeting point").define("customerMessages", true);
        b.pop();
        COMMON_SPEC = b.build();

        ModConfigSpec.Builder c = new ModConfigSpec.Builder();
        c.comment("Visual effects (client)").push("visuals");
        ENABLE_SHADERS = c.comment("Screen shaders for drug effects (disable if you have problems with shader packs)").define("enableShaders", true);
        SHADER_INTENSITY = c.comment("Strength of the screen shaders").defineInRange("shaderIntensity", 1.0, 0.0, 2.0);
        ENABLE_CAMERA_EFFECTS = c.comment("Camera sway and FOV pulsing").define("enableCameraEffects", true);
        ENABLE_HUD_OVERLAY = c.comment("Coloured vignette in the HUD").define("enableHudOverlay", true);
        CRAVING_DISPLAY = c.comment("Small display next to the hotbar while you crave a drug or are in withdrawal").define("cravingDisplay", true);
        ENABLE_PARTICLES = c.comment("Hallucination and smoke particles").define("enableParticles", true);
        SHADERS_WITH_SHADERPACK = c.comment("Also apply the screen shaders while an Iris shader pack is active (applied after the shader pack)")
                .define("shadersWithShaderpack", true);
        c.pop();
        c.comment("Sounds (client)").push("sounds");
        MACHINE_VOLUME = c.comment("Volume of running machines and exhaust fans").defineInRange("machineVolume", 1.0, 0.0, 2.0);
        c.pop();
        c.comment("Updates (client)").push("updates");
        AUTO_UPDATE = c.comment("Install the newer version of HighCraft by itself when a server has one (only official releases from GitHub, the server cannot choose the file)")
                .define("autoUpdate", true);
        c.pop();
        CLIENT_SPEC = c.build();
    }

    private HighCraftConfig() {}
}
