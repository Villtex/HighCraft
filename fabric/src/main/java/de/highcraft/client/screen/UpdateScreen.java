package de.highcraft.client.screen;

import de.highcraft.client.UpdateClient;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Progress of the update ({@link UpdateClient}), then the button to leave the game. Laid out like the vanilla screen for a lost connection. */
public class UpdateScreen extends Screen {
    private Component shown;

    public UpdateScreen() { super(Component.translatable("gui.highcraft.update.title")); }

    @Override
    protected void init() {
        shown = UpdateClient.message();
        LinearLayout layout = LinearLayout.vertical();
        layout.defaultCellSetting().alignHorizontallyCenter().padding(10);
        layout.addChild(new StringWidget(title, font));
        layout.addChild(new MultiLineTextWidget(shown, font).setMaxWidth(width - 50).setCentered(true));
        layout.defaultCellSetting().padding(2);
        if (UpdateClient.state() == UpdateClient.State.DONE) {
            layout.addChild(Button.builder(Component.translatable("menu.quit"), b -> UpdateClient.quit()).width(200).build());
        }
        layout.addChild(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).width(200).build());
        layout.arrangeElements();
        FrameLayout.centerInRectangle(layout, getRectangle());
        layout.visitWidgets(this::addRenderableWidget);
    }

    @Override
    public void tick() {
        if (!UpdateClient.message().equals(shown)) rebuildWidgets();
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(new JoinMultiplayerScreen(new TitleScreen())); }

    @Override
    public Component getNarrationMessage() { return CommonComponents.joinForNarration(title, shown); }
}
