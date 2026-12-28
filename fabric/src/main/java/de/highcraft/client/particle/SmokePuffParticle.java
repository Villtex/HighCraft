package de.highcraft.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/**
 * Soft smoke that grows and becomes more transparent. Fast: exhaled, it shoots out, slows down and becomes a cloud. Slow: a thin wisp that rises and curls.
 */
public class SmokePuffParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final boolean exhaled;
    private final float startSize, opacity;

    protected SmokePuffParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz, sprites.first());
        this.sprites = sprites;
        this.exhaled = dx * dx + dy * dy + dz * dz > 0.003;
        this.xd = dx + (random.nextDouble() - 0.5) * 0.004;
        this.yd = dy + (exhaled ? 0 : 0.012 + random.nextDouble() * 0.006);
        this.zd = dz + (random.nextDouble() - 0.5) * 0.004;
        this.lifetime = exhaled ? 45 + random.nextInt(35) : 35 + random.nextInt(20);
        this.startSize = exhaled ? 0.07f + random.nextFloat() * 0.05f : 0.022f + random.nextFloat() * 0.012f;
        this.opacity = exhaled ? 0.42f : 0.26f;
        this.quadSize = startSize;
        float grey = 0.86f + random.nextFloat() * 0.12f;
        this.setColor(grey, grey, grey);
        this.alpha = opacity;
        this.friction = exhaled ? 0.91f : 0.98f;
        this.gravity = exhaled ? -0.0012f : -0.002f;
        this.roll = random.nextFloat() * 6.28f;
        this.oRoll = roll;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!removed) {
            setSpriteFromAge(sprites);
            float life = age / (float) lifetime;
            quadSize = startSize * (1f + (exhaled ? 5.5f * (float) Math.sqrt(life) : 5f * life));
            alpha = opacity * (1f - life) * Math.min(1f, age / 3f + 0.3f);
            oRoll = roll;
            roll += exhaled ? 0.012f : 0.03f;
            double curl = exhaled ? 0.0008 : 0.0011;
            xd += Math.sin(age * 0.22 + startSize * 900) * curl;
            zd += Math.cos(age * 0.19 + startSize * 700) * curl;
        }
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) { this.sprites = sprites; }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                                       RandomSource random) {
            return new SmokePuffParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
