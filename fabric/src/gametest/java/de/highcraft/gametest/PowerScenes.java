package de.highcraft.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import de.highcraft.client.screen.PowerScreen;
import de.highcraft.power.BikeBlockEntity;
import de.highcraft.power.FuelBlockEntity;
import de.highcraft.power.FuseBoxBlockEntity;
import de.highcraft.power.HangingCable;
import de.highcraft.power.LightningCatcherBlockEntity;
import de.highcraft.power.PowerBlock;
import de.highcraft.power.PowerBlockEntity;
import de.highcraft.registry.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

import static de.highcraft.gametest.ClientTests.scene;
import static de.highcraft.gametest.ClientTests.wanted;

/** Sources, cables, batteries and their screens. */
@SuppressWarnings("UnstableApiUsage")
final class PowerScenes {
    private static final int X = -400, Y = -60, Z = -400;
    private static final String TURBINE = "highcraft:wind_turbine[facing=north,half=", CATCHER = "highcraft:lightning_catcher[facing=north,half=";

    private PowerScenes() {}

    private static BlockPos at(int x, int y, int z) { return new BlockPos(X + x, Y + y, Z + z); }

    private static String set(int x, int y, int z, String block) { return "setblock " + (X + x) + " " + (Y + y) + " " + (Z + z) + " " + block; }

    private static String look(double x, double y, double z, double yaw, double pitch) { return "tp @a " + (X + x) + " " + (Y + y) + " " + (Z + z) + " " + yaw + " " + pitch; }

    private static PowerBlockEntity power(ServerLevel level, int x, int y, int z) { return (PowerBlockEntity) level.getBlockEntity(at(x, y, z)); }

