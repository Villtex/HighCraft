package de.highcraft.client;

import de.highcraft.client.screen.DrugReportScreen;
import de.highcraft.config.HighCraftConfig;
import de.highcraft.drug.DrugPayloads;
import de.highcraft.drug.DrugType;
import de.highcraft.drug.Withdrawal;
import de.highcraft.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A slot left of the hotbar with what the player misses. The bar below fills up: yellow while the craving grows, red in the withdrawal,
 * then the slot shakes as well. The arrow says whether it gets worse or better. Nothing to see while clean or satisfied.
 */
public final class CravingHud {
    private static final Identifier SLOT = Identifier.withDefaultNamespace("hud/hotbar_offhand_left");
    private static final int DARK = 0xFF1A1418, YELLOW = 0xFFF2C14E, RED = 0xFFE5383B, GREEN = 0xFF7BD88F;

    private static DrugPayloads.Craving craving = DrugPayloads.Craving.NONE;

    private CravingHud() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(DrugPayloads.Craving.TYPE, (payload, ctx) -> craving = payload);
        ClientPlayNetworking.registerGlobalReceiver(DrugPayloads.Report.TYPE, (report, ctx) -> ctx.client().gui.setScreen(new DrugReportScreen(report)));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> craving = DrugPayloads.Craving.NONE);
    }

    /** What stands for a substance in the display and in the report. */
    public static ItemStack icon(DrugType type) {
        Item item = switch (type) {
            case CANNABIS -> ModItems.JOINT.get();
            case NICOTINE -> ModItems.CIGARETTE.get();
            case COCAINE -> ModItems.COCAINE.get();
            case OPIATES -> ModItems.MORPHINE_SYRINGE.get();
            case PSILOCYBIN -> ModItems.MAGIC_MUSHROOM.get();
            case LSD -> ModItems.LSD_BLOTTER.get();
            case METH -> ModItems.CRYSTAL_METH.get();
            case MDMA -> ModItems.ECSTASY_PILL_PINK.get();
            case ALCOHOL -> ModItems.BEER.get();
        };
        return new ItemStack(item);
    }

    static void render(GuiGraphicsExtractor g) {
        if (craving.drug() < 0 || craving.level() == 0 || !HighCraftConfig.CRAVING_DISPLAY.get()) return;
        Withdrawal.Phase phase = craving.stage();
        boolean withdrawal = phase.isWithdrawal();
        float strength = craving.strength(), time = DrugVisuals.time(g.partialTicks());
        // left of the hotbar, the slot of the second hand and the attack indicator
        int x = g.guiWidth() / 2 - 91 - 29 - 30, y = g.guiHeight() - 23;
        int color = withdrawal ? ARGB.srgbLerp(0.5f + 0.5f * Mth.sin(time * 5f), RED, 0xFFFF8A80) : YELLOW;
        g.pose().pushMatrix();
        if (withdrawal) g.pose().translate(Mth.sin(time * 37f) * strength * 1.4f, Mth.sin(time * 29f) * strength);
        g.blitSprite(GuiPipeline.TEXTURED, SLOT, x, y - 4, 29, 24);
        g.fakeItem(icon(craving.substance()), x + 3, y);
        g.pose().popMatrix();
        g.fill(x, y + 19, x + 22, y + 22, DARK);
        g.fill(x + 1, y + 20, x + 1 + Math.max(1, Math.round(20 * strength)), y + 21, color);
        if (phase == Withdrawal.Phase.FADING) arrow(g, x + 25, y + 7, false, GREEN);
        else arrow(g, x + 25, y + 7, true, color);
    }

    private static void arrow(GuiGraphicsExtractor g, int x, int y, boolean up, int color) {
        for (int i = 0; i < 3; i++) {
            int row = up ? i : 2 - i;
            g.fill(x - i - 1, y + row - 1, x + i + 2, y + row + 2, DARK);
        }
        for (int i = 0; i < 3; i++) {
            int row = up ? i : 2 - i;
            g.fill(x - i, y + row, x + i + 1, y + row + 1, color);
        }
    }
}
