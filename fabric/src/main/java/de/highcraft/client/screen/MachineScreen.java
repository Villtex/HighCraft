package de.highcraft.client.screen;

import de.highcraft.HighCraft;
import de.highcraft.block.MachineType;
import de.highcraft.block.entity.GrowTentBlockEntity;
import de.highcraft.menu.MachineMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared screen of all machines. Texture layout ({@code textures/gui/<machine>.png}):
 * <ul>
 *     <li>(176, 0)  14x14 flame (full)</li>
 *     <li>(176, 14) 24x17 arrow (full)</li>
 *     <li>(176, 31) 10x52 energy bar (full)</li>
 *     <li>(186, 31) 10x52 water tank (full)</li>
 * </ul>
 */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    public static final int ENERGY_X = 8, ENERGY_Y = 17, BAR_W = 10, BAR_H = 52;
    public static final int WATER_X = 24, WATER_Y = 17;
    private final Identifier texture;

    public MachineScreen(MachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
        this.texture = HighCraft.id("textures/gui/" + menu.machine().id + ".png");
        this.inventoryLabelY = this.imageHeight - 94;
    }

    public MachineType machine() { return menu.machine(); }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = (imageWidth - font.width(title)) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        int x = leftPos, y = topPos;
        blit(g, x, y, 0, 0, imageWidth, imageHeight);
        MachineType m = menu.machine();

        // Flame
        if (m.flamePos != null && menu.burn() > 0) {
            int h = Math.max(1, Math.round(menu.burn() * 13)) ;
            blit(g, x + m.flamePos[0], y + m.flamePos[1] + 13 - h, 176, 13 - h, 14, h + 1);
        }
        // Progress arrow
        int w = Math.round(menu.progress() * 24);
        if (w > 0) blit(g, x + m.arrowPos[0], y + m.arrowPos[1], 176, 14, w, 17);
        // Energy
        int eh = m.isPassive() ? 0 : Math.round(menu.energyFraction() * BAR_H);
        if (eh > 0) blit(g, x + ENERGY_X, y + ENERGY_Y + BAR_H - eh, 176, 31 + BAR_H - eh, BAR_W, eh);
        // Water (grow tent)
        if (m == MachineType.GROW_TENT) {
            int wh = Math.round(menu.waterFraction() * BAR_H);
            if (wh > 0) blit(g, x + WATER_X, y + WATER_Y + BAR_H - wh, 186, 31 + BAR_H - wh, BAR_W, wh);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        super.extractLabels(g);
        if (menu.machine() == MachineType.REACTOR) {
            boolean vent = menu.data(MachineType.DATA_STATUS) == 1;
            g.text(font, Component.translatable(vent ? "gui.highcraft.ventilated" : "gui.highcraft.not_ventilated"),
                    98, 64, vent ? 0xFF2E7D32 : 0xFFB02020, false);
        } else if (menu.machine() == MachineType.CRYSTALLIZER) {
            int cool = menu.data(MachineType.DATA_STATUS);
            g.text(font, Component.translatable("gui.highcraft.cooling." + cool), 80, 64, cool == 0 ? 0xFFB02020 : 0xFF1E5AA8, false);
        }
        if (menu.machine() == MachineType.VAT || menu.machine() == MachineType.CASK) {
            int status = menu.data(MachineType.DATA_STATUS);
            boolean vat = menu.machine() == MachineType.VAT;
            Component text = Component.translatable("gui.highcraft." + (vat ? "vat." : "cask.") + status);
            g.text(font, text, (imageWidth - font.width(text)) / 2, 64, status == 1 ? 0xFF2E7D32 : vat && status == 0 ? 0xFF1E5AA8 : vat ? 0xFFB02020 : 0xFF6D4C41, false);
        }
        if (menu.machine() == MachineType.GROW_TENT) {
            int light = menu.data(MachineType.DATA_LIGHT);
            Component text = Component.translatable("gui.highcraft.light." + light);
            int color = light == GrowTentBlockEntity.LIGHT_NONE ? 0xFFB02020 : 0xFF2E7D32;
            g.text(font, text, 98, 64, color, false);
            if (menu.data(MachineType.DATA_FERTILIZED) == 1) {
                g.text(font, Component.translatable("gui.highcraft.fertilized"), 62, 18, 0xFF6D4C41, false);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int rx = g.mouseX() - leftPos, ry = g.mouseY() - topPos;
        MachineType m = menu.machine();
        List<Component> tip = new ArrayList<>();
        if (!m.isPassive() && in(rx, ry, ENERGY_X, ENERGY_Y, BAR_W, BAR_H)) {
            tip.add(Component.translatable("gui.highcraft.energy", menu.data(MachineType.DATA_ENERGY), MachineType.ENERGY_CAPACITY));
            tip.add(Component.translatable("gui.highcraft.energy_hint").withStyle(ChatFormatting.GRAY));
        } else if (m == MachineType.GROW_TENT && in(rx, ry, WATER_X, WATER_Y, BAR_W, BAR_H)) {
            tip.add(Component.translatable("gui.highcraft.water", menu.data(MachineType.DATA_WATER), MachineType.WATER_CAPACITY));
        } else if (in(rx, ry, m.arrowPos[0], m.arrowPos[1], 24, 17)) {
            tip.add(Component.translatable("gui.highcraft.progress", Math.round(menu.progress() * 100)));
        }
        if (!tip.isEmpty()) g.setComponentTooltipForNextFrame(font, tip, g.mouseX(), g.mouseY());
    }

    private void blit(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, w, h, 256, 256);
    }

    private static boolean in(int x, int y, int rx, int ry, int w, int h) {
        return x >= rx && x < rx + w && y >= ry && y < ry + h;
    }
}
