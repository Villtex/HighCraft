package de.highcraft.phone;

import de.highcraft.drug.Strain;
import de.highcraft.config.HighCraftConfig;
import de.highcraft.phone.PhoneData.Talk;
import de.highcraft.registry.ModItems;
import de.highcraft.villager.QualityOffers;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** The server side of the dealer phone: prices nearby, contacts, messages between players and now and then one from a stranger ({@link Deals}). */
public final class Phone {
    public static final int MAX_TEXT = 120;
    /** How far the phone finds villagers, in blocks. */
    private static final int RANGE = 96;
    private static final int MAX_BUYERS = 16;
    private static final int MAX_CONTACTS = 50;
    /** Least time between two messages or requests of a player. */
    private static final int COOLDOWN = 5;
    /** Once a minute a dealer thinks about writing: on average every 15 minutes. */
    private static final int TEXT_INTERVAL = 1200, DEALER_CHANCE = 15, DEALER_TEXTS = 5;
    /** The same for somebody who wants to meet: every 8 minutes. */
    private static final int DEAL_CHANCE = 8;

    private static final Map<UUID, Integer> lastWrite = new HashMap<>();

    private Phone() {}

    public static void register() {
        PhonePayloads.register();
        ServerPlayNetworking.registerGlobalReceiver(PhonePayloads.Action.TYPE, (action, ctx) -> handle(ctx.player(), action));
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
            ServerPlayer player = listener.player;
            PhoneData.get(server).rename(player.getUUID(), player.getPlainTextName());
            if (hasPhone(player)) sendContacts(player, false);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> lastWrite.remove(listener.player.getUUID()));
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            for (ServerPlayer player : level.players()) {
                if (player.tickCount % 20 == 0) Deals.tick(player);
                if (player.tickCount % TEXT_INTERVAL != 0) continue;
                if (level.getRandom().nextInt(DEALER_CHANCE) == 0) dealerWrites(player);
                if (level.getRandom().nextInt(DEAL_CHANCE) == 0) somebodyWrites(player, level.getRandom());
            }
        });
    }

    /** In the inventory or in a fanny pack in it. */
    public static boolean hasPhone(Player player) {
        return player.getInventory().contains(Phone::isPhone);
    }

    private static boolean isPhone(ItemStack stack) {
        if (stack.is(ModItems.DEALER_PHONE.get())) return true;
        if (!stack.is(ModItems.FANNY_PACK.get())) return false;
        return stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().anyMatch(s -> s.is(ModItems.DEALER_PHONE.get()));
    }

    public static void open(ServerPlayer player) {
        send(player, new PhonePayloads.Market(buyers(player)));
        sendContacts(player, true);
    }

    /** Everything comes from the client: nothing here is taken for granted. */
    public static void handle(ServerPlayer player, PhonePayloads.Action action) {
        if (!hasPhone(player) || player.isSpectator()) return;
        PhoneData data = PhoneData.get(player.level().getServer());
        UUID me = player.getUUID();
        Talk talk = action.target().equals(me) ? null : data.find(me, action.target());
        switch (action.kind()) {
            case MARKET -> send(player, new PhonePayloads.Market(buyers(player)));
            case ADD -> add(player, data, talk, action.target());
            case REMOVE -> {
                if (talk != null) remove(player, data, talk);
            }
            case READ -> {
                if (talk == null || talk.unread(me) == 0) return;
                talk.read(me);
                data.setDirty();
            }
            case YES, NO -> {
                Stranger stranger = Stranger.byId(action.target());
                if (talk != null && stranger != null) Deals.answer(player, data, talk, stranger, action.kind() == PhonePayloads.Action.Kind.YES);
            }
            case SEND -> {
                if (!HighCraftConfig.PHONE_MESSAGES.get() || talk == null || talk.state != Talk.State.FRIENDS || Stranger.byId(action.target()) != null) return;
                String text = StringUtil.filterText(action.text()).strip();
                if (text.isEmpty() || !mayWrite(player)) return;
                write(player.level().getServer(), data, talk, me, Component.literal(text));
            }
        }
    }

    private static void add(ServerPlayer player, PhoneData data, Talk talk, UUID target) {
        UUID me = player.getUUID();
        MinecraftServer server = player.level().getServer();
        if (talk != null && talk.withdrawn && talk.second.equals(me)) { // the other one does not want it any more: ask anew
            data.remove(talk);
            talk = null;
        }
        if (talk == null) {
            ServerPlayer other = server.getPlayerList().getPlayer(target);
            if (!HighCraftConfig.PHONE_MESSAGES.get() || other == null || other == player || data.of(me).size() >= MAX_CONTACTS || !mayWrite(player)) return;
            talk = data.add(new Talk(me, target, Talk.State.REQUEST));
            update(server, data, talk, target, true);
        } else if (talk.state != Talk.State.FRIENDS && talk.second.equals(me)) { // was asked, now or some time ago
            talk.state = Talk.State.FRIENDS;
            update(server, data, talk, target, true);
        } else {
            talk.withdrawn = false;
        }
        data.setDirty();
        update(server, data, talk, me, false);
    }

    private static void remove(ServerPlayer player, PhoneData data, Talk talk) {
        UUID me = player.getUUID(), other = talk.other(me);
        MinecraftServer server = player.level().getServer();
        boolean asked = talk.first.equals(me);
        if (talk.state == Talk.State.REQUEST && !asked) {
            talk.state = Talk.State.DECLINED;
            data.setDirty();
        } else if (talk.state == Talk.State.DECLINED) {
            if (asked) talk.withdrawn = true;
            data.setDirty();
        } else {
            data.remove(talk);
            gone(server, data, other, me);
        }
        gone(server, data, me, other);
    }

    private static void somebodyWrites(ServerPlayer player, RandomSource random) {
        Stranger.Kind kind = Stranger.Kind.values()[random.nextInt(Stranger.Kind.values().length)];
        Deals.propose(player, kind, kind == Stranger.Kind.JUNKIE && random.nextDouble() < HighCraftConfig.JUNKIE_ROBBERY_CHANCE.get());
    }

    static void write(MinecraftServer server, PhoneData data, Talk talk, UUID from, Component text) {
        talk.write(from, text);
        data.setDirty();
        update(server, data, talk, talk.other(from), true);
        update(server, data, talk, from, false);
    }

    private static boolean mayWrite(ServerPlayer player) {
        int now = player.level().getServer().getTickCount();
        Integer last = lastWrite.get(player.getUUID());
        if (last != null && now - last >= 0 && now - last < COOLDOWN) return false;
        lastWrite.put(player.getUUID(), now);
        return true;
    }

    // ---------------- Villagers ----------------

    private static List<Villager> traders(ServerPlayer player) {
        return player.level().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(RANGE), v -> v.isAlive() && QualityOffers.isTrader(v)).stream()
                .sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(MAX_BUYERS).toList();
    }

    public static List<Buyer> buyers(ServerPlayer player) {
        return traders(player).stream().map(v -> new Buyer(v.getDisplayName(), v.blockPosition(), offers(v, player).stream()
                .map(o -> new Buyer.Offer(o.getCostA(), o.getResult().getCount(), o.isOutOfStock())).toList())).filter(b -> !b.offers().isEmpty()).toList();
    }

    /** What he buys, with the better prices for good quality and for the strains the customer has. */
    private static List<MerchantOffer> offers(Villager villager, ServerPlayer customer) {
        QualityOffers.refresh(villager, customer);
        return villager.getOffers().stream().filter(QualityOffers::buysAnything).toList();
    }

    /** A dealer nearby asks for something he really buys. Nobody near, no message. */
    public static boolean dealerWrites(ServerPlayer player) {
        if (!HighCraftConfig.DEALER_MESSAGES.get() || !hasPhone(player)) return false;
        List<MerchantOffer> wanted = traders(player).stream().flatMap(v -> offers(v, player).stream()).filter(o -> !o.isOutOfStock()).toList();
        if (wanted.isEmpty()) return false;
        RandomSource random = player.getRandom();
        MerchantOffer offer = wanted.get(random.nextInt(wanted.size()));
        ItemStack goods = offer.getCostA();
        PhoneData data = PhoneData.get(player.level().getServer());
        write(player.level().getServer(), data, data.talk(Stranger.DEALER, player.getUUID()), Stranger.DEALER.id, Component.translatable("phone.highcraft.dealer." + random.nextInt(DEALER_TEXTS),
                goods.getCount(), Strain.nameWithStrain(goods), offer.getResult().getCount()));
        return true;
    }

    // ---------------- To the clients ----------------

    private static Contact view(PhoneData data, Talk talk, UUID player, Contact.Status status) {
        UUID other = talk.other(player);
        return new Contact(other, Stranger.byId(other) != null ? "" : data.name(other), status, talk.unread(player),
                talk.messages.stream().map(m -> new Contact.Line(m.from().equals(player), m.text(), m.time())).toList(), Optional.ofNullable(talk.deal));
    }

    public static List<Contact> contacts(MinecraftServer server, UUID player) {
        PhoneData data = PhoneData.get(server);
        return data.of(player).stream().flatMap(t -> t.status(player).map(s -> view(data, t, player, s)).stream()).toList();
    }

    private static void sendContacts(ServerPlayer player, boolean open) {
        send(player, new PhonePayloads.Contacts(contacts(player.level().getServer(), player.getUUID()), open));
    }

    /** Changed without a new message. */
    static void changed(MinecraftServer server, PhoneData data, Talk talk, UUID player) {
        data.setDirty();
        update(server, data, talk, player, false);
    }

    private static void update(MinecraftServer server, PhoneData data, Talk talk, UUID to, boolean ring) {
        ServerPlayer player = server.getPlayerList().getPlayer(to);
        if (player != null) talk.status(to).ifPresent(s -> send(player, new PhonePayloads.Update(view(data, talk, to, s), ring && hasPhone(player))));
    }

    private static void gone(MinecraftServer server, PhoneData data, UUID to, UUID who) {
        ServerPlayer player = server.getPlayerList().getPlayer(to);
        if (player != null) send(player, new PhonePayloads.Update(new Contact(who, "", Contact.Status.GONE, 0, List.of(), Optional.empty()), false));
    }

    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
    }
}
