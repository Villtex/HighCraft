package de.highcraft.drug;

import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import de.highcraft.registry.ModAttachments;
import de.highcraft.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.game.ClientboundRecipeBookAddPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Central server logic: consumption, tolerance, addiction, withdrawal and overdose.
 */
public final class DrugHandler {
    public static final ResourceKey<DamageType> OVERDOSE_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, HighCraft.id("overdose"));

    public static final float OVERDOSE_THRESHOLD = 100f;
    public static final float LETHAL_THRESHOLD = 170f;

    private DrugHandler() {}

    /**
     * The first dose opens the mind: every recipe of the mod is in the recipe book. Asked with every dose, known ones are skipped:
     * players from before this change and recipes of later versions are covered as well.
     */
    private static void unlockRecipes(ServerPlayer player) {
        RecipeManager manager = player.level().getServer().getRecipeManager();
        List<RecipeHolder<?>> ours = manager.getRecipes().stream().filter(r -> r.id().identifier().getNamespace().equals(HighCraft.MODID)).toList();
        player.awardRecipes(ours);
        // vanilla leaves out "special" recipes, which those of the machines have to be
        List<ClientboundRecipeBookAddPacket.Entry> machines = new ArrayList<>();
        for (RecipeHolder<?> recipe : ours) {
            if (player.getRecipeBook().contains(recipe.id())) continue;
            player.getRecipeBook().add(recipe.id());
            manager.listDisplaysForRecipe(recipe.id(), display -> machines.add(new ClientboundRecipeBookAddPacket.Entry(display, false, true)));
        }
        if (!machines.isEmpty()) player.connection.send(new ClientboundRecipeBookAddPacket(machines, false));
    }

    /**
     * Applies a dose to a living entity.
     *
     * @param qualityMult multiplier from the product's quality (1.0 .. 1.6)
     */
    public static void consume(LivingEntity entity, DrugDose dose, float qualityMult) {
        if (entity.level().isClientSide()) return;
        float tolerance = 0f;
        PlayerDrugData data = null;
        if (entity instanceof Player player) {
            data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            tolerance = data.effectiveTolerance(dose.type());
        }
        // shortens the effect and slows the intoxication down: at the highest tolerance (0.85) it takes twice as much for an overdose (1.21.1: a third more)
        float doseMult = qualityMult * (1f - tolerance * 0.6f);
        float durationMult = doseMult * HighCraftConfig.EFFECT_DURATION_MULTIPLIER.get().floatValue();

        for (DrugDose.Entry e : dose.effects()) {
            int duration = Math.max(40, Math.round(e.duration() * durationMult));
            int amplifier = e.amplifier();
            MobEffectInstance existing = entity.getEffect(e.effect());
            if (existing != null) {
                // Topping up: extend the duration, strength rises up to +2
                amplifier = Math.min(e.amplifier() + 2, Math.max(existing.getAmplifier() + 1, amplifier));
                duration = Math.min(e.duration() * 3, Math.max(duration, existing.getDuration() + duration / 2));
            }
            entity.addEffect(new MobEffectInstance(e.effect(), duration, amplifier, false, false, true));
        }
        if (dose.instantHeal() > 0) entity.heal(dose.instantHeal() * qualityMult);

        if (data != null) {
            Player player = (Player) entity;
            DrugType.Family family = dose.type().family();
            data.setIntoxication(family, data.intoxication(family) + dose.intoxication() * doseMult);
            if (HighCraftConfig.ENABLE_ADDICTION.get()) addict(data, dose);
            data.setTolerance(dose.type(), data.tolerance(dose.type()) + dose.type().toleranceGain());
            data.setSober(dose.type(), 0);
            data.addDose(dose.type());
            if (player instanceof ServerPlayer server) unlockRecipes(server);

            // Consuming relieves withdrawal
            if (player.hasEffect(ModEffects.WITHDRAWAL.getDelegate()) && worst(data) == null) {
                player.removeEffect(ModEffects.WITHDRAWAL.getDelegate());
            }
            if (data.intoxication(family) > OVERDOSE_THRESHOLD * 0.8f && data.intoxication(family) <= OVERDOSE_THRESHOLD) {
                player.sendOverlayMessage(Component.translatable("message.highcraft.dizzy").withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    /** Doses of a substance until one of them counts fully: nobody is addicted after trying it once or twice. */
    private static final int HABIT = 8;

    /**
     * Regular use makes addicted, a dose now and then only half as much, and the first ones hardly at all. Whoever was addicted before gets back there twice as fast.
     */
    private static void addict(PlayerDrugData data, DrugDose dose) {
        DrugType type = dose.type();
        float current = data.addiction(type), peak = data.peak(type);
        boolean regular = data.doses(type) > 0 && data.sober(type) < 2 * type.cravingDelay();
        float gain = dose.addiction() * type.addictiveness() * HighCraftConfig.ADDICTION_MULTIPLIER.get().floatValue()
                * (1f + current / 100f) * (regular ? 1f : 0.5f) * Math.min(1f, (data.doses(type) + 1f) / HABIT);
        float value = current + gain;
        if (peak >= Withdrawal.MIN_ADDICTION) value = Math.max(value, Math.min(peak, current + 2 * gain));
        data.setAddiction(type, value);
    }

    /** Called every second (20 ticks) per player on the server. */
    public static void tickPlayer(ServerPlayer player) {
        PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
        long now = player.level().getGameTime();

        // Crash after the cocaine high (queued by the expired event)
        if (data.pendingCrash() > 0) {
            int amp = data.pendingCrash() - 1;
            data.setPendingCrash(0);
            player.addEffect(new MobEffectInstance(ModEffects.CRASH.getDelegate(), 20 * (60 + 30 * amp), amp, false, true, true));
            player.sendOverlayMessage(Component.translatable("message.highcraft.crash").withStyle(ChatFormatting.GRAY));
        }

        // Comedown after meth or ecstasy (queued by the expired event)
        if (data.pendingComedown() > 0) {
            int amp = data.pendingComedown() - 1;
            data.clearPendingComedown();
            player.addEffect(new MobEffectInstance(ModEffects.COMEDOWN.getDelegate(), 20 * (90 + 60 * amp), amp, false, true, true));
            player.sendOverlayMessage(Component.translatable("message.highcraft.comedown").withStyle(ChatFormatting.GRAY));
        }

        // Hangover after being really drunk (queued by the expired event)
        if (data.pendingHangover() > 0) {
            int amp = data.pendingHangover() - 1;
            data.setPendingHangover(0);
            player.addEffect(new MobEffectInstance(ModEffects.HANGOVER.getDelegate(), 20 * (90 + 60 * amp), amp, false, true, true));
            player.sendOverlayMessage(Component.translatable("message.highcraft.hangover").withStyle(ChatFormatting.GRAY));
        }

        // Time passes: intoxication, tolerance and addiction fall, withdrawals go on
        Withdrawal.Phase[] before = new Withdrawal.Phase[DrugType.values().length];
        for (DrugType t : DrugType.values()) before[t.ordinal()] = Withdrawal.phase(data, t);
        data.tick();
        if (HighCraftConfig.ENABLE_ADDICTION.get() && HighCraftConfig.ENABLE_WITHDRAWAL.get()) {
            for (DrugType t : DrugType.values()) announce(player, t, before[t.ordinal()], Withdrawal.phase(data, t));
            DrugType worst = worst(data);
            if (worst != null) suffer(player, worst, Withdrawal.severity(data, worst));
            show(player, data, DrugPayloads.Craving.of(data, worst));
        } else show(player, data, DrugPayloads.Craving.NONE);

        // Overdose
        if (HighCraftConfig.ENABLE_OVERDOSE.get()) {
            DrugType.Family family = data.strongest();
            float intox = data.intoxication(family);
            if (intox >= LETHAL_THRESHOLD) {
                data.setIntoxication(family, OVERDOSE_THRESHOLD * 0.5f);
                player.hurtServer(player.level(), overdoseSource(player.level()), Float.MAX_VALUE);
            } else if (intox >= OVERDOSE_THRESHOLD) {
                int amp = intox >= 140 ? 2 : intox >= 120 ? 1 : 0;
                player.addEffect(new MobEffectInstance(ModEffects.OVERDOSE.getDelegate(), 60, amp, false, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0, false, false, false));
                if (now - data.lastMessageTick() > 20 * 20) {
                    data.setLastMessageTick(now);
                    player.sendOverlayMessage(Component.translatable("message.highcraft.overdose").withStyle(ChatFormatting.DARK_RED));
                }
            }
        }
    }

    /** The substance with the strongest withdrawal right now. */
    private static @Nullable DrugType worst(PlayerDrugData data) {
        DrugType worst = null;
        float worstValue = 0;
        for (DrugType t : DrugType.values()) {
            float severity = Withdrawal.severity(data, t);
            if (severity <= worstValue) continue;
            worst = t;
            worstValue = severity;
        }
        return worst;
    }

    /** Tells the player when the course of an addiction changes, and reminds him now and then of what he gave up. */
    private static void announce(ServerPlayer player, DrugType type, Withdrawal.Phase before, Withdrawal.Phase now) {
        String key = null;
        if (before == now) {
            if (now == Withdrawal.Phase.OVER && player.getRandom().nextInt(400) == 0) key = "craving";
        } else {
            key = switch (now) {
                case CRAVING -> "craving";
                case RISING -> "withdrawal_rising";
                case WORST -> "withdrawal_worst";
                case FADING -> "withdrawal_fading";
                case OVER, NONE -> before.isWithdrawal() ? "withdrawal_over" : null;
                case SATISFIED -> null;
            };
        }
        if (key == null) return;
        ChatFormatting color = now == Withdrawal.Phase.CRAVING || now == Withdrawal.Phase.OVER && before == now ? ChatFormatting.YELLOW
                : now == Withdrawal.Phase.RISING || now == Withdrawal.Phase.WORST ? ChatFormatting.RED : ChatFormatting.GREEN;
        player.sendOverlayMessage(Component.translatable("message.highcraft." + key, type.displayName()).withStyle(color));
    }

    /** The effect with its lasting weakness, and now and then a symptom that belongs to the substance. */
    private static void suffer(ServerPlayer player, DrugType type, float severity) {
        int amp = Withdrawal.amplifier(severity);
        MobEffectInstance current = player.getEffect(ModEffects.WITHDRAWAL.getDelegate());
        // a stronger one would hide the weaker one
        if (current != null && current.getAmplifier() > amp) player.removeEffect(ModEffects.WITHDRAWAL.getDelegate());
        // renewed before the picture starts to fade (the last 10 seconds)
        if (current == null || current.getDuration() < 220 || current.getAmplifier() != amp) {
            player.addEffect(new MobEffectInstance(ModEffects.WITHDRAWAL.getDelegate(), 20 * 30, amp, false, true, true));
        }
        if (player.getRandom().nextFloat() >= 0.01f + 0.04f * severity) return;
        symptom(player, type, severity);
        player.sendOverlayMessage(Component.translatable("message.highcraft.symptom." + type.id()).withStyle(ChatFormatting.GRAY));
    }

    static void symptom(ServerPlayer player, DrugType type, float severity) {
        Holder<MobEffect> effect = switch (type) {
            case CANNABIS -> MobEffects.HUNGER;
            case NICOTINE, ALCOHOL -> MobEffects.MINING_FATIGUE;
            case COCAINE -> MobEffects.SLOWNESS;
            case METH -> MobEffects.DARKNESS;
            case OPIATES -> MobEffects.NAUSEA;
            default -> MobEffects.WEAKNESS;
        };
        player.addEffect(new MobEffectInstance(effect, Math.round(20 * (5 + 7 * severity)), 0, false, false, false));
    }

    private static void show(ServerPlayer player, PlayerDrugData data, DrugPayloads.Craving craving) {
        if (craving.equals(data.shown)) return;
        data.shown = craving;
        DrugPayloads.send(player, craving);
    }

    public static DamageSource overdoseSource(ServerLevel level) {
        return level.damageSources().source(OVERDOSE_DAMAGE);
    }
}
