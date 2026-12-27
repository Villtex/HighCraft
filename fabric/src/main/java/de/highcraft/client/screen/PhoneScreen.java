package de.highcraft.client.screen;

import de.highcraft.client.ClientPhone;
import de.highcraft.drug.Quality;
import de.highcraft.phone.Buyer;
import de.highcraft.phone.Contact;
import de.highcraft.phone.Deal;
import de.highcraft.phone.Phone;
import de.highcraft.phone.PhonePayloads.Action;
import de.highcraft.phone.Stranger;
import de.highcraft.registry.ModItems;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * The dealer phone: prices of the villagers nearby, chats, new contacts. Everything is drawn anew each frame from {@link ClientPhone};
 * what can be tapped is noted while drawing.
 */
public class PhoneScreen extends Screen {
    private static final int W = 150, H = 222, EDGE = 6, INNER = W - 2 * EDGE;
    private static final int STATUS = 11, HEADER = 16, NAV = 20, INPUT = 18, DEAL = 38, LINE = 9;
    private static final int CASE = 0xFF17131F, RIM = 0xFFFF3EA5, GLASS = 0xFF0E0B16, BAR = 0xFF1E1830, CARD = 0xFF241D38, HOVER = 0xFF33294F,
            TEXT = 0xFFF2EEFF, DIM = 0xFF9B90B8, NEON = 0xFF46F0C0, PINK = 0xFFFF5DB4, RED = 0xFFFF6B6B, MINE = 0xFF7A2E8E, THEIRS = 0xFF2E2648;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    public enum Tab { MARKET, CHATS, ADD }

    private record Button(int x, int y, int w, int h, Runnable action) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Button> buttons = new ArrayList<>();
    private Tab tab;
    private @Nullable UUID chat;
    private EditBox input;
    private String draft = "";
    private int scroll, maxScroll, ticks, lastSent = -100;
    private int left, top;

    public PhoneScreen() {
        super(Component.translatable("phone.highcraft.title"));
        this.tab = ClientPhone.unread(minecraft) > 0 ? Tab.CHATS : Tab.MARKET;
    }

    /** The messages of this contact are on the screen right now. */
    public boolean shows(UUID contact) { return contact.equals(chat); }

    public void show(Tab tab) {
        this.tab = tab;
        this.chat = null;
        this.scroll = 0;
        input.setValue("");
        layout();
        if (tab == Tab.MARKET) ClientPhone.send(Action.Kind.MARKET, Stranger.DEALER.id, "");
    }

    public void openChat(Contact contact) {
        this.tab = Tab.CHATS;
        this.chat = contact.id();
        this.scroll = 0;
        input.setValue("");
        ClientPhone.read(contact);
        layout();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        input = new EditBox(font, left + EDGE + 5, top + H - EDGE - NAV - INPUT + 5, INNER - 30, 10, Component.translatable("phone.highcraft.write"));
        input.setBordered(false);
        input.setMaxLength(Phone.MAX_TEXT);
        input.setTextColor(TEXT);
        input.setHint(Component.translatable("phone.highcraft.write"));
        input.setValue(draft);
        input.setResponder(s -> draft = s);
        addRenderableWidget(input);
        layout();
    }

    /** The text field is only there in a chat with a player. */
    private void layout() {
        input.setVisible(canWrite());
        input.setEditable(input.isVisible());
        if (input.isVisible()) setFocused(input);
        else clearFocus();
    }

    private boolean canWrite() {
        Contact c = chat == null ? null : ClientPhone.contact(chat);
        return c != null && c.status() == Contact.Status.FRIEND && minecraft.player.chatAbilities().canSendMessages();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void tick() {
        ticks++;
        if (tab == Tab.MARKET && ticks % 40 == 0) ClientPhone.send(Action.Kind.MARKET, Stranger.DEALER.id, "");
        if (chat != null && ClientPhone.contact(chat) == null) show(Tab.CHATS); // the other one took us off the list
        if (input.isVisible() != canWrite()) layout();
    }

    private void send() {
        String text = input.getValue().strip();
        if (text.isEmpty() || !canWrite() || ticks - lastSent < 10) return; // the server takes one every 5 ticks
        ClientPhone.send(Action.Kind.SEND, chat, text);
        lastSent = ticks;
        scroll = 0;
        input.setValue("");
    }

    // ---------------- Input ----------------

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (input.isVisible() && event.isConfirmation()) {
            send();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse()) {
            for (Button b : List.copyOf(buttons)) {
                if (!b.has(event.x(), event.y())) continue;
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4f, 0.25f));
                b.action.run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int up = (int) Math.round(scrollY * 14);
        scroll = Math.clamp(scroll + (chat != null ? up : -up), 0, maxScroll); // a chat starts at the bottom
        return true;
    }

