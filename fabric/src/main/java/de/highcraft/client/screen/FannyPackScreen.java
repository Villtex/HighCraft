package de.highcraft.client.screen;

import de.highcraft.HighCraft;
import de.highcraft.menu.FannyPackMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class FannyPackScreen extends AbstractContainerScreen<FannyPackMenu> {
    private static final Identifier TEXTURE = HighCraft.id("textures/gui/fanny_pack.png");

    public FannyPackScreen(FannyPackMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 114 + FannyPackMenu.ROWS * 18);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        g.blit(GuiPipeline.TEXTURED, TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
    }
}
