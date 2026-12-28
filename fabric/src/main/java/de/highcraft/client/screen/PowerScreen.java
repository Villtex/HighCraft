package de.highcraft.client.screen;

import de.highcraft.HighCraft;
import de.highcraft.power.FuseBoxBlockEntity;
import de.highcraft.power.PowerBlockEntity;
import de.highcraft.power.PowerMenu;
import de.highcraft.power.PowerType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Generator, biogas tank and fuse box. The pictures lie like in {@link MachineScreen}: flame (or bubbles) at (176, 0), full energy bar at (176, 31). */
public class PowerScreen extends AbstractContainerScreen<PowerMenu> {
    private static final int GREEN = 0xFF2E7D32, RED = 0xFFB02020, TEXT = 0xFF404040, FLAME_X = 81, FLAME_Y = 26;

    private final Identifier texture;
    private Button flip;

    public PowerScreen(PowerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
        this.texture = HighCraft.id("textures/gui/" + menu.type().id + ".png");
        this.inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        if (menu.type() == PowerType.FUSE_BOX) {
            flip = addRenderableWidget(Button.builder(Component.empty(), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0))
                    .bounds(leftPos + 116, topPos + 48, 52, 18).build());
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (flip != null) flip.setMessage(text(menu.data(PowerMenu.STATE) == PowerMenu.ON ? "switch_off" : "switch_on"));
    }

    private static Component text(String key, Object... args) { return Component.translatable("gui.highcraft.power." + key, args); }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        blit(g, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (menu.type() == PowerType.FUSE_BOX) return;
        int max = menu.data(PowerMenu.BURN_MAX), burn = menu.data(PowerMenu.BURN);
        if (max > 0 && burn > 0) {
            int h = Math.max(1, burn * 13 / max);
            blit(g, leftPos + FLAME_X, topPos + FLAME_Y + 13 - h, 176, 13 - h, 14, h + 1);
        }
        int bar = Math.round(menu.data(PowerMenu.ENERGY) * 10f / menu.type().capacity * MachineScreen.BAR_H);
        if (bar > 0) blit(g, leftPos + MachineScreen.ENERGY_X, topPos + MachineScreen.ENERGY_Y + MachineScreen.BAR_H - bar, 176, 31 + MachineScreen.BAR_H - bar, MachineScreen.BAR_W, bar);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        super.extractLabels(g);
        int rate = menu.data(PowerMenu.RATE);
        if (menu.type() != PowerType.FUSE_BOX) {
            g.text(font, text("rate", rate), 108, 48, rate > 0 ? GREEN : TEXT, false);
            return;
        }
        int state = menu.data(PowerMenu.STATE), used = menu.data(PowerMenu.USED), percent = (short) menu.data(PowerMenu.PERCENT);
        g.text(font, text("made", rate), 10, 20, TEXT, false);
        g.text(font, text("used", used, FuseBoxBlockEntity.LIMIT), 10, 32, used > FuseBoxBlockEntity.LIMIT ? RED : TEXT, false);
        g.text(font, percent < 0 ? text("no_battery") : text("charge", percent), 10, 44, TEXT, false);
        g.text(font, text("state." + state), 10, 58, state == PowerMenu.ON ? GREEN : RED, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int x = g.mouseX() - leftPos - MachineScreen.ENERGY_X, y = g.mouseY() - topPos - MachineScreen.ENERGY_Y;
        if (menu.type() == PowerType.FUSE_BOX || x < 0 || y < 0 || x >= MachineScreen.BAR_W || y >= MachineScreen.BAR_H) return;
        g.setTooltipForNextFrame(font, Component.translatable("message.highcraft.power.battery", PowerBlockEntity.number(menu.data(PowerMenu.ENERGY) * 10L),
                PowerBlockEntity.number(menu.type().capacity)), g.mouseX(), g.mouseY());
    }

    private void blit(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, w, h, 256, 256);
    }
}
