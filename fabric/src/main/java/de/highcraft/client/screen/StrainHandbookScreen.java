package de.highcraft.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import de.highcraft.HighCraft;
import de.highcraft.drug.DrugDose;
import de.highcraft.drug.DrugDoses;
import de.highcraft.drug.Strain;
import de.highcraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The breeder's handbook: the collection, the family tree over two pages, and two pages for every strain. How to get a strain is always there,
 * what it does and how it looks only once the player has owned it; the criteria of the advancement "Master Breeder" know that.
 */
public class StrainHandbookScreen extends BookScreen {
    private static final Identifier BOOK = HighCraft.id("textures/gui/strain_handbook.png");
    private static final Identifier ALL = HighCraft.id("strain/all");
    private static final int INK = 0xFF2F3A24, FAINT = 0xFF7D7F56, FRAME = 0xFFA9A56C, GOLD = 0xFF9A6A10, GREEN = 0xFF3C7A3F, UNKNOWN = 0xC4EFE4C6, SHADOW = 0xFF3A4636;
    /** One bookmark each for the wild ones and three generations, the last one is for all above. */
    private static final int[] GROUPS = {0xFF4F7F3A, 0xFF2F8577, 0xFF4569A0, 0xFF77509F, 0xFFB08A2A};
    /** Collection and family tree come before the strains. */
    private static final int FIRST = 2;
    private static final List<Strain> STRAINS = Arrays.stream(Strain.values()).filter(s -> s != Strain.HEMP).sorted(Comparator.comparingInt(Strain::generation)).toList();

    /** What was open last, for the next time. */
    private static int spread;

    private final Map<Strain, int[]> tree = new EnumMap<>(Strain.class);

    public StrainHandbookScreen() { super(Component.translatable("handbook.highcraft.title"), BOOK, INK, FAINT, FRAME); }

    @Override
    protected int spread() { return spread; }

    @Override
    public int spreads() { return FIRST + STRAINS.size(); }

    @Override
    public void open(int number) { spread = Math.clamp(number, 0, spreads() - 1); }

    /** Opens the pages of a strain. */
    public void choose(Strain strain) { open(FIRST + STRAINS.indexOf(strain)); }

    /** The player has had goods of this strain. */
    public boolean known(Strain strain) {
        ClientAdvancements advancements = minecraft.player.connection.getAdvancements();
        AdvancementHolder all = advancements.get(ALL);
        AdvancementProgress progress = all == null ? null : advancements.progress().get(all);
        CriterionProgress owned = progress == null ? null : progress.getCriterion(strain.getSerializedName());
        return owned != null && owned.isDone();
    }

    private static int group(Strain strain) { return Math.min(strain.generation(), GROUPS.length - 1); }

    private static List<Strain> members(int group) { return STRAINS.stream().filter(s -> group(s) == group).toList(); }

    private static List<Strain> generation(int n) { return STRAINS.stream().filter(s -> s.generation() == n).toList(); }

    private static ItemStack bud(Strain strain) { return Strain.set(new ItemStack(ModItems.CANNABIS_BUD.get()), strain); }

    private static MutableComponent text(String key, Object... args) { return Component.translatable("handbook.highcraft." + key, args); }

    private static Component name(Strain strain) { return Component.translatable("strain.highcraft." + strain.getSerializedName()); }

    /** Colour of the strain, dark enough to be read on paper. */
    private static int dark(Strain strain) { return ARGB.scaleRGB(strain.color(), 0.56f); }

    /** "x1.25", "x2" */
    private static String price(Strain strain) { return "x" + (strain.price() % 1 == 0 ? String.valueOf((int) strain.price()) : String.valueOf(strain.price())); }

    // ---------------- Layout ----------------

    /** Places in the family tree: a column per generation, children near the middle of their parents, so that few lines cross. */
    @Override
    protected void init() {
        super.init();
        tree.clear();
        for (int n = 0; !generation(n).isEmpty(); n++) {
            List<Strain> column = new ArrayList<>(generation(n));
            if (n > 0) column.sort(Comparator.comparingInt(s -> tree.get(s.mother())[1] + tree.get(s.father())[1]));
            int x = n < 3 ? LEFT + 4 + n * 60 : RIGHT + 6 + (n - 3) * 64;
            for (int i = 0; i < column.size(); i++) tree.put(column.get(i), new int[]{x, 34 + (int) ((i + 0.5f) * 162 / column.size()) - CELL / 2});
        }
    }

