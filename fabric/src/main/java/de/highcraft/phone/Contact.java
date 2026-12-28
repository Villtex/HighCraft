package de.highcraft.phone;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Entry of the contact list with its messages, as one player sees it. */
public record Contact(UUID id, String name, Status status, int unread, List<Line> lines, Optional<Deal> deal) {
    /** GONE: take it off the list. */
    public enum Status { STRANGER, FRIEND, INCOMING, OUTGOING, GONE }

    public record Line(boolean mine, Component text, long time) {
        static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Line::mine, ComponentSerialization.TRUSTED_STREAM_CODEC, Line::text, ByteBufCodecs.VAR_LONG, Line::time, Line::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Contact> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Contact::id,
            ByteBufCodecs.STRING_UTF8, Contact::name,
            ByteBufCodecs.VAR_INT.map(i -> Status.values()[i], Status::ordinal), Contact::status,
            ByteBufCodecs.VAR_INT, Contact::unread,
            Line.STREAM_CODEC.apply(ByteBufCodecs.list()), Contact::lines,
            ByteBufCodecs.optional(Deal.STREAM_CODEC), Contact::deal,
            Contact::new);
}
