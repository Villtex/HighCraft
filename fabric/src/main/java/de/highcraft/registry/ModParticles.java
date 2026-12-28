package de.highcraft.registry;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
    public static final Registrar<ParticleType<?>> PARTICLES = new Registrar<>(BuiltInRegistries.PARTICLE_TYPE);

    public static final Reg<SimpleParticleType> SMOKE_PUFF = PARTICLES.register("smoke_puff", () -> FabricParticleTypes.simple());
    public static final Reg<SimpleParticleType> SMOKE_RING = PARTICLES.register("smoke_ring", () -> FabricParticleTypes.simple());
    public static final Reg<SimpleParticleType> TRIP_SPARKLE = PARTICLES.register("trip_sparkle", () -> FabricParticleTypes.simple(true));

    private ModParticles() {}
}
