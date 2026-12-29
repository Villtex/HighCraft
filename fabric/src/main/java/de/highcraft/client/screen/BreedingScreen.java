package de.highcraft.client.screen;

import de.highcraft.block.MachineType;
import de.highcraft.block.entity.BreedingStationBlockEntity;
import de.highcraft.drug.Strain;
import de.highcraft.menu.MachineMenu;
import de.highcraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Breeding station: seeds + seeds + fertilizer = cross. The panel below says what comes of it and with what chance, what is missing, or which strains match the one that is in. */
public class BreedingScreen extends MachineScreen {
    /** Panel in the texture (tools/fabric_items.py). */
    private static final int PANEL_X = 8, PANEL_Y = 45, PANEL_W = 160, LINE = 10;
    private static final int WHITE = 0xFFE8EFE0, GRAY = 0xFFA4AF9A, RED = 0xFFFF8A78, GREEN = 0xFF8EF0A0;

    public BreedingScreen(MachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.inventoryLabelY = -1000; // the panel is there
    }

    private ItemStack in(int slot) { return menu.getSlot(slot).getItem(); }

    private static ItemStack seeds(Strain strain) { return Strain.set(new ItemStack(ModItems.CANNABIS_SEEDS.get()), strain); }

    private static Component text(String key, Object... args) { return Component.translatable("gui.highcraft.breeding." + key, args); }

    private @Nullable Strain cross() {
        ItemStack a = in(BreedingStationBlockEntity.SLOT_MOTHER), b = in(BreedingStationBlockEntity.SLOT_FATHER);
        return a.isEmpty() || b.isEmpty() ? null : Strain.cross(Strain.get(a), Strain.get(b));
    }

    /** The strain whose partners are shown: only one is in, or the two do not match. */
    private @Nullable Strain lonely() {
        ItemStack a = in(BreedingStationBlockEntity.SLOT_MOTHER), b = in(BreedingStationBlockEntity.SLOT_FATHER);
        return a.isEmpty() && b.isEmpty() || cross() != null ? null : Strain.get(a.isEmpty() ? b : a);
    }

    private static int partnerX(int i) { return PANEL_X + 5 + i * 20; }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        super.extractLabels(g);
        Strain cross = cross(), lonely = lonely();
        if (in(BreedingStationBlockEntity.SLOT_FERTILIZER).isEmpty()) ghost(g, new ItemStack(ModItems.FERTILIZER.get()), BreedingStationBlockEntity.SLOT_FERTILIZER);
        if (cross != null && in(BreedingStationBlockEntity.SLOT_RESULT).isEmpty()) ghost(g, seeds(cross), BreedingStationBlockEntity.SLOT_RESULT);
        if (cross != null) {
            line(g, 0, cross.displayName());
            Component chance = text("chance", menu.data(MachineType.DATA_STATUS));
            g.text(font, chance, PANEL_X + PANEL_W - 5 - font.width(chance), PANEL_Y + 4, 0xFFFFD76A, false);
            Component missing = missing(cross);
            int left = (cross.breedingTicks() - menu.data(MachineType.DATA_PROGRESS)) / 20;
            line(g, 1, menu.data(MachineType.DATA_FERTILIZED) == 1 ? text("failed").copy().withColor(RED)
                    : text("line", Component.translatable("handbook.highcraft.gen." + cross.generation()), cross.kindName()).copy().withColor(GRAY));
            line(g, 2, missing != null ? missing.copy().withColor(RED) : text("left", "%d:%02d".formatted(left / 60, left % 60)).copy().withColor(GREEN));
        } else if (lonely == null) {
            int y = PANEL_Y + 4;
            for (FormattedCharSequence s : font.split(text("empty"), PANEL_W - 10)) {
                g.text(font, s, PANEL_X + 5, y, WHITE, false);
                y += LINE;
            }
        } else if (lonely.children().isEmpty()) {
            line(g, 0, text(lonely == Strain.HEMP ? "hemp" : "none").copy().withColor(RED));
        } else {
            boolean both = !in(BreedingStationBlockEntity.SLOT_MOTHER).isEmpty() && !in(BreedingStationBlockEntity.SLOT_FATHER).isEmpty();
            line(g, 0, text(both ? "mismatch" : "partners", lonely.displayName()).copy().withColor(both ? RED : WHITE));
            List<Strain> children = lonely.children();
            for (int i = 0; i < children.size(); i++) g.fakeItem(seeds(children.get(i).partnerOf(lonely)), partnerX(i), PANEL_Y + 16);
        }
    }

    private @Nullable Component missing(Strain cross) {
        for (int slot : new int[]{BreedingStationBlockEntity.SLOT_MOTHER, BreedingStationBlockEntity.SLOT_FATHER}) {
            if (in(slot).getCount() < BreedingStationBlockEntity.SEEDS) return text("seeds", BreedingStationBlockEntity.SEEDS);
        }
        if (in(BreedingStationBlockEntity.SLOT_FERTILIZER).isEmpty()) return text("fertilizer");
        ItemStack out = in(BreedingStationBlockEntity.SLOT_RESULT);
        return out.isEmpty() || Strain.get(out) == cross && out.getCount() < out.getMaxStackSize() ? null : text("full");
    }

    private void line(GuiGraphicsExtractor g, int row, Component text) { g.text(font, text, PANEL_X + 5, PANEL_Y + 4 + row * LINE, WHITE, false); }

    /** What belongs into an empty slot, pale. */
    private void ghost(GuiGraphicsExtractor g, ItemStack stack, int slot) {
        int x = menu.getSlot(slot).x, y = menu.getSlot(slot).y;
        g.fakeItem(stack, x, y);
        g.nextStratum();
        g.fill(x, y, x + 16, y + 16, 0x908B8B8B);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        Strain lonely = lonely();
        if (lonely == null) return;
        List<Strain> children = lonely.children();
        for (int i = 0; i < children.size(); i++) {
            int x = g.mouseX() - leftPos - partnerX(i), y = g.mouseY() - topPos - PANEL_Y - 16;
            if (x < 0 || x >= 16 || y < 0 || y >= 16) continue;
            Strain child = children.get(i), partner = child.partnerOf(lonely);
            g.setComponentTooltipForNextFrame(font, List.of(partner.displayName(), text("gives", child.displayName()).copy().withStyle(ChatFormatting.GRAY),
                    partner.origin().copy().withStyle(ChatFormatting.DARK_GRAY)), g.mouseX(), g.mouseY());
        }
    }
}
