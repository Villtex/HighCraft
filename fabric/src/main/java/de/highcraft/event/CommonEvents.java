package de.highcraft.event;

import de.highcraft.HighCraft;
import de.highcraft.block.BongBlock;
import de.highcraft.command.HighCraftCommand;
import de.highcraft.drug.Breath;
import de.highcraft.drug.DrugHandler;
import de.highcraft.drug.PlayerDrugData;
import de.highcraft.lab.LabSafety;
import de.highcraft.registry.ModAttachments;
import de.highcraft.registry.ModEffects;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.effect.ServerMobEffectEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class CommonEvents {
    private CommonEvents() {}

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(CommonEvents::onLevelTick);
        ServerMobEffectEvents.AFTER_REMOVE.register((effect, entity, ctx) -> onEffectRemoved(entity, effect));
        EntitySleepEvents.ALLOW_SLEEPING.register(CommonEvents::onCanSleep);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(CommonEvents::allowDamage);
        // Fabric copies the attachments to the new player in the same event: without a phase of our own it is chance who comes first
        Identifier late = HighCraft.id("after_attachments");
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, late);
        ServerPlayerEvents.AFTER_RESPAWN.register(late, CommonEvents::onRespawn);
        CommandRegistrationCallback.EVENT.register((dispatcher, ctx, selection) -> HighCraftCommand.register(dispatcher));
    }

    private static void onLevelTick(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            BongBlock.tickHit(player);
            Breath.tick(player);
            if (player.tickCount % 20 == 0) DrugHandler.tickPlayer(player);
        }
    }

    /**
     * What follows a high comes when it runs out. Commands and death skip it: there the effect still has time left.
     * Milk ends the high early, but not what follows: ClearAllStatusEffectsMixin.
     */
    private static void onEffectRemoved(LivingEntity entity, MobEffectInstance effect) {
        if (effect.getDuration() == 0) queueHangover(entity, effect);
    }

    /** Don't add effects directly here (ConcurrentModification during tickEffects) - DrugHandler.tickPlayer does it. */
    public static void queueHangover(LivingEntity entity, MobEffectInstance inst) {
        if (!(entity instanceof Player player)) return;
        PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
        if (inst.is(ModEffects.RUSH.getDelegate())) data.setPendingCrash(inst.getAmplifier() + 1);
        if (inst.is(ModEffects.METH_HIGH.getDelegate()) || inst.is(ModEffects.EUPHORIA.getDelegate())) data.setPendingComedown(inst.getAmplifier() + 1);
        if (inst.is(ModEffects.DRUNK.getDelegate()) && inst.getAmplifier() > 0) data.setPendingHangover(inst.getAmplifier()); // one beer does no harm
    }

    /** Nobody sleeps while on meth or in a serious withdrawal. */
    private static Player.BedSleepingProblem onCanSleep(Player player, BlockPos pos) {
        if (player.hasEffect(ModEffects.METH_HIGH.getDelegate())) return new Player.BedSleepingProblem(Component.translatable("message.highcraft.too_wired"));
        MobEffectInstance withdrawal = player.getEffect(ModEffects.WITHDRAWAL.getDelegate());
        return withdrawal != null && withdrawal.getAmplifier() > 0 ? new Player.BedSleepingProblem(Component.translatable("message.highcraft.sleepless")) : null;
    }

    /** Full hazmat suit: immune to lab accidents and toxic fumes. */
    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        return !((source.is(LabSafety.LAB_ACCIDENT) || source.is(LabSafety.TOXIC_FUMES)) && LabSafety.hasFullHazmat(entity));
    }

    private static void onRespawn(ServerPlayer oldPlayer, ServerPlayer player, boolean fromEnd) {
        if (!fromEnd) {
            PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            data.scaleIntoxication(0);
            data.setPendingCrash(0);
            data.clearPendingComedown();
            data.setPendingHangover(0);
        }
    }
}
