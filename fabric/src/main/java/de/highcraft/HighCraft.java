package de.highcraft;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Empty mod until the port moves in: the ported class of the same path in wip/java replaces it (docs/PLAN.md). */
public class HighCraft implements ModInitializer {
    public static final String MODID = "highcraft";
    public static final Logger LOGGER = LoggerFactory.getLogger("HighCraft");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    @Override
    public void onInitialize() {
        LOGGER.info("HighCraft (Fabric) loaded");
    }
}
