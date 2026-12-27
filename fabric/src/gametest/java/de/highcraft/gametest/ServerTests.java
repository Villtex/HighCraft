package de.highcraft.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;

/** Behaviour without a player at the screen: one method per feature. Names become highcraft_gametest:server_tests_<method>. */
public class ServerTests {
    @GameTest
    public void modsAreLoaded(GameTestHelper helper) {
        for (String mod : new String[] {"highcraft", "geckolib", "fabric-api"}) {
            helper.assertTrue(FabricLoader.getInstance().isModLoaded(mod), mod + " is not loaded");
        }
        helper.succeed();
    }
}
