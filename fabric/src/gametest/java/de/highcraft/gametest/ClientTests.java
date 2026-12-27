package de.highcraft.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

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
        }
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
