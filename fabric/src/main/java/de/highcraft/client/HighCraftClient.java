package de.highcraft.client;

import de.highcraft.HighCraft;
import de.highcraft.client.geo.GeoMachineRenderer;
import de.highcraft.client.particle.SmokePuffParticle;
import de.highcraft.client.particle.SmokeRingParticle;
import de.highcraft.client.particle.TripSparkleParticle;
import de.highcraft.client.render.DryingRackRenderer;
import de.highcraft.client.render.SnusCansRenderer;
import de.highcraft.client.render.GrowTentRenderer;
import de.highcraft.client.render.LabDeviceRenderer;
import de.highcraft.client.screen.BreedingScreen;
import de.highcraft.client.screen.FannyPackScreen;
import de.highcraft.client.screen.JunkieHandbookScreen;
import de.highcraft.client.screen.MachineScreen;
import de.highcraft.client.screen.StrainHandbookScreen;
import de.highcraft.config.HighCraftConfig;
import de.highcraft.item.DrugItem;
import de.highcraft.item.JunkieHandbookItem;
import de.highcraft.item.StrainHandbookItem;
import de.highcraft.registry.ModBlockEntities;
import de.highcraft.registry.ModEntities;
import de.highcraft.registry.ModMenus;
import de.highcraft.registry.ModParticles;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.api.v6.client.ConfigScreenFactoryRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import de.highcraft.client.render.HangingCableRenderer;
import de.highcraft.client.screen.PowerScreen;
import de.highcraft.power.PowerMenu;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;

import java.util.List;

public class HighCraftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ConfigRegistry.INSTANCE.register(HighCraft.MODID, ModConfig.Type.CLIENT, HighCraftConfig.CLIENT_SPEC);
        ConfigScreenFactoryRegistry.INSTANCE.register(HighCraft.MODID); // button in Mod Menu
        JunkieHandbookItem.open = () -> Minecraft.getInstance().gui.setScreen(new JunkieHandbookScreen());
        StrainHandbookItem.open = () -> Minecraft.getInstance().gui.setScreen(new StrainHandbookScreen());
        DrugItem.shiftDown = () -> Minecraft.getInstance().hasShiftDown();

        ParticleProviderRegistry particles = ParticleProviderRegistry.getInstance();
        particles.register(ModParticles.SMOKE_PUFF.get(), SmokePuffParticle.Provider::new);
        particles.register(ModParticles.SMOKE_RING.get(), SmokeRingParticle.Provider::new);
        particles.register(ModParticles.TRIP_SPARKLE.get(), TripSparkleParticle.Provider::new);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, HighCraft.id("drug_overlay"), DrugHudLayer::render);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, HighCraft.id("craving"), CravingHud::render);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, HighCraft.id("meeting_marker"), MeetingMarker::render);
        ClientGameEvents.register();
        CravingHud.register();
        GunClient.register();
        Inspect.register();
        ClientPhone.register();
        UpdateClient.register();
        registerScreens();
        registerRenderers();
    }

    @SuppressWarnings("unchecked")
    private static void registerScreens() {
        var screens = (WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN;
        // one line each: in a loop all of them would be the same lambda object, which the registry refuses as a duplicate
        MenuScreens.register(screens, ModMenus.GRINDER.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.EXTRACTOR.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.LAB_STATION.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.PRESS.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.GROW_TENT.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.CHEMICAL_REACTOR.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.CRYSTALLIZER.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.PILL_PRESS.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.ROSIN_PRESS.get(), MachineScreen::new);
        ModMenus.POWER.forEach((type, menu) -> MenuScreens.<PowerMenu, PowerScreen>register(screens, menu.get(), (m, inv, title) -> type == m.type() ? new PowerScreen(m, inv, title) : null));
        MenuScreens.register(screens, ModMenus.BREW_KETTLE.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.FERMENTATION_VAT.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.POT_STILL.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.OAK_CASK.get(), MachineScreen::new);
        MenuScreens.register(screens, ModMenus.BREEDING_STATION.get(), BreedingScreen::new);
        MenuScreens.register(screens, ModMenus.FANNY_PACK.get(), FannyPackScreen::new);
    }

    @SuppressWarnings("unchecked")
    private static void registerRenderers() {
        Registry.register(BuiltInClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, HighCraft.id("cigarettes"), CigaretteCount.CODEC);
        var entities = (WritableRegistry<EntityRendererProvider<?>>) BuiltInClientRegistries.ENTITY_RENDERER;
        EntityRenderers.register(entities, ModEntities.MEETING_VILLAGER.get(), VillagerRenderer::new);
        EntityRenderers.register(entities, ModEntities.SEAT.get(), NoopRenderer::new);
        EntityRenderers.register(entities, ModEntities.HANGING_CABLE.get(), HangingCableRenderer::new);
        var renderers = (WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER;
        BlockEntityRenderers.register(renderers, ModBlockEntities.DRYING_RACK.get(), DryingRackRenderer::new);
        BlockEntityRenderers.register(renderers, ModBlockEntities.SNUS_CANS.get(), SnusCansRenderer::new);
        BlockEntityRenderers.register(renderers, ModBlockEntities.GROW_TENT.get(), GrowTentRenderer::new);
        BlockEntityRenderers.register(renderers, ModBlockEntities.LAB_DEVICE.get(), LabDeviceRenderer::new);
        // GeckoLib models (tools/geo_machines.py), named like the block
        for (var type : List.of(ModBlockEntities.GRINDER, ModBlockEntities.EXTRACTOR, ModBlockEntities.LAB_STATION, ModBlockEntities.PRESS,
                ModBlockEntities.CHEMICAL_REACTOR, ModBlockEntities.CRYSTALLIZER, ModBlockEntities.PILL_PRESS, ModBlockEntities.ROSIN_PRESS,
                ModBlockEntities.BREW_KETTLE, ModBlockEntities.FERMENTATION_VAT, ModBlockEntities.POT_STILL, ModBlockEntities.OAK_CASK)) {
            BlockEntityRenderers.register(renderers, type.get(), ctx -> new GeoMachineRenderer<>(ctx, type.getId().getPath()));
        }
        ModBlockEntities.POWER.forEach((type, be) -> {
            if (type.geo) BlockEntityRenderers.register(renderers, be.get(), ctx -> new GeoMachineRenderer<>(ctx, type.id));
        });
        BlockEntityRenderers.register(renderers, ModBlockEntities.BREEDING_STATION.get(), ctx -> new GeoMachineRenderer<>(ctx, "breeding_station"));
        BlockEntityRenderers.register(renderers, ModBlockEntities.GROW_LAMP.get(), ctx -> new GeoMachineRenderer<>(ctx, "grow_lamp"));
    }
}