    // ---------------- Drawing ----------------

    @Override
    protected void tabs(GuiGraphicsExtractor g) {
        Strain open = spread < FIRST ? null : STRAINS.get(spread - FIRST);
        tab(g, true, 0, new ItemStack(ModItems.STRAIN_HANDBOOK.get()), text("home"), GREEN, spread == 0, () -> open(0));
        tab(g, true, 1, new ItemStack(Items.OAK_SAPLING), text("tree"), GREEN, spread == 1, () -> open(1));
        for (int i = 0; i < GROUPS.length; i++) {
            Strain first = members(i).getFirst();
            tab(g, true, i + 2, bud(first), text(i == GROUPS.length - 1 ? "legends" : "gen." + i), GROUPS[i], open != null && group(open) == i, () -> choose(first));
        }
        if (open == null) return;
        List<Strain> members = members(group(open));
        for (int i = 0; i < members.size(); i++) {
            Strain s = members.get(i);
            tab(g, false, i, bud(s), s.displayName(), GROUPS[group(s)], s == open, () -> choose(s));
        }
    }

    @Override
    protected void pages(GuiGraphicsExtractor g) {
        if (spread == 0) {
            welcome(g, LEFT, TOP);
            collection(g, RIGHT, TOP);
        } else if (spread == 1) {
            familyTree(g);
        } else {
            Strain strain = STRAINS.get(spread - FIRST);
            looks(g, strain, LEFT, TOP);
            effects(g, strain, RIGHT, TOP);
        }
    }

    private int heading(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        g.text(font, text, x, y, color, false);
        return y + 12;
    }

    private int wrapped(GuiGraphicsExtractor g, Component text, int x, int y, int w, int color) {
        for (FormattedCharSequence line : font.split(text, w)) {
            g.text(font, line, x, y, color, false);
            y += LINE;
        }
        return y;
    }

    /** The bud of a strain, pale until the player had it; a click opens its pages. */
    private void icon(GuiGraphicsExtractor g, Strain strain, int x, int y) {
        slot(g, bud(strain), x, y, null, () -> choose(strain));
        if (inside(x, y, CELL - 1, CELL - 1)) {
            List<Component> lines = strain.isCross() ? List.of(strain.displayName(), strain.mother().displayName().append(Component.literal(" + ").withStyle(ChatFormatting.GRAY)).append(strain.father().displayName()))
                    : List.of(strain.displayName(), strain.origin().copy().withStyle(ChatFormatting.GRAY));
            hint(() -> g.setComponentTooltipForNextFrame(font, lines, g.mouseX(), g.mouseY()));
        }
        if (known(strain)) return;
        g.nextStratum();
        g.fill(x, y, x + CELL - 1, y + CELL - 1, UNKNOWN);
    }

    private void welcome(GuiGraphicsExtractor g, int x, int y) {
        text(g, title, x, y + 1, GREEN, 1.5f);
        g.text(font, text("by"), x, y + 17, FAINT, false);
        g.fill(x, y + 31, x + PAGE_W, y + 33, GREEN);
        y += 40;
        int found = (int) STRAINS.stream().filter(this::known).count(), done = (PAGE_W - 2) * found / STRAINS.size();
        g.text(font, text("found", found, STRAINS.size()), x, y, INK, false);
        g.fill(x, y + 11, x + PAGE_W, y + 18, 0x40000000);
        g.fillGradient(x + 1, y + 12, x + 1 + done, y + 17, 0xFF7CC05A, GREEN);
        y = heading(g, text("how"), x, y + 28, GREEN);
        for (int i = 0; i < 5; i++) {
            g.fill(x + 2, y + 2, x + 5, y + 5, GREEN);
            y = wrapped(g, text("how." + i), x + 9, y, PAGE_W - 9, INK) + 2;
        }
    }

