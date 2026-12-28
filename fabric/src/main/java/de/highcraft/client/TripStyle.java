package de.highcraft.client;

import de.highcraft.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.feline.CatSoundVariants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The character of one trip, rolled anew with every dose, so that no two look alike: two of six forms that take turns, a palette, tempo, size, camera,
 * sparks and sounds. One object for magic mushrooms, one for LSD. Purely visual and only on the client.
 */
public final class TripStyle {
    /** The forms in the shader. Mushrooms: melting, breathing, mandala, swirl, ripples, lace. LSD: kaleidoscope, tunnel, honeycomb, liquid, shards, echoes. */
    public static final int FORMS = 6;
    /** A trip in dark colours is a bad one. */
    private static final float DARK_CHANCE = 0.12f;

    public enum Palette {
        FOREST(0x35A047, 0xF0C050, 0x8A48B0, false),
        SUNSET(0xFF6A3D, 0xFFC94D, 0xD43A8C, false),
        OCEAN(0x1FA8B8, 0x3A5BE0, 0x8BF0C8, false),
        RAINBOW(0xFF4545, 0x40F060, 0x5560FF, false),
        CANDY(0xFF7AC8, 0x7AE0FF, 0xFFF07A, false),
        TOXIC(0xA6FF1F, 0x18B87A, 0xF4FF6A, false),
        AURORA(0x3CFFB0, 0x5A7BFF, 0xD060FF, false),
        NEON(0xFF1FA0, 0x1FF0FF, 0x7A30FF, false),
        COPPER(0xE08A3C, 0x2FA89A, 0xF6E3B0, false),
        ABYSS(0x7A1024, 0x2A1C66, 0x0F5A48, true),
        EMBER(0xC42A0A, 0x3A0A22, 0xF08A1E, true);

        private final int[] colors;
        final boolean dark;

        Palette(int a, int b, int c, boolean dark) {
            colors = new int[]{a, b, c};
            this.dark = dark;
        }

        /** Colour at x, once around from 0 to 1 (the same as palette() in the shader, only without its softer steps). */
        public int color(float x) {
            float f = Mth.positiveModulo(x, 1f) * 3;
            int i = Math.min(2, (int) f);
            return ARGB.srgbLerp(f - i, 0xFF000000 | colors[i], 0xFF000000 | colors[(i + 1) % 3]);
        }

        private void put(List<Float> out, int i, float w) {
            DrugPostEffect.vec4(out, ARGB.redFloat(colors[i]), ARGB.greenFloat(colors[i]), ARGB.blueFloat(colors[i]), w);
        }
    }

    /** How the sparks move. */
    public enum Sparks { DRIFT, RAIN, RISE, ORBIT, SWARM }

    private final RandomSource random = RandomSource.create();
    private final float[] weights = new float[FORMS];
    private int main = -1;
    private int accent;
    private boolean accentTurn;
    private int turn;
    private Palette palette = Palette.RAINBOW;
    private Sparks sparks = Sparks.DRIFT;
    private List<SoundEvent> sounds = List.of(ModSounds.TRIP.get());
    private float speed = 1, scale = 1, wash = 0.5f, lines = 0.5f, direction = 1, waveSpeed = 0.01f;
    private int segments = 6;
    private float tilt = 1, sway = 1, zoom = 1;
    private float clock, previousClock;
    private int age;
    /** 0 while the trip changes its character: with another dose the old one fades out first. */
    private float level = 1;
    private boolean change;

    /** Another dose. */
    void dose(boolean sober) {
        if (sober || main < 0) roll();
        else change = true;
    }

    void tick() {
        age++;
        previousClock = clock;
        clock += 0.05f * speed;
        level = Mth.approach(level, change ? 0 : 1, 0.025f);
        if (change && level == 0) roll();
        if (--turn <= 0) {
            accentTurn = !accentTurn;
            turn = accentTurn ? 400 + random.nextInt(400) : 700 + random.nextInt(700);
        }
        int form = accentTurn ? accent : main;
        for (int i = 0; i < FORMS; i++) weights[i] = Mth.approach(weights[i], i == form ? 1 : 0, 0.01f);
    }

