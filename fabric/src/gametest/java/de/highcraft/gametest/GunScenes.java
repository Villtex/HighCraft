package de.highcraft.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import de.highcraft.client.Inspect;
import de.highcraft.item.GunItem;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import static de.highcraft.gametest.ClientTests.scene;
import static de.highcraft.gametest.ClientTests.wanted;

/** The Glock in the hand, while shooting and reloading, from outside, as an icon and on the ground. */
final class GunScenes {
    private static final String HAND = "item replace entity @a weapon.mainhand with highcraft:glock";

    private GunScenes() {}

    static void run(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("glock")) return;
        context.getInput().resizeWindow(1600, 900);
        game.getServer().runCommand("gamemode survival @a");
        scene(context, game, "glock_hand", "kill @e[type=armor_stand]", "clear @a", "tp @a 0.5 -60 -20 180 0", "fill -3 -60 -28 4 -56 -28 minecraft:smooth_quartz",
                HAND + "[highcraft:ammo=17]", "give @a highcraft:pistol_ammo 40");
        context.waitTicks(10);
        context.takeScreenshot("hc_glock_hand");

        // the real way of a shot: mouse button, server, components, picture
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitFor(mc -> GunItem.ammo(mc.player.getMainHandItem()) == 16);
        context.takeScreenshot("hc_glock_shot_1");
        context.takeScreenshot("hc_glock_shot_2");
        context.waitTicks(10);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        rounds(context, 16, "one click, button held for a while");

        scene(context, game, "glock_switch", HAND + "[highcraft:ammo=17,highcraft:glock_switch={}]");
        context.waitTicks(10);
        context.takeScreenshot("hc_glock_switch");
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(6);
        context.takeScreenshot("hc_glock_auto");
        context.waitTicks(25);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        rounds(context, 0, "button held with the switch");
        context.waitTicks(5);
        context.takeScreenshot("hc_glock_empty");

        context.getInput().pressKey(InputConstants.KEY_R);
        for (int i = 1; i <= 3; i++) {
            context.waitTicks(i == 1 ? 4 : 3);
            context.takeScreenshot("hc_glock_reload_" + i);
        }
        context.waitTicks(20);
        rounds(context, 17, "reload key");

        // Ctrl+F inspects and does not swap the hands; shooting ends it
        context.getInput().holdKey(InputConstants.KEY_LCONTROL);
        context.getInput().pressKey(InputConstants.KEY_F);
        context.waitTicks(1);
        context.getInput().releaseKey(InputConstants.KEY_LCONTROL);
        for (int i = 1; i <= 6; i++) {
            float from = i * 550;
            context.waitFor(mc -> Inspect.age() >= from);
            context.takeScreenshot("hc_glock_inspect_" + i);
        }
        rounds(context, 17, "inspecting");
        context.runOnClient(mc -> {
            if (Inspect.age() > 4000) throw new AssertionError("does not inspect");
        });
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        context.runOnClient(mc -> {
            if (Inspect.age() < 50_000) throw new AssertionError("still inspecting after a shot");
        });
        sword(context, game);

        // F alone swaps the hands as always
        for (int i = 0; i < 2; i++) {
            boolean away = i == 0;
            context.getInput().pressKey(InputConstants.KEY_F);
            context.waitFor(mc -> mc.player.getOffhandItem().getItem() instanceof GunItem == away);
        }

        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        scene(context, game, "glock_front");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        scene(context, game, "glock_back", "tp @a 0.5 -60 -20 150 10");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

        scene(context, game, "glock_aim", "tp @a 0.5 -60 -24.5 180 5", "clear @a", "summon mannequin 1.3 -60 -26.6 {Rotation:[90f,0f],equipment:{mainhand:{id:\"highcraft:glock\","
                + "components:{\"highcraft:glock_switch\":{},\"highcraft:ammo\":17}}}}");
        String npc = "summon villager %s -60 -26.5 {NoAI:1b,Rotation:[%sf,0f],VillagerData:{profession:\"highcraft:%s\",level:2,type:\"minecraft:plains\"},"
                + "equipment:{mainhand:{id:\"highcraft:glock\",components:{\"highcraft:ammo\":17}}}}";
        scene(context, game, "glock_npcs", "kill @e[type=mannequin]", npc.formatted("-0.9", "0", "dealer"), npc.formatted("0.5", "35", "grower"), npc.formatted("1.9", "90", "chemist"));
        scene(context, game, "glock_items", "kill @e[type=villager]", "tp @a 0.5 -60 -19.2 180 12", "fill -1 -59 -23 2 -58 -23 minecraft:smooth_quartz",
                "summon item_frame 0 -58 -22 {Facing:3b,Item:{id:\"highcraft:glock\"}}", "summon item_frame 1 -58 -22 {Facing:3b,Item:{id:\"highcraft:glock_switch\"}}",
                "summon item -0.2 -60 -21.5 {PickupDelay:32767,Item:{id:\"highcraft:glock\"}}", "summon item 0.6 -60 -21.5 {PickupDelay:32767,Item:{id:\"highcraft:glock_switch\"}}",
                "summon item 1.3 -60 -21.5 {PickupDelay:32767,Item:{id:\"highcraft:pistol_ammo\"}}",
                "item replace entity @a hotbar.0 with highcraft:glock[highcraft:ammo=17]", "item replace entity @a hotbar.1 with highcraft:glock[highcraft:glock_switch={}]",
                "item replace entity @a hotbar.2 with highcraft:glock_switch", "item replace entity @a hotbar.3 with highcraft:pistol_ammo 24");
        context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(3);
        context.takeScreenshot("hc_glock_inventory");
        context.setScreen(() -> null);
        game.getServer().runCommand("gamemode creative @a");
        game.getServer().runCommand("clear @a");
        game.getServer().runCommand("kill @e[type=!player]");
        context.getInput().resizeWindow(854, 480);
    }

    /** Ctrl+F with a sword; a blow ends it. */
    private static void sword(ClientGameTestContext context, TestSingleplayerContext game) {
        scene(context, game, "glock_sword", "item replace entity @a hotbar.4 with minecraft:diamond_sword");
        context.getInput().pressKey(InputConstants.KEY_5);
        context.waitTicks(15);
        context.takeScreenshot("hc_sword_0");
        context.getInput().holdKey(InputConstants.KEY_LCONTROL);
        context.getInput().pressKey(InputConstants.KEY_F);
        context.waitTicks(1);
        context.getInput().releaseKey(InputConstants.KEY_LCONTROL);
        for (int i = 1; i <= 8; i++) {
            float from = new float[] {250, 600, 1400, 1700, 2100, 2800, 3050, 3300}[i - 1];
            context.waitFor(mc -> Inspect.age() >= from);
            context.takeScreenshot("hc_sword_" + i);
        }
        context.runOnClient(mc -> {
            if (Inspect.age() > 4000 || !mc.player.getOffhandItem().isEmpty()) throw new AssertionError("Ctrl+F with a sword");
        });
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        context.runOnClient(mc -> {
            if (Inspect.age() < 50_000) throw new AssertionError("still inspecting after a blow");
        });
        context.getInput().pressKey(InputConstants.KEY_1);
        context.waitTicks(15);
    }

    private static void rounds(ClientGameTestContext context, int expected, String after) {
        context.runOnClient(mc -> {
            int ammo = GunItem.ammo(mc.player.getMainHandItem());
            if (ammo != expected) throw new AssertionError(ammo + " rounds instead of " + expected + " after: " + after);
        });
    }
}