    // ---------------- Drawing ----------------

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        buttons.clear();
        int x = left + EDGE, y = top + EDGE, bottom = top + H - EDGE;
        round(g, left - 1, top - 1, W + 2, H + 2, RIM);
        round(g, left, top, W, H, CASE);
        g.fill(x, y, x + INNER, bottom, GLASS);
        status(g, x, y);
        y += STATUS;
        g.fill(x, y, x + INNER, y + HEADER, BAR);
        Contact c = chat == null ? null : ClientPhone.contact(chat);
        if (c == null) g.text(font, Component.translatable("phone.highcraft.tab." + tab.name().toLowerCase(java.util.Locale.ROOT)), x + 6, y + 4, TEXT, false);
        else chatHeader(g, c, x, y);
        y += HEADER;
        nav(g, x, bottom - NAV);
        int end = bottom - NAV - (c == null ? 0 : c.deal().isPresent() ? DEAL : INPUT);
        if (c != null && c.deal().isPresent()) deal(g, c, c.deal().get(), x, end);
        else if (c != null) inputBar(g, c, x, end);
        g.enableScissor(x, y, x + INNER, end);
        int before = buttons.size();
        int used = c != null ? messages(g, c, x, y, end) : switch (tab) {
            case MARKET -> market(g, x, y - scroll, y, end);
            case CHATS -> chats(g, x, y - scroll);
            case ADD -> players(g, x, y - scroll);
        };
        g.disableScissor();
        maxScroll = Math.max(0, used - (end - y));
        scroll = Math.min(scroll, maxScroll);
        clip(before, y, end);
        if (maxScroll > 0) {
            int size = Math.max(10, (end - y) * (end - y) / used), at = (end - y - size) * scroll / maxScroll;
            int from = c != null ? end - size - at : y + at;
            g.fill(x + INNER - 2, from, x + INNER - 1, from + size, PINK);
        }
    }

    /** Rows that are scrolled out of sight cannot be tapped. */
    private void clip(int first, int y0, int y1) {
        for (int i = buttons.size() - 1; i >= first; i--) {
            Button b = buttons.remove(i);
            int from = Math.max(b.y, y0), to = Math.min(b.y + b.h, y1);
            if (to > from) buttons.add(i, new Button(b.x, from, b.w, to - from, b.action));
        }
    }

    private static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 3, y, x + w - 3, y + h, color);
        g.fill(x + 1, y + 1, x + 3, y + h - 1, color);
        g.fill(x + w - 3, y + 1, x + w - 1, y + h - 1, color);
        g.fill(x, y + 3, x + 1, y + h - 3, color);
        g.fill(x + w - 1, y + 3, x + w, y + h - 3, color);
    }

    private boolean over(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        return g.mouseX() >= x && g.mouseX() < x + w && g.mouseY() >= y && g.mouseY() < y + h && g.containsPointInScissor(g.mouseX(), g.mouseY());
    }

    private void status(GuiGraphicsExtractor g, int x, int y) {
        g.text(font, TIME.format(Instant.now()), x + 4, y + 2, DIM, false);
        g.fill(x + INNER / 2 - 12, y + 3, x + INNER / 2 + 12, y + 6, CASE);     // camera
        for (int i = 0; i < 4; i++) g.fill(x + INNER - 32 + i * 3, y + 8 - i * 2, x + INNER - 30 + i * 3, y + 9, NEON);
        g.outline(x + INNER - 17, y + 3, 12, 6, DIM);
        g.fill(x + INNER - 15, y + 5, x + INNER - 9, y + 7, NEON);
        g.fill(x + INNER - 5, y + 5, x + INNER - 4, y + 7, DIM);
    }

    private void nav(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + INNER, y + NAV, BAR);
        int w = INNER / 3, unread = ClientPhone.unread(minecraft);
        for (Tab t : Tab.values()) {
            int bx = x + t.ordinal() * w;
            boolean on = t == tab;
            if (on) g.fill(bx + 6, y, bx + w - 6, y + 1, PINK);
            g.centeredText(font, Component.translatable("phone.highcraft.tab." + t.name().toLowerCase(java.util.Locale.ROOT)), bx + w / 2, y + 6,
                    on ? PINK : over(g, bx, y, w, NAV) ? TEXT : DIM);
            if (t == Tab.CHATS && unread > 0) badge(g, bx + w - 7, y + 2, unread);
            buttons.add(new Button(bx, y, w, NAV, () -> show(t)));
        }
    }

    private void badge(GuiGraphicsExtractor g, int x, int y, int count) {
        String s = count > 9 ? "9+" : String.valueOf(count);
        int w = font.width(s) + 3;
        g.fill(x - w / 2, y, x - w / 2 + w, y + 9, 0xFFE0245E);
        g.text(font, s, x - w / 2 + 2, y + 1, TEXT, false);
    }

    private int empty(GuiGraphicsExtractor g, String key, int x, int y) {
        int h = 12;
        for (FormattedCharSequence line : font.split(Component.translatable(key), INNER - 24)) {
            g.centeredText(font, line, x + INNER / 2, y + h, DIM);
            h += LINE + 1;
        }
        return h;
    }

    // Market

    private int market(GuiGraphicsExtractor g, int x, int y, int y0, int y1) {
        if (ClientPhone.buyers().isEmpty()) return empty(g, "phone.highcraft.no_buyers", x, y);
        int start = y;
        for (Buyer buyer : ClientPhone.buyers()) {
            String way = ClientPhone.way(minecraft, buyer.pos());
            g.text(font, font.plainSubstrByWidth(buyer.name().getString(), INNER - 16 - font.width(way)), x + 5, y + 4, NEON, false);
            g.text(font, way, x + INNER - 6 - font.width(way), y + 4, DIM, false);
            y += 15;
            for (Buyer.Offer offer : buyer.offers()) {
                boolean over = over(g, x + 3, y, INNER - 8, 18);
                g.fill(x + 3, y, x + INNER - 5, y + 18, over ? HOVER : CARD);
                ItemStack goods = offer.goods();
                g.fakeItem(goods, x + 5, y + 1);
                g.itemDecorations(font, goods, x + 5, y + 1);
                int stars = Quality.get(goods);
                if (stars > 0) g.text(font, stars + "★", x + 26, y + 5, 0xFFFFC94A, false);
                if (offer.soldOut()) {
                    Component full = Component.translatable("phone.highcraft.sold_out");
                    g.text(font, full, x + INNER - 9 - font.width(full), y + 5, RED, false);
                } else {
                    String price = String.valueOf(offer.emeralds());
                    g.text(font, price, x + INNER - 27 - font.width(price), y + 5, TEXT, false);
                    g.fakeItem(new ItemStack(Items.EMERALD), x + INNER - 24, y + 1);
                }
                if (over && g.mouseY() >= y0 && g.mouseY() < y1) g.setTooltipForNextFrame(font, goods, g.mouseX(), g.mouseY());
                y += 19;
            }
            y += 3;
        }
        return y - start;
    }

    // Chats

    private int chats(GuiGraphicsExtractor g, int x, int y) {
        List<Contact> contacts = ClientPhone.visible(minecraft);
        if (contacts.isEmpty()) return empty(g, "phone.highcraft.no_chats", x, y);
        int start = y;
        for (Contact c : contacts) {
            boolean friend = c.status() == Contact.Status.FRIEND || c.status() == Contact.Status.STRANGER;
            g.fill(x + 3, y + 1, x + INNER - 5, y + 25, friend && over(g, x + 3, y + 1, INNER - 8, 24) ? HOVER : CARD);
            face(g, c, x + 6, y + 5, 16);
            g.text(font, font.plainSubstrByWidth(ClientPhone.name(c).getString(), 72), x + 26, y + 5, c.status() == Contact.Status.STRANGER ? NEON : TEXT, false);
            Component below = switch (c.status()) {
                case INCOMING -> Component.translatable("phone.highcraft.wants_contact");
                case OUTGOING -> Component.translatable("phone.highcraft.waiting");
                default -> c.lines().isEmpty() ? Component.translatable("phone.highcraft.say_hi") : c.lines().getLast().text();
            };
            int room = c.status() == Contact.Status.INCOMING ? 62 : 86;
            String text = below.getString();
            g.text(font, font.width(text) > room ? font.plainSubstrByWidth(text, room - 6) + "…" : text, x + 26, y + 15, DIM, false);
            if (c.unread() > 0) badge(g, x + INNER - 15, y + 5, c.unread());
            switch (c.status()) {
                case INCOMING -> {
                    small(g, "✔", NEON, x + INNER - 38, y + 6, () -> ClientPhone.send(Action.Kind.ADD, c.id(), ""));
                    small(g, "✘", RED, x + INNER - 22, y + 6, () -> ClientPhone.send(Action.Kind.REMOVE, c.id(), ""));
                }
                case OUTGOING -> small(g, "✘", RED, x + INNER - 22, y + 6, () -> ClientPhone.send(Action.Kind.REMOVE, c.id(), ""));
                default -> buttons.add(new Button(x + 3, y + 1, INNER - 8, 24, () -> openChat(c)));
            }
            y += 26;
        }
        return y - start;
    }

    private void small(GuiGraphicsExtractor g, String sign, int color, int x, int y, Runnable action) {
        g.fill(x, y, x + 14, y + 14, over(g, x, y, 14, 14) ? HOVER : BAR);
        g.centeredText(font, sign, x + 7, y + 3, color);
        buttons.add(new Button(x, y, 14, 14, action));
    }

    private void face(GuiGraphicsExtractor g, Contact c, int x, int y, int size) {
        Stranger stranger = Stranger.byId(c.id());
        if (stranger != null) {
            g.fill(x, y, x + size, y + size, 0xFF0B3B30);
            g.fakeItem(new ItemStack(switch (stranger.kind) {
                case DEALER -> Items.EMERALD;
                case JUNKIE -> ModItems.EMPTY_SYRINGE.get();
                case JOBLESS -> Items.BREAD;
            }), x + (size - 16) / 2, y + (size - 16) / 2);
            return;
        }
        PlayerInfo info = minecraft.getConnection().getPlayerInfo(c.id());
        if (info != null) {
            PlayerFaceExtractor.extractRenderState(g, info.getSkin(), x, y, size);
            g.fill(x + size - 3, y + size - 3, x + size + 1, y + size + 1, NEON);     // online
        } else {
            g.fill(x, y, x + size, y + size, THEIRS);
            g.centeredText(font, c.name().isEmpty() ? "?" : c.name().substring(0, 1), x + size / 2, y + size / 2 - 4, DIM);
        }
    }

    private void chatHeader(GuiGraphicsExtractor g, Contact c, int x, int y) {
        g.text(font, "<", x + 5, y + 4, over(g, x, y, 14, HEADER) ? TEXT : PINK, false);
        buttons.add(new Button(x, y, 14, HEADER, () -> show(Tab.CHATS)));
        g.text(font, font.plainSubstrByWidth(ClientPhone.name(c).getString(), 90), x + 16, y + 4, TEXT, false);
        boolean over = over(g, x + INNER - 16, y, 16, HEADER);
        g.text(font, "✘", x + INNER - 12, y + 4, over ? RED : DIM, false);
        if (over) g.setTooltipForNextFrame(font, Component.translatable("phone.highcraft.remove"), g.mouseX(), g.mouseY());
        buttons.add(new Button(x + INNER - 16, y, 16, HEADER, () -> {
            ClientPhone.send(Action.Kind.REMOVE, c.id(), "");
            show(Tab.CHATS);
        }));
    }

    /** Newest message at the bottom. */
    private int messages(GuiGraphicsExtractor g, Contact c, int x, int y0, int y1) {
        if (c.lines().isEmpty()) return empty(g, "phone.highcraft.say_hi", x, y0);
        int y = y1 - 3 + scroll, used = 6;
        for (int i = c.lines().size() - 1; i >= 0; i--) {
            Contact.Line line = c.lines().get(i);
            List<FormattedCharSequence> rows = font.split(line.text(), INNER - 42);
            int w = rows.stream().mapToInt(font::width).max().orElse(0) + 8, h = rows.size() * LINE + 6;
            y -= h + 10;
            int bx = line.mine() ? x + INNER - 6 - w : x + 5;
            if (y < y1 && y + h + 10 > y0) {
                round(g, bx, y, w, h, line.mine() ? MINE : THEIRS);
                for (int r = 0; r < rows.size(); r++) g.text(font, rows.get(r), bx + 4, y + 4 + r * LINE, TEXT, false);
                String time = TIME.format(Instant.ofEpochMilli(line.time()));
                g.text(font, time, line.mine() ? bx + w - font.width(time) : bx, y + h + 1, 0xFF6E6488, false);
            }
            used += h + 10;
        }
        return used;
    }

    private void inputBar(GuiGraphicsExtractor g, Contact c, int x, int y) {
        g.fill(x, y, x + INNER, y + INPUT, CARD);
        if (canWrite()) {
            boolean over = over(g, x + INNER - 20, y, 20, INPUT);
            g.text(font, "➤", x + INNER - 14, y + 5, over ? TEXT : PINK, false);
            buttons.add(new Button(x + INNER - 20, y, 20, INPUT, this::send));
        } else {
            g.centeredText(font, Component.translatable(c.status() == Contact.Status.STRANGER ? "phone.highcraft.no_reply" : "phone.highcraft.chat_off"), x + INNER / 2, y + 5, DIM);
        }
    }

    /** What a stranger offers: first yes or no, then where and how long he waits. */
    private void deal(GuiGraphicsExtractor g, Contact c, Deal deal, int x, int y) {
        g.fill(x, y, x + INNER, y + DEAL, CARD);
        ItemStack emeralds = new ItemStack(Items.EMERALD, deal.emeralds());
        ItemStack give = deal.selling() ? emeralds : deal.goods(), get = deal.selling() ? deal.goods() : emeralds;
        for (int i = 0; i < 2; i++) {
            ItemStack stack = i == 0 ? give : get;
            int sx = x + 5 + i * 30;
            g.fakeItem(stack, sx, y + 2);
            g.itemDecorations(font, stack, sx, y + 2);
            if (over(g, sx, y + 2, 16, 16)) g.setTooltipForNextFrame(font, stack, g.mouseX(), g.mouseY());
        }
        g.text(font, "→", x + 24, y + 6, DIM, false);
        long seconds = Math.max(0, (deal.until() - minecraft.level.getGameTime()) / 20);
        String left = "%d:%02d".formatted(seconds / 60, seconds % 60);
        g.text(font, left, x + INNER - 6 - font.width(left), y + 6, seconds < 60 ? RED : DIM, false);
        if (deal.meet().isPresent()) {
            BlockPos pos = deal.meet().get();
            g.text(font, pos.getX() + " " + pos.getY() + " " + pos.getZ(), x + 5, y + 19, NEON, false);
            g.text(font, ClientPhone.way(minecraft, pos), x + 5, y + 28, TEXT, false);
            small(g, "✘", RED, x + INNER - 20, y + 21, () -> ClientPhone.send(Action.Kind.NO, c.id(), ""));
        } else {
            wide(g, "phone.highcraft.button.yes", NEON, x + 5, y + 21, () -> ClientPhone.send(Action.Kind.YES, c.id(), ""));
            wide(g, "phone.highcraft.button.no", RED, x + 5 + INNER / 2, y + 21, () -> ClientPhone.send(Action.Kind.NO, c.id(), ""));
        }
    }

    private void wide(GuiGraphicsExtractor g, String key, int color, int x, int y, Runnable action) {
        int w = INNER / 2 - 10;
        g.fill(x, y, x + w, y + 14, over(g, x, y, w, 14) ? HOVER : BAR);
        g.centeredText(font, Component.translatable(key), x + w / 2, y + 3, color);
        buttons.add(new Button(x, y, w, 14, action));
    }

    // Add

    private int players(GuiGraphicsExtractor g, int x, int y) {
        List<PlayerInfo> online = minecraft.getConnection().getListedOnlinePlayers().stream()
                .filter(p -> !p.getProfile().id().equals(minecraft.player.getUUID()) && !ClientPhone.ids().contains(p.getProfile().id()) && !minecraft.isBlocked(p.getProfile().id()))
                .sorted(Comparator.comparing(p -> p.getProfile().name(), String.CASE_INSENSITIVE_ORDER)).toList();
        if (online.isEmpty()) return empty(g, "phone.highcraft.nobody", x, y);
        int start = y;
        for (PlayerInfo p : online) {
            boolean over = over(g, x + 3, y + 1, INNER - 8, 20);
            g.fill(x + 3, y + 1, x + INNER - 5, y + 21, over ? HOVER : CARD);
            PlayerFaceExtractor.extractRenderState(g, p.getSkin(), x + 7, y + 5, 12);
            g.text(font, font.plainSubstrByWidth(p.getProfile().name(), 90), x + 24, y + 7, TEXT, false);
            g.text(font, "+", x + INNER - 15, y + 7, over ? TEXT : NEON, false);
            buttons.add(new Button(x + 3, y + 1, INNER - 8, 20, () -> ClientPhone.send(Action.Kind.ADD, p.getProfile().id(), "")));
            y += 22;
        }
        return y - start;
    }
}
