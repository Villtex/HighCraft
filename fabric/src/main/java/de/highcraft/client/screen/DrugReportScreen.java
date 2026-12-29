package de.highcraft.client.screen;

import de.highcraft.client.CravingHud;
import de.highcraft.drug.DrugHandler;
import de.highcraft.drug.DrugPayloads;
import de.highcraft.drug.DrugType;
import de.highcraft.drug.PlayerDrugData;
import de.highcraft.drug.Withdrawal;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

import java.util.Locale;

/**
 * The result of a drug test as a sheet of paper: what is in the blood, all substances on the left, and for the chosen one
 * addiction, tolerance and the course of the withdrawal with a line for now.
 */
public class DrugReportScreen extends Screen {
    private static final int W = 306, H = 206, LIST = 116, ROW = 17, TOP = 49;
    private static final int SHADOW = 0x60000000, PAPER = 0xFFF3EFE4, SHADE = 0xFFE4DECB, LINE = 0xFFBDB49C, INK = 0xFF2C2A33, DIM = 0xFF7D7768, PALE = 0xFFB4AD9A,
            RED = 0xFFC8323C, LIGHT_RED = 0xFFE9A9A6, BLUE = 0xFF3A74B8, PURPLE = 0xFF8A4FBF, YELLOW = 0xFFD99A1E, GREEN = 0xFF3F8F4F;

    private final Component name;
    private final PlayerDrugData data;
    private DrugType selected;
    private int left, top;

    public DrugReportScreen(DrugPayloads.Report report) {
        super(Component.translatable("report.highcraft.title"));
        this.name = report.name();
        this.data = report.data();
        this.selected = mostImportant(data);
    }

