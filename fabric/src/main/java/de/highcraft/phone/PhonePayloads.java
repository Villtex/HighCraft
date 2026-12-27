package de.highcraft.phone;

import de.highcraft.HighCraft;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.UUID;

/** What phone and server tell each other. */
public final class PhonePayloads {
    private PhonePayloads() {}

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(Action.TYPE, Action.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Contacts.TYPE, Contacts.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Update.TYPE, Update.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Market.TYPE, Market.STREAM_CODEC);
    }

    /** Client -> server: something was tapped. */
    public record Action(Kind kind, UUID target, String text) implements CustomPacketPayload {
        /** ADD also accepts a request, REMOVE also declines one or takes it back. YES and NO answer the deal of a stranger. */
        public enum Kind { MARKET, ADD, REMOVE, READ, SEND, YES, NO }

        public static final Type<Action> TYPE = new Type<>(HighCraft.id("phone_action"));
        static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.map(i -> Kind.values()[i], Kind::ordinal), Action::kind,
                UUIDUtil.STREAM_CODEC, Action::target, ByteBufCodecs.stringUtf8(Phone.MAX_TEXT), Action::text, Action::new);

        @Override
        public Type<Action> type() { return TYPE; }
    }

    /** Server -> client: the whole contact list; open = show the phone. */
    public record Contacts(List<Contact> contacts, boolean open) implements CustomPacketPayload {
        public static final Type<Contacts> TYPE = new Type<>(HighCraft.id("phone_contacts"));
        static final StreamCodec<RegistryFriendlyByteBuf, Contacts> STREAM_CODEC = StreamCodec.composite(
                Contact.STREAM_CODEC.apply(ByteBufCodecs.list()), Contacts::contacts, ByteBufCodecs.BOOL, Contacts::open, Contacts::new);

        @Override
        public Type<Contacts> type() { return TYPE; }
    }

    /** Server -> client: one contact changed; ring = the phone makes itself heard. */
    public record Update(Contact contact, boolean ring) implements CustomPacketPayload {
        public static final Type<Update> TYPE = new Type<>(HighCraft.id("phone_update"));
        static final StreamCodec<RegistryFriendlyByteBuf, Update> STREAM_CODEC = StreamCodec.composite(
                Contact.STREAM_CODEC, Update::contact, ByteBufCodecs.BOOL, Update::ring, Update::new);

        @Override
        public Type<Update> type() { return TYPE; }
    }

    /** Server -> client: who buys what nearby. */
    public record Market(List<Buyer> buyers) implements CustomPacketPayload {
        public static final Type<Market> TYPE = new Type<>(HighCraft.id("phone_market"));
        static final StreamCodec<RegistryFriendlyByteBuf, Market> STREAM_CODEC =
                Buyer.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Market::new, Market::buyers).cast();

        @Override
        public Type<Market> type() { return TYPE; }
    }
}
