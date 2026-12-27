package de.highcraft.gametest;

import de.highcraft.registry.ModCreativeTabs;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;

/**
 * Scenes with screenshots (successor of the 1.21.1 DevTest). Pictures land in build/run/clientGameTest/screenshots.
 * -Pscene=name runs only that scene.
 */
@SuppressWarnings("UnstableApiUsage")
public class ClientTests implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            game.getServer().runCommand("gamemode creative @a");
            scene(context, game, "start", "tp @a 0.5 -60 -4 0 15", "setblock 0 -60 0 minecraft:brewing_stand");
            creativeTab(context);
            scene(context, game, "decor", "tp @a 4.5 -59 -5 0 15", "setblock 0 -60 0 highcraft:lab_counter[facing=north]",
                    "setblock 1 -60 0 highcraft:chemical_barrel", "setblock 2 -60 0 highcraft:hazard_barrel", "setblock 3 -60 0 highcraft:gas_cylinder",
                    "setblock 4 -60 0 highcraft:lab_tiles", "setblock 5 -60 0 highcraft:hazard_stripes", "setblock 6 -60 0 highcraft:lab_tile_stairs[facing=south]",
                    "setblock 7 -60 0 highcraft:lab_tile_slab", "setblock 8 -60 0 highcraft:plastic_sheeting[east=true,west=true]",
                    "setblock 4 -59 0 highcraft:glassware_shelf[facing=north]", "setblock 5 -59 0 highcraft:hazard_sign[facing=north]",
                    "setblock 4 -57 0 highcraft:lab_light", "setblock 0 -59 0 highcraft:bong[load=cannabis,water=true]", "setblock 1 -59 0 highcraft:precision_scale");
            scene(context, game, "gear", "tp @a 4.5 -60 -2 180 0", "kill @e[type=armor_stand]", "summon armor_stand 4.5 -60 -5 {equipment:{"
                    + "head:{id:\"highcraft:gas_mask\"},chest:{id:\"highcraft:hazmat_suit\"},legs:{id:\"highcraft:hazmat_pants\"},feet:{id:\"highcraft:hazmat_boots\"}}}",
                    "item replace entity @a weapon.mainhand with highcraft:joint");
        }
    }

    /** All pages of our creative tab, by scrolling. */
    private static void creativeTab(ClientGameTestContext context) {
        String only = System.getProperty("highcraft.scene", "");
        if (!only.isEmpty() && !only.equals("tab")) return;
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
    private static void scene(ClientGameTestContext context, TestSingleplayerContext game, String name, String... commands) {
        String only = System.getProperty("highcraft.scene", "");
        if (!only.isEmpty() && !only.equals(name)) return;
        for (String command : commands) game.getServer().runCommand(command);
        game.getConnection().waitForClientboundPackets();
        context.waitTicks(5);
        game.getConnection().waitForChunksRender();
        context.takeScreenshot("hc_" + name);
    }
}
