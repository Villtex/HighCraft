package de.highcraft.phone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.highcraft.HighCraft;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Contacts and messages of all players, saved with the world (data/highcraft/phone.dat). It belongs to the player and not to the
 * phone, so a lost phone loses nothing and messages reach players who are offline.
 */
public class PhoneData extends SavedData {
    /** The oldest messages of a talk make room for new ones. */
    public static final int MAX_MESSAGES = 40;

    private static final Codec<PhoneData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Talk.CODEC.listOf().fieldOf("talks").forGetter(d -> d.talks),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).fieldOf("names").forGetter(d -> d.names)
    ).apply(i, PhoneData::new));
    /** No data fixer: Fabric allows null for data of mods. */
    public static final SavedDataType<PhoneData> TYPE = new SavedDataType<>(HighCraft.id("phone"), PhoneData::new, CODEC, null);

    private final List<Talk> talks;
    /** Last known names, for contacts who are offline. */
    private final Map<UUID, String> names;

    public PhoneData() { this(List.of(), Map.of()); }

    private PhoneData(List<Talk> talks, Map<UUID, String> names) {
        this.talks = new ArrayList<>(talks);
        this.names = new HashMap<>(names);
    }

    public static PhoneData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    public @Nullable Talk find(UUID a, UUID b) {
        for (Talk talk : talks) if (talk.has(a) && talk.has(b)) return talk;
        return null;
    }

    public List<Talk> of(UUID player) { return talks.stream().filter(t -> t.has(player)).toList(); }

    public Talk add(Talk talk) {
        talks.add(talk);
        setDirty();
        return talk;
    }

    /** The chat with a stranger, a new one if there is none yet. */
    public Talk talk(Stranger stranger, UUID player) {
        Talk talk = find(player, stranger.id);
        return talk != null ? talk : add(new Talk(stranger.id, player, Talk.State.FRIENDS));
    }

    public void remove(Talk talk) {
        talks.remove(talk);
        setDirty();
    }

    public void rename(UUID player, String name) {
        if (!name.equals(names.put(player, name))) setDirty();
    }

    public String name(UUID player) { return names.getOrDefault(player, "?"); }

    public record Message(UUID from, Component text, long time) {
        static final Codec<Message> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("from").forGetter(Message::from),
                ComponentSerialization.CODEC.fieldOf("text").forGetter(Message::text),
                Codec.LONG.fieldOf("time").forGetter(Message::time)
        ).apply(i, Message::new));
    }

    /** Two players (or a player and a stranger): first a request of {@code first}, after "yes" a talk. */
    public static final class Talk {
        public enum State { REQUEST, DECLINED, FRIENDS }

        static final Codec<Talk> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("first").forGetter(t -> t.first),
                UUIDUtil.CODEC.fieldOf("second").forGetter(t -> t.second),
                Codec.STRING.xmap(State::valueOf, State::name).fieldOf("state").forGetter(t -> t.state),
                Codec.BOOL.optionalFieldOf("withdrawn", false).forGetter(t -> t.withdrawn),
                Message.CODEC.listOf().fieldOf("messages").forGetter(t -> t.messages),
                Codec.INT.optionalFieldOf("unread_first", 0).forGetter(t -> t.unreadFirst),
                Codec.INT.optionalFieldOf("unread_second", 0).forGetter(t -> t.unreadSecond),
                Deal.CODEC.optionalFieldOf("deal").forGetter(t -> Optional.ofNullable(t.deal)),
                Codec.BOOL.optionalFieldOf("trap", false).forGetter(t -> t.trap)
        ).apply(i, Talk::new));

        /** Who asked. */
        public final UUID first;
        public final UUID second;
        public State state;
        /** The declined request was taken back: gone for the one who asked, but still remembered, or asking again would get around the "no". */
        public boolean withdrawn;
        public final List<Message> messages;
        private int unreadFirst, unreadSecond;
        /** Only with strangers: what is on the table. */
        public @Nullable Deal deal;
        /** He does not want to buy, he wants to rob. Never sent to the client. */
        public boolean trap;

        public Talk(UUID first, UUID second, State state) { this(first, second, state, false, List.of(), 0, 0, Optional.empty(), false); }

        private Talk(UUID first, UUID second, State state, boolean withdrawn, List<Message> messages, int unreadFirst, int unreadSecond, Optional<Deal> deal, boolean trap) {
            this.first = first;
            this.second = second;
            this.state = state;
            this.withdrawn = withdrawn;
            this.messages = new ArrayList<>(messages);
            this.unreadFirst = unreadFirst;
            this.unreadSecond = unreadSecond;
            this.deal = deal.orElse(null);
            this.trap = trap;
        }

        public boolean has(UUID player) { return first.equals(player) || second.equals(player); }

        public UUID other(UUID player) { return first.equals(player) ? second : first; }

        public int unread(UUID player) { return first.equals(player) ? unreadFirst : unreadSecond; }

        public void read(UUID player) {
            if (first.equals(player)) unreadFirst = 0;
            else unreadSecond = 0;
        }

        public void write(UUID from, Component text) {
            messages.add(new Message(from, text, System.currentTimeMillis()));
            if (messages.size() > MAX_MESSAGES) messages.removeFirst();
            if (first.equals(from)) unreadSecond++;
            else unreadFirst++;
        }

        /** How the player sees it; empty = not in the list. */
        public Optional<Contact.Status> status(UUID player) {
            boolean asked = first.equals(player);
            return switch (state) {
                case FRIENDS -> Optional.of(Stranger.byId(other(player)) != null ? Contact.Status.STRANGER : Contact.Status.FRIEND);
                case REQUEST -> Optional.of(asked ? Contact.Status.OUTGOING : Contact.Status.INCOMING);
                case DECLINED -> asked && !withdrawn ? Optional.of(Contact.Status.OUTGOING) : Optional.empty(); // whoever asked is not told
            };
        }
    }
}
