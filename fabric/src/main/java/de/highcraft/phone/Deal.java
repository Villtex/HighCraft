package de.highcraft.phone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Goods for emeralds, proposed by a stranger.
 * @param selling the stranger sells, the player pays; otherwise the other way round
 * @param meet    where they meet, empty as long as the player has not said yes
 * @param until   game time at which it is over
 */
public record Deal(ItemStack goods, int emeralds, boolean selling, Optional<BlockPos> meet, long until) {
    static final Codec<Deal> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.fieldOf("goods").forGetter(Deal::goods),
            Codec.INT.fieldOf("emeralds").forGetter(Deal::emeralds),
            Codec.BOOL.fieldOf("selling").forGetter(Deal::selling),
            BlockPos.CODEC.optionalFieldOf("meet").forGetter(Deal::meet),
            Codec.LONG.fieldOf("until").forGetter(Deal::until)
    ).apply(i, Deal::new));

    static final StreamCodec<RegistryFriendlyByteBuf, Deal> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Deal::goods, ByteBufCodecs.VAR_INT, Deal::emeralds, ByteBufCodecs.BOOL, Deal::selling,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Deal::meet, ByteBufCodecs.VAR_LONG, Deal::until, Deal::new);

    public Deal at(BlockPos pos, long until) { return new Deal(goods, emeralds, selling, Optional.of(pos), until); }
}
