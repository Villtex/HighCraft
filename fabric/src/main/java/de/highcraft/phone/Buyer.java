package de.highcraft.phone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** A villager nearby and what he pays for. */
public record Buyer(Component name, BlockPos pos, List<Offer> offers) {
    public record Offer(ItemStack goods, int emeralds, boolean soldOut) {
        static final StreamCodec<RegistryFriendlyByteBuf, Offer> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Offer::goods, ByteBufCodecs.VAR_INT, Offer::emeralds, ByteBufCodecs.BOOL, Offer::soldOut, Offer::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Buyer> STREAM_CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC, Buyer::name, BlockPos.STREAM_CODEC, Buyer::pos,
            Offer.STREAM_CODEC.apply(ByteBufCodecs.list()), Buyer::offers, Buyer::new);
}
