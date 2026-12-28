package de.highcraft.gametest;

import net.minecraft.core.BlockPos;
import de.highcraft.block.entity.SnusCansBlockEntity;
import de.highcraft.drug.Quality;
import de.highcraft.registry.ModCreativeTabs;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModRecipes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/**
 * Scenes with screenshots (successor of the 1.21.1 DevTest). Pictures land in build/run/clientGameTest/screenshots.
 * -Pscene=name runs only the scenes whose name starts like that.
 */
@SuppressWarnings("UnstableApiUsage")
public class ClientTests implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (System.getProperty("highcraft.world") != null) {
            realWorld(context, System.getProperty("highcraft.world").split(" "), System.getProperty("highcraft.views", ""));
            return;
        }
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            game.getServer().runCommand("gamemode creative @a");
            scene(context, game, "start", "tp @a 0.5 -60 -4 0 15", "setblock 0 -60 0 minecraft:brewing_stand");
            game.getConnection().waitForClientboundPackets(); // the tab needs the client to be in creative mode
            creativeTab(context);
            context.runOnClient(mc -> {
                int n = mc.level.recipeAccess().getSynchronizedRecipes().getAllOfType(ModRecipes.DRYING.get()).size();
                if (n != 5) throw new AssertionError("the client knows " + n + " drying recipes instead of 5");
            });
            context.runOnClient(mc -> {
                ItemStack bud = new ItemStack(ModItems.CANNABIS_BUD.get());
                Quality.set(bud, 4);
                var lines = bud.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
                if (!lines.get(1).equals(Quality.tooltip(4))) throw new AssertionError("tooltip without quality: " + lines);
            });
            scene(context, game, "decor", "tp @a 4.5 -59 -5 0 15", "setblock 0 -60 0 highcraft:lab_counter[facing=north]",
                    "setblock 1 -60 0 highcraft:chemical_barrel", "setblock 2 -60 0 highcraft:hazard_barrel", "setblock 3 -60 0 highcraft:gas_cylinder",
                    "setblock 4 -60 0 highcraft:lab_tiles", "setblock 5 -60 0 highcraft:hazard_stripes", "setblock 6 -60 0 highcraft:lab_tile_stairs[facing=south]",
                    "setblock 7 -60 0 highcraft:lab_tile_slab", "setblock 8 -60 0 highcraft:plastic_sheeting[east=true,west=true]",
                    "setblock 4 -59 0 highcraft:glassware_shelf[facing=north]", "setblock 5 -59 0 highcraft:hazard_sign[facing=north]",
                    "setblock 4 -57 0 highcraft:lab_light", "setblock 0 -59 0 highcraft:bong[load=cannabis,water=true]", "setblock 1 -59 0 highcraft:precision_scale");
            scene(context, game, "decor_light", "tp @a 4.5 -60 -2 0 -35", "setblock 4 -57 0 highcraft:lab_light", "setblock 5 -57 0 highcraft:lab_tiles");
            scene(context, game, "gear", "tp @a 4.5 -60 -2 180 0", "kill @e[type=armor_stand]", "summon armor_stand 4.5 -60 -5 {equipment:{"
                    + "head:{id:\"highcraft:gas_mask\"},chest:{id:\"highcraft:hazmat_suit\"},legs:{id:\"highcraft:hazmat_pants\"},feet:{id:\"highcraft:hazmat_boots\"}}}",
                    "item replace entity @a weapon.mainhand with highcraft:joint");
            snacks(context, game);
            scene(context, game, "crops", crops());
            GunScenes.run(context, game);
            plants(context, game);
            HelperScenes.run(context, game);
            plantation(context, game);
            MachineScenes.run(context, game);
            EffectScenes.run(context, game);
            if (wanted("mods_jei") && FabricLoader.getInstance().isModLoaded("jei")) JeiScenes.run(context, game);
            if (wanted("mods_modmenu") && FabricLoader.getInstance().isModLoaded("modmenu")) modMenu(context);
        }
    }

    /** Snus can, mushroom chocolate and crack: in the hand, in item frames, on the ground. */
    private static void snacks(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("snus")) return;
        context.getInput().resizeWindow(1600, 900);
        scene(context, game, "snus_hand", "tp @a 20.5 -60 -5 0 0", "item replace entity @a weapon.mainhand with highcraft:snus_can", "item replace entity @a weapon.offhand with highcraft:mushroom_chocolate");
        scene(context, game, "snus_roll", "item replace entity @a weapon.mainhand with highcraft:snus_roll", "item replace entity @a weapon.offhand with highcraft:shrink_wrap");
        scene(context, game, "snus_world", "item replace entity @a weapon.mainhand with air", "item replace entity @a weapon.offhand with air", "tp @a 20.5 -60 -2.6 0 12", "fill 18 -60 1 22 -58 1 minecraft:smooth_quartz",
                "summon item_frame 21 -59 0 {Facing:2b,Item:{id:\"highcraft:snus_can\"}}", "summon item_frame 20 -59 0 {Facing:2b,Item:{id:\"highcraft:mushroom_chocolate\"}}",
                "summon item_frame 19 -59 0 {Facing:2b,Item:{id:\"highcraft:crack\"}}", "summon item_frame 18 -59 0 {Facing:2b,Item:{id:\"highcraft:nicotine_pouch\"}}", "summon item_frame 22 -59 0 {Facing:2b,Item:{id:\"highcraft:nicotine_extract\"}}", "summon item_frame 20 -58 0 {Facing:2b,Item:{id:\"highcraft:snus_roll\"}}", "summon item_frame 21 -58 0 {Facing:2b,Item:{id:\"highcraft:shrink_wrap\"}}", "summon item 20.5 -60 -0.6 {Item:{id:\"highcraft:snus_roll\"},PickupDelay:32767}", "summon item 21.2 -60 -0.6 {Item:{id:\"highcraft:snus_can\"},PickupDelay:32767}",
                "summon item 19.8 -60 -0.6 {Item:{id:\"highcraft:mushroom_chocolate\"},PickupDelay:32767}");
        String cans = "";
        double[][] spots = {{4, 4, 20}, {4, 4, -15}, {4, 4, 40}, {11, 4.5, 0}, {5, 11, -30}};
        for (double[] s : spots) cans += "{item:{id:\"highcraft:snus_can\"},x:" + s[0] + "d,z:" + s[1] + "d,yaw:" + s[2] + "f},";
        scene(context, game, "snus_placed", "tp @a 20.5 -60 -2.3 0 38", "kill @e[type=item]", "setblock 20 -60 -1 highcraft:snus_cans{Cans:[" + cans + "{item:{id:\"highcraft:snus_roll\"},x:12.5d,z:11.5d,yaw:10f}]}",
                "setblock 21 -60 -1 highcraft:snus_cans{Cans:[{item:{id:\"highcraft:snus_roll\"},x:5d,z:6d,yaw:0f}]}");
        game.getServer().runCommand("setblock 20 -60 -1 air");
        game.getServer().runCommand("setblock 21 -60 -1 air");
        game.getServer().runCommand("kill @e[type=item]");
        // like a player: sneak and right-click, two cans on each other, turned towards him; an empty hand takes the upper one back
        scene(context, game, "snus_ready", "gamemode survival @a", "clear @a", "tp @a 24.5 -60 -5 -90 50", "item replace entity @a weapon.mainhand with highcraft:snus_can");
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(10);
        for (int i = 1; i <= 2; i++) {
            int expected = i;
            context.getInput().pressKey(options -> options.keyUse);
            context.waitFor(mc -> placedCans(mc) == expected, 40);
            game.getServer().runCommand("item replace entity @a weapon.mainhand with highcraft:snus_can");
            context.waitTicks(10);
        }
        context.getInput().releaseKey(options -> options.keyShift);
        game.getServer().runCommand("clear @a");
        scene(context, game, "snus_put_down");
        context.getInput().pressKey(options -> options.keyUse);
        context.waitFor(mc -> placedCans(mc) == 1 && mc.player.getMainHandItem().is(ModItems.SNUS_CAN.get()), 40);
        game.getServer().runCommand("gamemode creative @a");
        scene(context, game, "snus_stand", "tp @a 20.5 -60 -6.5 180 25", "summon armor_stand 20.5 -60 -8.7 {ShowArms:1b,equipment:{mainhand:{id:\"highcraft:snus_can\"},offhand:{id:\"highcraft:snus_roll\"}}}");
        game.getServer().runCommand("kill @e[type=!player]");
        context.getInput().resizeWindow(854, 480);
    }

    private static int placedCans(Minecraft mc) {
        return BlockPos.betweenClosedStream(mc.player.getBoundingBox().inflate(3)).map(mc.level::getBlockEntity)
                .mapToInt(be -> be instanceof SnusCansBlockEntity cans ? cans.placed().size() : 0).sum();
    }

    /** A place of a normally generated world (-Pworld), to look at structures: from above and four sides, or from the given views. */
    private static void realWorld(ClientGameTestContext context, String[] place, String views) {
        String x = place[1], z = place[2];
        try (TestSingleplayerContext game = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(c -> {
            c.setSeed(place[0]);
            c.setAllowCommands(true);
        }).create()) {
            for (String command : List.of("gamerule send_command_feedback false", "gamemode spectator @a", "time set 6000", "tick freeze", "tp @a " + x + " 120 " + z)) {
                game.getServer().runCommand(command);
            }
            context.waitTicks(160);
            if (views.isEmpty()) {
                String[] cameras = {"~ ~60 ~20", "~ ~26 ~-38", "~38 ~26 ~", "~ ~26 ~38", "~-38 ~26 ~"};
                for (int i = 0; i < cameras.length; i++) {
                    scene(context, game, "world_" + i, "execute positioned " + x + " 0 " + z + " positioned over motion_blocking_no_leaves run tp @a " + cameras[i] + " facing ~ ~ ~");
                }
                return;
            }
            String[] list = views.split(";");
            for (int i = 0; i < list.length; i++) scene(context, game, "world_" + i, "tp @a " + list[i].trim().replaceFirst("^(\\S+ \\S+ \\S+) ", "$1 facing "));
        }
    }

    /** The pieces of the coca plantation, side by side on flat ground. */
    private static void plantation(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("plantation")) return;
        for (String command : List.of("time set 6000", "gamemode spectator @a", "tp @a 111 -50 90")) game.getServer().runCommand(command);
        context.waitTicks(40);
        scene(context, game, "plantation_yard", "gamerule send_command_feedback false", "place template highcraft:coca_plantation/yard 100 -61 100", "tp @a 117.5 -42 88 0 42");
        scene(context, game, "plantation_hall", "tp @a 112 -57.5 117 -50 8");
        scene(context, game, "plantation_tree", "tp @a 122 -54 117 125 0");
        scene(context, game, "plantation_huts", "place template highcraft:coca_plantation/hut_a 145 -61 100", "place template highcraft:coca_plantation/hut_b 145 -61 118",
                "place template highcraft:coca_plantation/hut_c 145 -61 136", "tp @a 127 -52 125.5 -90 10");
        scene(context, game, "plantation_hut_a", "tp @a 137 -54 99 -57 6");
        scene(context, game, "plantation_hut_b", "tp @a 138 -54 117 -57 6");
        scene(context, game, "plantation_hut_c", "tp @a 139 -53 151 -118 12");
        scene(context, game, "plantation_room", "tp @a 152.9 -56.2 107.5 -90 20");
        scene(context, game, "plantation_back", "tp @a 171 -51 132 65 14");
        scene(context, game, "plantation_field", "place template highcraft:coca_plantation/field_a 60 -61 100", "tp @a 73 -50 95 0 45");
        scene(context, game, "plantation_path", "place template highcraft:coca_plantation/path_a 60 -61 80", "tp @a 58 -56 84.5 -90 25");
        for (String command : List.of("kill @e[type=villager]", "gamemode creative @a")) game.getServer().runCommand(command);
    }

    /** The config screen behind the button in Mod Menu. */
    private static void modMenu(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            try {
                Class<?> modMenu = Class.forName("com.terraformersmc.modmenu.ModMenu");
                Screen screen = (Screen) modMenu.getMethod("getConfigScreen", String.class, Screen.class).invoke(null, "highcraft", null);
                if (screen == null) throw new AssertionError("no config screen in Mod Menu");
                mc.gui.setScreen(screen);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        context.waitTicks(5);
        context.takeScreenshot("hc_mods_modmenu");
        context.setScreen(() -> null);
    }

    /** One row per crop with its stages, the wild plants behind them, a filled bong, and the report of the drug test in the chat. */
    private static String[] crops() {
        List<String> c = new ArrayList<>(List.of("kill @e[type=armor_stand]", "tp @a 31 -56.5 -2.5 0 38", "fill 24 -61 0 38 -61 8 farmland[moisture=7]"));
        String[] rows = {"tobacco_crop", "poppy_crop", "cannabis_crop"};
        for (int row = 0; row < rows.length; row++) {
            for (int age = 0; age < 8; age++) {
                String at = "setblock " + (27 + age) + " %d " + row * 2 + " highcraft:" + rows[row] + "[age=" + age;
                boolean tall = row == 2 && age >= 4;
                if (tall) c.add(at.formatted(-59) + ",half=upper] strict");
                c.add(at.formatted(-60) + "]" + (tall ? " strict" : ""));
            }
        }
        for (int age = 0; age < 5; age++) c.add("setblock " + (36 + age % 3) + " -60 " + age / 3 * 2 + " highcraft:coca_bush[age=" + age + "]");
        c.add("fill 24 -61 0 26 -61 0 mycelium");
        for (int age = 0; age < 3; age++) c.add("setblock " + (24 + age) + " -60 0 highcraft:magic_mushroom[age=" + age + "]");
        String[] wild = {"cannabis", "tobacco", "coca", "poppy"};
        for (int i = 0; i < 4; i++) c.add("setblock " + (27 + i * 2) + " -60 6 highcraft:wild_" + wild[i]);
        c.add("setblock 25 -60 2 highcraft:bong[load=cannabis,water=true]");
        c.add("execute as @a run highcraft addiction @s cannabis 40");
        c.add("execute as @a run highcraft status");
        return c.toArray(String[]::new);
    }

    /** Close-ups of the plant models: all stages of a crop from the front, and a small field of ripe ones. */
    private static void plants(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("plants")) return;
        String[] crops = {"cannabis_crop", "tobacco_crop", "poppy_crop", "coca_bush", "magic_mushroom"};
        int[] ages = {8, 8, 8, 5, 3};
        for (int i = 0; i < crops.length; i++) {
            int z = 40 + i * 20, max = ages[i] - 1;
            List<String> row = new ArrayList<>(List.of("time set 6000", "fill 0 -61 " + z + " 16 -61 " + (z + 6) + (i == 4 ? " mycelium" : " farmland[moisture=7]")));
            for (int age = 0; age <= max; age++) plant(row, crops[i], 4 + max - age, z, age);
            row.add("tp @a " + (4.5 + max / 2.0) + " -60.4 " + (z - ages[i] * 0.42) + " 0 " + (i == 0 ? 8 : 20));
            scene(context, game, "plants_" + crops[i], row.toArray(String[]::new));
            List<String> field = new ArrayList<>();
            for (int x = 0; x <= 16; x++) for (int dz = 0; dz <= 6; dz++) plant(field, crops[i], x, z + dz, max);
            field.add("tp @a 8.5 -59.2 " + (z - 1.8) + " 0 28");
            scene(context, game, "plants_" + crops[i] + "_field", field.toArray(String[]::new));
        }
    }

    private static void plant(List<String> commands, String crop, int x, int z, int age) {
        boolean tall = crop.equals("cannabis_crop") && age >= 4;
        if (tall) commands.add("setblock " + x + " -59 " + z + " highcraft:" + crop + "[age=" + age + ",half=upper] strict");
        commands.add("setblock " + x + " -60 " + z + " highcraft:" + crop + "[age=" + age + "]" + (tall ? " strict" : ""));
    }

    /** A group name ("geo") is wanted for a single scene of it ("geo_press_a"), and the other way round. Several with commas. */
    static boolean wanted(String name) {
        for (String only : System.getProperty("highcraft.scene", "").split(",", -1)) {
            if (name.startsWith(only) || only.startsWith(name)) return true;
        }
        return false;
    }

    /** All pages of our creative tab, by scrolling. */
    private static void creativeTab(ClientGameTestContext context) {
        if (!wanted("tab")) return;
        context.setScreen(() -> {
            Minecraft mc = Minecraft.getInstance();
            return new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), false);
        });
        context.runOnClient(mc -> ((CreativeModeInventoryScreen) mc.gui.screen()).setSelectedTab(ModCreativeTabs.MAIN.get()));
        for (int page = 0; page < 3; page++) {
            context.waitTicks(3);
            context.takeScreenshot("hc_tab_" + page);
            for (int i = 0; i < 5; i++) context.getInput().scroll(-1);
        }
        context.setScreen(() -> null);
    }

    /** Runs the commands, waits until the client has drawn the result and takes a picture. */
    static void scene(ClientGameTestContext context, TestSingleplayerContext game, String name, String... commands) {
        if (!wanted(name)) return;
        for (String command : commands) game.getServer().runCommand(command);
        game.getConnection().waitForClientboundPackets();
        context.waitTicks(5);
        game.getConnection().waitForChunksRender();
        context.takeScreenshot("hc_" + name);
    }
}
