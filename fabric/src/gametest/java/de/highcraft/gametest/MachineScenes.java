package de.highcraft.gametest;

import de.highcraft.block.BreedingStationBlock;
import de.highcraft.block.MachineBlock;
import de.highcraft.block.MachineType;
import de.highcraft.block.entity.AbstractMachineBlockEntity;
import de.highcraft.block.entity.DryingRackBlockEntity;
import de.highcraft.client.screen.BreedingScreen;
import de.highcraft.client.screen.MachineScreen;
import de.highcraft.drug.Strain;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static de.highcraft.gametest.ClientTests.scene;
import static de.highcraft.gametest.ClientTests.wanted;

/** Machines as models and with their screens. Same places and cameras as mode "geo" of the 1.21.1 DevTest, so the pictures compare directly. */
@SuppressWarnings("UnstableApiUsage")
final class MachineScenes {
    /** The floor, and what stood on Y + 1 in the DevTest stands on Y + 1 here. */
    private static final int Y = -61;
    private static final String[] GEO = {"grinder", "extractor", "lab_station", "press", "grow_tent", "chemical_reactor", "crystallizer", "pill_press",
            "fume_hood", "exhaust_fan", "rosin_press", "brew_kettle", "fermentation_vat", "pot_still", "oak_cask"};
    /** Places in GEO of the machines that have a screen and can run. */
    private static final int[] RUNNING = {0, 1, 2, 3, 4, 5, 6, 7, 10, 11, 12, 13, 14};

    private MachineScenes() {}

    private static BlockPos geoPos(int i) { return new BlockPos(2 + i * 3, Y + 1, 34); }

