package de.highcraft.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.BlockPos;
import de.highcraft.block.entity.SnusCansBlockEntity;
import de.highcraft.drug.Quality;
import de.highcraft.drug.Strain;
import de.highcraft.item.CaseContents;
import de.highcraft.registry.ModCreativeTabs;
import de.highcraft.registry.ModItems;
import de.highcraft.client.screen.JunkieHandbookScreen;
import de.highcraft.client.screen.StrainHandbookScreen;
import de.highcraft.registry.ModRecipes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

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
            scene(context, game, "bong", "tp @a 0.8 -60 -21.2 0 32", "setblock 0 -60 -20 highcraft:bong[facing=north,load=rosin,water=true]",
                    "setblock 1 -60 -20 highcraft:bong[facing=north,load=opium,water=true]");
            scene(context, game, "rosin_joint", "kill @e[type=item_frame]", "fill -1 -60 -29 3 -58 -29 minecraft:smooth_stone", "tp @a 1 -60 -31.5 0 0",
                    "summon item_frame 0 -59 -30 {Facing:2b,Item:{id:\"highcraft:joint\"}}", "summon item_frame 1 -59 -30 {Facing:2b,Item:{id:\"highcraft:rosin_joint\"}}",
                    "item replace entity @a weapon.mainhand with highcraft:rosin_joint");
            scene(context, game, "gear", "tp @a 4.5 -60 -2 180 0", "kill @e[type=armor_stand]", "summon armor_stand 4.5 -60 -5 {equipment:{"
                    + "head:{id:\"highcraft:gas_mask\"},chest:{id:\"highcraft:hazmat_suit\"},legs:{id:\"highcraft:hazmat_pants\"},feet:{id:\"highcraft:hazmat_boots\"}}}",
                    "item replace entity @a weapon.mainhand with highcraft:joint");
            snacks(context, game);
            drinks(context, game);
            pack(context, game);
            scene(context, game, "crops", crops());
            GunScenes.run(context, game);
            plants(context, game);
            strains(context, game);
            junkieBook(context, game);
            HelperScenes.run(context, game);
            furniture(context, game);
            addiction(context, game);
            SmokeScenes.run(context, game);
            plantation(context, game);
            growerHouses(context, game);
            caravans(context, game);
            villa(context, game);
            grottos(context, game);
            terraces(context, game);
            MachineScenes.run(context, game);
            PowerScenes.run(context, game);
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

    /** Bottles in item frames, in the hand and on the ground; hops on a tall trellis and vines. */
    private static void drinks(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("drinks")) return;
        context.getInput().resizeWindow(1600, 900);
        scene(context, game, "drinks_load", "gamemode creative @a", "time set 6000", "clear @a", "tp @a 200.5 -60 -5 0 0");
        context.waitTicks(40);
        List<String> frames = new ArrayList<>(List.of("tp @a 200.5 -60 -2.2 0 4", "advancement grant @a everything", "fill 197 -60 1 201 -57 1 minecraft:smooth_quartz"));
        String[] bottles = {"schnapps", "vodka", "wine", "beer"};
        for (int i = 0; i < 4; i++) {
            frames.add("summon item_frame " + (198 + i) + " -59 0 {Facing:2b,Item:{id:\"highcraft:" + bottles[i] + "\"}}");
            frames.add("summon item " + (198.5 + i) + " -60 -0.7 {Item:{id:\"highcraft:" + bottles[i] + "\"},PickupDelay:32767}");
        }
        for (String command : frames) game.getServer().runCommand(command);
        context.waitTicks(20);
        context.runOnClient(mc -> {
            mc.gui.hud.getChat().clearMessages(false);
            mc.gui.toastManager().clear();
        });
        scene(context, game, "drinks_frames");
        scene(context, game, "drinks_close", "tp @a 200 -60 -0.9 0 6");
        scene(context, game, "drinks_hand", "kill @e[type=!player]", "tp @a 200.5 -60 -5 180 0", "item replace entity @a weapon.mainhand with highcraft:beer", "item replace entity @a weapon.offhand with highcraft:vodka");
        scene(context, game, "drinks_hand_2", "item replace entity @a weapon.mainhand with highcraft:wine", "item replace entity @a weapon.offhand with highcraft:schnapps");
        scene(context, game, "drinks_stand", "clear @a", "tp @a 200.5 -60 -6.5 180 15", "summon armor_stand 200.5 -60 -8.7 {ShowArms:1b,equipment:{mainhand:{id:\"highcraft:beer\"},offhand:{id:\"highcraft:vodka\"}}}");
        String[] row = {"beer", "vodka", "wine", "schnapps", "snus_can"};
        String standing = "";
        for (int i = 0; i < 5; i++) standing += (i > 0 ? "," : "") + "{item:{id:\"highcraft:" + row[i] + "\"},x:" + (13.5 - i * 2.75) + "d,z:" + (i % 2 == 0 ? 5 : 9) + "d,yaw:" + (i * 9 - 18) + "f}";
        scene(context, game, "drinks_placed", "kill @e[type=!player]", "setblock 200 -60 -1 highcraft:snus_cans{Cans:[" + standing + "]}", "setblock 201 -60 -1 minecraft:barrel", "setblock 201 -59 -1 highcraft:snus_cans{Cans:[{item:{id:\"highcraft:beer\"},x:8d,z:6d,yaw:0f}]}", "tp @a 200.8 -60 -2.7 0 28");
        List<String> field = new ArrayList<>(List.of("fill 200 -60 -1 201 -59 -1 air", "kill @e[type=!player]", "gamemode spectator @a", "tp @a 211 -57 -9 0 8", "fill 202 -61 -2 220 -61 4 minecraft:farmland[moisture=7]"));
        for (int i = 0; i < 8; i++) {
            field.add("setblock " + (218 - i) + " -60 0 highcraft:grape_vine[age=" + i + "]");
            field.add("setblock " + (218 - i) + " -60 3 highcraft:hop_crop[age=" + i + "]");
        }
        for (int i = 0; i < 4; i++) {
            field.add("setblock " + (209 - i * 2) + " -60 1 highcraft:hop_crop[age=7]");
            for (int y = 1; y < 6; y++) {
                int age = 7 - Math.max(0, y - 1 - i) * 3;
                field.add("setblock " + (209 - i * 2) + " " + (y - 60) + " 1 " + (age < 0 ? "highcraft:hop_trellis" : "highcraft:hop_crop[climbing=true,age=" + age + "]"));
            }
        }
        scene(context, game, "drinks_plants", field.toArray(String[]::new));
        scene(context, game, "drinks_hops", "tp @a 206 -58.5 -4 0 -8");
        scene(context, game, "drinks_vines", "tp @a 213.5 -60 -2.6 0 12");
        scene(context, game, "drinks_wild", "fill 202 -60 -1 220 -50 4 air", "fill 202 -61 -2 220 -61 4 grass_block", "setblock 212 -60 0 highcraft:wild_hops", "setblock 214 -60 0 highcraft:wild_grapevine", "tp @a 213.5 -60 -2.6 0 20");
        game.getServer().runCommand("gamemode creative @a");
        context.getInput().resizeWindow(854, 480);
    }

    /** Pack of cigarettes: full, half empty and empty in the hand, played with real clicks, in the world and from outside. */
    private static void pack(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("pack")) return;
        context.getInput().resizeWindow(1600, 900);
        scene(context, game, "pack_hand", "clear @a", "tp @a 20.5 -60 -5 0 0", "item replace entity @a weapon.mainhand with " + pack(20));
        scene(context, game, "pack_half", "item replace entity @a weapon.mainhand with " + pack(11), "item replace entity @a weapon.offhand with " + pack(0));
        // like a player: the first click takes one out, holding the key smokes it
        scene(context, game, "pack_ready", "gamemode survival @a", "clear @a", "give @a highcraft:lighter", "item replace entity @a hotbar.1 with highcraft:lighter", "item replace entity @a weapon.mainhand with " + pack(20));
        context.getInput().pressKey(options -> options.keyUse);
        context.waitFor(mc -> mc.player.getOffhandItem().is(ModItems.CIGARETTE.get()) && CaseContents.count(mc.player.getMainHandItem()) == 19, 40);
        scene(context, game, "pack_taken");
        context.getInput().holdKey(options -> options.keyUse);
        context.waitFor(mc -> mc.player.isUsingItem() && mc.player.getUsedItemHand() == InteractionHand.OFF_HAND && mc.player.getTicksUsingItem() > 20, 60);
        context.takeScreenshot("hc_pack_smoking");
        context.waitFor(mc -> !mc.player.getOffhandItem().is(ModItems.CIGARETTE.get()), 80);
        context.getInput().releaseKey(options -> options.keyUse);
        game.getServer().runCommand("gamemode creative @a");
        scene(context, game, "pack_world", "clear @a", "tp @a 20.5 -60 -2.3 0 14", "fill 18 -60 1 22 -58 1 minecraft:smooth_quartz", "kill @e[type=item]",
                "summon item_frame 20 -59 0 {Facing:2b,Item:{id:\"highcraft:cigarette_pack\"}}", "summon item 21 -60 -0.6 {Item:{id:\"highcraft:cigarette_pack\"},PickupDelay:32767}");
        scene(context, game, "pack_stand", "kill @e[type=!player]", "tp @a 20.9 -60 -6.9 180 36", "summon armor_stand 20.5 -60 -8.3 {ShowArms:1b,equipment:{mainhand:{id:\"highcraft:cigarette_pack\",components:{\"minecraft:container\":[{slot:0,item:{id:\"highcraft:cigarette\",count:16}}]}}}}");
        game.getServer().runCommand("kill @e[type=!player]");
        scene(context, game, "pack_inventory", "gamemode survival @a", "give @a " + pack(20), "give @a " + pack(7), "give @a " + pack(0), "give @a highcraft:cigarette 20");
        context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
        context.waitTicks(5);
        context.takeScreenshot("hc_pack_inventory_open");
        context.setScreen(() -> null);
        game.getServer().runCommand("gamemode creative @a");
        game.getServer().runCommand("clear @a");
        context.getInput().resizeWindow(854, 480);
    }

    private static String pack(int cigarettes) {
        return "highcraft:cigarette_pack" + (cigarettes == 0 ? "" : "[minecraft:container=[{slot:0,item:{id:\"highcraft:cigarette\",count:" + cigarettes + "}}]]");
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

    /** The display next to the hotbar in craving and withdrawal, and the report of the drug test. */
    private static void addiction(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("addiction")) return;
        game.getServer().runCommand("time set 6000");
        game.getServer().runCommand("clear @a");
        String[][] states = {{"craving", "nicotine 60 5"}, {"worst", "opiates 90 14"}, {"fading", "cocaine 70 17"}};
        for (String[] state : states) {
            game.getServer().runCommand("highcraft reset @a");
            game.getServer().runCommand("highcraft addiction @p " + state[1]);
            context.waitTicks(80);
            scene(context, game, "addiction_" + state[0]);
        }
        for (String more : new String[] {"cannabis 35 3", "meth 55 60", "mdma 12 5", "alcohol 45 15", "opiates 90 14"}) game.getServer().runCommand("highcraft addiction @p " + more);
        game.getServer().runOnServer(server -> {
            var data = server.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(de.highcraft.registry.ModAttachments.DRUG_DATA);
            data.setIntoxication(de.highcraft.drug.DrugType.Family.PSYCHEDELIC, 84);
            data.setIntoxication(de.highcraft.drug.DrugType.Family.OPIATE, 60);
        });
        scene(context, game, "addiction_report", "execute as @a run highcraft status");
        double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
        int[] corner = context.computeOnClient(mc -> new int[] {(mc.getWindow().getGuiScaledWidth() - 306) / 2, (mc.getWindow().getGuiScaledHeight() - 206) / 2});
        for (int row : new int[] {0, 5, 6, 8}) {
            context.getInput().setCursorPos((corner[0] + 40) * scale, (corner[1] + 49 + row * 17 + 8) * scale);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            scene(context, game, "addiction_report_" + row);
        }
        context.setScreen(() -> null);
        for (String command : List.of("highcraft reset @a", "effect clear @a")) game.getServer().runCommand(command);
    }

    /** The pieces of the coca plantation, side by side on flat ground. */
    private static void plantation(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("plantation")) return;
        for (String command : List.of("time set 6000", "gamemode spectator @a", "tp @a 111 -50 90")) game.getServer().runCommand(command);
        context.waitTicks(40);
        scene(context, game, "plantation_yard", "gamerule send_command_feedback false", "place template highcraft:coca_plantation/yard 100 -61 100", "tp @a 117.5 -42 88 0 42");
        scene(context, game, "plantation_hall", "tp @a 112 -57.5 117 -50 8");
        scene(context, game, "plantation_benches", "tp @a 118.5 -56.5 119.5 160 18");
        scene(context, game, "plantation_pond_bench", "tp @a 121 -57.5 116.5 -145 22");
        scene(context, game, "plantation_lab", "place template highcraft:village/plains/drug_lab 100 -61 70", "place template highcraft:village/desert/drug_lab 118 -61 70",
                "fill 100 -56 70 128 -50 80 air", "tp @a 102.7 -56 72.5 -60 48");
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

    /** The pieces of the poppy terraces in the air: their walls reach 7 blocks below the ground. */
    private static void terraces(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("terraces")) return;
        game.getServer().runCommand("gamemode spectator @a");
        game.getServer().runCommand("tp @a 740 40 620");
        context.waitTicks(60);
        String[] pieces = {"up_a 700", "down_a 725", "level 750", "house_a 775", "house_b 797", "tower 819", "shelter 836", "spring 853"};
        game.getServer().runCommand("gamerule send_command_feedback false");
        for (String piece : pieces) game.getServer().runCommand("place template highcraft:poppy_terraces/" + piece + " 20 600");
        context.waitTicks(40);
        context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
        String[][] views = {{"up", "692 38 600 709 29 609"}, {"down", "718 40 594 734 28 608"}, {"up_close", "701 30 608.5 712 30 607"}, {"house_a", "769 33 599 784 30 607"}, {"house_b", "791 33 599 806 31 607"},
                {"inside", "783 27.5 607 787 27.5 607"}, {"tower", "812 34 596 825 32 605"}, {"tower_room", "823 27.3 605 827 27 606"}, {"shelter", "831 31 598 842 29 605"}, {"spring", "850 31 601 860 28 605"}};
        for (String[] view : views) scene(context, game, "terraces_" + view[0], "tp @a " + view[1].replaceFirst("^(\\S+ \\S+ \\S+) ", "$1 facing "));
        game.getServer().runCommand("gamemode creative @a");
    }

    /** The cartel villa on a lawn in the air, the flat world is not deep enough for its cellar: ground at y 20, the cellar from 12 on. */
    private static void villa(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("villa")) return;
        context.getInput().resizeWindow(1280, 720);
        for (String command : List.of("gamerule send_command_feedback false", "gamemode spectator @a", "time set 6000", "tp @a 924 60 924")) game.getServer().runCommand(command);
        context.waitTicks(80);
        for (String command : List.of("fill 880 20 880 969 20 985 grass_block", "place template highcraft:cartel_villa/cellar 900 12 900", "place template highcraft:cartel_villa/villa 900 20 900",
                "place template highcraft:cartel_villa/drive 925 20 948", "tick freeze")) game.getServer().runCommand(command);
        context.waitTicks(40);
        context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
        String[][] views = {{"front", "945 40 966 920 24 924"}, {"left", "888 38 952 922 24 922"}, {"pool", "908 33 890 922 24 918"}, {"back", "952 40 888 924 24 918"}, {"top", "923 72 940 923 20 925"},
                {"gate", "930.5 23 957 924 25 930"}, {"court", "917 23.5 943 923 25.5 925"}, {"terrace", "906 22.6 902.5 926 24 916"}, {"hall", "915 23.7 919 926 22.5 925"}, {"tower", "936 39 934 932 36 920"},
                {"lab", "925.5 14.8 921.5 916 14.5 914"}, {"lab_back", "913.7 14.8 914.5 923 14 923"}, {"vault_door", "927 14.7 925.5 933 14.3 925"}, {"vault", "933.5 14.2 921 941 13.5 926"}, {"under_water", "917.5 13.6 909.5 918 15 914"},
                {"hippo", "930 23.5 944 922 23 938"}, {"helicopter", "945.5 22.5 937 940 23 928"}, {"salon", "920.5 23.4 919 928 22.5 923"}, {"kitchen", "922.5 23.4 919 914 22 922"}, {"club", "931.8 23.6 915.8 935 22 910"},
                {"bedroom", "916.5 28.2 919 914.5 27 924"}, {"gallery", "918.6 28.2 919 923 27 925"}, {"office", "926.4 28.2 922.2 929 27.4 924"}, {"tunnel", "939.5 12.7 911.5 939.5 13.2 919.5"}, {"hatch", "947.5 25 900 942 20 906.5"}};
        for (String[] view : views) scene(context, game, "villa_" + view[0], "tp @a " + view[1].replaceFirst("^(\\S+ \\S+ \\S+) ", "$1 facing "));
        for (String command : List.of("kill @e[type=pillager]", "tick unfreeze", "summon iron_golem 884 21 976 {NoAI:1b,Tags:[\"villa\"]}", "summon pillager 884 21 966 {Tags:[\"highcraft.glock\"]}")) game.getServer().runCommand(command);
        game.getServer().runCommand("tp @a 886.5 21.3 968 facing 884 22 966.5");
        context.waitTicks(100);
        if (!game.getServer().computeOnServer(server -> server.overworld().getEntities(EntityTypes.PILLAGER, e -> e.getX() < 890).stream()
                .allMatch(e -> e.getMainHandItem().is(ModItems.GLOCK.get()) && e.isAggressive()))) throw new AssertionError("the guard does not shoot");
        scene(context, game, "villa_guard");
        for (String command : List.of("kill @e[type=pillager]", "kill @e[tag=villa]", "gamemode creative @a")) game.getServer().runCommand(command);
    }

    /** The mushroom grottos hang in the air here, the flat world is not deep enough: ground at y 45, the cave from 25 on. */
    private static void grottos(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("grotto")) return;
        game.getServer().runCommand("gamemode spectator @a");
        game.getServer().runCommand("tp @a 650 60 620");
        context.waitTicks(60);
        for (String command : List.of("gamerule send_command_feedback false", "place template highcraft:mushroom_grotto/dark_forest 600 20 600",
                "place template highcraft:mushroom_grotto/swamp 660 20 600")) game.getServer().runCommand(command);
        context.waitTicks(40);
        context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
        String[][] views = {{"tree", "632 53 638 612 49 618"}, {"bridge", "618.5 31.3 620.5 636 31 620"}, {"hut", "619.5 32 614 634 31.5 621"}, {"altar", "624 28.5 624.5 624 26 632"},
                {"beds", "629 30 618 624 26 608"}, {"inside", "629.5 31 620.5 637 30.6 620"}, {"shaft", "615 46 617.5 612.5 38 622"}, {"west", "605 29 612 620 30 624"},
                {"swamp", "692 53 602 672 49 621"}, {"swamp_cave", "676 26 612 690 27 622"}};
        for (String[] view : views) scene(context, game, "grotto_" + view[0], "tp @a " + view[1].replaceFirst("^(\\S+ \\S+ \\S+) ", "$1 facing "));
        game.getServer().runCommand("gamemode creative @a");
    }

    /** The lab in a caravan and the one that blew up, on sand. */
    private static void caravans(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("caravan")) return;
        game.getServer().runCommand("tp @a 512 -50 512");
        context.waitTicks(60);
        for (String command : List.of("gamerule send_command_feedback false", "fill 490 -61 490 575 -61 535 sand", "place template highcraft:caravan_lab/caravan 500 -61 500",
                "place template highcraft:caravan_lab/wreck 540 -61 500")) game.getServer().runCommand(command);
        String[][] views = {{"camp", "499 -52 526 512 -58 508"}, {"back", "501 -54 494 512 -58 508"}, {"front", "530 -53 503 514 -58 508"}, {"inside", "515.5 -58 508 507 -57.6 506.5"},
                {"fire", "517 -58.6 518.5 510 -58 510"}, {"wreck", "541 -52 525 552 -59 508"}, {"wreck_back", "562 -53 497 551 -59 508"}, {"wreck_close", "553 -57.5 515 551 -58 506"}};
        game.getServer().runCommand("gamemode spectator @a");
        context.waitTicks(5);
        context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
        for (String[] view : views) scene(context, game, "caravan_" + view[0], "tp @a " + view[1].replaceFirst("^(\\S+ \\S+ \\S+) ", "$1 facing "));
        game.getServer().runCommand("gamemode creative @a");
    }

    /** The houses of single growers on flat ground, one per biome: from the front, close to the porch and from behind. */
    private static void growerHouses(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("grower")) return;
        for (String command : List.of("gamerule send_command_feedback false", "time set 6000", "gamemode spectator @a")) game.getServer().runCommand(command);
        List<String> biomes = game.getServer().computeOnServer(server -> server.registryAccess().lookupOrThrow(Registries.STRUCTURE).keySet().stream()
                .map(Identifier::getPath).filter(p -> p.startsWith("grower_house/")).map(p -> p.substring(13)).sorted().toList());
        for (int i = 0; i < biomes.size(); i++) {
            int x = 200 + i % 6 * 64, z = 200 + i / 6 * 64;
            String name = "grower_" + biomes.get(i);
            if (!wanted(name)) continue;
            game.getServer().runCommand("tp @a " + (x + 15) + " -47 " + (z + 37) + " 180 27");
            context.waitTicks(20);
            scene(context, game, name, "place template highcraft:grower_house/" + biomes.get(i) + " " + x + " -61 " + z);
            scene(context, game, name + "_porch", "tp @a " + (x + 15) + " -56.5 " + (z + 20) + " facing " + (x + 15) + " -57 " + (z + 6));
            scene(context, game, name + "_back", "tp @a " + (x + 15) + " -49 " + (z - 12) + " 0 25");
        }
        for (String command : List.of("kill @e[type=villager]", "gamemode creative @a")) game.getServer().runCommand(command);
    }

    /** All pieces, then somebody sits down with a real click, smokes there and gets up again. */
    private static void furniture(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("furniture")) return;
        context.getInput().resizeWindow(1280, 720);
        game.getServer().runCommand("tp @a 300 -58 299"); // blocks can only be set where the land is loaded
        context.waitTicks(40);
        List<String> room = new ArrayList<>(List.of("time set 6000", "gamemode creative @a", "clear @a", "effect clear @a", "fill 290 -60 290 312 -55 312 air", "fill 290 -61 290 312 -61 312 spruce_planks"));
        // living room: a sofa around the corner, table, bean bags
        for (int x = 301; x <= 303; x++) room.add("setblock " + x + " -60 306 highcraft:sofa[facing=north,color=green]");
        for (int z = 305; z >= 303; z--) room.add("setblock 304 -60 " + z + " highcraft:sofa[facing=west,color=green]");
        room.addAll(List.of("setblock 304 -60 306 highcraft:sofa[facing=north,color=green]", "setblock 302 -60 304 highcraft:pallet_table[facing=north]",
                "setblock 300 -60 303 highcraft:bean_bag[facing=east,color=purple]", "setblock 301 -60 301 highcraft:bean_bag[facing=south,color=orange]",
                "tp @a 300.2 -58.2 299.8 -28 30"));
        scene(context, game, "furniture_lounge", room.toArray(String[]::new));
        scene(context, game, "furniture_lounge_back", "tp @a 307.5 -58 309 135 30");
        List<String> street = new ArrayList<>();
        for (int x = 293; x <= 295; x++) street.add("setblock " + x + " -60 296 highcraft:park_bench[facing=north]");
        street.addAll(List.of("setblock 291 -60 296 highcraft:park_bench[facing=north]", "setblock 297 -60 296 highcraft:lab_stool[facing=north]",
                "setblock 297 -60 297 highcraft:lab_counter[facing=north]", "tp @a 294.5 -58.6 292 0 25"));
        scene(context, game, "furniture_bench", street.toArray(String[]::new));
        List<String> colors = new ArrayList<>();
        var dyes = DyeColor.VALUES;
        for (int i = 0; i < 16; i++) {
            colors.add("setblock " + (291 + i % 8 * 2) + " -60 " + (310 - i / 8 * 2) + " highcraft:sofa[facing=north,color=" + dyes.get(i).getName() + "]");
        }
        colors.addAll(List.of("fill 290 -60 296 312 -60 306 air", "tp @a 298.5 -56 302 0 32"));
        scene(context, game, "furniture_colors", colors.toArray(String[]::new));

        for (String command : List.of("fill 290 -60 290 312 -60 312 air", "setblock 301 -60 300 highcraft:sofa[facing=west]", "setblock 301 -60 301 highcraft:sofa[facing=west]",
                "gamemode survival @a", "tp @a 299.5 -60 300.5 -90 35", "give @a highcraft:joint", "give @a highcraft:lighter")) game.getServer().runCommand(command);
        context.waitTicks(10);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitFor(mc -> mc.player.isPassenger(), 40);
        context.waitTicks(5);
        context.runOnClient(mc -> {
            float yaw = Mth.wrapDegrees(mc.player.getYRot());
            if (Math.abs(yaw - 90) > 1) throw new AssertionError("looks to " + yaw + " instead of away from the back");
        });
        context.takeScreenshot("hc_furniture_view");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        scene(context, game, "furniture_sitting");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        context.getInput().holdKeyFor(options -> options.keyShift, 5);
        context.waitFor(mc -> !mc.player.isPassenger(), 40);
        context.waitTicks(5);
        context.runOnClient(mc -> {
            if (mc.player.getX() > 301 || mc.player.getY() > -59.9) throw new AssertionError("got up to " + mc.player.position());
        });
        for (String command : List.of("gamemode creative @a", "clear @a")) game.getServer().runCommand(command);
        context.getInput().resizeWindow(854, 480);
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

    /** One row per crop with its stages, the wild plants behind them, a filled bong. */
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

    /** All strains side by side, close-ups of three of them, the buds as items and in the tent, and the tooltips. */
    private static void strains(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("strains")) return;
        Strain[] all = Strain.values();
        context.getInput().resizeWindow(1280, 720);
        scene(context, game, "strains_load", "tp @a 6.5 -58.6 210");               // far away: the chunks have to be there first
        List<String> row = new ArrayList<>(List.of("time set 6000", "fill -2 -61 200 50 -61 206 farmland[moisture=7]", "fill -2 -60 207 50 -56 207 white_concrete"));
        for (int i = 0; i < all.length; i++) strain(row, all[i], i * 2, 204, 7);
        row.add("tp @a 5.5 -58.9 198.8 0 4");
        scene(context, game, "strains_a", row.toArray(String[]::new));
        for (int k = 1; k < 4; k++) scene(context, game, "strains_" + "abcd".charAt(k), "tp @a " + (5.5 + k * 13) + " -58.9 198.8 0 4");
        List<String> stages = new ArrayList<>(List.of("fill -2 -61 220 30 -61 226 farmland[moisture=7]"));
        Strain[] habits = {Strain.HAZE, Strain.COOKIES, Strain.BLUEBERRY};
        for (int k = 0; k < 3; k++) for (int age = 0; age < 8; age++) strain(stages, habits[k], 14 - age * 2, 222 + k * 2, age);
        stages.add("tp @a 7.5 -57.8 216.8 0 18");
        scene(context, game, "strains_stages", stages.toArray(String[]::new));
        for (int k = 0; k < 3; k++) scene(context, game, "strains_close_" + k, "tp @a " + (new int[] {4, 16, 10}[k] + 0.5) + " -60.3 202.2 0 5");
        List<String> tent = new ArrayList<>(List.of("setblock 0 -60 240 highcraft:grow_tent[facing=north]", "setblock 0 -59 240 highcraft:grow_tent[facing=north,half=upper]"));
        tent.add("data merge block 0 -60 240 {Water:2000,Progress:4700,Strain:\"blue_cookies\",Inventory:{Items:[{Slot:0b,id:\"highcraft:cannabis_seeds\",count:4,components:{\"highcraft:strain\":\"blue_cookies\"}}]}}");
        for (int i = 1; i < all.length; i++) {
            String id = all[i].getSerializedName();
            tent.add("summon item_display %d.5 -59 242 {item:{id:\"highcraft:cannabis_bud\",count:1,components:{\"highcraft:strain\":\"%s\"}},item_display:\"fixed\"}".formatted(2 + i % 6, id).replace(" -59 ", " %d ".formatted(-59 + (i - 1) / 6)));
            tent.add("summon item_display %d.5 -59 242 {item:{id:\"highcraft:dried_cannabis_bud\",count:1,components:{\"highcraft:strain\":\"%s\"}},item_display:\"fixed\"}".formatted(-6 + i % 6, id).replace(" -59 ", " %d ".formatted(-59 + (i - 1) / 6)));
        }
        tent.add("item replace entity @a weapon.mainhand with highcraft:cannabis_bud[highcraft:strain=\"blueberry\"]");
        tent.add("tp @a 0.5 -60.2 237 0 0");
        scene(context, game, "strains_items", tent.toArray(String[]::new));
        handbook(context, game);
        context.getInput().resizeWindow(854, 480);
        context.runOnClient(mc -> {
            var lines = Strain.set(new ItemStack(ModItems.CANNABIS_SEEDS.get()), Strain.BLUE_DREAM).getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
            String text = lines.stream().map(Component::getString).toList().toString();
            if (!text.contains("Strain: Blue Dream (Sativa), Cross of Blueberry and Haze")) throw new AssertionError("tooltip of the seeds: " + text);
            for (Strain s : all) {
                for (Component line : s.tooltip(true)) if (s != Strain.HEMP && line.getString().contains("highcraft.")) throw new AssertionError("no text: " + line.getString());
            }
        });
    }

    /** Opened with the use key: unknown strains stay pale and keep their effects to themselves, a click opens the page of a parent. */
    private static void handbook(ClientGameTestContext context, TestSingleplayerContext game) {
        for (String c : List.of("clear @a", "advancement revoke @a everything", "tp @a 0.5 -60 300 0 0", "item replace entity @a weapon.mainhand with highcraft:strain_handbook"))
            game.getServer().runCommand(c);
        context.waitTicks(10);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(StrainHandbookScreen.class);
        context.runOnClient(mc -> {
            var screen = (StrainHandbookScreen) mc.gui.screen();
            for (Strain s : Strain.values()) if (screen.known(s)) throw new AssertionError("known without having it: " + s);
        });
        context.waitTicks(3);
        context.takeScreenshot("hc_strains_book_new");
        openBook(context, screen -> screen.choose(Strain.GELATO), "unknown");
        for (Strain s : Strain.values()) {
            if (s != Strain.HEMP && s != Strain.GELATO && s != Strain.WEDDING_CAKE && s != Strain.PURPLE_PUNCH)
                game.getServer().runCommand("give @a highcraft:cannabis_seeds[highcraft:strain=\"" + s.getSerializedName() + "\"]");
        }
        context.waitFor(mc -> ((StrainHandbookScreen) mc.gui.screen()).known(Strain.ICE_CREAM_CAKE));
        context.waitTicks(5);
        context.runOnClient(mc -> mc.gui.toastManager().clear());
        openBook(context, screen -> screen.open(0), "0");
        openBook(context, screen -> screen.open(1), "1");
        for (Strain s : List.of(Strain.BLUEBERRY, Strain.COOKIES, Strain.CHERRY_PIE, Strain.GRANDDADDY_PURPLE, Strain.SUPER_SILVER_HAZE, Strain.ICE_CREAM_CAKE))
            openBook(context, screen -> screen.choose(s), s.getSerializedName());
        // a line of ancestors lights up below the mouse
        context.getInput().setCursorPos(1115, 375);
        openBook(context, screen -> screen.open(1), "tree");
        context.getInput().setCursorPos(0, 0);
        context.setScreen(() -> null);
    }

    private static void openBook(ClientGameTestContext context, java.util.function.Consumer<StrainHandbookScreen> action, String name) {
        context.runOnClient(mc -> action.accept((StrainHandbookScreen) mc.gui.screen()));
        context.waitTicks(3);
        context.takeScreenshot("hc_strains_book_" + name);
    }

    /** Every page of the junkie's handbook; a click leads to where an item comes from, and everything of the mod is in it. */
    private static void junkieBook(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("junkiebook")) return;
        context.getInput().resizeWindow(1280, 720);
        for (String c : List.of("clear @a", "tp @a 0.5 -60 300 0 0", "item replace entity @a weapon.mainhand with highcraft:junkie_handbook")) game.getServer().runCommand(c);
        context.waitTicks(10);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(JunkieHandbookScreen.class);
        int[] spreads = {0};
        context.runOnClient(mc -> {
            var screen = (JunkieHandbookScreen) mc.gui.screen();
            for (var item : ModItems.ITEMS.getEntries()) if (!screen.find(item.get())) throw new AssertionError("not in the handbook: " + item.getId());
            spreads[0] = screen.spreads();
            if (screen.tileHeight() < 11) throw new AssertionError("too many topics for the first two pages, tiles only " + screen.tileHeight() + " high");
            // a topic is one look at two pages; only these need more
            List<String> tooLong = new java.util.ArrayList<>();
            screen.lengths().forEach((topic, n) -> {
                if (n > (Set.of("Weed", "Machines", "Lab design").contains(topic) ? 2 : 1)) tooLong.add(topic + " takes " + n + " spreads");
            });
            if (!tooLong.isEmpty()) throw new AssertionError(tooLong.toString());
            if (screen.search("cocaine") != 1 || screen.search("wild") != 6 || screen.search("xyz") != 0) throw new AssertionError("the search finds something else");
            screen.search("");
        });
        for (int i = 0; i < spreads[0]; i++) {
            int n = i;
            context.runOnClient(mc -> ((JunkieHandbookScreen) mc.gui.screen()).open(n));
            context.waitTicks(2);
            context.takeScreenshot("hc_junkiebook_%02d".formatted(i));
        }
        context.setScreen(() -> null);
        context.getInput().resizeWindow(854, 480);
    }

    private static void strain(List<String> commands, Strain strain, int x, int z, int age) {
        String of = ",strain=" + strain.getSerializedName();
        if (age >= 4) commands.add("setblock " + x + " -59 " + z + " highcraft:cannabis_crop[age=" + age + ",half=upper" + of + "] strict");
        commands.add("setblock " + x + " -60 " + z + " highcraft:cannabis_crop[age=" + age + of + "] strict");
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
        context.waitFor(mc -> mc.player != null && mc.player.hasInfiniteMaterials()); // before that the screen turns into the survival inventory and crashes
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
