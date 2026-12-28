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
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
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

/**
 * The junkie's handbook. First two pages: all topics as tiles. Then the topics, each one spread if it fits. Last: everything there is as pictures, with a
 * search field. Bookmarks on the left lead to the sections, those on the right to the topics of the open one; a click on an item of the mod opens the
 * page that tells where it comes from.
 */
public class JunkieHandbookScreen extends BookScreen {
    private static final Identifier BOOK = HighCraft.id("textures/gui/junkie_handbook.png");
    private static final int INK = 0xFF33241A, FAINT = 0xFF7F6748, FRAME = 0xFFB08C56, PALE = 0x30804020, HOME_COLOR = 0xFF6B5048;

    /** What was open last, for the next time. */
    private static int spread;

    private interface Piece {
        int height();
        void draw(GuiGraphicsExtractor g, int x, int y);
    }
    private record Placed(int y, Piece piece) {}
    /** A chapter and the spread it starts on. */
    private record Topic(JunkieBook.Section section, JunkieBook.Chapter chapter, int spread) {}

    private final JunkieBook book = JunkieBook.load();
    private final List<List<Placed>> pages = new ArrayList<>();
    private final List<Topic> topics = new ArrayList<>();
    /** Where an item is explained: page number. */
    private final Map<Item, Integer> where = new LinkedHashMap<>();
    private EditBox search;
    /** Of the tiles on the first pages; more topics make them smaller. */
    private int tileHeight;
    private String query = "";
    private int fill, accent;
    /** While laying out a topic: its first page, and how many page breaks there were in its text. */
    private int topicPage, planned;

    public JunkieHandbookScreen() { super(Component.translatable("item.highcraft.junkie_handbook"), BOOK, INK, FAINT, FRAME); }

    @Override
    protected int spread() { return spread; }

    @Override
    public int spreads() { return pages.size() / 2; }

    @Override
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
        super.init();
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
        List<JunkieBook.Section> first = book.sections().subList(0, 3), others = book.sections().subList(3, book.sections().size());
        tileHeight = Math.min(Tiles.row(first, true), Tiles.row(others, false));
        add(new Tiles(first, true, tileHeight));
        newPage();
        add(new Tiles(others, false, tileHeight));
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

    /** Height of the tiles on the first pages, to keep an eye on it. */
    public int tileHeight() { return tileHeight; }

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

    /** What the junkie has to say. */
    private final class Note implements Piece {
        private final List<FormattedCharSequence> lines;

        Note(Component text) { this.lines = noteLines(text); }

        @Override public int height() { return noteHeight(lines); }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) { note(g, lines, x, y); }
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
        private static final int TILE = 78, TITLE = 31, SECTION = 10;
        private final List<JunkieBook.Section> sections;
        private final boolean title;
        private final int row;

        Tiles(List<JunkieBook.Section> sections, boolean title, int row) { this.sections = sections; this.title = title; this.row = row; }

        /** Height of the tiles with which these sections fill a page, a slot at most. */
        static int row(List<JunkieBook.Section> sections, boolean title) {
            int rows = sections.stream().mapToInt(section -> (section.chapters().size() + 1) / 2).sum();
            return Math.min(16, (PAGE_H - (title ? TITLE : 0) - sections.size() * SECTION) / rows);
        }

        @Override public int height() { return PAGE_H; }

        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            if (title) {
                text(g, JunkieHandbookScreen.this.title, x, y + 1, HOME_COLOR, 1.5f);
                g.text(font, Component.translatable("junkie.highcraft.by"), x, y + 17, FAINT, false);
                y += TITLE;
            }
            for (JunkieBook.Section section : sections) {
                g.text(font, Component.translatable(section.title()), x, y, section.color(), false);
                g.fill(x, y + 8, x + PAGE_W, y + 9, section.color());
                y += SECTION;
                float small = row / 16f;
                for (int i = 0; i < section.chapters().size(); i++) {
                    JunkieBook.Chapter chapter = section.chapters().get(i);
                    int tx = x + i % 2 * (PAGE_W - TILE), ty = y + i / 2 * row;
                    boolean over = button(tx, ty, TILE, row - 1, () -> open(start(chapter)));
                    g.fill(tx, ty, tx + TILE, ty + row - 1, over ? OVER : FIELD);
                    g.fill(tx, ty, tx + 2, ty + row - 1, section.color());
                    g.pose().pushMatrix();
                    g.pose().translate(tx + 3, ty).scale(small);
                    g.fakeItem(chapter.icon(), 0, 0);
                    g.pose().popMatrix();
                    int text = Math.round(16 * small) + 5;
                    fitted(g, Component.translatable(chapter.title()), tx + text, ty, TILE - text - 1, row - 1);
                }
                y += (section.chapters().size() + 1) / 2 * row;
            }
        }
    }

    /** Half of the last spread: all items, or what the search leaves of them. */
    private final class Everything implements Piece {
        private static final int COLUMNS = 9, STEP = 18, ROWS_LEFT = 7, ROWS_RIGHT = 10;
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

    /** One item in a frame, several take turns; a click leads to its page. Empty: a gap in the pattern. */
    private void slot(GuiGraphicsExtractor g, List<ItemStack> options, int x, int y, String label) {
        if (options.isEmpty()) {
            frame(g, x, y);
            return;
        }
        ItemStack stack = options.get((int) (Util.getMillis() / 1000 % options.size()));
        slot(g, stack, x, y, label, where.containsKey(stack.getItem()) ? () -> find(stack.getItem()) : null);
    }

    @Override
    protected void tabs(GuiGraphicsExtractor g) {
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
    }

    @Override
    protected void pages(GuiGraphicsExtractor g) {
        page(g, spread * 2, LEFT);
        page(g, spread * 2 + 1, RIGHT);
    }

    private void page(GuiGraphicsExtractor g, int number, int x) {
        for (Placed p : pages.get(number)) p.piece.draw(g, x, TOP + p.y);
    }

    // ---------------- Input ----------------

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
