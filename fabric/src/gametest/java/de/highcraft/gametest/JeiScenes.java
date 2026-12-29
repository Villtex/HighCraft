package de.highcraft.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import de.highcraft.block.MachineType;
import de.highcraft.client.screen.MachineScreen;
import de.highcraft.compat.jei.HighCraftJeiPlugin;
import de.highcraft.registry.ModItems;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IRecipesGui;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/** Only with JEI (-Pmods): all categories, a click on the progress arrow of a machine and the "+" button. */
@SuppressWarnings("UnstableApiUsage")
final class JeiScenes {
    private static final BlockPos GRINDER = new BlockPos(100, -60, 0);

    private JeiScenes() {}

    static void run(ClientGameTestContext context, TestSingleplayerContext game) {
        context.waitFor(mc -> HighCraftJeiPlugin.runtime != null, 200);
        // as many as there are files in data/highcraft/recipe
        Map<IRecipeType<?>, Integer> types = new java.util.LinkedHashMap<>(Map.of(HighCraftJeiPlugin.DRYING, 5, HighCraftJeiPlugin.GRINDING, 9, HighCraftJeiPlugin.EXTRACTING, 6,
                HighCraftJeiPlugin.LAB, 5, HighCraftJeiPlugin.PRESSING, 3, HighCraftJeiPlugin.GROWING, 7, HighCraftJeiPlugin.REACTING, 2,
                HighCraftJeiPlugin.CRYSTALLIZING, 2, HighCraftJeiPlugin.PILL_PRESSING, 4, HighCraftJeiPlugin.ROSIN_PRESSING, 2));
        types.putAll(Map.of(HighCraftJeiPlugin.BREWING, 3, HighCraftJeiPlugin.FERMENTING, 5, HighCraftJeiPlugin.DISTILLING, 3, HighCraftJeiPlugin.AGING, 2, HighCraftJeiPlugin.BREEDING, 18));
        for (IRecipeType<?> type : types.keySet()) {
            context.runOnClient(mc -> {
                long known = HighCraftJeiPlugin.runtime.getRecipeManager().createRecipeLookup(type).get().count();
                if (known != types.get(type)) throw new AssertionError("JEI knows " + known + " recipes of " + type.getUid());
                gui().showTypes(List.of(type));
            });
            context.waitTicks(5);
            context.takeScreenshot("hc_mods_jei_" + type.getUid().getPath());
            context.setScreen(() -> null);
        }

        for (String c : List.of("gamemode survival @a", "tp @a 100.5 -60 -2 0 30", "clear @a", "give @a highcraft:dried_cannabis_bud 9",
                "setblock 100 -60 0 highcraft:grinder[facing=north]")) game.getServer().runCommand(c);
        game.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu((MenuProvider) server.overworld().getBlockEntity(GRINDER)));
        context.waitForScreen(MachineScreen.class);
        context.waitTicks(5);
        int[] arrow = MachineType.GRINDER.arrowPos;
        click(context, context.computeOnClient(mc -> new int[]{(mc.getWindow().getGuiScaledWidth() - 176) / 2 + arrow[0] + 8,
                (mc.getWindow().getGuiScaledHeight() - 166) / 2 + arrow[1] + 8}));
        context.waitFor(mc -> gui().isOpen(), 40);
        context.waitTicks(5);
        context.takeScreenshot("hc_mods_jei_arrow");
        // the "+" of the recipe that takes the buds
        click(context, context.computeOnClient(mc -> {
            for (IRecipeLayoutDrawable<?> layout : gui().getVisibleRecipeLayouts()) {
                boolean buds = layout.getRecipeSlotsView().getSlotViews().getFirst().getItemStacks().anyMatch(s -> s.is(ModItems.DRIED_CANNABIS_BUD.get()));
                Rect2i at = layout.getRecipeTransferButtonArea(), recipe = layout.getRect();
                if (buds) return new int[]{recipe.getX() + at.getX() + at.getWidth() / 2, recipe.getY() + at.getY() + at.getHeight() / 2};
            }
            throw new AssertionError("no recipe for dried buds behind the arrow");
        }));
        context.waitTicks(20);
        context.takeScreenshot("hc_mods_jei_transfer");
        context.runOnClient(mc -> {
            ItemStack input = mc.player.containerMenu.getSlot(0).getItem();
            if (!input.is(ModItems.DRIED_CANNABIS_BUD.get())) throw new AssertionError("JEI put " + input + " into the grinder");
        });
        context.runOnClient(mc -> mc.player.closeContainer());
        game.getServer().runCommand("gamemode creative @a");
    }

    private static IRecipesGui gui() { return HighCraftJeiPlugin.runtime.getRecipesGui(); }

    private static void click(ClientGameTestContext context, int[] at) {
        double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
        context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }
}
