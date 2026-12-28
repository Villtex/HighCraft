package de.highcraft.drug;

import de.highcraft.HighCraft;
import de.highcraft.registry.ModAttachments;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** What the client learns about addictions: the small display next to the hotbar and the report of the drug test. */
public final class DrugPayloads {
    private static final int STEPS = 20;

    private DrugPayloads() {}

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(Craving.TYPE, Craving.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Report.TYPE, Report.STREAM_CODEC);
    }

    static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
    }

    public static void sendReport(ServerPlayer target, ServerPlayer receiver) {
        send(receiver, new Report(target.getDisplayName(), target.getAttachedOrCreate(ModAttachments.DRUG_DATA).copy()));
    }

    /**
     * What the player misses most.
     *
     * @param drug  ordinal of the {@link DrugType}, -1 = nothing
     * @param phase ordinal of the {@link Withdrawal.Phase}
     * @param level 0..20, in steps so that it is rarely sent
     */
    public record Craving(int drug, int phase, int level) implements CustomPacketPayload {
        public static final Craving NONE = new Craving(-1, 0, 0);
        public static final Type<Craving> TYPE = new Type<>(HighCraft.id("craving"));
        static final StreamCodec<RegistryFriendlyByteBuf, Craving> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Craving::drug, ByteBufCodecs.VAR_INT, Craving::phase, ByteBufCodecs.VAR_INT, Craving::level, Craving::new);

        /** A withdrawal goes first, without one the strongest craving. */
        static Craving of(PlayerDrugData data, @Nullable DrugType withdrawal) {
            if (withdrawal != null) return of(data, withdrawal, Withdrawal.severity(data, withdrawal));
            Craving strongest = NONE;
            for (DrugType t : DrugType.values()) {
                Craving craving = of(data, t, Withdrawal.craving(data, t));
                if (craving.level > strongest.level) strongest = craving;
            }
            return strongest;
        }

        private static Craving of(PlayerDrugData data, DrugType t, float level) {
            return new Craving(t.ordinal(), Withdrawal.phase(data, t).ordinal(), Math.round(level * STEPS));
        }

        public DrugType substance() { return DrugType.values()[drug]; }
        public Withdrawal.Phase stage() { return Withdrawal.Phase.values()[phase]; }
        /** 0..1 */
        public float strength() { return level / (float) STEPS; }

        @Override
        public Type<Craving> type() { return TYPE; }
    }

    /** The result of a drug test, opens the report. */
    public record Report(Component name, PlayerDrugData data) implements CustomPacketPayload {
        public static final Type<Report> TYPE = new Type<>(HighCraft.id("drug_report"));
        static final StreamCodec<RegistryFriendlyByteBuf, Report> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Report::name, ByteBufCodecs.fromCodecTrusted(PlayerDrugData.CODEC).cast(), Report::data, Report::new);

        @Override
        public Type<Report> type() { return TYPE; }
    }
}
