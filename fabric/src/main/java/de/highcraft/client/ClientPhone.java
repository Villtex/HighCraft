package de.highcraft.client;

import de.highcraft.client.screen.PhoneScreen;
import de.highcraft.phone.Buyer;
import de.highcraft.phone.Contact;
import de.highcraft.phone.Deal;
import de.highcraft.phone.PhonePayloads;
import de.highcraft.phone.Stranger;
import de.highcraft.registry.ModItems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the phone of the local player knows. The server sends it, the screen reads it. */
public final class ClientPhone {
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId();
    private static final String[] WINDS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final Map<UUID, Contact> contacts = new LinkedHashMap<>();
    private static List<Buyer> buyers = List.of();

    private ClientPhone() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(PhonePayloads.Market.TYPE, (market, ctx) -> buyers = market.buyers());
        ClientPlayNetworking.registerGlobalReceiver(PhonePayloads.Contacts.TYPE, (list, ctx) -> onContacts(ctx.client(), list));
        ClientPlayNetworking.registerGlobalReceiver(PhonePayloads.Update.TYPE, (update, ctx) -> onUpdate(ctx.client(), update));
        ClientTickEvents.END_CLIENT_TICK.register(ClientPhone::showWay);
        ClientTickEvents.END_CLIENT_TICK.register(MeetingMarker::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> {
            contacts.clear();
            buyers = List.of();
        });
    }

    private static void onContacts(Minecraft mc, PhonePayloads.Contacts list) {
        contacts.clear();
        for (Contact c : list.contacts()) contacts.put(c.id(), c);
        int unread = unread(mc);
        if (list.open()) {
            SystemToast.forceHide(mc.gui.toastManager(), TOAST);
            mc.gui.setScreen(new PhoneScreen());
        } else if (unread > 0) ring(mc, Component.translatable("phone.highcraft.title"), Component.translatable("phone.highcraft.unread", unread));
    }

    private static void onUpdate(Minecraft mc, PhonePayloads.Update update) {
        Contact c = update.contact();
        if (c.status() == Contact.Status.GONE) {
            contacts.remove(c.id());
            return;
        }
        contacts.put(c.id(), c);
        if (!update.ring() || hidden(mc, c)) return;
        if (mc.gui.screen() instanceof PhoneScreen phone && phone.shows(c.id())) {
            read(c);
            return;
        }
        ring(mc, name(c), switch (c.status()) {
            case INCOMING -> Component.translatable("phone.highcraft.wants_contact");
            case FRIEND, STRANGER -> c.unread() > 0 && !c.lines().isEmpty() ? c.lines().getLast().text() : Component.translatable("phone.highcraft.accepted");
            default -> Component.empty();
        });
    }

    /** With the phone in the hand the next meeting point stands above the hotbar. */
    private static void showWay(Minecraft mc) {
        if (mc.player == null || mc.player.tickCount % 10 != 0 || mc.gui.screen() != null
                || !mc.player.getMainHandItem().is(ModItems.DEALER_PHONE.get()) && !mc.player.getOffhandItem().is(ModItems.DEALER_PHONE.get())) return;
        contacts.values().stream().filter(c -> c.deal().flatMap(Deal::meet).isPresent())
                .min(Comparator.comparingDouble(c -> c.deal().orElseThrow().meet().orElseThrow().distToCenterSqr(mc.player.position())))
                .ifPresent(c -> mc.player.sendOverlayMessage(Component.translatable("phone.highcraft.way", name(c), way(mc, c.deal().orElseThrow().meet().orElseThrow()))));
    }

    /** "57m NE" */
    public static String way(Minecraft mc, BlockPos pos) {
        double dx = pos.getX() + 0.5 - mc.player.getX(), dz = pos.getZ() + 0.5 - mc.player.getZ();
        return Math.round(Math.sqrt(dx * dx + dz * dz)) + "m " + WINDS[Math.floorMod(Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8)];
    }

    private static void ring(Minecraft mc, Component title, Component text) {
        // only the newest one, and none in front of the open phone
        if (!(mc.gui.screen() instanceof PhoneScreen)) SystemToast.addOrUpdate(mc.gui.toastManager(), TOAST, title, text);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT, 1.6f, 0.5f));
    }

    /** Players blocked in the social menu, and everybody when the account may not read messages of players. */
    private static boolean hidden(Minecraft mc, Contact c) {
        return c.status() != Contact.Status.STRANGER && (mc.isBlocked(c.id()) || mc.player != null && !mc.player.chatAbilities().canReceivePlayerMessages());
    }

    /** Requests first, then whoever wrote last. */
    public static List<Contact> visible(Minecraft mc) {
        return contacts.values().stream().filter(c -> !hidden(mc, c)).sorted((a, b) -> {
            boolean askA = a.status() == Contact.Status.INCOMING, askB = b.status() == Contact.Status.INCOMING;
            return askA != askB ? (askA ? -1 : 1) : Long.compare(last(b), last(a));
        }).toList();
    }

    private static long last(Contact c) { return c.lines().isEmpty() ? 0 : c.lines().getLast().time(); }

    /** Unread messages and open requests. */
    public static int unread(Minecraft mc) {
        return visible(mc).stream().mapToInt(c -> c.unread() + (c.status() == Contact.Status.INCOMING ? 1 : 0)).sum();
    }

    public static @Nullable Contact contact(UUID id) { return contacts.get(id); }

    public static Collection<UUID> ids() { return contacts.keySet(); }

    public static List<Buyer> buyers() { return buyers; }

    public static Component name(Contact c) {
        Stranger stranger = Stranger.byId(c.id());
        return stranger != null ? stranger.displayName() : Component.literal(c.name());
    }

    public static void read(Contact c) {
        if (c.unread() == 0) return;
        contacts.put(c.id(), new Contact(c.id(), c.name(), c.status(), 0, c.lines(), c.deal()));
        send(PhonePayloads.Action.Kind.READ, c.id(), "");
    }

    public static void send(PhonePayloads.Action.Kind kind, UUID target, String text) {
        ClientPlayNetworking.send(new PhonePayloads.Action(kind, target, text));
    }
}