    /** The worst withdrawal, or else the strongest addiction. */
    private static DrugType mostImportant(PlayerDrugData data) {
        DrugType best = DrugType.CANNABIS;
        float value = 0;
        for (DrugType t : DrugType.values()) {
            float v = Withdrawal.severity(data, t) * 1000 + data.addiction(t) + data.tolerance(t);
            if (v <= value) continue;
            best = t;
            value = v;
        }
        return best;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int row = (int) Math.floor((event.y() - top - TOP) / ROW);
        if (event.isLeftMouse() && event.x() >= left + 6 && event.x() < left + LIST && row >= 0 && row < DrugType.values().length) {
            selected = DrugType.values()[row];
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.2f, 0.6f));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        g.fill(left + 3, top + 3, left + W + 3, top + H + 3, SHADOW);
        g.fill(left, top, left + W, top + H, PAPER);
        g.outline(left, top, W, H, LINE);
        // letterhead
        g.fill(left, top, left + W, top + 3, RED);
        g.fill(left + 10, top + 9, left + 13, top + 18, RED);
        g.fill(left + 7, top + 12, left + 16, top + 15, RED);
        g.text(font, title, left + 21, top + 10, INK, false);
        g.text(font, name, left + W - 8 - font.width(name), top + 10, DIM, false);
        g.fill(left + 7, top + 22, left + W - 7, top + 23, LINE);
        blood(g, left + 8, top + 28);
        g.fill(left + 7, top + 45, left + W - 7, top + 46, LINE);
        for (DrugType t : DrugType.values()) row(g, t, left + 6, top + TOP + t.ordinal() * ROW);
        g.fill(left + LIST + 2, top + TOP, left + LIST + 3, top + H - 8, LINE);
        details(g, selected, left + LIST + 11, top + TOP + 2, W - LIST - 21);
    }

    /** What there is most of in the blood right now, on a scale up to the lethal amount. */
    private void blood(GuiGraphicsExtractor g, int x, int y) {
        DrugType.Family family = data.strongest();
        float value = data.intoxication(family);
        g.text(font, Component.translatable("report.highcraft.blood"), x, y + (value < 0.5f ? 2 : -1), INK, false);
        if (value >= 0.5f) small(g, Component.translatable("report.highcraft.family." + family.id()), x, y + 9, DIM);
        int bx = x + LIST + 3, w = W - LIST - 21, limit = Math.round(w * DrugHandler.OVERDOSE_THRESHOLD / DrugHandler.LETHAL_THRESHOLD);
        bar(g, bx, y, w, 5, value / DrugHandler.LETHAL_THRESHOLD, value >= DrugHandler.OVERDOSE_THRESHOLD ? RED : PURPLE);
        g.fill(bx + limit, y - 2, bx + limit + 1, y + 7, RED);
        g.text(font, String.valueOf(Math.round(value)), x + LIST - 12 - font.width(String.valueOf(Math.round(value))), y + 2, value >= DrugHandler.OVERDOSE_THRESHOLD ? RED : INK, false);
        small(g, Component.translatable("report.highcraft.overdose"), bx + limit + 3, y + 8, RED);
    }

    private void row(GuiGraphicsExtractor g, DrugType t, int x, int y) {
        boolean known = data.doses(t) > 0 || data.addiction(t) > 0;
        boolean over = g.mouseX() >= x && g.mouseX() < left + LIST && g.mouseY() >= y && g.mouseY() < y + ROW;
        if (t == selected) g.fill(x, y, left + LIST + 2, y + ROW, SHADE);
        if (t == selected) g.fill(x, y, x + 1, y + ROW, RED);
        g.fakeItem(CravingHud.icon(t), x + 3, y + 1);
        g.text(font, Component.translatable("drug.highcraft." + t.id()), x + 23, y + 2, known || over ? INK : PALE, false);
        bar(g, x + 23, y + 12, LIST - 42, 3, data.addiction(t) / 100, RED);
        if (Withdrawal.phase(data, t).isWithdrawal()) g.text(font, "!", left + LIST - 7, y + 5, RED, false);
    }

    private void details(GuiGraphicsExtractor g, DrugType t, int x, int y, int w) {
        float addiction = data.addiction(t);
        g.text(font, Component.translatable("drug.highcraft." + t.id()), x, y, INK, false);
        Component level = Component.translatable("report.highcraft.level." + level(addiction));
        g.text(font, level, x + w - font.width(level), y, addiction >= 50 ? RED : addiction >= Withdrawal.MIN_ADDICTION ? YELLOW : GREEN, false);
        value(g, "addiction", addiction / 100, RED, x, y + 14, w);
        int notch = x + 58 + Math.round((w - 88) * data.peak(t) / 100);
        if (data.peak(t) >= Withdrawal.MIN_ADDICTION) g.fill(notch, y + 13, notch + 1, y + 21, INK); // highest so far
        value(g, "tolerance", data.effectiveTolerance(t), BLUE, x, y + 26, w);
        Component last = data.doses(t) == 0 ? Component.translatable("report.highcraft.never")
                : Component.translatable("report.highcraft.last", data.doses(t), time(data.sober(t)));
        small(g, last, x, y + 38, DIM);
        course(g, t, x, y + 50, w, 46);
        int ty = y + 110;
        for (FormattedCharSequence line : font.split(state(t), w)) {
            g.text(font, line, x, ty, INK, false);
            ty += 10;
        }
    }

    private static String level(float addiction) {
        return addiction >= 75 ? "heavy" : addiction >= 50 ? "dependent" : addiction >= Withdrawal.MIN_ADDICTION ? "habit" : addiction >= 1 ? "occasional" : "clean";
    }

    private void value(GuiGraphicsExtractor g, String key, float value, int color, int x, int y, int w) {
        g.text(font, Component.translatable("report.highcraft." + key), x, y, DIM, false);
        bar(g, x + 58, y + 1, w - 88, 5, value, color);
        String percent = Math.round(value * 100) + "%";
        g.text(font, percent, x + w - font.width(percent), y, INK, false);
    }

    /** From the last dose to the end of the withdrawal; what is behind the player is darker. */
    private void course(GuiGraphicsExtractor g, DrugType t, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, SHADE);
        for (int i = 1; i < 4; i++) g.fill(x, y + h * i / 4, x + w, y + h * i / 4 + 1, PAPER);
        g.fill(x, y + h, x + w, y + h + 1, INK);
        if (t.withdrawalLength() == 0 || data.addiction(t) < Withdrawal.MIN_ADDICTION) {
            Component none = Component.translatable(t.withdrawalLength() == 0 ? "report.highcraft.harmless" : "report.highcraft.no_withdrawal");
            g.text(font, none, x + (w - font.width(none)) / 2, y + h / 2 - 4, DIM, false);
            return;
        }
        int total = t.cravingDelay() + t.withdrawalLength(), now = Math.min(w - 1, data.sober(t) * w / total);
        float height = (h - 4) * t.withdrawalStrength();
        for (int i = 0; i < w; i++) {
            float curve = Withdrawal.curve((i * (float) total / w - t.cravingDelay()) / t.withdrawalLength());
            if (curve > 0) g.fill(x + i, y + h - Math.round(curve * height), x + i + 1, y + h, i <= now ? RED : LIGHT_RED);
        }
        g.fill(x + now, y - 2, x + now + 1, y + h, INK);
        Component here = Component.translatable("report.highcraft.now");
        int hw = Math.round(font.width(here) * 0.75f);
        small(g, here, now > w - hw - 4 ? x + now - hw - 2 : x + now + 3, y + 1, INK);
        small(g, Component.literal("0"), x, y + h + 3, DIM);
        String start = t.cravingDelay() / 60 + " min", end = total / 60 + " min";
        small(g, Component.literal(start), x + t.cravingDelay() * w / total - 2, y + h + 3, DIM);
        small(g, Component.literal(end), x + w - Math.round(font.width(end) * 0.75f), y + h + 3, DIM);
    }

    private Component state(DrugType t) {
        Withdrawal.Phase phase = Withdrawal.phase(data, t);
        String key = "report.highcraft.phase." + phase.name().toLowerCase(Locale.ROOT);
        return switch (phase) {
            case NONE -> Component.empty();
            case SATISFIED, CRAVING -> Component.translatable(key, time(t.cravingDelay() - data.sober(t)));
            case RISING, WORST, FADING -> Component.translatable(data.relief() > 0 ? key + ".relief" : key, time(Withdrawal.remaining(data, t)));
            case OVER -> Component.translatable(key);
        };
    }

    private static Component time(int seconds) {
        return seconds < 60 ? Component.translatable("report.highcraft.seconds", seconds) : Component.translatable("report.highcraft.minutes", Math.round(seconds / 60f));
    }

    private void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float value, int color) {
        g.fill(x, y, x + w, y + h, LINE);
        g.fill(x, y, x + Math.round(w * Math.clamp(value, 0f, 1f)), y + h, color);
    }

    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75f, 0.75f);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }
}
