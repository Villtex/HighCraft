package de.highcraft;

import de.highcraft.config.HighCraftConfig;
import de.highcraft.drug.DrugPayloads;
import de.highcraft.event.CommonEvents;
import de.highcraft.item.ReloadPayload;
import de.highcraft.phone.Phone;
import de.highcraft.power.HangingCableItem;
import de.highcraft.power.PowerGrid;
import de.highcraft.registry.*;
import de.highcraft.update.VersionPayload;
import de.highcraft.villager.ArmedNpcs;
import de.highcraft.villager.QualityOffers;
import de.highcraft.world.LootInjection;
import de.highcraft.world.VillageLabs;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * HighCraft - growing, processing and trading.
 * Mod entry point: registers everything. The order matters, see {@link Registrar}.
 */
public class HighCraft implements ModInitializer {
    public static final String MODID = "highcraft";
    public static final Logger LOGGER = LoggerFactory.getLogger("HighCraft");

    @Override
    public void onInitialize() {
        ModDataComponents.COMPONENTS.init();
        ModAttachments.init();
        ModSounds.SOUNDS.init();
        ModEffects.EFFECTS.init();
        ModParticles.PARTICLES.init();
        ModBlocks.BLOCKS.init();
        ModItems.ITEMS.init();
        ModBlockEntities.BLOCK_ENTITIES.init();
        ModCapabilities.register();
        ModMenus.MENUS.init();
        ModRecipes.RECIPE_TYPES.init();
        ModLootFunctions.FUNCTIONS.init();
        ModLootConditions.CONDITIONS.init();
        ModVillagers.PROFESSIONS.init();
        ModEntities.ENTITIES.init();
        ModCreativeTabs.TABS.init();
        CommonEvents.register();
        QualityOffers.register();
        ArmedNpcs.register();
        PowerGrid.register();
        HangingCableItem.register();
        LootInjection.register();
        VillageLabs.register();
        ReloadPayload.register();
        DrugPayloads.register();
        Phone.register();
        VersionPayload.register();

        // LOCAL is NeoForge's COMMON; the file name keeps the old one
        ConfigRegistry.INSTANCE.register(MODID, ModConfig.Type.LOCAL, HighCraftConfig.COMMON_SPEC, MODID + "-common.toml");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