    /** All strains, a row per generation. */
    private void collection(GuiGraphicsExtractor g, int x, int y) {
        for (int n = 0; !generation(n).isEmpty(); n++) {
            List<Strain> row = generation(n);
            int color = GROUPS[group(row.getFirst())];
            g.text(font, text("gen." + n), x, y, color, false);
            String price = price(row.getFirst());
            g.text(font, price, x + PAGE_W - font.width(price), y, GOLD, false);
            for (int i = 0; i < row.size(); i++) icon(g, row.get(i), x + 1 + i * 20, y + 11);
            y += 31;
        }
    }

    // ---------------- Family tree ----------------

    private void familyTree(GuiGraphicsExtractor g) {
        Strain over = null;
        for (var e : tree.entrySet()) if (inside(e.getValue()[0] - 1, e.getValue()[1] - 1, CELL + 1, CELL + 1)) over = e.getKey();
        // the strain below the mouse with all it comes from, and what comes of it
        Set<Strain> family = EnumSet.noneOf(Strain.class);
        if (over != null) ancestors(over, family);
        for (int n = 0; !generation(n).isEmpty(); n++) {
            Strain first = generation(n).getFirst();
            int x = tree.get(first)[0] + CELL / 2;
            Component label = text("short." + n);
            g.text(font, label, x - font.width(label) / 2, TOP + 1, GROUPS[group(first)], false);
            text(g, Component.literal(price(first)), x - font.width(price(first)) * 0.75f / 2, TOP + 11, GOLD, 0.75f);
        }
        for (int pass = 0; pass < 2; pass++) {
            for (Strain child : STRAINS) {
                if (!child.isCross()) continue;
                for (Strain parent : List.of(child.mother(), child.father())) {
                    boolean lit = family.contains(child) || parent == over;
                    if (lit == (pass == 1)) line(g, parent, child, lit ? dark(child) : over == null ? 0x70807A50 : 0x28807A50, lit ? 2 : 1);
                }
            }
        }
        g.nextStratum();
        for (var e : tree.entrySet()) {
            int x = e.getValue()[0], y = e.getValue()[1];
            g.fill(x, y, x + CELL - 1, y + CELL - 1, 0xFFEFE4C6);
            icon(g, e.getKey(), x, y);
        }
    }

    private static void ancestors(Strain strain, Set<Strain> out) {
        if (!strain.isCross() || !out.add(strain)) return;
        ancestors(strain.mother(), out);
        ancestors(strain.father(), out);
    }

    private void line(GuiGraphicsExtractor g, Strain from, Strain to, int color, int thick) {
        int[] a = tree.get(from), b = tree.get(to);
        float x = a[0] + CELL, y = a[1] + CELL / 2f, dx = b[0] - 1 - x, dy = b[1] + CELL / 2f - y;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate((float) Math.atan2(dy, dx));
        g.fill(0, 0, Math.round((float) Math.hypot(dx, dy)), thick, color);
        g.pose().popMatrix();
    }

    // ---------------- Pages of a strain ----------------

