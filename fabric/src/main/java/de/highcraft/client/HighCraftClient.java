package de.highcraft.client;

import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import de.highcraft.item.DrugItem;
import de.highcraft.registry.ModParticles;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EndRodParticle;
import net.minecraft.client.particle.SmokeParticle;

public class HighCraftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ConfigRegistry.INSTANCE.register(HighCraft.MODID, ModConfig.Type.CLIENT, HighCraftConfig.CLIENT_SPEC);
        DrugItem.shiftDown = () -> Minecraft.getInstance().hasShiftDown();

        // placeholder until part 5: vanilla movement with our textures (a particle type without a provider stops the client)
        ParticleProviderRegistry particles = ParticleProviderRegistry.getInstance();
        particles.register(ModParticles.SMOKE_PUFF.get(), SmokeParticle.Provider::new);
        particles.register(ModParticles.TRIP_SPARKLE.get(), EndRodParticle.Provider::new);
    }
}
