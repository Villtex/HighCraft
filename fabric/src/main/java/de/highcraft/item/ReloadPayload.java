package de.highcraft.item;

import de.highcraft.HighCraft;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player pressed the reload key. */
public record ReloadPayload() implements CustomPacketPayload {
    public static final Type<ReloadPayload> TYPE = new Type<>(HighCraft.id("reload"));

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, StreamCodec.<RegistryFriendlyByteBuf, ReloadPayload>unit(new ReloadPayload()));
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> GunItem.reload(context.player(), context.player().getMainHandItem()));
    }

    @Override
    public Type<ReloadPayload> type() { return TYPE; }
}