    /** Left: name, portrait, how it grows and where it comes from. */
    private void looks(GuiGraphicsExtractor g, Strain s, int x, int y) {
        big(g, bud(s), x, y - 3, 2f);
        int color = dark(s);
        float size = Math.min(1.5f, (PAGE_W - 38) / (float) font.width(name(s)));
        text(g, name(s), x + 38, y + 8 - 4.5f * size, color, size);
        g.text(font, text("line", s.kindName(), text("gen." + s.generation())), x + 38, y + 17, FAINT, false);
        g.fill(x, y + 31, x + PAGE_W, y + 33, color);
        y += 38;

        // portrait like a pressed plant with two strips of tape
        int px = x + PAGE_W - 92;
        g.fill(px + 2, y + 2, px + 94, y + 112, 0x28000000);
        g.fill(px, y, px + 92, y + 110, 0xFFF9F4E4);
        g.outline(px, y, 92, 110, 0xFFD9D2B0);
        g.blit(GuiPipeline.TEXTURED, HighCraft.id("textures/gui/strain/" + s.getSerializedName() + ".png"), px, y, 0, 0, 92, 110, 92, 110, known(s) ? -1 : SHADOW);
        g.fill(px + 34, y - 3, px + 58, y + 4, 0xA0E0D9A0);
        if (!known(s)) text(g, Component.literal("?"), px + 40, y + 42, 0xFFEFE4C6, 3f);

        int sy = y + 2;
        g.text(font, text("growth"), x, sy, FAINT, false);
        g.fill(x, sy + 11, x + 56, sy + 17, 0x40000000);
        g.fillGradient(x + 1, sy + 12, x + 1 + Math.round(54 * s.growth() / 1.2f), sy + 16, 0xFF7CC05A, GREEN);
        if (inside(x, sy, 58, 18)) hint(() -> g.setTooltipForNextFrame(font, Component.literal(Math.round(s.growth() * 100) + " %"), g.mouseX(), g.mouseY()));
        sy = stat(g, "yield", s.extraBuds() > 0 ? Component.literal("+" + s.extraBuds()) : text("normal"), INK, x, sy + 27);
        sy = stat(g, "climate", text(s.lovesWarmth() ? "warm" : "any"), INK, x, sy);
        stat(g, "price", Component.literal(price(s)), GOLD, x, sy);

        y += 115;
        if (!s.isCross()) {
            wrapped(g, s.origin(), x, heading(g, text("origin"), x, y, color) - 1, PAGE_W, INK);
            return;
        }
        String chance = s.breedingChance() + " %";
        g.text(font, chance, x + PAGE_W - font.width(chance), y, GOLD, false);
        if (inside(x + PAGE_W - font.width(chance), y, font.width(chance), 9)) hint(() -> g.setTooltipForNextFrame(font, text("chance"), g.mouseX(), g.mouseY()));
        y = heading(g, text("parents"), x, y, color);
        g.fill(x, y - 1, x + PAGE_W, y + 18, FIELD);
        pair(g, s.mother(), s.father(), "+", x, y);
    }

    private int stat(GuiGraphicsExtractor g, String key, Component value, int color, int x, int y) {
        g.text(font, text(key), x, y, FAINT, false);
        g.text(font, value, x, y + 11, color, false);
        return y + 27;
    }

    /** Two strains side by side with a sign between them. */
    private void pair(GuiGraphicsExtractor g, Strain a, Strain b, String sign, int x, int y) {
        icon(g, a, x + 1, y);
        fitted(g, name(a), x + 20, y - 1, 54, 18);
        g.text(font, sign, x + 77, y + 4, FAINT, false);
        icon(g, b, x + 85, y);
        fitted(g, name(b), x + 104, y - 1, 55, 18);
    }

    /** Right: the effects, and what it can be crossed with. */
    private void effects(GuiGraphicsExtractor g, Strain s, int x, int y) {
        int color = dark(s);
        y = heading(g, text("effects"), x, y, color);
        if (known(s)) {
            for (DrugDose.Entry e : s.apply(DrugDoses.JOINT.get()).effects()) {
                g.fill(x, y - 1, x + PAGE_W, y + 10, FIELD);
                g.blitSprite(GuiPipeline.TEXTURED, Hud.getMobEffectSprite(e.effect()), x + 2, y, 9, 9);
                MutableComponent line = e.effect().value().getDisplayName().copy();
                if (e.amplifier() > 0) line.append(" ").append(Component.translatable("enchantment.level." + (e.amplifier() + 1)));
                g.text(font, line, x + 15, y + 1, INK, false);
                String time = "%d:%02d".formatted(e.duration() / 1200, e.duration() / 20 % 60);
                g.text(font, time, x + PAGE_W - 3 - font.width(time), y + 1, FAINT, false);
                y += 12;
            }
        } else {
            y = wrapped(g, text("unknown"), x, y, PAGE_W, INK);
        }
        y += 6;
        List<Strain> children = s.children();
        if (children.isEmpty()) {
            if (s.price() < 4) wrapped(g, text("none"), x, y, PAGE_W, FAINT);
            else note(g, noteLines(text("last")), x, y);
            return;
        }
        y = heading(g, text("children"), x, y, color);
        for (Strain child : children) {
            g.fill(x, y - 1, x + PAGE_W, y + 18, FIELD);
            pair(g, child.partnerOf(s), child, "=", x, y);
            y += 21;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int step = switch (event.key()) {
            case InputConstants.KEY_LEFT, InputConstants.KEY_PAGEUP -> -1;
            case InputConstants.KEY_RIGHT, InputConstants.KEY_PAGEDOWN -> 1;
            default -> 0;
        };
        if (step == 0) return super.keyPressed(event);
        turn(() -> open(spread + step));
        return true;
    }
}