    /** A new trip that has neither the form nor the colours of the last one. */
    private void roll() {
        int form = random.nextInt(FORMS - 1);
        if (main >= 0 && form >= main) form++;
        boolean dark = random.nextFloat() < DARK_CHANCE;
        List<Palette> palettes = new ArrayList<>(List.of(Palette.values()));
        palettes.removeIf(p -> p == palette || p.dark != dark);
        set(form, (form + 1 + random.nextInt(FORMS - 1)) % FORMS, palettes.get(random.nextInt(palettes.size())));
    }

    /** Main form, second form and colours are given, the rest is rolled. */
    public void set(int main, int accent, Palette palette) {
        this.main = main;
        this.accent = accent;
        this.palette = palette;
        accentTurn = false;
        turn = 700 + random.nextInt(700);
        for (int i = 0; i < FORMS; i++) weights[i] = i == main ? 1 : 0;
        speed = between(0.65f, 1.35f) * (palette.dark ? 0.75f : 1);
        scale = between(0.7f, 1.45f);
        wash = between(0.45f, 0.95f);
        lines = between(0.35f, 0.85f);
        direction = random.nextBoolean() ? 1 : -1;
        segments = 4 + random.nextInt(6);
        waveSpeed = Mth.TWO_PI / between(400, 1000);
        tilt = between(0.4f, 1.25f) * direction;
        sway = between(0.4f, 1.4f);
        zoom = between(0.4f, 1.3f);
        sparks = Sparks.values()[random.nextInt(Sparks.values().length)];
        List<SoundEvent> all = new ArrayList<>(palette.dark
                ? List.of(SoundEvents.ENDERMAN_AMBIENT, SoundEvents.AMBIENT_CAVE.value(), SoundEvents.PHANTOM_AMBIENT, SoundEvents.WITCH_AMBIENT, SoundEvents.WOODEN_DOOR_CLOSE)
                : List.of(purr(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundEvents.BEE_LOOP,
                        SoundEvents.DOLPHIN_AMBIENT_WATER, SoundEvents.VILLAGER_AMBIENT, SoundEvents.ENDERMAN_AMBIENT));
        Collections.shuffle(all, new java.util.Random(random.nextLong()));
        sounds = List.copyOf(all.subList(0, 2));
        previousClock = clock = between(0, 100);
        age = 0;
        change = false;
    }

    private float between(float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    private static SoundEvent purr() {
        return SoundEvents.CAT_SOUNDS.get(CatSoundVariants.SoundSet.CLASSIC).adultSounds().purrSound().orElseThrow().value();
    }

    public int form() { return main; }
    public Palette palette() { return palette; }
    public Sparks sparks() { return sparks; }

    /** A trip comes in waves. */
    float strength() { return level * (0.88f + 0.12f * Mth.sin(age * waveSpeed)); }

    /** Time of this trip in seconds, each has its own tempo. */
    float clock(float partialTick) { return Mth.lerp(partialTick, previousClock, clock); }

    float weight(int form) { return weights[form]; }
    float tilt() { return tilt; }
    float sway() { return sway; }
    float zoom() { return zoom; }
    public int color(float x, float partialTick) { return palette.color(x + clock(partialTick) * 0.04f); }

    /** Mostly our own sound, now and then something that isn't there. */
    SoundEvent sound(RandomSource r) {
        return r.nextInt(5) < 2 ? ModSounds.TRIP.get() : sounds.get(r.nextInt(sounds.size()));
    }

    /** The four vec4 Look, A, B and C of the shader. */
    void put(List<Float> out) {
        DrugPostEffect.vec4(out, scale, wash, lines, segments);
        palette.put(out, 0, palette.dark ? 1 : 0);
        palette.put(out, 1, direction);
        palette.put(out, 2, 0);
    }
}
