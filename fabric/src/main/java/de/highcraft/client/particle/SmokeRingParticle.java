package de.highcraft.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A ring that flies on slowly, gets wider and dissolves. */
public class SmokeRingParticle extends SingleQuadParticle {
    protected SmokeRingParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz, sprites.first());
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.lifetime = 50;
        this.quadSize = 0.07f;
        this.alpha = 0.8f;
        this.friction = 0.95f;
        this.gravity = -0.001f;
        this.roll = random.nextFloat() * 6.28f;
        this.oRoll = roll;
    }

    @Override
    public void tick() {
        super.tick();
        float life = age / (float) lifetime;
        quadSize = 0.07f + 0.38f * (float) Math.sqrt(life);
        alpha = 0.8f * (1 - life);
        oRoll = roll;
        roll += 0.02f;
    }

    @Override
    protected Layer getLayer() { return Layer.TRANSLUCENT; }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz, RandomSource random) {
            return new SmokeRingParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
