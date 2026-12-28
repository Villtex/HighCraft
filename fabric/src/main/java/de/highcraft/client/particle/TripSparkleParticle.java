package de.highcraft.client.particle;

import de.highcraft.client.TripStyle;
import de.highcraft.registry.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Hallucination: glowing, colour-changing sparks. Colours and movement come from the trip (TripStyle). */
public class TripSparkleParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final float hueOffset;
    private float baseSize;
    private @Nullable TripStyle style;
    private @Nullable Player player;

    protected TripSparkleParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz, sprites.first());
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.lifetime = 40 + random.nextInt(40);
        this.hueOffset = random.nextFloat();
        this.baseSize = 0.06f + random.nextFloat() * 0.1f;
        this.quadSize = baseSize;
        this.friction = 0.98f;
        this.gravity = 0f;
        this.hasPhysics = false;
        setSpriteFromAge(sprites);
        updateColor();
    }

    /** A new spark somewhere around the player. */
    public static void spawn(ParticleEngine engine, TripStyle style, Player player, RandomSource r) {
        TripStyle.Sparks sparks = style.sparks();
        double range = sparks == TripStyle.Sparks.ORBIT ? 8 : 12;
        double x = player.getX() + (r.nextDouble() - 0.5) * range;
        double y = player.getEyeY() + (r.nextDouble() - 0.4) * 5 + (sparks == TripStyle.Sparks.RAIN ? 2 : 0);
        double z = player.getZ() + (r.nextDouble() - 0.5) * range;
        double dy = switch (sparks) {
            case RAIN -> -0.05;
            case RISE -> 0.07;
            default -> 0.01;
        };
        if (engine.createParticle(ModParticles.TRIP_SPARKLE.get(), x, y, z, (r.nextDouble() - 0.5) * 0.02, dy, (r.nextDouble() - 0.5) * 0.02)
                instanceof TripSparkleParticle spark) {
            spark.style = style;
            spark.player = player;
            if (sparks == TripStyle.Sparks.SWARM) spark.baseSize *= 0.6f;
            spark.updateColor();
        }
    }

    private void updateColor() {
        float hue = hueOffset + age * 0.02f;
        int rgb = style == null ? Mth.hsvToRgb(hue % 1f, 0.75f, 1f) : style.color(hue * 0.5f, 1f);
        setColor(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        setSpriteFromAge(sprites);
        updateColor();
        float life = age / (float) lifetime;
        quadSize = baseSize * (0.6f + 0.4f * Mth.sin(age * 0.4f)) * (life < 0.2f ? life * 5 : 1f);
        alpha = life > 0.7f ? (1f - life) / 0.3f : 1f;
        xd += Mth.sin(age * 0.15f + hueOffset * 6f) * 0.002;
        zd += Mth.cos(age * 0.15f + hueOffset * 6f) * 0.002;
        if (style == null || player == null) return;
        if (style.sparks() == TripStyle.Sparks.ORBIT) {
            // around the player, all the same way
            double dx = x - player.getX(), dz = z - player.getZ(), distance = Math.max(1, Math.sqrt(dx * dx + dz * dz));
            xd = -dz / distance * 0.12;
            zd = dx / distance * 0.12;
        } else if (style.sparks() == TripStyle.Sparks.SWARM && random.nextInt(6) == 0) {
            xd = random.nextGaussian() * 0.07;
            yd = random.nextGaussian() * 0.05;
            zd = random.nextGaussian() * 0.07;
        }
    }

    @Override
    public int getLightCoords(float partialTick) {
        return LightCoordsUtil.FULL_BRIGHT;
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
            return new TripSparkleParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
