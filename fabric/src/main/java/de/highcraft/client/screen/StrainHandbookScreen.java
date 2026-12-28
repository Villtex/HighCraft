package de.highcraft.client.screen;

import de.highcraft.HighCraft;
import de.highcraft.drug.Strain;
import de.highcraft.registry.ModItems;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The breeder's handbook: all strains on the left page, one of them in detail on the right one. How to get a strain is always there, what it
 * does only once the player has owned it; the criteria of the advancement "Master Breeder" know that.
 */
public class StrainHandbookScreen extends Screen {
    private static final Identifier BOOK = HighCraft.id("textures/gui/strain_handbook.png");
    private static final Identifier ALL = HighCraft.id("strain/all");
    private static final int W = 300, H = 190, PAGE = 122, LEFT = 14, RIGHT = 164, CELL = 20, COLUMNS = 6, LINE = 10;
    private static final int INK = 0xFF3B2E1E, FAINT = 0xFF8A7752, GOLD = 0xFF9A6A10, FRAME = 0xFFCBB98C, OVER = 0x40FFFFFF, CHOSEN = 0xFF2F7A3E, UNKNOWN = 0xC8EFE4C6;

    private record Spot(int x, int y, int size, Strain strain) {
        boolean has(double mx, double my) { return mx >= x && mx < x + size && my >= y && my < y + size; }
    }

    private final List<Spot> spots = new ArrayList<>();
    private Strain chosen = Strain.AFGHAN_KUSH;
    private int left, top;

    public StrainHandbookScreen() { super(Component.translatable("handbook.highcraft.title")); }

    public void choose(Strain strain) { chosen = strain; }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    /** The player has had goods of this strain. */
    public boolean known(Strain strain) {
        ClientAdvancements advancements = minecraft.player.connection.getAdvancements();
        AdvancementHolder all = advancements.get(ALL);
        AdvancementProgress progress = all == null ? null : advancements.progress().get(all);
        CriterionProgress owned = progress == null ? null : progress.getCriterion(strain.getSerializedName());
        return owned != null && owned.isDone();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse()) {
            for (Spot spot : List.copyOf(spots)) {
                if (!spot.has(event.x(), event.y())) continue;
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f, 0.6f));
                choose(spot.strain);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    // ---------------- Drawing ----------------

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        spots.clear();
        g.blit(GuiPipeline.TEXTURED, BOOK, left, top, 0, 0, W, H, 320, 200);
        overview(g, left + LEFT, top + 13);
        details(g, left + RIGHT, top + 13);
        for (Spot spot : spots) {
            if (spot.has(g.mouseX(), g.mouseY())) g.setTooltipForNextFrame(font, spot.strain.displayName(), g.mouseX(), g.mouseY());
        }
    }

    private void overview(GuiGraphicsExtractor g, int x, int y) {
        g.text(font, title, x + (PAGE - font.width(title)) / 2, y, INK, false);
        List<Strain> strains = Arrays.stream(Strain.values()).filter(s -> s != Strain.HEMP).toList();
        y = grid(g, "wild", strains.stream().filter(s -> !s.isCross()).toList(), x, y + 14);
        y = grid(g, "crosses", strains.stream().filter(Strain::isCross).toList(), x, y + 2);
        g.text(font, text("found", strains.stream().filter(this::known).count(), strains.size()), x + 1, y + 1, GOLD, false);
        wrapped(g, text("help"), x + 1, y + 13, FAINT);
    }

    private int grid(GuiGraphicsExtractor g, String key, List<Strain> strains, int x, int y) {
        g.text(font, Component.translatable("handbook.highcraft." + key), x + 1, y, FAINT, false);
        y += LINE;
        for (int i = 0; i < strains.size(); i++) icon(g, strains.get(i), x + i % COLUMNS * CELL, y + i / COLUMNS * CELL);
        return y + (strains.size() + COLUMNS - 1) / COLUMNS * CELL;
    }

    /** A bud in a frame, pale until the player had it. A click opens its page. */
    private void icon(GuiGraphicsExtractor g, Strain strain, int x, int y) {
        Spot spot = new Spot(x, y, CELL - 1, strain);
        spots.add(spot);
        g.outline(x, y, CELL - 1, CELL - 1, strain == chosen ? CHOSEN : FRAME);
        if (spot.has(g.mouseX(), g.mouseY())) g.fill(x + 1, y + 1, x + CELL - 2, y + CELL - 2, OVER);
        g.fakeItem(Strain.set(new ItemStack(ModItems.CANNABIS_BUD.get()), strain), x + 1, y + 1);
        if (!known(strain)) {
            g.nextStratum();
            g.fill(x + 1, y + 1, x + CELL - 2, y + CELL - 2, UNKNOWN);
        }
    }

    private void details(GuiGraphicsExtractor g, int x, int y) {
        Strain s = chosen;
        Component name = Component.translatable("strain.highcraft." + s.getSerializedName());
        g.text(font, name, x, y, INK, false);
        y += LINE;
        g.text(font, s.isCross() ? text("kind.cross", s.kindName(), s.generation()) : text("kind.wild", s.kindName()), x, y, FAINT, false);
        y += LINE + 4;

        if (s.isCross()) {
            g.text(font, text("parents"), x, y, FAINT, false);
            y += LINE;
            icon(g, s.mother(), x, y);
            g.text(font, "x", x + CELL + 2, y + 5, INK, false);
            icon(g, s.father(), x + CELL + 10, y);
            y += CELL + 3;
        } else {
            y = wrapped(g, s.origin(), x, y, INK) + 4;
        }

        g.text(font, text("effects"), x, y, FAINT, false);
        y += LINE;
        if (!known(s)) {
            y = wrapped(g, text("unknown"), x, y, INK);
        } else if (s.extras().isEmpty()) {
            y = wrapped(g, text("plain"), x, y, INK);
        } else {
            for (Strain.Extra extra : s.extras()) {
                MutableComponent line = Component.translatable(extra.effect().value().getDescriptionId());
                if (extra.amplifier() > 0) line.append(" ").append(Component.translatable("enchantment.level." + (extra.amplifier() + 1)));
                g.text(font, line, x + 4, y, INK, false);
                y += LINE;
            }
        }
        y += 3;
        MutableComponent grows = text("grows", Math.round(s.growth() * 100));
        if (s.extraBuds() > 0) grows.append(", ").append(text("buds", s.extraBuds()));
        if (s.lovesWarmth()) grows.append(", ").append(text("warm"));
        y = wrapped(g, grows, x, y, INK);
        g.text(font, text("price", number(s.price())), x, y, GOLD, false);
        y += LINE + 4;

        List<Strain> children = s.children();
        if (children.isEmpty()) return;
        g.text(font, text("children"), x, y, FAINT, false);
        y += LINE;
        for (int i = 0; i < children.size(); i++) icon(g, children.get(i), x + i * CELL, y);
    }

    private int wrapped(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        for (FormattedCharSequence line : font.split(text, PAGE)) {
            g.text(font, line, x, y, color, false);
            y += LINE;
        }
        return y;
    }

    private static MutableComponent text(String key, Object... args) { return Component.translatable("handbook.highcraft." + key, args); }

    /** 1.25, 1.5, 2 */
    private static String number(float value) { return value == (int) value ? String.valueOf((int) value) : String.valueOf(value); }
}