    static void run(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("power")) return;
        context.getInput().resizeWindow(1280, 720);
        for (String c : List.of(look(5, 3, -4, 0, 25), "time set 6000", "weather clear", "gamemode creative @a", "clear @a", "effect clear @a")) game.getServer().runCommand(c);
        context.waitTicks(40);
        List<String> c = new ArrayList<>(List.of("fill " + X + " " + (Y - 1) + " " + Z + " " + (X + 14) + " " + (Y - 1) + " " + (Z + 10) + " smooth_stone",
                "fill " + (X + 1) + " " + Y + " " + (Z + 8) + " " + (X + 13) + " " + (Y + 3) + " " + (Z + 8) + " bricks"));
        // front row
        c.addAll(List.of(set(1, 0, 3, "highcraft:generator[facing=north]"), set(3, 0, 3, "highcraft:biogas_tank[facing=north]"), set(5, 0, 3, "highcraft:exercise_bike[facing=north]"),
                set(7, 0, 3, TURBINE + "lower]"), set(7, 1, 3, TURBINE + "upper]"), set(7, 0, 3, TURBINE + "lower]"),
                set(9, 0, 3, CATCHER + "lower]"), set(9, 1, 3, CATCHER + "upper]"), set(9, 0, 3, CATCHER + "lower]"),
                set(11, 0, 3, "highcraft:battery[facing=north]"), set(13, 0, 3, "highcraft:car_battery[facing=north]")));
        // at the wall: fuse box, cables on the floor, up the wall and along it, a lamp, two machines
        c.addAll(List.of(set(4, 2, 7, "highcraft:fuse_box[facing=north]"), set(2, 0, 7, "highcraft:battery[facing=north]"), set(9, 0, 7, "highcraft:grinder[facing=north]"),
                set(11, 0, 7, "highcraft:lab_station[facing=north]"), set(12, 4, 8, "stone"), set(12, 4, 7, "stone"), set(12, 3, 7, "highcraft:grow_lamp")));
        for (int x = 3; x <= 8; x++) c.add(set(x, 0, 7, "highcraft:power_cable"));
        c.add(set(10, 0, 7, "highcraft:power_cable"));
        c.add(set(4, 1, 7, "highcraft:power_cable[facing=south]"));
        for (int y = 1; y <= 3; y++) c.add(set(6, y, 7, "highcraft:power_cable[facing=south]"));
        for (int x = 7; x <= 11; x++) c.add(set(x, 3, 7, "highcraft:power_cable[facing=south]"));
        for (int x = 0; x < 4; x++) for (int z = 0; z < 2; z++) c.add(set(1 + x, 4, 8 + z, "highcraft:solar_panel"));
        for (int y = 0; y < 4; y++) c.add(set(1, y, 9, "bricks"));
        for (String command : c) game.getServer().runCommand(command);
        game.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            ((FuelBlockEntity) power(level, 1, 0, 3)).inventory().setItem(0, new ItemStack(Items.COAL, 24));
            ((FuelBlockEntity) power(level, 3, 0, 3)).inventory().setItem(0, new ItemStack(ModItems.CANNABIS_LEAF.get(), 40));
            power(level, 11, 0, 3).setStored(130_000);
            power(level, 13, 0, 3).setStored(20_000);
            power(level, 2, 0, 7).setStored(90_000);
            for (BlockPos[] ends : new BlockPos[][]{{at(1, 0, 3), at(2, 0, 7)}, {at(7, 0, 3), at(11, 0, 3)}, {at(11, 0, 3), at(12, 3, 7)}, {at(3, 0, 3), at(9, 0, 7)}}) {
                level.addFreshEntity(HangingCable.between(level, ends[0], ends[1]));
            }
        });
        context.waitTicks(40);
        game.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            for (int x : new int[]{1, 3, 7}) if (!level.getBlockState(at(x, 0, 3)).getValue(PowerBlock.LIT)) throw new AssertionError("does not run: " + level.getBlockState(at(x, 0, 3)));
            ((LightningCatcherBlockEntity) power(level, 9, 0, 3)).strike(level);
        });
        scene(context, game, "power_all", look(7.5, 3.2, -3.5, 0, 22));
        scene(context, game, "power_sources", look(3.5, 0.6, 0.2, 0, 22));
        scene(context, game, "power_masts", look(8.5, 1.2, -0.6, 0, 15));
        scene(context, game, "power_batteries", look(12.5, 0.2, 0.6, 0, 25));
        scene(context, game, "power_cables", look(6.5, 1.4, 4, 0, 25));
        scene(context, game, "power_roof", look(3, 5.5, 5.5, 0, 35));
        scene(context, game, "power_night", "time set 18000", look(7.5, 3.2, -3.5, 0, 22));
        game.getServer().runCommand("time set 6000");

        // somebody pedals with the real key
        game.getServer().runCommand("gamemode survival @a");
        game.getServer().runCommand(look(5.5, 0, 1.2, 0, 30));
        context.waitTicks(10);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(10);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(20);
        game.getServer().runOnServer(server -> {
            PowerBlockEntity bike = power(server.overworld(), 5, 0, 3);
            if (bike.rate() != BikeBlockEntity.RATE) throw new AssertionError("nobody pedals: " + bike.rate());
        });
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        scene(context, game, "power_bike");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        scene(context, game, "power_bike_first");
        context.getInput().releaseKey(options -> options.keyUp);
        game.getServer().runCommand("gamemode creative @a");
        game.getServer().runCommand("ride @p dismount");

        // screens, opened with a click
        double[][] places = {{1.5, 0, 1.2}, {3.5, 0, 1.2}, {4.5, 0, 5.2}};
        String[] names = {"generator", "biogas", "fuse"};
        for (int i = 0; i < places.length; i++) {
            context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(true));
            game.getServer().runCommand(look(places[i][0], places[i][1], places[i][2], 0, i == 2 ? -19 : 40));
            context.waitTicks(10);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(PowerScreen.class);
            context.waitTicks(5);
            context.takeScreenshot("hc_power_screen_" + names[i]);
            if (i == 2) {
                int[] cursor = context.computeOnClient(mc -> new int[]{mc.getWindow().getGuiScaledWidth() / 2 - 88 + 140, mc.getWindow().getGuiScaledHeight() / 2 - 83 + 57, (int) mc.getWindow().getGuiScale()});
                context.getInput().setCursorPos(cursor[0] * cursor[2], cursor[1] * cursor[2]);
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(10);
                context.takeScreenshot("hc_power_screen_fuse_off");
                game.getServer().runOnServer(server -> {
                    FuseBoxBlockEntity fuse = (FuseBoxBlockEntity) power(server.overworld(), 4, 2, 7);
                    if (fuse.percent() < 0 || fuse.made() == 0) throw new AssertionError("the fuse box sees no grid");
                    if (server.overworld().getBlockState(at(4, 2, 7)).getValue(PowerBlock.LIT)) throw new AssertionError("the button does not switch it off");
                });
            }
            context.runOnClient(mc -> mc.player.closeContainer());
            context.waitTicks(3);
        }
        for (String command : List.of("gamemode spectator @a", look(40, 3, 40, 0, 20))) game.getServer().runCommand(command);
        context.waitTicks(40);
        scene(context, game, "power_lab", "place template highcraft:village/plains/drug_lab " + (X + 40) + " " + (Y - 1) + " " + (Z + 40), look(42.6, 1.6, 45.2, -75, 25));
        scene(context, game, "power_lab_fuse", look(44.2, 1.7, 46.6, -115, 12));
        scene(context, game, "power_lab_back", look(47, 1.7, 43.2, 40, 20));
        game.getServer().runCommand(look(70, 3, 40, 0, 20));
        context.waitTicks(40);
        scene(context, game, "power_greenhouse", "place template highcraft:grower_house/forest " + (X + 60) + " " + (Y - 1) + " " + (Z + 40), look(75, 9, 38, 0, 40));
        scene(context, game, "power_greenhouse_inside", look(79.5, 1.9, 44.3, -10, -8));
        game.getServer().runCommand("gamemode creative @a");
    }
}
