package de.highcraft.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

import java.util.List;

import static de.highcraft.gametest.ClientTests.scene;
import static de.highcraft.gametest.ClientTests.wanted;

/** Everything to smoke: in the hand, at the moments of a drag, from outside, in item frames, and the bong while somebody takes a hit. */
final class SmokeScenes {
    private static final List<String> ITEMS = List.of("joint", "spliff", "cigarette", "cigar", "smoking_pipe", "glass_pipe");

    private SmokeScenes() {}

    static void run(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("smoke")) return;
        context.getInput().resizeWindow(1280, 720);
        for (String c : List.of("kill @e[type=armor_stand]", "gamerule announce_advancements false", "gamerule send_command_feedback false", "clear @a", "time set 6000", "gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true",
                "attribute @p minecraft:camera_distance base set 1.6", "fill -6 -60 38 6 -55 38 minecraft:polished_deepslate", "tp @a 0.5 -60 32.5 0 0")) game.getServer().runCommand(c);
        for (String item : ITEMS) if (wanted("smoke_" + item)) smoke(context, game, item);
        frames(context, game);
        bong(context, game);
        for (String c : List.of("clear @a", "attribute @p minecraft:camera_distance base reset", "gamemode creative @a", "highcraft reset @a", "effect clear @a")) game.getServer().runCommand(c);
        context.getInput().resizeWindow(854, 480);
    }

    private static void smoke(ClientGameTestContext context, TestSingleplayerContext game, String item) {
        for (boolean outside : new boolean[] {false, true}) {
            String name = "smoke_" + item + (outside ? "_outside_" : "_");
            for (String c : List.of("clear @a", "effect clear @a", "highcraft reset @a", "item replace entity @a weapon.mainhand with highcraft:" + item,
                    "item replace entity @a hotbar.8 with highcraft:lighter", "give @a highcraft:ground_cannabis 8", "give @a highcraft:crystal_meth 8")) game.getServer().runCommand(c);
            context.runOnClient(mc -> mc.options.setCameraType(outside ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON));
            context.waitTicks(15);
            context.runOnClient(mc -> {
                mc.gui.toastManager().clear();
                mc.gui.hud.getChat().clearMessages(false);
            });
            context.waitTicks(1);
            context.takeScreenshot("hc_" + name + "00");
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            int at = 0;
            for (int tick : outside ? new int[] {9, 30} : new int[] {9, 26, 41}) {
                context.waitTicks(tick - at);
                at = tick;
                context.takeScreenshot("hc_" + name + (tick < 10 ? "0" : "") + tick);
            }
            context.waitFor(mc -> !mc.player.isUsingItem());
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(12);
            context.takeScreenshot("hc_" + name + "60");
            context.waitTicks(30);
        }
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private static void frames(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("smoke_frames")) return;
        for (int i = 0; i < 7; i++) {
            String item = i < 6 ? ITEMS.get(i) : "lighter";
            game.getServer().runCommand("summon item_frame " + (3 - i) + " -58 37 {Facing:2b,Item:{id:\"highcraft:" + item + "\",count:1}}");
            game.getServer().runCommand("summon item " + (3.5 - i) + " -60 36.5 {Item:{id:\"highcraft:" + item + "\",count:1},PickupDelay:32767}");
        }
        scene(context, game, "smoke_frames", "clear @a", "tp @a 0.5 -60 33.7 0 6");
        scene(context, game, "smoke_frames_lighter", "tp @a 0.5 -60 28 180 0", "item replace entity @a weapon.mainhand with highcraft:lighter");
        for (String c : List.of("kill @e[type=item_frame]", "kill @e[type=item]")) game.getServer().runCommand(c);
    }

    private static void bong(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("smoke_bong")) return;
        scene(context, game, "smoke_bong_row", "clear @a", "effect clear @a", "setblock 2 -60 36 highcraft:bong", "setblock 1 -60 36 highcraft:bong[water=true,load=cannabis]",
                "setblock 0 -60 36 highcraft:bong[water=true,load=opium,smoke=2,facing=south]", "setblock -1 -60 36 highcraft:bong[water=true,load=tobacco,smoke=3,facing=east]",
                "tp @a 1 -60 33.9 0 30");
        game.getServer().runCommand("fill -1 -60 36 2 -60 36 air");
        scene(context, game, "smoke_bong_hit_00", "give @a highcraft:lighter", "setblock 0 -60 36 highcraft:bong[water=true,load=cannabis]", "tp @a 0.5 -60 34.2 0 36");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(4));
        context.waitTicks(10);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        for (int i = 1; i <= 5; i++) {
            context.waitTicks(12);
            context.takeScreenshot("hc_smoke_bong_hit_" + i * 12);
        }
        scene(context, game, "smoke_bong_hand", "clear @a", "item replace entity @a hotbar.4 with highcraft:bong", "setblock 0 -60 36 air");
        context.waitTicks(15);
        context.takeScreenshot("hc_smoke_bong_hand");
        // rings while sneaking
        for (String c : List.of("clear @a", "effect clear @a", "item replace entity @a hotbar.8 with highcraft:lighter", "item replace entity @a hotbar.4 with highcraft:cigar", "tp @a 0.5 -60 32.5 20 0")) game.getServer().runCommand(c);
        context.waitTicks(15);
        context.getInput().holdKey(InputConstants.KEY_LSHIFT);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        context.waitFor(mc -> !mc.player.isUsingItem());
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(16);
        context.takeScreenshot("hc_smoke_rings");
        context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
    }
}
