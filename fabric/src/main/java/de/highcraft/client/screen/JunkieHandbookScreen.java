package de.highcraft.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import de.highcraft.HighCraft;
import de.highcraft.client.JunkieBook;
import de.highcraft.drug.DrugDose;
import de.highcraft.item.DrugItem;
import de.highcraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The junkie's handbook. First two pages: all topics as tiles. Then the topics, each one spread if it fits. Last: everything there is as pictures, with a
 * search field. Bookmarks on the left lead to the sections, those on the right to the topics of the open one; a click on an item of the mod opens the
 * page that tells where it comes from.
 * Everything is drawn in the coordinates of the book, whose corner is 0/0; {@link #scale} makes it smaller where the window is too small.
 */
public class JunkieHandbookScreen extends Screen {
    private static final Identifier BOOK = HighCraft.id("textures/gui/junkie_handbook.png");
    private static final int W = 376, H = 220, TAB = 22, TAB_STEP = 24, PAGE_W = 160, PAGE_H = 184, LEFT = 14, RIGHT = 202, TOP = 13, NAV = 201, LINE = 10, CELL = 17;
    private static final int INK = 0xFF33241A, FAINT = 0xFF7F6748, FRAME = 0xFFB08C56, FIELD = 0x38FFFFFF, OVER = 0x60FFFFFF, RED = 0xFFB3261E, PALE = 0x30804020,
            PAPER = 0xFFF6E27A, PAPER_EDGE = 0xFFD9BE4C, PEN = 0xFF27407C, HOME_COLOR = 0xFF6B5048;

    /** What was open last, for the next time. */
    private static int spread;

    private interface Piece {
        int height();
        void draw(GuiGraphicsExtractor g, int x, int y);
    }
    private record Placed(int y, Piece piece) {}
    private record Spot(int x, int y, int w, int h, Runnable action) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }
    /** A chapter and the spread it starts on. */
    private record Topic(JunkieBook.Section section, JunkieBook.Chapter chapter, int spread) {}

    private final JunkieBook book = JunkieBook.load();
    private final List<List<Placed>> pages = new ArrayList<>();
    private final List<Topic> topics = new ArrayList<>();
    /** Where an item is explained: page number. */
    private final Map<Item, Integer> where = new LinkedHashMap<>();
    private final List<Spot> spots = new ArrayList<>();
    private EditBox search;
    private String query = "";
    private int fill, accent;
    /** While laying out a topic: its first page, and how many page breaks there were in its text. */
    private int topicPage, planned;
    private float left, top, scale;
    private double mx, my;
    private Runnable tooltip = () -> {};

    public JunkieHandbookScreen() { super(Component.translatable("item.highcraft.junkie_handbook")); }

    @Override
    public boolean isPauseScreen() { return false; }

    public int spreads() { return pages.size() / 2; }

    /** Opens the two pages with this number, as far as there are any. */
    public void open(int number) {
        spread = Math.clamp(number, 0, spreads() - 1);
        search.setVisible(spread == spreads() - 1);
        if (search.isVisible()) setFocused(search);
        else clearFocus();
    }

    /** Opens the page that explains an item; false if there is none. */
    public boolean find(Item item) {
        Integer page = where.get(item);
        if (page != null) open(page / 2);
        return page != null;
    }

    /** Types into the search field; how many items are left. */
    public int search(String text) {
        open(spreads() - 1);
        search.setValue(text);
        return found().size();
    }

    private List<Item> found() {
        String q = query.strip().toLowerCase(Locale.ROOT);
        return where.keySet().stream().filter(i -> name(new ItemStack(i)).getString().toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    // ---------------- Layout ----------------

    @Override
    protected void init() {
        scale = Math.min(1f, Math.min(width / (float) (W + 2 * TAB + 4), height / (float) (H + 4)));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
        search = new EditBox(font, Math.round(left + (LEFT + 20) * scale), Math.round(top + (TOP + 25) * scale), Math.round((PAGE_W - 24) * scale), 10, Component.translatable("junkie.highcraft.search"));
        search.setBordered(false);
        search.setTextShadow(false);
        search.setTextColor(INK);
        search.setHint(Component.translatable("junkie.highcraft.search").withColor(FAINT));
        search.setMaxLength(30);
        search.setValue(query);
        search.setResponder(s -> query = s);
        addRenderableWidget(search);

        pages.clear();
        topics.clear();
        where.clear();
        newPage();
        add(new Tiles(book.sections().subList(0, 2), true));
        newPage();
        add(new Tiles(book.sections().subList(2, book.sections().size()), false));
        for (JunkieBook.Section section : book.sections()) {
            for (JunkieBook.Chapter chapter : section.chapters()) {
                newSpread();
                accent = section.color();
                topicPage = pages.size() - 1;
                planned = 0;
                topics.add(new Topic(section, chapter, pages.size() / 2));
                add(new Heading(chapter.title(), chapter.line(), chapter.icon(), accent));
                for (JunkieBook.Block block : chapter.blocks()) add(block);
            }
        }
        newSpread();
        add(new Everything(0));
        newPage();
        add(new Everything(1));
        open(spread);
    }

    private void newPage() {
        pages.add(new ArrayList<>());
        fill = 0;
    }

    /** Topics start on the left. */
    private void newSpread() {
        newPage();
        if (pages.size() % 2 == 0) newPage();
    }

    private void add(Piece piece) {
        if (fill + piece.height() > PAGE_H && fill > 0) {
            // a heading goes along with what it belongs to
            Placed last = pages.getLast().getLast();
            boolean along = last.piece() instanceof Lines lines && lines.heading && last.y() > 0;
            if (along) pages.getLast().removeLast();
            newPage();
            if (along) place(last.piece());
        }
        place(piece);
    }

    private void place(Piece piece) {
        pages.getLast().add(new Placed(fill, piece));
        fill += piece.height();
    }

    /** How many spreads each topic takes, to keep an eye on it. */
    public Map<String, Integer> lengths() {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < topics.size(); i++)
            out.put(Component.translatable(topics.get(i).chapter().title()).getString(), (i + 1 < topics.size() ? topics.get(i + 1).spread() : spreads() - 1) - topics.get(i).spread());
        return out;
    }

    private void add(JunkieBook.Block block) {
        // planned page: nothing to do when the text has already run over to it
        if (!(block instanceof JunkieBook.NextPage) && planned > pages.size() - 1 - topicPage) newPage();
        switch (block) {
            case JunkieBook.NextPage ignored -> planned++;
            case JunkieBook.Text t -> {
                Component text = Component.translatable(t.key());
                add(switch (t.kind()) {
                    case HEADING -> new Lines(text, accent, 0, 2, fill > 0 ? 3 : 0, true);
                    case FACT -> new Fact(text, accent);
                    case NOTE -> new Note(text);
                    case TEXT -> new Lines(text, INK, 0, 4, 0, false);
                });
            }
            case JunkieBook.Entry e -> {
                add(new Found(e.item(), Component.translatable(e.key())));
                where.put(e.item().getItem(), pages.size() - 1);
            }
            case JunkieBook.Recipe r -> {
                if (r.cells().size() <= 3 && r.width() == 3) add(new Making(r));
                else if (pages.getLast().isEmpty() || !(pages.getLast().getLast().piece() instanceof Grids open) || !open.takes(r)) add(new Grids(r));
                if (HighCraft.MODID.equals(BuiltInRegistries.ITEM.getKey(r.result().getItem()).getNamespace())) where.putIfAbsent(r.result().getItem(), pages.size() - 1);
            }
            case JunkieBook.Dose d -> add(new Effects(d.item()));
        }
    }

    private static Component name(ItemStack stack) { return stack.getItemName(); }

    // ---------------- Pieces of a page ----------------

    /** Top of a topic: big picture, title, a line below it. */
    private final class Heading implements Piece {
        private final Component title, line;
        private final ItemStack icon;
        private final int color;

        Heading(String title, String line, ItemStack icon, int color) {
            this.title = Component.translatable(title);
            this.line = Component.translatable(line);
            this.icon = icon;
            this.color = color;
        }

        @Override public int height() { return 38; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            big(g, icon, x, y - 3, 2f);
            text(g, title, x + 38, y + 2, color, 1.5f);
            g.text(font, line, x + 38, y + 17, FAINT, false);
            g.fill(x, y + 31, x + PAGE_W, y + 33, color);
        }
    }

    private final class Lines implements Piece {
        private final List<FormattedCharSequence> lines;
        private final int color, indent, below, above;
        private final boolean heading;

        Lines(Component text, int color, int indent, int below, int above, boolean heading) {
            this.heading = heading;
            this.lines = font.split(text, PAGE_W - indent);
            this.color = color;
            this.indent = indent;
            this.below = below;
            this.above = above;
        }

        @Override public int height() { return above + lines.size() * LINE + below; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), x + indent, y + above + i * LINE, color, false);
        }
    }

    /** One fact with a dot in the colour of the section. */
    private final class Fact implements Piece {
        private final Lines lines;
        private final int color;

        Fact(Component text, int color) {
            this.lines = new Lines(text, INK, 9, 2, 0, false);
            this.color = color;
        }

        @Override public int height() { return lines.height(); }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            g.fill(x + 2, y + 2, x + 5, y + 5, color);
            lines.draw(g, x, y);
        }
    }

    /** A yellow note, stuck on a bit crooked: what the junkie has to say. */
    private final class Note implements Piece {
        private static final int INSET = 6;
        private final List<FormattedCharSequence> lines;

        Note(Component text) { this.lines = font.split(text, PAGE_W - 2 * INSET - 14); }

        @Override public int height() { return lines.size() * LINE + 24; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            int w = PAGE_W - 2 * INSET, h = lines.size() * LINE + 11;
            g.pose().pushMatrix();
            g.pose().translate(x + INSET, y + 8);
            g.pose().rotate((x + y) % 2 == 0 ? 0.014f : -0.014f);
            g.fill(2, 2, w + 2, h + 2, 0x30000000);
            g.fill(0, 0, w, h, PAPER);
            g.fill(0, h - 2, w, h, PAPER_EDGE);
            g.fill(w / 2 - 14, -4, w / 2 + 14, 4, 0xB0E8E4DA);                  // tape
            for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), 7, 6 + i * LINE, PEN, false);
            g.pose().popMatrix();
        }
    }

    /** Something that is found: picture, name, where. */
    private final class Found implements Piece {
        private final ItemStack item;
        private final List<FormattedCharSequence> lines;

        Found(ItemStack item, Component text) {
            this.item = item;
            this.lines = font.split(text, PAGE_W - 22);
        }

        @Override public int height() { return LINE + lines.size() * LINE + 3; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            slot(g, List.of(item), x + 1, y + 1, null);
            g.text(font, name(item), x + 22, y, INK, false);
            for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), x + 22, y + LINE + i * LINE, FAINT, false);
        }
    }

    /** A line of the cookbook: result, name, up to three ingredients, and where it is made. */
    private final class Making implements Piece {
        private final JunkieBook.Recipe recipe;

        Making(JunkieBook.Recipe recipe) { this.recipe = recipe; }

        @Override public int height() { return 21; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            g.fill(x, y, x + PAGE_W, y + 19, FIELD);
            slot(g, List.of(recipe.result()), x + 2, y + 2, null);
            int cells = recipe.cells().size(), from = x + PAGE_W - 22 - cells * CELL;
            fitted(g, name(recipe.result()), x + 22, y, from - x - 25, 19);
            for (int i = 0; i < cells; i++) slot(g, recipe.cells().get(i), from + i * CELL, y + 2, null);
            g.fill(x + PAGE_W - 20, y, x + PAGE_W, y + 19, PALE);
            String time = recipe.time() > 0 ? Component.translatable("junkie.highcraft.seconds", recipe.time() / 20).getString().replace(" ", "") : null;
            slot(g, List.of(recipe.station()), x + PAGE_W - 18, y + 2, time);
        }
    }

    /** One or two patterns of the crafting table side by side. */
    private final class Grids implements Piece {
        private static final int CARD = 78;
        private final List<JunkieBook.Recipe> recipes = new ArrayList<>();

        Grids(JunkieBook.Recipe first) { recipes.add(first); }

        private static int rows(JunkieBook.Recipe r) { return (r.cells().size() + r.width() - 1) / r.width(); }

        /** Room for a second one of the same height. */
        boolean takes(JunkieBook.Recipe r) {
            if (recipes.size() > 1 || rows(r) > rows(recipes.getFirst())) return false;
            return recipes.add(r);
        }

        @Override public int height() { return 13 + rows(recipes.getFirst()) * CELL + 5; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            for (int n = 0; n < recipes.size(); n++) {
                JunkieBook.Recipe r = recipes.get(n);
                int cx = x + n * (PAGE_W - CARD), h = height() - 3;
                g.fill(cx, y, cx + CARD, y + h, FIELD);
                fitted(g, name(r.result()), cx + 3, y, CARD - 5, 12);
                int gy = y + 13, gh = rows(r) * CELL, shift = (3 - r.width()) * CELL / 2;
                for (int i = 0; i < r.cells().size(); i++) slot(g, r.cells().get(i), cx + 2 + shift + i % r.width() * CELL, gy + i / r.width() * CELL, null);
                g.text(font, "›", cx + 54, gy + gh / 2 - 5, FAINT, false);
                slot(g, List.of(r.result()), cx + 60, gy + gh / 2 - 8, null);
            }
        }
    }

    /** What a drug does, read from the item: symbols with their time, and red dots for how fast it hooks. */
    private final class Effects implements Piece {
        private static final float[] DOTS = {0.1f, 3, 7, 15, 25};
        private final ItemStack stack;
        private final DrugDose dose;
        private final float hook;

        Effects(ItemStack stack) {
            if (!(stack.getItem() instanceof DrugItem drug)) throw new IllegalArgumentException(stack + " is not a drug");
            this.stack = stack;
            this.dose = drug.dose();
            this.hook = Math.round(dose.addiction() * dose.type().addictiveness() * 10) / 10f;
        }

        private static String time(DrugDose.Entry e) { return "%d:%02d".formatted(e.duration() / 1200, e.duration() / 20 % 60); }

        private List<Component> details() {
            List<Component> out = new ArrayList<>(List.of(name(stack)));
            for (DrugDose.Entry e : dose.effects()) {
                MutableComponent line = e.effect().value().getDisplayName().copy();
                if (e.amplifier() > 0) line.append(" ").append(Component.translatable("enchantment.level." + (e.amplifier() + 1)));
                out.add(line.append(" " + time(e)).withStyle(ChatFormatting.DARK_AQUA));
            }
            out.add(Component.translatable("junkie.highcraft.intoxication", Math.round(dose.intoxication())).withStyle(ChatFormatting.GRAY));
            out.add(Component.translatable("junkie.highcraft.addictive", hook).withStyle(ChatFormatting.RED));
            return out;
        }

        @Override public int height() { return 27; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            g.fill(x, y, x + PAGE_W, y + 24, PALE);
            slot(g, List.of(stack), x + 4, y + 4, null);
            fitted(g, name(stack), x + 25, y + 1, 92, 11);
            for (int i = 0; i < DOTS.length; i++) {
                int dx = x + PAGE_W - 36 + i * 7;
                g.fill(dx, y + 4, dx + 5, y + 9, hook >= DOTS[i] ? RED : 0x40804020);
            }
            int at = x + 25;
            for (DrugDose.Entry e : dose.effects()) {
                g.blitSprite(GuiPipeline.TEXTURED, Hud.getMobEffectSprite(e.effect()), at, y + 13, 9, 9);
                g.text(font, time(e), at + 11, y + 14, INK, false);
                at += 16 + font.width(time(e));
            }
            if (!inside(x + 22, y, PAGE_W - 22, 24)) return;
            hint(() -> g.setComponentTooltipForNextFrame(font, details(), g.mouseX(), g.mouseY()));
        }
    }

    /** Start: the topics of some sections as tiles. */
    private final class Tiles implements Piece {
        private static final int TILE = 78;
        private final List<JunkieBook.Section> sections;
        private final boolean title;

        Tiles(List<JunkieBook.Section> sections, boolean title) { this.sections = sections; this.title = title; }

        @Override public int height() { return PAGE_H; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            if (title) {
                text(g, JunkieHandbookScreen.this.title, x, y + 1, HOME_COLOR, 1.5f);
                g.text(font, Component.translatable("junkie.highcraft.by"), x, y + 17, FAINT, false);
                y += 34;
            }
            for (JunkieBook.Section section : sections) {
                g.text(font, Component.translatable(section.title()), x, y, section.color(), false);
                g.fill(x, y + 9, x + PAGE_W, y + 10, section.color());
                y += 13;
                for (int i = 0; i < section.chapters().size(); i++) {
                    JunkieBook.Chapter chapter = section.chapters().get(i);
                    int tx = x + i % 2 * (PAGE_W - TILE), ty = y + i / 2 * 20;
                    boolean over = button(tx, ty, TILE, 18, () -> open(start(chapter)));
                    g.fill(tx, ty, tx + TILE, ty + 18, over ? OVER : FIELD);
                    g.fill(tx, ty, tx + 2, ty + 18, section.color());
                    g.fakeItem(chapter.icon(), tx + 3, ty + 1);
                    fitted(g, Component.translatable(chapter.title()), tx + 21, ty, TILE - 22, 18);
                }
                y += (section.chapters().size() + 1) / 2 * 20 + 3;
            }
        }
    }

    /** Half of the last spread: all items, or what the search leaves of them. */
    private final class Everything implements Piece {
        private static final int COLUMNS = 8, STEP = 20, ROWS_LEFT = 7, ROWS_RIGHT = 9;
        private final int half;

        Everything(int half) { this.half = half; }

        @Override public int height() { return PAGE_H; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            List<Item> items = found();
            if (half == 0) {
                text(g, Component.translatable("junkie.highcraft.index"), x, y + 1, HOME_COLOR, 1.5f);
                g.fill(x, y + 20, x + PAGE_W, y + 36, FIELD);
                g.outline(x, y + 20, PAGE_W, 16, FRAME);
                g.fakeItem(new ItemStack(Items.SPYGLASS), x + 1, y + 20);
                if (items.isEmpty()) g.text(font, Component.translatable("junkie.highcraft.nothing"), x + 2, y + 44, FAINT, false);
                y += 42;
            }
            int first = half == 0 ? 0 : COLUMNS * ROWS_LEFT, last = Math.min(items.size(), half == 0 ? first + COLUMNS * ROWS_LEFT : first + COLUMNS * ROWS_RIGHT);
            for (int i = first; i < last; i++) slot(g, List.of(new ItemStack(items.get(i))), x + 2 + (i - first) % COLUMNS * STEP, y + 1 + (i - first) / COLUMNS * STEP, null);
        }
    }

    // ---------------- Drawing ----------------

    private int start(JunkieBook.Chapter chapter) { return topics.stream().filter(t -> t.chapter() == chapter).findFirst().orElseThrow().spread(); }

    /** The topic that is open, null on the first and the last pages. */
    private Topic topic() {
        if (spread == spreads() - 1) return null;
        return topics.reversed().stream().filter(t -> t.spread() <= spread).findFirst().orElse(null);
    }

    private boolean inside(int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    /** Notes an area that can be clicked; whether the mouse is over it. */
    private boolean button(int x, int y, int w, int h, Runnable action) {
        spots.add(new Spot(x, y, w, h, action));
        return inside(x, y, w, h);
    }

    /** Tooltips are drawn at the end, in the coordinates of the window. */
    private void hint(Runnable tooltip) { this.tooltip = tooltip; }

    private void text(GuiGraphicsExtractor g, Component text, float x, float y, int color, float size) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size, size);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** A name in the middle of a box: in one line, in two, or smaller. */
    private void fitted(GuiGraphicsExtractor g, Component text, int x, int y, int w, int h) {
        float size = 1f;
        List<FormattedCharSequence> lines = font.split(text, w);
        // a single word that is too long is broken up by split, which looks bad: smaller then
        while (size > 0.5f && (lines.size() * 9 * size > h + 1 || lines.size() > text.getString().split(" ").length)) {
            size -= 0.125f;
            lines = font.split(text, (int) (w / size));
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y + (h - lines.size() * 9 * size) / 2 + 0.5f);
        g.pose().scale(size, size);
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), 0, i * 9, INK, false);
        g.pose().popMatrix();
    }

    private void big(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float size) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size, size);
        g.fakeItem(stack, 0, 0);
        g.pose().popMatrix();
    }

    /** One item in a frame, several take turns. Empty: a gap in the pattern. */
    private void slot(GuiGraphicsExtractor g, List<ItemStack> options, int x, int y, String label) {
        g.fill(x, y, x + CELL - 1, y + CELL - 1, FIELD);
        g.outline(x - 1, y - 1, CELL + 1, CELL + 1, FRAME);
        if (options.isEmpty()) return;
        ItemStack stack = options.get((int) (Util.getMillis() / 1000 % options.size()));
        boolean over = where.containsKey(stack.getItem()) ? button(x, y, CELL - 1, CELL - 1, () -> find(stack.getItem())) : inside(x, y, CELL - 1, CELL - 1);
        if (over) g.fill(x, y, x + CELL - 1, y + CELL - 1, OVER);
        g.fakeItem(stack, x, y);
        if (label == null) g.itemDecorations(font, stack, x, y);
        else {
            g.nextStratum();
            g.fill(x, y + 10, x + CELL - 1, y + CELL - 1, 0xD0241A14);
            text(g, Component.literal(label), x + (CELL - 1 - font.width(label) * 0.625f) / 2 + 0.3f, y + 10.8f, 0xFFFFF3D8, 0.625f);
        }
        if (over) hint(() -> g.setTooltipForNextFrame(font, stack, g.mouseX(), g.mouseY()));
    }

    /** A ribbon that sticks out of the book. */
    private void tab(GuiGraphicsExtractor g, boolean onLeft, int row, ItemStack icon, Component name, int color, boolean open, Runnable action) {
        int w = open ? TAB : TAB - 4, x = onLeft ? -w : W, y = 10 + row * TAB_STEP;
        boolean over = button(x, y, w, 20, action);
        g.fill(x, y, x + w, y + 20, 0xFF2A2020);
        g.fill(onLeft ? x + 1 : x, y + 1, onLeft ? x + w : x + w - 1, y + 19, color);
        if (over || open) g.fill(onLeft ? x + 1 : x, y + 1, onLeft ? x + w : x + w - 1, y + 19, 0x40FFFFFF);
        g.fakeItem(icon, onLeft ? x + 2 : x + w - 18, y + 2);
        if (over) hint(() -> g.setTooltipForNextFrame(font, name, g.mouseX(), g.mouseY()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        spots.clear();
        tooltip = () -> {};
        mx = (g.mouseX() - left) / scale;
        my = (g.mouseY() - top) / scale;
        g.pose().pushMatrix();
        g.pose().translate(left, top);
        g.pose().scale(scale, scale);
        Topic topic = topic();
        tab(g, true, 0, new ItemStack(ModItems.JUNKIE_HANDBOOK.get()), Component.translatable("junkie.highcraft.contents"), HOME_COLOR, spread == 0, () -> open(0));
        for (int i = 0; i < book.sections().size(); i++) {
            JunkieBook.Section s = book.sections().get(i);
            tab(g, true, i + 1, s.icon(), Component.translatable(s.title()), s.color(), topic != null && topic.section() == s, () -> open(start(s.chapters().getFirst())));
        }
        tab(g, true, book.sections().size() + 1, new ItemStack(Items.SPYGLASS), Component.translatable("junkie.highcraft.index"), HOME_COLOR, spread == spreads() - 1, () -> open(spreads() - 1));
        if (topic != null) {
            List<JunkieBook.Chapter> chapters = topic.section().chapters();
            for (int i = 0; i < chapters.size(); i++) {
                JunkieBook.Chapter c = chapters.get(i);
                tab(g, false, i, c.icon(), Component.translatable(c.title()), topic.section().color(), topic.chapter() == c, () -> open(start(c)));
            }
        }
        g.blit(GuiPipeline.TEXTURED, BOOK, 0, 0, 0, 0, W, H, 512, 256);
        page(g, spread * 2, LEFT);
        page(g, spread * 2 + 1, RIGHT);
        if (spread > 0) arrow(g, "◀", LEFT, () -> open(spread - 1));
        if (spread < spreads() - 1) arrow(g, "▶", RIGHT + PAGE_W - 20, () -> open(spread + 1));
        String number = String.valueOf(spread * 2 + 1);
        g.text(font, number, LEFT + PAGE_W - font.width(number), NAV, FAINT, false);
        g.text(font, String.valueOf(spread * 2 + 2), RIGHT, NAV, FAINT, false);
        g.pose().popMatrix();
        tooltip.run();
    }

    private void page(GuiGraphicsExtractor g, int number, int x) {
        for (Placed p : pages.get(number)) p.piece.draw(g, x, TOP + p.y);
    }

    private void arrow(GuiGraphicsExtractor g, String text, int x, Runnable action) {
        g.text(font, text, x, NAV, button(x - 4, NAV - 3, 18, 14, action) ? RED : FAINT, false);
    }

    // ---------------- Input ----------------

    /** Turns a page if the action leads to another one. */
    private void turn(Runnable action) {
        int before = spread;
        action.run();
        if (spread != before) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f, 0.6f));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse()) {
            double x = (event.x() - left) / scale, y = (event.y() - top) / scale;
            Optional<Spot> hit = spots.stream().filter(s -> s.has(x, y)).findFirst();
            if (hit.isPresent()) {
                turn(hit.get().action());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY != 0) turn(() -> open(spread - (int) Math.signum(scrollY)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int step = switch (event.key()) {
            case InputConstants.KEY_LEFT -> search.isVisible() && !query.isEmpty() ? 0 : -1;       // the cursor of the search field
            case InputConstants.KEY_RIGHT -> search.isVisible() ? 0 : 1;
            case InputConstants.KEY_PAGEUP -> -1;
            case InputConstants.KEY_PAGEDOWN -> 1;
            default -> 0;
        };
        if (step == 0) return super.keyPressed(event);
        turn(() -> open(spread + step));
        return true;
    }
}
