package de.highcraft.gametest;

import de.highcraft.client.DrugVisuals;
import de.highcraft.client.IrisCompat;
import de.highcraft.client.TripStyle;
import de.highcraft.config.HighCraftConfig;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** One picture per drug effect, garden and camera of the DevTest mode "effects" of 1.21.1; then every client option switched off. */
@SuppressWarnings("UnstableApiUsage")
final class EffectScenes {
    private static final Map<String, Integer> EFFECTS = new LinkedHashMap<>();
    static {
        EFFECTS.put("trip", DrugVisuals.TRIP);
        EFFECTS.put("stoned", DrugVisuals.STONED);
        EFFECTS.put("sedated", DrugVisuals.SEDATED);
        EFFECTS.put("overdose", DrugVisuals.OVERDOSE);
        EFFECTS.put("rush", DrugVisuals.RUSH);
        EFFECTS.put("withdrawal", DrugVisuals.WITHDRAWAL);
        EFFECTS.put("acid", DrugVisuals.ACID);
        EFFECTS.put("meth_high", DrugVisuals.METH);
        EFFECTS.put("euphoria", DrugVisuals.ECSTASY);
        EFFECTS.put("comedown", DrugVisuals.COMEDOWN);
        EFFECTS.put("crash", DrugVisuals.CRASH);
        EFFECTS.put("nicotine_buzz", DrugVisuals.NICOTINE);
        EFFECTS.put("drunk", DrugVisuals.DRUNK);
        EFFECTS.put("hangover", DrugVisuals.HANGOVER);
    }

    private EffectScenes() {}

