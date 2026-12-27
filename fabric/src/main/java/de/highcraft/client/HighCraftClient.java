package de.highcraft.client;

import de.highcraft.HighCraft;
import net.fabricmc.api.ClientModInitializer;

public class HighCraftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HighCraft.LOGGER.info("HighCraft client (Fabric) loaded");
    }
}