    private static String tp(double x, double y, double z, double yaw, double pitch) {
        return String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch);
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext game) {
        if (wanted("geo") || wanted("screen")) {
            build(context, game);
            geo(context, game);
            screens(context, game);
        }
        breeding(context, game);
        tents(context, game);
        rack(context, game);
        particles(context, game);
    }

    /** Front row runs, back row stands still. */
    private static void build(ClientGameTestContext context, TestSingleplayerContext game) {
        game.getServer().runCommand(tp(9, Y + 3.2, 29, 0, 28));    // the scene before may have been far away: blocks can only be set where the land is loaded
        context.waitTicks(40);
        List<String> c = new ArrayList<>(List.of("kill @e[type=!player]", tp(9, Y + 3.2, 29, 0, 28), "time set 6000", "gamemode spectator @a",
                "fill -2 " + Y + " 30 50 " + Y + " 46 highcraft:lab_tiles"));
        for (int i = 0; i < GEO.length; i++) {
            BlockPos p = geoPos(i);
            c.add("setblock " + p.getX() + " " + p.getY() + " " + p.getZ() + " highcraft:" + GEO[i] + "[facing=north]");
            c.add("setblock " + p.getX() + " " + p.getY() + " " + (p.getZ() + 5) + " highcraft:" + GEO[i] + "[facing=" + (i % 2 == 0 ? "west" : "south") + "]");
        }
        c.add("fill 28 " + (Y + 1) + " 35 30 " + (Y + 3) + " 35 minecraft:smooth_quartz");
        c.add("setblock 14 " + (Y + 4) + " 34 highcraft:grow_lamp");
        for (String command : c) game.getServer().runCommand(command);
        game.getServer().runOnServer(server -> {
            ItemStack coal = stack(Items.COAL, 64);
            fill(server, 0, stack(ModItems.DRIED_CANNABIS_BUD.get(), 64), coal);
            fill(server, 1, stack(ModItems.DRIED_CANNABIS_BUD.get(), 64), stack(ModItems.SOLVENT.get(), 16), coal);
            fill(server, 2, stack(ModItems.COCA_PASTE.get(), 64), stack(ModItems.REAGENT.get(), 16), stack(ModItems.SOLVENT.get(), 16), coal);
            fill(server, 3, stack(ModItems.CANNABIS_RESIN.get(), 64), coal);
            fill(server, 4, stack(ModItems.CANNABIS_SEEDS.get(), 16), ItemStack.EMPTY, stack(Items.WATER_BUCKET, 1));
            machine(server, geoPos(4)).energyStorage().setStored(20000);
            fill(server, 5, stack(ModItems.PRECURSOR.get(), 64), stack(ModItems.CATALYST.get(), 64), stack(ModItems.SOLVENT.get(), 16), coal);
            fill(server, 6, stack(ModItems.METH_BATCH.get(), 16), stack(Items.BLUE_ICE, 16));
            fill(server, 7, stack(ModItems.MDMA_POWDER.get(), 64), stack(Items.SUGAR, 64), stack(Items.DYE.pink(), 64), coal);
            fill(server, 10, stack(ModItems.DRIED_CANNABIS_BUD.get(), 64), stack(ModItems.ROLLING_PAPER.get(), 64), coal);
            fill(server, 11, stack(ModItems.SWEET_WORT.get(), 16), stack(ModItems.HOPS.get(), 64), ItemStack.EMPTY, coal);
            fill(server, 12, stack(ModItems.HOPPED_WORT.get(), 16), stack(ModItems.YEAST.get(), 64));
            fill(server, 13, stack(ModItems.RAW_SPIRIT.get(), 16), stack(Items.CHARCOAL, 64), coal);
            fill(server, 14, stack(ModItems.YOUNG_WINE.get(), 16), stack(Items.GLASS_BOTTLE, 64));
        });
        context.waitTicks(30);
        context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(true));
        game.getServer().runOnServer(server -> {
            for (int i : RUNNING) {
                if (!server.overworld().getBlockState(geoPos(i)).getValue(MachineBlock.LIT)) throw new AssertionError(GEO[i] + " does not run");
                if (server.overworld().getBlockState(geoPos(i).south(5)).getValue(MachineBlock.LIT)) throw new AssertionError(GEO[i] + " runs without fuel");
            }
        });
    }

    private static void geo(ClientGameTestContext context, TestSingleplayerContext game) {
        scene(context, game, "geo_row_left", tp(9, Y + 3.2, 29, 0, 28));
        scene(context, game, "geo_row_right", tp(23, Y + 3.2, 29, 0, 28));
        scene(context, game, "geo_row_brewery", tp(39, Y + 2.6, 30, 0, 28));
        for (int i = 0; i < GEO.length; i++) {
            double y = Y + 1 + (i == 4 ? 0.3 : 0), pitch = i == 4 ? 14 : 27;
            scene(context, game, "geo_" + GEO[i] + "_a", tp(geoPos(i).getX() + 1.7, y, 32.3, 30, pitch));
            scene(context, game, "geo_" + GEO[i] + "_b", tp(geoPos(i).getX() - 0.7, y, 32.3, -30, pitch));
        }
        scene(context, game, "geo_idle", tp(9, Y + 3, 43.6, 180, 26));
        scene(context, game, "geo_lamp", tp(13, Y + 0.6, 32.8, -40, -45));
        scene(context, game, "geo_night", "time set 18000", tp(13, Y + 3, 29.2, 0, 28));
        scene(context, game, "geo_hand", "time set 6000", "gamemode creative @a", tp(13, Y + 1, 30, 0, 15), "item replace entity @a weapon.mainhand with highcraft:chemical_reactor",
                "summon item 13.5 " + (Y + 1) + " 32.5 {Item:{id:\"highcraft:lab_station\"},PickupDelay:32767,Age:-32768}");
        game.getServer().runCommand("item replace entity @a weapon.mainhand with air");
    }

    /** Opens every machine that runs, and shows the tooltips of the bars. */
    private static void screens(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("screen")) return;
        for (String c : List.of("gamemode creative @a", tp(13, Y + 1, 32, 0, 30), "clear @a", "give @a highcraft:reagent 7")) game.getServer().runCommand(c);
        for (int i : RUNNING) {
            BlockPos pos = geoPos(i);
            game.getServer().runCommand(tp(pos.getX() + 0.5, Y + 1, 32, 0, 30));
            game.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(machine(server, pos)));
            context.waitForScreen(MachineScreen.class);
            // energy, water, arrow: relative to the middle of the screen, in GUI pixels
            MachineType machine = MachineType.values()[context.computeOnClient(mc -> ((MachineScreen) mc.gui.screen()).machine().ordinal())];
            hover(context, 170, 160);
            context.waitTicks(5);
            context.takeScreenshot("hc_screen_" + GEO[i]);
            if (machine == MachineType.GROW_TENT) {
                hover(context, MachineScreen.WATER_X + 3, MachineScreen.WATER_Y + 20);
                context.takeScreenshot("hc_screen_tip_water");
            } else if (machine == MachineType.REACTOR) {
                hover(context, MachineScreen.ENERGY_X + 3, MachineScreen.ENERGY_Y + 20);
                context.takeScreenshot("hc_screen_tip_energy");
            } else if (machine == MachineType.PRESS) {
                hover(context, machine.arrowPos[0] + 5, machine.arrowPos[1] + 5);
                context.takeScreenshot("hc_screen_tip_progress");
            }
            context.runOnClient(mc -> mc.player.closeContainer());
            context.waitTicks(2);
        }
    }

    private static void hover(ClientGameTestContext context, int x, int y) {
        double[] at = context.computeOnClient(mc -> {
            double scale = mc.getWindow().getGuiScale();
            return new double[] {(mc.getWindow().getGuiScaledWidth() / 2.0 - 88 + x) * scale, (mc.getWindow().getGuiScaledHeight() / 2.0 - 83 + y) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
    }

    /** The breeding station: running from three sides, standing still, as an item, and its screen in all cases (-Pscene=breeding). */
    private static void breeding(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("breeding")) return;
        BlockPos on = new BlockPos(80, Y + 1, 0), off = on.east(7);
        game.getServer().runCommand(tp(80.5, Y + 2.5, -6, 0, 15));
        context.waitTicks(40);
        for (String c : List.of("time set 6000", "gamemode creative @a", "clear @a", "fill 74 " + Y + " -8 92 " + Y + " 6 grass_block")) game.getServer().runCommand(c);
        game.getServer().runOnServer(server -> {
            BlockState state = ModBlocks.BREEDING_STATION.get().defaultBlockState();
            BreedingStationBlock.build(server.overworld(), on, state);
            BreedingStationBlock.build(server.overworld(), off, state);
            breed(server, on, Strain.BLUEBERRY, 9, Strain.HAZE, 5, 9);
        });
        scene(context, game, "breeding_front", tp(80.5, Y + 1.6, -4.5, 0, 8));
        scene(context, game, "breeding_side", tp(84.6, Y + 2.6, -3.6, 45, 20));
        scene(context, game, "breeding_back", tp(77, Y + 2.6, 4.8, -145, 20));
        scene(context, game, "breeding_both", tp(84, Y + 3, -6, 0, 18));
        scene(context, game, "breeding_night", "time set 18000", tp(84.6, Y + 2.6, -3.6, 45, 20));
        game.getServer().runCommand("item replace entity @a weapon.mainhand with highcraft:breeding_station");
        context.waitTicks(20);
        scene(context, game, "breeding_hand", "time set 6000", tp(84, Y + 1, -6, 180, 10));

        Object[][] cases = {{"empty", Strain.HEMP, 0, Strain.HEMP, 0, 0}, {"one", Strain.BLUEBERRY, 9, Strain.HEMP, 0, 0}, {"mismatch", Strain.COOKIES, 9, Strain.HAZE, 3, 1},
                {"few", Strain.WEDDING_CAKE, 9, Strain.GELATO, 1, 1}, {"fertilizer", Strain.GRANDDADDY_PURPLE, 9, Strain.DURBAN_POISON, 9, 0}, {"runs", Strain.BLUEBERRY, 9, Strain.HAZE, 5, 9}};
        for (Object[] c : cases) {
            game.getServer().runCommand(tp(80.5, Y + 1, -4, 0, 8));
            game.getServer().runOnServer(server -> {
                breed(server, on, (Strain) c[1], (int) c[2], (Strain) c[3], (int) c[4], (int) c[5]);
                server.getPlayerList().getPlayers().getFirst().openMenu(machine(server, on));
            });
            context.waitForScreen(BreedingScreen.class);
            hover(context, c[0].equals("one") ? 15 + 40 : 170, c[0].equals("one") ? 68 : 160);
            context.waitTicks(10);
            context.takeScreenshot("hc_breeding_screen_" + c[0]);
            context.runOnClient(mc -> mc.player.closeContainer());
            context.waitTicks(2);
        }
    }

    private static void breed(MinecraftServer server, BlockPos pos, Strain a, int n, Strain b, int m, int fertilizer) {
        var inv = machine(server, pos).inventory();
        inv.setItem(0, Strain.set(stack(ModItems.CANNABIS_SEEDS.get(), n), a));
        inv.setItem(1, Strain.set(stack(ModItems.CANNABIS_SEEDS.get(), m), b));
        inv.setItem(2, stack(ModItems.FERTILIZER.get(), fertilizer));
    }

    /** Grown plants, and a tent without room for its upper half. */
    private static void tents(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("tent")) return;
        String[] plants = {"cannabis_crop", "poppy_crop", "tobacco_crop", "cannabis_crop"};
        float[] progress = {0.95f, 0.99f, 0.99f, 0.5f};
        for (int i = 0; i < 5; i++) {
            int x = 40 + i * 2;
            if (i == 4) game.getServer().runCommand("setblock " + x + " " + (Y + 2) + " 0 stone");
            else game.getServer().runCommand("setblock " + x + " " + (Y + 2) + " 0 highcraft:grow_tent[facing=north,half=upper] strict");
            game.getServer().runCommand("setblock " + x + " " + (Y + 1) + " 0 highcraft:grow_tent[facing=north,half=lower] strict");
        }
        game.getConnection().waitForClientboundPackets();
        context.waitTicks(5);
        context.runOnClient(mc -> { // the server would take a plant without seeds away again
            for (int i = 0; i < 4; i++) {
                CompoundTag tag = new CompoundTag();
                tag.putString("Display", "highcraft:" + plants[i]);
                tag.putFloat("DisplayProgress", progress[i]);
                BlockEntity tent = mc.level.getBlockEntity(new BlockPos(40 + i * 2, Y + 1, 0));
                tent.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, mc.level.registryAccess(), tag));
            }
        });
        scene(context, game, "tents", "time set 6000", "gamemode creative @a", tp(44.5, Y + 1, -4, 0, 0));
        scene(context, game, "tent_close", tp(41.5, Y + 1, -2.6, 0, 2));
    }

    private static void rack(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("rack")) return;
        int[] x = {60, 62, 64, 66};
        String[] facing = {"north", "east", "south", "west"};
        for (int i = 0; i < 4; i++) game.getServer().runCommand("setblock " + x[i] + " " + (Y + 1) + " 0 highcraft:drying_rack[facing=" + facing[i] + "]");
        game.getServer().runOnServer(server -> {
            for (int k : x) {
                DryingRackBlockEntity rack = (DryingRackBlockEntity) server.overworld().getBlockEntity(new BlockPos(k, Y + 1, 0));
                for (ItemLike item : List.of(ModItems.CANNABIS_BUD.get(), ModItems.TOBACCO_LEAF.get(), ModItems.COCA_LEAVES.get(), ModItems.MAGIC_MUSHROOM.get())) {
                    rack.addItem(new ItemStack(item));
                }
            }
        });
        scene(context, game, "rack", "time set 6000", "gamemode creative @a", tp(63.5, Y + 1, -2.8, 0, 22));
    }

    private static void particles(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!wanted("particles")) return;
        for (String c : List.of("gamemode creative @a", tp(80.5, Y + 1, -4, 0, 0))) game.getServer().runCommand(c);
        context.waitTicks(10);
        scene(context, game, "particles", "particle highcraft:smoke_puff 78.5 " + (Y + 2) + " 0 0.3 0.3 0.3 0 25 force @a",
                "particle highcraft:trip_sparkle 82.5 " + (Y + 2) + " 0 0.8 0.8 0.8 0 60 force @a");
        context.waitTicks(25);
        context.takeScreenshot("hc_particles_later");
    }

    private static ItemStack stack(ItemLike item, int n) { return new ItemStack(item, n); }

    private static AbstractMachineBlockEntity machine(MinecraftServer server, BlockPos pos) {
        return (AbstractMachineBlockEntity) server.overworld().getBlockEntity(pos);
    }

    private static void fill(MinecraftServer server, int machine, ItemStack... stacks) {
        var inventory = machine(server, geoPos(machine)).inventory();
        for (int i = 0; i < stacks.length; i++) if (!stacks[i].isEmpty()) inventory.setItem(i, stacks[i].copy());
    }
}