    static void run(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!ClientTests.wanted("effect")) return;
        ClientTests.scene(context, game, "effect_none", garden());
        for (var e : EFFECTS.entrySet()) {
            String name = "effect_" + e.getKey();
            if (!ClientTests.wanted(name)) continue;
            sober(context, game);
            game.getServer().runCommand("effect give @a highcraft:" + e.getKey() + " 120 1 true");
            context.waitFor(mc -> DrugVisuals.get(e.getValue(), 1f) > 0.75f, 400);
            ClientTests.scene(context, game, name);
        }
        trips(context, game);
        doses(context, game);
        turning(context, game);
        views(context, game);
        shaderPack(context, game);
        options(context, game);
        sober(context, game);
    }

    /** Every form of both trips, each in other colours. */
    private static void trips(ClientGameTestContext context, TestSingleplayerContext game) {
        for (String effect : List.of("trip", "acid")) {
            if (!ClientTests.wanted("effect_form_" + effect)) continue;
            boolean acid = effect.equals("acid");
            sober(context, game);
            game.getServer().runCommand("effect give @a highcraft:" + effect + " 600 1 true");
            context.waitFor(mc -> DrugVisuals.get(acid ? DrugVisuals.ACID : DrugVisuals.TRIP, 1f) > 0.75f, 400);
            TripStyle.Palette[] palettes = TripStyle.Palette.values();
            for (int form = 0; form < TripStyle.FORMS; form++) {
                int f = form;
                context.runOnClient(mc -> (acid ? DrugVisuals.LSD : DrugVisuals.SHROOMS).set(f, f, palettes[(f + (acid ? 5 : 0)) % palettes.length]));
                context.waitTicks(15);
                ClientTests.scene(context, game, "effect_form_" + effect + "_" + form);
            }
        }
    }

    /** No trip looks like the one before, neither from sober nor with another dose on top. */
    private static void doses(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!ClientTests.wanted("effect_doses")) return;
        sober(context, game);
        int form = -1;
        TripStyle.Palette palette = null;
        for (int i = 0; i < 8; i++) {
            if (i % 2 == 0) sober(context, game);
            game.getServer().runCommand("effect give @a highcraft:acid " + (100 + i * 20) + " 0 true");
            game.getConnection().waitForClientboundPackets();
            int oldForm = form;
            TripStyle.Palette oldPalette = palette;
            context.waitFor(mc -> DrugVisuals.LSD.form() != oldForm && DrugVisuals.LSD.palette() != oldPalette, 100);
            form = context.computeOnClient(mc -> DrugVisuals.LSD.form());
            palette = context.computeOnClient(mc -> DrugVisuals.LSD.palette());
        }
    }

    /** While the head turns, bright things leave a trail and the cells of the honeycomb stay where they are in the world. */
    private static void turning(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!ClientTests.wanted("effect_turning")) return;
        sober(context, game);
        game.getServer().runCommand("effect give @a highcraft:acid 600 1 true");
        context.waitFor(mc -> DrugVisuals.get(DrugVisuals.ACID, 1f) > 0.75f, 400);
        context.runOnClient(mc -> DrugVisuals.LSD.set(2, 2, TripStyle.Palette.NEON));
        ClientTests.scene(context, game, "effect_turning_before", garden());
        for (int i = 0; i < 5; i++) {
            context.runOnClient(mc -> mc.player.turn(20, 10)); // 3 degrees to the right, 1.5 down
            context.waitTick();
        }
        context.takeScreenshot("hc_effect_turning_after");
        context.runOnClient(mc -> DrugVisuals.LSD.set(5, 5, TripStyle.Palette.CANDY));
        for (int i = 0; i < 5; i++) {
            context.runOnClient(mc -> mc.player.turn(-20, 0));
            context.waitTick();
        }
        context.takeScreenshot("hc_effect_turning_echoes");
        game.getServer().runCommand("tp @a 7.5 -57 -4 0 20");
    }

    /** Third person from behind and from the front: the camera sways around the player, who stays in the middle. */
    private static void views(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!ClientTests.wanted("effect_view")) return;
        sober(context, game);
        game.getServer().runCommand("effect give @a highcraft:overdose 120 1 true");
        context.waitFor(mc -> DrugVisuals.get(DrugVisuals.OVERDOSE, 1f) > 0.75f, 400);
        for (CameraType view : List.of(CameraType.THIRD_PERSON_BACK, CameraType.THIRD_PERSON_FRONT)) {
            context.runOnClient(mc -> mc.options.setCameraType(view));
            ClientTests.scene(context, game, "effect_view_" + view.name().toLowerCase(Locale.ROOT));
        }
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    /** With Iris and a shader pack (-Pmods): our shader can be left out, the rest of the trip stays. */
    private static void shaderPack(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!ClientTests.wanted("effect_shaderpack") || !context.computeOnClient(mc -> IrisCompat.isShaderPackActive())) return;
        sober(context, game);
        context.runOnClient(mc -> HighCraftConfig.SHADERS_WITH_SHADERPACK.set(false));
        game.getServer().runCommand("effect give @a highcraft:acid 120 1 true");
        context.waitFor(mc -> DrugVisuals.get(DrugVisuals.ACID, 1f) > 0.75f, 400);
        ClientTests.scene(context, game, "effect_shaderpack_off");
        context.runOnClient(mc -> HighCraftConfig.SHADERS_WITH_SHADERPACK.set(true));
    }

    /** Acid with each option alone and with none, which has to look like sober. */
    private static void options(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!ClientTests.wanted("effect_option")) return;
        Map<String, ModConfigSpec.BooleanValue> all = new LinkedHashMap<>();
        all.put("shader", HighCraftConfig.ENABLE_SHADERS);
        all.put("camera", HighCraftConfig.ENABLE_CAMERA_EFFECTS);
        all.put("hud", HighCraftConfig.ENABLE_HUD_OVERLAY);
        all.put("none", null);
        all.put("particles", HighCraftConfig.ENABLE_PARTICLES); // last, they stay for a while
        sober(context, game);
        only(context, all, "none");
        game.getServer().runCommand("effect give @a highcraft:acid 120 1 true");
        context.waitFor(mc -> DrugVisuals.get(DrugVisuals.ACID, 1f) > 0.75f, 400);
        for (String name : all.keySet()) {
            only(context, all, name);
            context.waitTicks(20); // the field of view settles
            ClientTests.scene(context, game, "effect_option_" + name);
        }
        context.runOnClient(mc -> all.values().stream().filter(Objects::nonNull).forEach(value -> value.set(true)));
    }

    private static void only(ClientGameTestContext context, Map<String, ModConfigSpec.BooleanValue> all, String name) {
        context.runOnClient(mc -> all.forEach((option, value) -> {
            if (value != null) value.set(option.equals(name));
        }));
    }

    /** At once instead of fading out. */
    private static void sober(ClientGameTestContext context, TestSingleplayerContext game) {
        game.getServer().runCommand("effect clear @a");
        game.getConnection().waitForClientboundPackets();
        context.runOnClient(mc -> DrugVisuals.reset());
    }

    private static String[] garden() {
        List<String> c = new ArrayList<>(List.of("kill @e[type=armor_stand]", "time set 6000", "gamerule advance_time false", "tp @a 7.5 -57 -4 0 20",
                "clear @a", "fill -4 -61 -4 20 -61 20 grass_block", "fill -4 -60 -4 20 -52 20 air"));
        for (int row = 0; row < 3; row++) {
            String crop = List.of("cannabis_crop", "tobacco_crop", "poppy_crop").get(row);
            c.add("fill 0 -61 " + row * 3 + " 15 -61 " + row * 3 + " farmland[moisture=7]");
            for (int age = 0; age < 8; age++) {
                String pos = age * 2 + " %d " + row * 3;
                boolean tall = row == 0 && age >= 4;
                if (tall) c.add("setblock " + pos.formatted(-59) + " highcraft:" + crop + "[age=" + age + ",half=upper] strict");
                c.add("setblock " + pos.formatted(-60) + " highcraft:" + crop + "[age=" + age + "]" + (tall ? " strict" : ""));
            }
        }
        c.add("setblock 14 -57 0 highcraft:grow_lamp");
        c.add("kill @e[type=item]"); // crops of the last garden
        return c.toArray(String[]::new);
    }
}
