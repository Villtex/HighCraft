package de.highcraft.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * An open book with bookmarks on both sides: what the handbooks have in common.
 * Everything is drawn in the coordinates of the book, whose corner is 0/0; {@link #scale} makes it smaller where the window is too small.
 */
public abstract class BookScreen extends Screen {
    protected static final int W = 376, H = 220, TAB = 22, TAB_STEP = 24, PAGE_W = 160, PAGE_H = 184, LEFT = 14, RIGHT = 202, TOP = 13, NAV = 201, LINE = 10, CELL = 17;
    protected static final int FIELD = 0x38FFFFFF, OVER = 0x60FFFFFF, RED = 0xFFB3261E;
    private static final int PAPER = 0xFFF6E27A, PAPER_EDGE = 0xFFD9BE4C, PEN = 0xFF27407C, NOTE_INSET = 6;

    private record Spot(int x, int y, int w, int h, Runnable action) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final Identifier texture;
    /** Colours of the writing and of what is less important, of the frames around items. */
    protected final int ink, faint, frame;
    private final List<Spot> spots = new ArrayList<>();
    protected float left, top, scale;
    private double mx, my;
    private Runnable tooltip = () -> {};

    protected BookScreen(Component title, Identifier texture, int ink, int faint, int frame) {
        super(title);
        this.texture = texture;
        this.ink = ink;
        this.faint = faint;
        this.frame = frame;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        scale = Math.min(1f, Math.min(width / (float) (W + 2 * TAB + 4), height / (float) (H + 4)));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }

    /** The two pages that are open, counted from 0. */
    protected abstract int spread();

    public abstract int spreads();

    /** Opens the two pages with this number, as far as there are any. */
    public abstract void open(int number);

    /** Bookmarks; they lie behind the book. */
    protected abstract void tabs(GuiGraphicsExtractor g);

    protected abstract void pages(GuiGraphicsExtractor g);

    // ---------------- Drawing ----------------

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
        tabs(g);
        g.blit(GuiPipeline.TEXTURED, texture, 0, 0, 0, 0, W, H, 512, 256);
        pages(g);
        if (spread() > 0) arrow(g, "◀", LEFT, () -> open(spread() - 1));
        if (spread() < spreads() - 1) arrow(g, "▶", RIGHT + PAGE_W - 20, () -> open(spread() + 1));
        String number = String.valueOf(spread() * 2 + 1);
        g.text(font, number, LEFT + PAGE_W - font.width(number), NAV, faint, false);
        g.text(font, String.valueOf(spread() * 2 + 2), RIGHT, NAV, faint, false);
        g.pose().popMatrix();
        tooltip.run();
    }

    private void arrow(GuiGraphicsExtractor g, String text, int x, Runnable action) {
        g.text(font, text, x, NAV, button(x - 4, NAV - 3, 18, 14, action) ? RED : faint, false);
    }

    protected boolean inside(int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    /** Notes an area that can be clicked; whether the mouse is over it. */
    protected boolean button(int x, int y, int w, int h, Runnable action) {
        spots.add(new Spot(x, y, w, h, action));
        return inside(x, y, w, h);
    }

    /** Tooltips are drawn at the end, in the coordinates of the window. */
    protected void hint(Runnable tooltip) { this.tooltip = tooltip; }

    protected void text(GuiGraphicsExtractor g, Component text, float x, float y, int color, float size) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size, size);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** A name in the middle of a box: in one line, in two, or smaller. */
    protected void fitted(GuiGraphicsExtractor g, Component text, int x, int y, int w, int h) {
        float size = 1f;
        List<FormattedCharSequence> lines = font.split(text, w);
        // a word that is too long would be broken up: smaller then
        int longest = Arrays.stream(text.getString().split(" ")).mapToInt(font::width).max().orElse(0);
        while (size > 0.5f && (lines.size() * 9 * size > h + 1 || longest * size > w)) {
            size -= 0.125f;
            lines = font.split(text, (int) (w / size));
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y + (h - lines.size() * 9 * size) / 2 + 0.5f);
        g.pose().scale(size, size);
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), 0, i * 9, ink, false);
        g.pose().popMatrix();
    }

    protected void big(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float size) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size, size);
        g.fakeItem(stack, 0, 0);
        g.pose().popMatrix();
    }

    /** An item in a frame. label: a dark strip with it at the bottom instead of the count. A click does the action, if there is one. */
    protected void slot(GuiGraphicsExtractor g, ItemStack stack, int x, int y, String label, Runnable action) {
        frame(g, x, y);
        boolean over = action != null ? button(x, y, CELL - 1, CELL - 1, action) : inside(x, y, CELL - 1, CELL - 1);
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

    protected void frame(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + CELL - 1, y + CELL - 1, FIELD);
        g.outline(x - 1, y - 1, CELL + 1, CELL + 1, frame);
    }

    /** A ribbon that sticks out of the book. */
    protected void tab(GuiGraphicsExtractor g, boolean onLeft, int row, ItemStack icon, Component name, int color, boolean open, Runnable action) {
        int w = open ? TAB : TAB - 4, x = onLeft ? -w : W, y = 10 + row * TAB_STEP;
        boolean over = button(x, y, w, 20, action);
        g.fill(x, y, x + w, y + 20, 0xFF2A2020);
        g.fill(onLeft ? x + 1 : x, y + 1, onLeft ? x + w : x + w - 1, y + 19, color);
        if (over || open) g.fill(onLeft ? x + 1 : x, y + 1, onLeft ? x + w : x + w - 1, y + 19, 0x40FFFFFF);
        g.fakeItem(icon, onLeft ? x + 2 : x + w - 18, y + 2);
        if (over) hint(() -> g.setTooltipForNextFrame(font, name, g.mouseX(), g.mouseY()));
    }

    protected List<FormattedCharSequence> noteLines(Component text) { return font.split(text, PAGE_W - 2 * NOTE_INSET - 14); }

    protected static int noteHeight(List<FormattedCharSequence> lines) { return lines.size() * LINE + 24; }

    /** A yellow note, stuck on a bit crooked. */
    protected void note(GuiGraphicsExtractor g, List<FormattedCharSequence> lines, int x, int y) {
        int w = PAGE_W - 2 * NOTE_INSET, h = lines.size() * LINE + 11;
        g.pose().pushMatrix();
        g.pose().translate(x + NOTE_INSET, y + 8);
        g.pose().rotate((x + y) % 2 == 0 ? 0.014f : -0.014f);
        g.fill(2, 2, w + 2, h + 2, 0x30000000);
        g.fill(0, 0, w, h, PAPER);
        g.fill(0, h - 2, w, h, PAPER_EDGE);
        g.fill(w / 2 - 14, -4, w / 2 + 14, 4, 0xB0E8E4DA);                  // tape
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), 7, 6 + i * LINE, PEN, false);
        g.pose().popMatrix();
    }

    // ---------------- Input ----------------

    /** Turns a page if the action leads to another one. */
    protected void turn(Runnable action) {
        int before = spread();
        action.run();
        if (spread() != before) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f, 0.6f));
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
        if (scrollY != 0) turn(() -> open(spread() - (int) Math.signum(scrollY)));
        return true;
    }
}
