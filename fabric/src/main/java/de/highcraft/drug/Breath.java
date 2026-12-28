package de.highcraft.drug;

import de.highcraft.registry.ModAttachments;
import de.highcraft.registry.ModParticles;
import de.highcraft.registry.ModSounds;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Exhaled smoke, sent from the server so that everybody sees it: a stream that lasts as long as the breath, or smoke rings while sneaking. */
public final class Breath {
    private static final int RING_EVERY = 7;

    private Breath() {}

    /** @param ticks how long the smoke comes out: 14 after a joint, more after a bong */
    public static void exhale(LivingEntity entity, int ticks) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        level.playSound(null, entity.blockPosition(), ModSounds.EXHALE.get(), SoundSource.PLAYERS, 0.7f, 1.0f);
        if (entity instanceof Player player) {
            PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            data.breath = data.fullBreath = ticks;
            data.rings = player.isShiftKeyDown();
        } else for (int i = 0; i < ticks; i++) puff(level, entity, 1f);
    }

    /** Called every tick per player. */
    public static void tick(Player player) {
        PlayerDrugData data = player.getAttached(ModAttachments.DRUG_DATA);
        if (data == null || data.breath <= 0 || !(player.level() instanceof ServerLevel level)) return;
        int gone = data.fullBreath - data.breath--;
        if (data.rings) {
            if (gone % RING_EVERY == 0) send(level, ModParticles.SMOKE_RING.get(), mouth(player), player.getLookAngle().scale(0.13));
            return;
        }
        float strength = data.breath / (float) data.fullBreath; // the breath gets weaker
        puff(level, player, strength);
        if (strength > 0.4f) puff(level, player, strength);
    }

    private static Vec3 mouth(LivingEntity entity) {
        return entity.getEyePosition().add(entity.getLookAngle().scale(0.3)).add(entity.getUpVector(1f).scale(-0.16));
    }

    private static void puff(ServerLevel level, LivingEntity entity, float strength) {
        RandomSource random = entity.getRandom();
        Vec3 cone = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.013);
        send(level, ModParticles.SMOKE_PUFF.get(), mouth(entity), entity.getLookAngle().scale(0.1 + 0.13 * strength).add(cone));
    }

    /** One particle with exactly this speed (count 0). */
    private static void send(ServerLevel level, ParticleOptions particle, Vec3 at, Vec3 speed) {
        level.sendParticles(particle, at.x, at.y, at.z, 0, speed.x, speed.y, speed.z, 1);
    }
}
