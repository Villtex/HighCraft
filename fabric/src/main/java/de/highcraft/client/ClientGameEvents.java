package de.highcraft.client;

import de.highcraft.config.HighCraftConfig;
import de.highcraft.drug.Quality;
import de.highcraft.drug.Strain;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModParticles;
import de.highcraft.registry.ModSounds;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.feline.CatSoundVariants;
import org.jspecify.annotations.Nullable;

/** What the drugs do on the client besides shader and vignette. The camera parts are called by CameraMixin and AbstractClientPlayerMixin. */
public final class ClientGameEvents {
    private ClientGameEvents() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientGameEvents::onClientTick);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (Quality.has(stack)) lines.add(1, Quality.tooltip(Quality.get(stack)));
            if (Strain.get(stack) != Strain.HEMP) lines.addAll(1, Strain.get(stack).tooltip(stack.is(ModItems.CANNABIS_SEEDS.get())));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> DrugVisuals.reset());
    }

    private static void onClientTick(Minecraft mc) {
        if (mc.isPaused()) return;
        DrugVisuals.tick();
        LocalPlayer player = mc.player;
        // Sober (the usual case): nothing to spawn or play
        if (player == null || mc.level == null || !DrugVisuals.anyActive()) return;
        RandomSource r = player.getRandom();

        float trip = Math.max(DrugVisuals.get(DrugVisuals.TRIP, 1f), DrugVisuals.get(DrugVisuals.ACID, 1f) * 1.5f);
        if (trip > 0.05f && HighCraftConfig.ENABLE_PARTICLES.get()) {
            int count = Mth.ceil(trip * 3);
            for (int i = 0; i < count; i++) {
                double x = player.getX() + (r.nextDouble() - 0.5) * 12;
                double y = player.getEyeY() + (r.nextDouble() - 0.4) * 5;
                double z = player.getZ() + (r.nextDouble() - 0.5) * 12;
                mc.level.addParticle(ModParticles.TRIP_SPARKLE.get(), x, y, z, (r.nextDouble() - 0.5) * 0.02, 0.01, (r.nextDouble() - 0.5) * 0.02);
            }
            if (r.nextFloat() < 0.004f * trip * 4) {
                // mostly our own, now and then something familiar that isn't there
                SoundEvent s = r.nextInt(4) > 0 ? ModSounds.TRIP.get() : r.nextBoolean() ? SoundEvents.ENDERMAN_AMBIENT : purr();
                mc.level.playLocalSound(player.getX() + r.nextGaussian() * 6, player.getY() + r.nextGaussian() * 2,
                        player.getZ() + r.nextGaussian() * 6, s, SoundSource.AMBIENT, 0.5f, 0.7f + r.nextFloat() * 0.6f, false);
            }
        }
        float stoned = DrugVisuals.get(DrugVisuals.STONED, 1f);
        if (stoned > 0.3f && HighCraftConfig.ENABLE_PARTICLES.get() && r.nextFloat() < 0.04f * stoned) {
            mc.level.addParticle(ModParticles.SMOKE_PUFF.get(), player.getX() + r.nextGaussian() * 0.6,
                    player.getEyeY() + 0.3, player.getZ() + r.nextGaussian() * 0.6, 0, 0.01, 0);
        }
        // Ecstasy: hearts above everyone nearby
        float ecstasy = DrugVisuals.get(DrugVisuals.ECSTASY, 1f);
        if (ecstasy > 0.2f && HighCraftConfig.ENABLE_PARTICLES.get() && player.tickCount % 6 == 0) {
            for (var e : mc.level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(10))) {
                if (e == player || r.nextFloat() > 0.5f * ecstasy) continue;
                mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.HEART, e.getX() + r.nextGaussian() * 0.3,
                        e.getY() + e.getBbHeight() + 0.3, e.getZ() + r.nextGaussian() * 0.3, 0, 0.05, 0);
            }
            if (r.nextFloat() < 0.15f * ecstasy) {
                mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.NOTE, player.getX() + r.nextGaussian() * 2,
                        player.getEyeY() + 0.6, player.getZ() + r.nextGaussian() * 2, r.nextFloat(), 0, 0);
            }
        }
        // Meth: racing heart
        float meth = DrugVisuals.get(DrugVisuals.METH, 1f);
        if (meth > 0.3f && player.tickCount % 11 == 0) {
            mc.level.playLocalSound(player.getX(), player.getY(), player.getZ(), ModSounds.HEARTBEAT.get(),
                    SoundSource.PLAYERS, 0.4f * meth, 1.25f, false);
        }
        float overdose = DrugVisuals.get(DrugVisuals.OVERDOSE, 1f);
        if (overdose > 0.2f && player.tickCount % 18 == 0) {
            mc.level.playLocalSound(player.getX(), player.getY(), player.getZ(), ModSounds.HEARTBEAT.get(),
                    SoundSource.PLAYERS, 0.8f * overdose, 0.95f, false);
        }
    }

    private static SoundEvent purr() {
        return SoundEvents.CAT_SOUNDS.get(CatSoundVariants.SoundSet.CLASSIC).adultSounds().purrSound().orElseThrow().value();
    }

    /** How far the camera sways: yaw, pitch and roll in degrees, null when sober. */
    public static float @Nullable [] cameraSway(float pt) {
        if (!HighCraftConfig.ENABLE_CAMERA_EFFECTS.get() || !DrugVisuals.anyActive()) return null;
        float t = DrugVisuals.time(pt);
        float trip = DrugVisuals.get(DrugVisuals.TRIP, pt);
        float stoned = DrugVisuals.get(DrugVisuals.STONED, pt);
        float sedated = DrugVisuals.get(DrugVisuals.SEDATED, pt);
        float withdrawal = DrugVisuals.get(DrugVisuals.WITHDRAWAL, pt);
        float overdose = DrugVisuals.get(DrugVisuals.OVERDOSE, pt);
        float acid = DrugVisuals.get(DrugVisuals.ACID, pt);
        float roll = trip * 4.0f * Mth.sin(t * 0.7f) + acid * 7.0f * Mth.sin(t * 0.25f)
                + stoned * 1.4f * Mth.sin(t * 0.45f)
                + sedated * 2.2f * Mth.sin(t * 0.3f)
                + withdrawal * 0.6f * Mth.sin(t * 23f)
                + overdose * 5.0f * Mth.sin(t * 1.1f);
        float drunk = DrugVisuals.get(DrugVisuals.DRUNK, pt);
        roll += drunk * 5.0f * Mth.sin(t * 0.55f);
        float meth = DrugVisuals.get(DrugVisuals.METH, pt);
        float ecstasy = DrugVisuals.get(DrugVisuals.ECSTASY, pt);
        // Meth: nervous twitches (short, sharp jitters)
        float twitch = (float) Math.pow(Math.max(0, Mth.sin(t * 2.3f) * Mth.sin(t * 3.7f)), 6) * 8f;
        roll += meth * twitch * Mth.sin(t * 61f) * 0.8f + ecstasy * 1.2f * Mth.sin(t * 0.8f);
        float yaw = meth * twitch * Mth.sin(t * 47f) * 0.5f
                + acid * 2.5f * Mth.sin(t * 0.21f) + trip * 1.5f * Mth.sin(t * 0.37f) + withdrawal * 0.3f * Mth.sin(t * 31f) + drunk * 2.6f * Mth.sin(t * 0.43f);
        float pitch = meth * twitch * Mth.cos(t * 53f) * 0.35f + trip * 1.2f * Mth.cos(t * 0.41f) + stoned * 0.6f * Mth.sin(t * 0.33f) + drunk * 1.6f * Mth.cos(t * 0.38f);
        return new float[]{yaw, pitch, roll};
    }

    /** Factor for the field of view. */
    public static float fovFactor() {
        if (!HighCraftConfig.ENABLE_CAMERA_EFFECTS.get() || !DrugVisuals.anyActive()) return 1f;
        float t = DrugVisuals.time(1f);
        float trip = DrugVisuals.get(DrugVisuals.TRIP, 1f);
        float rush = DrugVisuals.get(DrugVisuals.RUSH, 1f);
        float sedated = DrugVisuals.get(DrugVisuals.SEDATED, 1f);
        float beat = (float) Math.pow(Math.max(0, Mth.sin(t * 8f)), 8);
        float acid = DrugVisuals.get(DrugVisuals.ACID, 1f);
        float meth = DrugVisuals.get(DrugVisuals.METH, 1f);
        float ecstasy = DrugVisuals.get(DrugVisuals.ECSTASY, 1f);
        float danceBeat = (float) Math.pow(Math.max(0, Mth.sin(t * 6.7f)), 6);
        return 1f + acid * 0.12f * Mth.sin(t * 0.6f) + trip * 0.06f * Mth.sin(t * 1.2f) + rush * 0.035f * beat - sedated * 0.04f
                - meth * 0.07f + ecstasy * 0.04f * danceBeat;
    }
}
