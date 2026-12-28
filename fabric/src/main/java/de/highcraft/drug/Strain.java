package de.highcraft.drug;

import com.mojang.serialization.Codec;
import de.highcraft.HighCraft;
import de.highcraft.registry.ModDataComponents;
import de.highcraft.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Cannabis strains, named after real ones and with their family tree. Stored as a data component on the goods and as a property of the
 * plant; the six landraces grow wild ({@link #biomes}), the others come from two ripe plants next to each other ({@link #cross}).
 * Looks, texts and biomes: {@code tools/strains.py}.
 */
public enum Strain implements StringRepresentable {
    /** Ordinary hemp: everything without the component. */
    HEMP("hemp", Kind.HYBRID, 0x9CC95C, 0, 1f, false, 1f, 1f, 1f),

    AFGHAN_KUSH("afghan_kush", Kind.INDICA, 0x9FB65F, 0, 1f, false, 1.15f, 1.2f, 1.1f, extra(MobEffects.RESISTANCE, 0.5f, 0)),
    HAZE("haze", Kind.SATIVA, 0xD5E07A, 0, 0.75f, true, 1f, 0.5f, 1f, extra(MobEffects.SPEED, 0.6f, 0)),
    DURBAN_POISON("durban_poison", Kind.SATIVA, 0x83CF5C, 0, 1.1f, true, 0.9f, 0.4f, 1f, extra(MobEffects.HASTE, 0.6f, 0)),
    NORTHERN_LIGHTS("northern_lights", Kind.INDICA, 0xA8D8B9, 0, 1.2f, false, 1.3f, 1f, 1f, extra(MobEffects.NIGHT_VISION, 0.6f, 0)),
    BLUEBERRY("blueberry", Kind.INDICA, 0x8F98E0, 0, 1f, false, 1.1f, 1.3f, 1f, extra(MobEffects.ABSORPTION, 0.5f, 0)),
    SKUNK("skunk", Kind.HYBRID, 0xD8DC5A, 1, 1.1f, false, 1f, 1.2f, 1.1f),

    BLUE_DREAM("blue_dream", Kind.SATIVA, 0x8CD0D0, 0, 0.9f, BLUEBERRY, HAZE, 1.2f, 0.8f, 1f,
            extra(MobEffects.SPEED, 0.6f, 0), extra(MobEffects.SLOW_FALLING, 0.6f, 0)),
    COOKIES("cookies", Kind.HYBRID, 0xB08FC8, 0, 0.9f, AFGHAN_KUSH, DURBAN_POISON, 1.1f, 1.5f, 1.25f,
            extra(MobEffects.HASTE, 0.6f, 0), extra(MobEffects.RESISTANCE, 0.6f, 0)),
    SHIVA_SKUNK("shiva_skunk", Kind.INDICA, 0xC4E6A0, 1, 1.1f, NORTHERN_LIGHTS, SKUNK, 1.5f, 1.2f, 1.2f,
            extra(MobEffects.NIGHT_VISION, 0.7f, 0)),
    SUPER_SKUNK("super_skunk", Kind.INDICA, 0xF0E850, 2, 1.1f, AFGHAN_KUSH, SKUNK, 1.2f, 1.4f, 1.25f,
            extra(MobEffects.RESISTANCE, 0.4f, 0)),

    SUPER_SILVER_HAZE("super_silver_haze", Kind.SATIVA, 0xDDEFE6, 0, 0.75f, SHIVA_SKUNK, HAZE, 1.4f, 0.4f, 1.2f,
            extra(MobEffects.SPEED, 0.7f, 1), extra(MobEffects.NIGHT_VISION, 0.7f, 0)),
    BLUE_COOKIES("blue_cookies", Kind.HYBRID, 0xA878F0, 0, 0.75f, COOKIES, BLUEBERRY, 1.4f, 1.5f, 1.3f,
            extra(MobEffects.HASTE, 0.7f, 1), extra(MobEffects.ABSORPTION, 0.7f, 1));

    public enum Kind { INDICA, SATIVA, HYBRID }

    /** An effect on top of the usual ones; share: how long compared to being stoned. */
    private record Extra(Holder<MobEffect> effect, float share, int amplifier) {}

    private static Extra extra(Holder<MobEffect> effect, float share, int amplifier) { return new Extra(effect, share, amplifier); }

    public static final Codec<Strain> CODEC = StringRepresentable.fromEnum(Strain::values);
    /** Goods that keep the strain of what they are made of; leaves and fibres do not. */
    public static final TagKey<Item> GOODS = TagKey.create(Registries.ITEM, HighCraft.id("strain_goods"));

    private final String id;
    private final Kind kind;
    private final int color;
    private final int extraBuds;
    private final float growth;
    private final boolean lovesWarmth;
    private final float high, munchies, strength;
    private final List<Extra> extras;
    private final @Nullable Strain mother, father;
    private final TagKey<Biome> biomes;

    /** Landrace. */
    Strain(String id, Kind kind, int color, int extraBuds, float growth, boolean lovesWarmth, float high, float munchies, float strength, Extra... extras) {
        this(id, kind, color, extraBuds, growth, lovesWarmth, null, null, high, munchies, strength, extras);
    }

    /** Cross. */
    Strain(String id, Kind kind, int color, int extraBuds, float growth, Strain mother, Strain father, float high, float munchies, float strength, Extra... extras) {
        this(id, kind, color, extraBuds, growth, false, mother, father, high, munchies, strength, extras);
    }

    /**
     * @param extraBuds   more buds per harvest
     * @param growth      factor for the speed of growth
     * @param lovesWarmth half as fast in cold biomes
     * @param high        factor for the duration of being stoned
     * @param munchies    factor for the duration of the munchies
     * @param strength    factor for the intoxication
     */
    Strain(String id, Kind kind, int color, int extraBuds, float growth, boolean lovesWarmth, @Nullable Strain mother, @Nullable Strain father,
           float high, float munchies, float strength, Extra... extras) {
        this.id = id;
        this.kind = kind;
        this.color = color;
        this.extraBuds = extraBuds;
        this.growth = growth;
        this.lovesWarmth = lovesWarmth;
        this.mother = mother;
        this.father = father;
        this.high = high;
        this.munchies = munchies;
        this.strength = strength;
        this.extras = List.of(extras);
        this.biomes = TagKey.create(Registries.BIOME, HighCraft.id("wild_strain/" + id));
    }

    @Override
    public String getSerializedName() { return id; }

    public int extraBuds() { return extraBuds; }
    public float growth() { return growth; }
    public boolean isCross() { return mother != null; }

    /** Growth outdoors; the grow tent has its own climate and only uses {@link #growth}. */
    public float growthIn(Biome biome) {
        return lovesWarmth && biome.getBaseTemperature() < 0.5f ? growth * 0.5f : growth;
    }

    // ---------------- Items ----------------

    public static Strain get(ItemInstance stack) {
        return stack.getOrDefault(ModDataComponents.STRAIN.get(), HEMP);
    }

    /** Only goods made of the flower carry a strain, everything else stays as it is. */
    public static ItemStack set(ItemStack stack, Strain strain) {
        if (strain != HEMP && stack.is(GOODS)) stack.set(ModDataComponents.STRAIN.get(), strain);
        else stack.remove(ModDataComponents.STRAIN.get());
        return stack;
    }

    /** The strain all the cannabis among the ingredients has in common; a mix of several is ordinary hemp. */
    public static Strain common(Iterable<ItemStack> ingredients) {
        Strain common = null;
        for (ItemStack stack : ingredients) {
            if (!stack.is(GOODS)) continue;
            if (common != null && common != get(stack)) return HEMP;
            common = get(stack);
        }
        return common == null ? HEMP : common;
    }

    // ---------------- Breeding ----------------

    /** What two strains can produce together, null if nothing comes of it. */
    public static @Nullable Strain cross(Strain a, Strain b) {
        for (Strain s : values()) {
            if (s.isCross() && (s.mother == a && s.father == b || s.mother == b && s.father == a)) return s;
        }
        return null;
    }

    /** The landrace that grows wild in a biome, ordinary hemp where there is none. */
    public static Strain wildIn(Holder<Biome> biome) {
        for (Strain s : values()) if (biome.is(s.biomes)) return s;
        return HEMP;
    }

    // ---------------- Effect ----------------

    /** The dose of a product with the character of this strain. */
    public DrugDose apply(DrugDose dose) {
        if (this == HEMP || dose.type() != DrugType.CANNABIS) return dose;
        List<DrugDose.Entry> effects = new ArrayList<>();
        int stoned = 0;
        for (DrugDose.Entry e : dose.effects()) {
            boolean isHigh = e.effect().is(ModEffects.STONED.getDelegate());
            float factor = isHigh ? high : e.effect().is(ModEffects.MUNCHIES.getDelegate()) ? munchies : 1f;
            int duration = Math.round(e.duration() * factor);
            if (isHigh) stoned = duration;
            effects.add(new DrugDose.Entry(e.effect(), duration, e.amplifier()));
        }
        for (Extra x : extras) effects.add(new DrugDose.Entry(x.effect, Math.round(stoned * x.share), x.amplifier));
        return new DrugDose(dose.type(), dose.intoxication() * strength, dose.addiction(), List.copyOf(effects), dose.instantHeal());
    }

    // ---------------- Texts ----------------

    public MutableComponent displayName() {
        return Component.translatable("strain.highcraft." + id).withColor(color);
    }

    /** Below the name of every item: the strain, and on seeds also where it comes from. */
    public List<Component> tooltip(boolean seeds) {
        MutableComponent type = Component.translatable("strain.highcraft.kind." + kind.name().toLowerCase(java.util.Locale.ROOT));
        Component name = Component.translatable("tooltip.highcraft.strain", displayName()).append(Component.literal(" (").append(type).append(")"))
                .withStyle(ChatFormatting.GRAY);
        if (!seeds) return List.of(name);
        Component origin = mother == null || father == null ? Component.translatable("strain.highcraft." + id + ".origin")
                : Component.translatable("tooltip.highcraft.strain.cross", mother.displayName(), father.displayName());
        return List.of(name, origin.copy().withStyle(ChatFormatting.DARK_GRAY));
    }
}
