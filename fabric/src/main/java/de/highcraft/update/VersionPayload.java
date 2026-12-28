package de.highcraft.update;

import de.highcraft.HighCraft;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.ConfigurationTask;

import java.util.function.Consumer;

/**
 * The version of the mod. The server sends its own one while a player joins, the client answers with the same packet to go on, or leaves to update itself.
 * The server only ever names a version, where the jar comes from is up to the client ({@link ModUpdate}).
 */
public record VersionPayload(String version) implements CustomPacketPayload {
    public static final Type<VersionPayload> TYPE = new Type<>(HighCraft.id("version"));
    private static final StreamCodec<FriendlyByteBuf, VersionPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.stringUtf8(64), VersionPayload::version, VersionPayload::new);
    private static final ConfigurationTask.Type TASK = new ConfigurationTask.Type(TYPE.id().toString());
    private static final Identifier FIRST = HighCraft.id("before_registry_sync");

    public static void register() {
        PayloadTypeRegistry.clientboundConfiguration().register(TYPE, CODEC);
        PayloadTypeRegistry.serverboundConfiguration().register(TYPE, CODEC);
        // before Fabric compares the registries: with a new block in the mod it throws the older client out
        var event = ServerConfigurationConnectionEvents.BEFORE_CONFIGURE;
        event.addPhaseOrdering(FIRST, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
        event.register(FIRST, (handler, server) -> {
            if (ServerConfigurationNetworking.canSend(handler, TYPE)) handler.addTask(new Ask());
        });
        ServerConfigurationNetworking.registerGlobalReceiver(TYPE, (payload, context) -> context.packetListener().completeTask(TASK));
    }

    @Override
    public Type<VersionPayload> type() { return TYPE; }

    private record Ask() implements ConfigurationTask {
        @Override
        public void start(Consumer<Packet<?>> connection) {
            connection.accept(ServerConfigurationNetworking.createClientboundPacket(new VersionPayload(ModUpdate.ownVersion())));
        }

        @Override
        public Type type() { return TASK; }
    }
}
