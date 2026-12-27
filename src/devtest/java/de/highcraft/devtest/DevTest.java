package de.highcraft.devtest;

import de.highcraft.HighCraft;
import de.highcraft.block.entity.DryingRackBlockEntity;
import de.highcraft.block.entity.GrowTentBlockEntity;
import de.highcraft.compat.jei.HighCraftJeiPlugin;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModCreativeTabs;
import de.highcraft.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Development only: builds a test scene, takes screenshots of plants, machines, GUIs, JEI and effects
 * and quits the game. Only active with -Dhighcraft.devtest=true.
 */
@Mod(value = "highcraft_devtest", dist = Dist.CLIENT)
public class DevTest {
    private static final int Y = 120;
    private final List<Step> steps = new ArrayList<>();
    private int index = 0;
    private int wait = 0;
    private int ticks = 0;

    private record Step(int delay, Consumer<Minecraft> action, java.util.function.Predicate<Minecraft> until) {}
    private int waited = 0;

    public DevTest(IEventBus modBus) {
        if (!Boolean.getBoolean("highcraft.devtest")) return;
        buildPlan();
        NeoForge.EVENT_BUS.addListener(this::onTick);
    }

    private void step(int delay, Consumer<Minecraft> action) { steps.add(new Step(delay, action, null)); }

    /** Waits (max. 900 ticks) until the condition is met. */
    private void waitUntil(java.util.function.Predicate<Minecraft> cond) { steps.add(new Step(0, mc -> {}, cond)); }

    private void effectShot(String id, int index, String name) {
        step(5, mc -> cmd(mc, "effect clear Dev"));
        waitUntil(mc -> !de.highcraft.client.DrugVisuals.anyActive());
        step(10, mc -> cmd(mc, "effect give Dev highcraft:" + id + " 120 1 true"));
        waitUntil(mc -> de.highcraft.client.DrugVisuals.get(index, 1f) > 0.75f);
        step(30, mc -> {});
        step(20, mc -> {
            HighCraft.LOGGER.info("[DevTest] {} intensity={}", id, de.highcraft.client.DrugVisuals.get(index, 1f));
            shot(mc, name);
        });
    }

    private boolean worldRequested;

    /**
     * Fresh checkout: the quick-play world "hctest" doesn't exist yet (quick play then shows an error screen).
     * Create it through the normal client world creation - a flat creative world with cheats.
     */
    private void createTestWorld(Minecraft mc) {
        worldRequested = true;
        HighCraft.LOGGER.info("[DevTest] world 'hctest' missing - creating a flat test world");
        var rules = new net.minecraft.world.level.GameRules();
        var settings = new net.minecraft.world.level.LevelSettings("hctest", net.minecraft.world.level.GameType.CREATIVE, false,
                net.minecraft.world.Difficulty.PEACEFUL, true, rules, net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("hctest", settings,
                new net.minecraft.world.level.levelgen.WorldOptions(1L, false, false),
                registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
                        .getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions(),
                new net.minecraft.client.gui.screens.TitleScreen());
    }

    private void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null && !worldRequested && mc.getOverlay() == null && mc.screen != null) {
            if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
                // First launch of a fresh run dir: the onboarding screen blocks quick play - skip it and open the world
                mc.options.onboardAccessibility = false;
                mc.options.save();
                if (mc.getLevelSource().levelExists("hctest")) {
                    worldRequested = true;
                    mc.createWorldOpenFlows().openWorld("hctest", () -> mc.setScreen(new net.minecraft.client.gui.screens.TitleScreen()));
                    return;
                }
            }
            if (!mc.getLevelSource().levelExists("hctest")) {
                createTestWorld(mc);
                return;
            }
        }
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) return;
        if (++ticks < 60) return;
        if (wait > 0) { wait--; return; }
        if (index >= steps.size()) return;
        Step s = steps.get(index);
        if (s.until != null) {
            if (!s.until.test(mc) && ++waited < 900) return;
            waited = 0;
        }
        index++;
        try {
            s.action.accept(mc);
        } catch (Throwable t) {
            HighCraft.LOGGER.error("[DevTest] step {} failed", index, t);
        }
        wait = s.delay;
    }

    // ------------------------------------------------------------------
    private static void cmd(Minecraft mc, String c) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withPermission(4).withSuppressedOutput(), c));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "hc_" + name + ".png", mc.getMainRenderTarget(), msg -> HighCraft.LOGGER.info("[DevTest] Screenshot {}", name));
    }

    private static void tp(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        cmd(mc, String.format(java.util.Locale.ROOT, "tp Dev %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
    }

    private static String setb(int x, int y, int z, String state) {
        return "setblock " + x + " " + y + " " + z + " " + state;
    }

    private void buildPlan() {
        boolean onlyEffects = "effects".equals(System.getProperty("highcraft.devtest.only"));
        // --- Prepare the world ---
        step(5, mc -> {
            for (String c : new String[]{"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule randomTickSpeed 0",
                    "gamerule doMobSpawning false", "time set 6000", "weather clear", "gamemode creative Dev",
                    "fill -4 " + (Y - 1) + " -4 40 " + (Y - 1) + " 40 minecraft:smooth_stone",
                    "fill -4 " + Y + " -4 40 " + Y + " 40 minecraft:grass_block",
                    "fill -4 " + (Y + 1) + " -4 40 " + (Y + 8) + " 40 minecraft:air"}) cmd(mc, c);
        });
        step(5, mc -> {
            List<String> c = new ArrayList<>();
            // Row 1: cannabis 0..7
            c.add("fill 0 " + Y + " 0 15 " + Y + " 0 minecraft:farmland[moisture=7]");
            for (int a = 0; a < 8; a++) {
                c.add(setb(a * 2, Y + 1, 0, "highcraft:cannabis_crop[age=" + a + ",half=lower]"));
                if (a >= 4) c.add(setb(a * 2, Y + 2, 0, "highcraft:cannabis_crop[age=" + a + ",half=upper]"));
            }
            // Row 2: tobacco
            c.add("fill 0 " + Y + " 3 15 " + Y + " 3 minecraft:farmland[moisture=7]");
            for (int a = 0; a < 8; a++) c.add(setb(a * 2, Y + 1, 3, "highcraft:tobacco_crop[age=" + a + "]"));
            // Row 3: poppy
            c.add("fill 0 " + Y + " 6 15 " + Y + " 6 minecraft:farmland[moisture=7]");
            for (int a = 0; a < 8; a++) c.add(setb(a * 2, Y + 1, 6, "highcraft:poppy_crop[age=" + a + "]"));
            // Row 4: coca + mushrooms + wild plants
            for (int a = 0; a < 5; a++) c.add(setb(a * 2, Y + 1, 9, "highcraft:coca_bush[age=" + a + "]"));
            c.add("fill 10 " + Y + " 9 15 " + Y + " 9 minecraft:mycelium");
            for (int a = 0; a < 3; a++) c.add(setb(10 + a * 2, Y + 1, 9, "highcraft:magic_mushroom[age=" + a + "]"));
            c.add(setb(0, Y + 1, 12, "highcraft:wild_cannabis")); c.add(setb(2, Y + 1, 12, "highcraft:wild_tobacco"));
            c.add(setb(4, Y + 1, 12, "highcraft:wild_coca")); c.add(setb(6, Y + 1, 12, "highcraft:wild_poppy"));
            // Row 5: machines
            int z = 16;
            c.add(setb(0, Y + 1, z, "highcraft:drying_rack[facing=north]"));
            c.add(setb(2, Y + 1, z, "highcraft:grinder[facing=north,lit=true]"));
            c.add(setb(4, Y + 1, z, "highcraft:extractor[facing=north,lit=true]"));
            c.add(setb(6, Y + 1, z, "highcraft:lab_station[facing=north,lit=true]"));
            c.add(setb(8, Y + 1, z, "highcraft:press[facing=north,lit=false]"));
            c.add(setb(10, Y + 1, z, "highcraft:grow_tent[facing=north,half=lower,lit=true]"));
            c.add(setb(10, Y + 2, z, "highcraft:grow_tent[facing=north,half=upper,lit=true]"));
            c.add(setb(12, Y + 1, z, "highcraft:bong[facing=north,water=true,load=cannabis]"));
            c.add(setb(14, Y + 1, z, "highcraft:precision_scale[facing=north]"));
            c.add(setb(2, Y + 1, z + 3, "highcraft:grinder[facing=north,lit=false]"));
            c.add(setb(4, Y + 1, z + 3, "highcraft:extractor[facing=north,lit=false]"));
            c.add(setb(6, Y + 1, z + 3, "highcraft:lab_station[facing=north,lit=false]"));
            c.add(setb(8, Y + 1, z + 3, "highcraft:press[facing=north,lit=true]"));
            c.add(setb(10, Y + 1, z + 3, "highcraft:grow_tent[facing=north,half=lower,lit=false]"));
            c.add(setb(10, Y + 2, z + 3, "highcraft:grow_tent[facing=north,half=upper,lit=false]"));
            c.add(setb(12, Y + 1, z + 3, "highcraft:bong[facing=north,water=false,load=empty]"));
            // Grow lamp above the cannabis
            c.add(setb(14, Y + 4, 0, "highcraft:grow_lamp"));
            // Villager
            c.add("summon minecraft:villager 18 " + (Y + 1) + " 16 {NoAI:1b,Rotation:[180f,0f],VillagerData:{profession:\"highcraft:dealer\",level:3,type:\"minecraft:plains\"}}");
            c.add("summon minecraft:villager 20 " + (Y + 1) + " 16 {NoAI:1b,Rotation:[180f,0f],VillagerData:{profession:\"highcraft:grower\",level:3,type:\"minecraft:savanna\"}}");
            c.add("summon minecraft:villager 22 " + (Y + 1) + " 16 {NoAI:1b,Rotation:[180f,0f],VillagerData:{profession:\"highcraft:dealer\",level:1,type:\"minecraft:taiga\"}}");
            // Item wall with invisible frames (shows the 3D item models)
            c.add("fill 0 " + (Y + 1) + " 25 15 " + (Y + 4) + " 25 minecraft:smooth_quartz");
            String[] items = {"joint", "spliff", "cigarette", "cigar", "smoking_pipe", "lighter", "empty_syringe", "morphine_syringe",
                    "cannabis_bud", "dried_cannabis_bud", "magic_mushroom", "poppy_pod", "hashish", "lsd_blotter", "solvent", "coca_tea"};
            for (int i = 0; i < items.length; i++) {
                int x = 2 + (i % 8) * 1;
                int y = Y + 3 - (i / 8);
                c.add("summon minecraft:item_frame " + (x + 2) + " " + y + " 24 {Facing:2b,Fixed:1b,Invisible:1b,Item:{id:\"highcraft:" + items[i] + "\",count:1}}");
            }
            for (String s : c) cmd(mc, s);
        });
        // Fill drying rack + grow tent (server side)
        step(10, mc -> mc.getSingleplayerServer().execute(() -> {
            ServerLevel level = mc.getSingleplayerServer().overworld();
            if (level.getBlockEntity(new BlockPos(0, Y + 1, 16)) instanceof DryingRackBlockEntity rack) {
                rack.addItem(new ItemStack(ModItems.CANNABIS_BUD.get()));
                rack.addItem(new ItemStack(ModItems.TOBACCO_LEAF.get()));
                rack.addItem(new ItemStack(ModItems.COCA_LEAVES.get()));
                rack.addItem(new ItemStack(ModItems.MAGIC_MUSHROOM.get()));
            }
        }));
        step(5, mc -> {
            // Client side: force the grow tent rendering
            setTent(mc, new BlockPos(10, Y + 1, 16), ModBlocks.CANNABIS_CROP.get(), 0.95f);
            setTent(mc, new BlockPos(10, Y + 1, 19), ModBlocks.POPPY_CROP.get(), 0.7f);
            mc.options.hideGui = true;
        });
        if (onlyEffects) { effects(); return; }
        if ("items".equals(System.getProperty("highcraft.devtest.only"))) { handTest(); return; }
        if ("iris".equals(System.getProperty("highcraft.devtest.only"))) { irisTest(); return; }
        if ("create".equals(System.getProperty("highcraft.devtest.only"))) { createTest(); return; }
        if ("lab".equals(System.getProperty("highcraft.devtest.only"))) { labTest(); return; }
        if ("geo".equals(System.getProperty("highcraft.devtest.only"))) { geoTest(); return; }
        if ("fixes".equals(System.getProperty("highcraft.devtest.only"))) { fixesTest(); return; }
        if ("tent".equals(System.getProperty("highcraft.devtest.only"))) { tentTest(); return; }
        if ("icons".equals(System.getProperty("highcraft.devtest.only"))) { iconTest(); return; }
        if ("structures".equals(System.getProperty("highcraft.devtest.only"))) { structureTest(true); return; }
        if ("villages".equals(System.getProperty("highcraft.devtest.only"))) { structureTest(false); return; }
        step(140, mc -> tp(mc, 7.5, Y + 6.5, -7.0, 0f, 32f));
        waitUntil(mc -> mc.player.getY() > Y + 2);
        step(60, mc -> {});
        step(20, mc -> shot(mc, "01_overview_crops"));
        step(40, mc -> tp(mc, 3.5, Y + 2.6, -2.8, -10f, 22f));
        step(20, mc -> shot(mc, "02_cannabis_close"));
        step(40, mc -> tp(mc, 12.0, Y + 2.9, -2.3, 20f, 30f));
        step(20, mc -> shot(mc, "03_cannabis_mature"));
        step(40, mc -> tp(mc, 7.5, Y + 2.4, 1.6, 0f, 25f));
        step(20, mc -> shot(mc, "04_tobacco"));
        step(40, mc -> tp(mc, 7.5, Y + 2.4, 4.6, 0f, 28f));
        step(20, mc -> shot(mc, "05_poppy"));
        step(40, mc -> tp(mc, 7.5, Y + 2.6, 7.2, 0f, 30f));
        step(20, mc -> shot(mc, "06_coca_mushroom"));
        step(40, mc -> tp(mc, 7.5, Y + 3.2, 11.8, 0f, 30f));
        step(20, mc -> shot(mc, "07_machines"));
        step(40, mc -> tp(mc, 5.5, Y + 2.2, 13.8, 0f, 22f));
        step(20, mc -> shot(mc, "08_machines_close"));
        step(1, mc -> HighCraft.LOGGER.info("[DevTest] sky light at the grinders (15 = bright): {} {}",
                mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, new BlockPos(2, Y + 1, 16)), mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, new BlockPos(2, Y + 1, 19))));
        step(40, mc -> tp(mc, 11.5, Y + 2.2, 13.8, 0f, 22f));
        step(20, mc -> shot(mc, "09_tent_bong_scale"));
        step(40, mc -> tp(mc, 20.0, Y + 2.0, 13.0, 0f, 10f));
        step(20, mc -> shot(mc, "10_villagers"));
        // --- 3D items ---
        step(40, mc -> tp(mc, 8.0, Y + 2.0, 20.6, 0f, 8f));
        step(30, mc -> shot(mc, "30_items_wall"));
        step(5, mc -> { mc.options.hideGui = false; tp(mc, 7.5, Y + 1.0, 14.0, 0f, 15f);
            cmd(mc, "item replace entity Dev weapon.mainhand with highcraft:joint");
            cmd(mc, "item replace entity Dev weapon.offhand with highcraft:lighter"); });
        step(40, mc -> { HighCraft.LOGGER.info("[DevTest] main={} strength={}", mc.player.getMainHandItem(), mc.player.getAttackStrengthScale(0f)); shot(mc, "31_hand_joint"); });
        step(5, mc -> cmd(mc, "item replace entity Dev weapon.mainhand with highcraft:cannabis_bud"));
        step(40, mc -> shot(mc, "32_hand_bud"));
        step(5, mc -> cmd(mc, "item replace entity Dev weapon.mainhand with highcraft:morphine_syringe"));
        step(40, mc -> shot(mc, "33_hand_syringe"));
        step(5, mc -> { cmd(mc, "item replace entity Dev weapon.mainhand with highcraft:joint");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
        step(40, mc -> shot(mc, "34_thirdperson_joint"));
        step(5, mc -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            cmd(mc, "item replace entity Dev weapon.mainhand with minecraft:air"); cmd(mc, "item replace entity Dev weapon.offhand with minecraft:air"); });
        // --- GUIs ---
        step(10, mc -> { mc.options.hideGui = false; tp(mc, 6.5, Y + 1.0, 14.5, 0f, 30f); });
        step(30, mc -> openBlock(mc, new BlockPos(6, Y + 1, 16)));
        step(30, mc -> shot(mc, "11_gui_lab"));
        step(5, mc -> mc.player.closeContainer());
        step(10, mc -> openBlock(mc, new BlockPos(10, Y + 1, 16)));
        step(30, mc -> shot(mc, "12_gui_tent"));
        step(5, mc -> mc.player.closeContainer());
        step(10, mc -> {
            CreativeModeInventoryScreen screen = new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true);
            mc.setScreen(screen);
        });
        step(10, mc -> {
            if (mc.screen instanceof CreativeModeInventoryScreen cs) {
                try {
                    var m = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
                    m.setAccessible(true);
                    m.invoke(cs, ModCreativeTabs.MAIN.get());
                } catch (Exception e) { HighCraft.LOGGER.error("selectTab", e); }
            }
        });
        step(30, mc -> shot(mc, "13_creative_tab"));
        step(5, mc -> mc.setScreen(null));
        // --- JEI ---
        step(10, mc -> showJei(HighCraftJeiPlugin.GROWING));
        step(30, mc -> shot(mc, "14_jei_growing"));
        step(5, mc -> showJei(HighCraftJeiPlugin.LAB));
        step(30, mc -> shot(mc, "15_jei_lab"));
        step(5, mc -> showJei(HighCraftJeiPlugin.EXTRACTING));
        step(30, mc -> shot(mc, "16_jei_extracting"));
        step(5, mc -> showJei(HighCraftJeiPlugin.DRYING));
        step(30, mc -> shot(mc, "17_jei_drying"));
        step(5, mc -> mc.setScreen(null));
        effects();
    }

    /** With Iris + shader pack: plants, machines and drug shaders after the shader pack. */
    private void irisTest() {
        step(200, mc -> tp(mc, 7.5, Y + 2.6, -2.8, -10f, 22f));
        waitUntil(mc -> mc.player.getY() > Y + 2);
        step(200, mc -> {});
        step(20, mc -> { HighCraft.LOGGER.info("[DevTest] iris shaderpack active={}", de.highcraft.client.IrisCompat.isShaderPackActive()); shot(mc, "50_iris_cannabis"); });
        step(10, mc -> tp(mc, 7.5, Y + 2.6, 7.2, 0f, 30f));
        step(160, mc -> shot(mc, "51_iris_coca_mushroom"));
        step(10, mc -> tp(mc, 5.5, Y + 2.2, 13.8, 0f, 22f));
        step(160, mc -> shot(mc, "52_iris_machines"));
        step(10, mc -> { mc.options.hideGui = false; tp(mc, 7.5, Y + 3.0, -4.0, 0f, 20f); });
        step(120, mc -> {});
        effectShot("trip", de.highcraft.client.DrugVisuals.TRIP, "53_iris_trip");
        effectShot("acid", de.highcraft.client.DrugVisuals.ACID, "54_iris_lsd");
        effectShot("sedated", de.highcraft.client.DrugVisuals.SEDATED, "55_iris_sedated");
        step(20, mc -> mc.stop());
    }

    /** With Create + addon: count recipes and show them in JEI. */
    private void createTest() {
        step(40, mc -> {
            var counts = new java.util.TreeMap<String, Integer>();
            for (var holder : mc.level.getRecipeManager().getRecipes()) {
                if (holder.id().getNamespace().equals("highcraft_create")) {
                    counts.merge(net.minecraft.core.registries.BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()).toString(), 1, Integer::sum);
                }
            }
            HighCraft.LOGGER.info("[DevTest] create recipes: {}", counts);
            for (String id : new String[]{"incomplete_joint", "incomplete_spliff", "incomplete_cigarette", "incomplete_cigar", "incomplete_blotter_sheet", "incomplete_syringe"}) {
                var rl = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("highcraft_create", id);
                HighCraft.LOGGER.info("[DevTest] item {} registered={}", rl, net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(rl));
            }
        });
        // Creative tab (icons + names in the pack's language setting)
        step(10, mc -> mc.setScreen(new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true)));
        step(10, mc -> {
            if (mc.screen instanceof CreativeModeInventoryScreen cs) {
                try {
                    var m = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
                    m.setAccessible(true);
                    m.invoke(cs, ModCreativeTabs.MAIN.get());
                } catch (Exception e) { HighCraft.LOGGER.error("selectTab", e); }
            }
        });
        step(30, mc -> shot(mc, "59_creative_tab"));
        step(5, mc -> mc.setScreen(null));
        // Functional test: creative motor + millstone grinds cannabis leaves (addon recipe milling/cannabis_leaf)
        final BlockPos mill = new BlockPos(2, Y + 2, -12);
        step(10, mc -> {
            cmd(mc, setb(mill.getX(), mill.getY() - 1, mill.getZ(), "create:creative_motor[facing=up]"));
            cmd(mc, setb(mill.getX(), mill.getY(), mill.getZ(), "create:millstone"));
        });
        step(40, mc -> millstone(mc, mill, true));
        step(400, mc -> {});
        step(5, mc -> millstone(mc, mill, false));
        // Go through all of Create's JEI categories and only show the addon recipes
        final java.util.List<String> shown = new java.util.ArrayList<>();
        step(20, mc -> {
            var rt = HighCraftJeiPlugin.runtime;
            var rm = rt.getRecipeManager();
            rm.createRecipeCategoryLookup().get().forEach(cat -> {
                var uid = cat.getRecipeType().getUid();
                if (!uid.getNamespace().equals("create")) return;
                long ours = rm.createRecipeLookup(cat.getRecipeType()).get()
                        .filter(r -> r instanceof net.minecraft.world.item.crafting.RecipeHolder<?> h && h.id().getNamespace().equals("highcraft_create")).count();
                if (ours > 0) shown.add(uid.toString());
                HighCraft.LOGGER.info("[DevTest] JEI {} -> {} addon recipes", uid, ours);
            });
        });
        for (int i = 0; i < 9; i++) {
            final int k = i;
            step(5, mc -> { if (k < shown.size()) showOurs(shown.get(k)); });
            step(40, mc -> { if (k < shown.size()) shot(mc, (60 + k) + "_jei_" + shown.get(k).replace(':', '_')); });
        }
        step(5, mc -> mc.setScreen(null));
        step(20, mc -> mc.stop());
    }

    private static void millstone(Minecraft mc, BlockPos pos, boolean insert) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerLevel lvl = server.overworld();
            var h = lvl.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
            if (h == null) { HighCraft.LOGGER.warn("[DevTest] millstone: no item handler at {} ({})", pos, lvl.getBlockState(pos)); return; }
            if (insert) {
                ItemStack rest = h.insertItem(0, new ItemStack(ModItems.CANNABIS_LEAF.get(), 3), false);
                HighCraft.LOGGER.info("[DevTest] millstone: inserted 3 cannabis leaves, remainder={}", rest);
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!s.isEmpty()) sb.append(" [").append(i).append("] ").append(s);
            }
            HighCraft.LOGGER.info("[DevTest] millstone result:{}", sb);
        });
    }


    // ------------------------------------------------------------------ GeckoLib machine models
    private static final String[] GEO = {"grinder", "extractor", "lab_station", "press", "grow_tent", "chemical_reactor", "crystallizer", "pill_press",
            "fume_hood", "exhaust_fan"};

    private static BlockPos geoPos(int i) { return new BlockPos(2 + i * 3, Y + 1, 34); }

    /** Fills a machine so that it really runs (the lit state can't be faked, the server resets it). */
    private static void geoFill(MinecraftServer server) {
        var coal = st(net.minecraft.world.item.Items.COAL, 64);
        var sugar = net.minecraft.world.item.Items.SUGAR;
        fill(server, geoPos(0), st(ModItems.DRIED_CANNABIS_BUD.get(), 64), coal.copy());
        fill(server, geoPos(1), st(ModItems.DRIED_CANNABIS_BUD.get(), 64), st(ModItems.SOLVENT.get(), 16), coal.copy());
        fill(server, geoPos(2), st(ModItems.COCA_PASTE.get(), 64), st(ModItems.REAGENT.get(), 16), st(ModItems.SOLVENT.get(), 16), coal.copy());
        fill(server, geoPos(3), st(ModItems.CANNABIS_RESIN.get(), 64), coal.copy());
        fill(server, geoPos(4), st(ModItems.CANNABIS_SEEDS.get(), 16), ItemStack.EMPTY, st(net.minecraft.world.item.Items.WATER_BUCKET, 1));
        for (int i = 0; i < 50; i++) machineAt(server, geoPos(4)).energyStorage().receiveEnergy(400, false);
        fill(server, geoPos(5), st(ModItems.PRECURSOR.get(), 64), st(ModItems.CATALYST.get(), 64), st(ModItems.SOLVENT.get(), 16), coal.copy());
        fill(server, geoPos(6), st(ModItems.METH_BATCH.get(), 16), st(net.minecraft.world.item.Items.BLUE_ICE, 16));
        fill(server, geoPos(7), st(ModItems.MDMA_POWDER.get(), 64), st(sugar, 64), st(net.minecraft.world.item.Items.PINK_DYE, 64), coal.copy());
    }

    /** All GeckoLib models: running from two sides, idle, at night, as items. */
    private void geoTest() {
        step(5, mc -> cmd(mc, "effect clear Dev"));
        waitUntil(mc -> !de.highcraft.client.DrugVisuals.anyActive());
        step(20, mc -> {
            cmd(mc, "kill @e[type=item]");
            cmd(mc, "fill -2 " + Y + " 30 34 " + Y + " 46 highcraft:lab_tiles");
            for (int i = 0; i < GEO.length; i++) {
                BlockPos p = geoPos(i);
                cmd(mc, setb(p.getX(), p.getY(), p.getZ(), "highcraft:" + GEO[i] + "[facing=north]"));
                cmd(mc, setb(p.getX(), p.getY(), p.getZ() + 5, "highcraft:" + GEO[i] + "[facing=" + (i % 2 == 0 ? "west" : "south") + "]"));
            }
            cmd(mc, "fill 28 " + (Y + 1) + " 35 30 " + (Y + 3) + " 35 minecraft:smooth_quartz");
            cmd(mc, setb(14, Y + 4, 34, "highcraft:grow_lamp"));
            mc.getSingleplayerServer().execute(() -> geoFill(mc.getSingleplayerServer()));
            mc.options.hideGui = true;
        });
        step(100, mc -> cmd(mc, "tick rate 20"));
        step(60, mc -> tp(mc, 9, Y + 3.2, 29.0, 0f, 28f));
        step(10, mc -> shot(mc, "70_geo_row_left"));
        step(60, mc -> tp(mc, 23, Y + 3.2, 29.0, 0f, 28f));
        step(10, mc -> shot(mc, "71_geo_row_right"));
        for (int i = 0; i < GEO.length; i++) {
            final int k = i;
            step(30, mc -> tp(mc, geoPos(k).getX() + 1.7, Y + 1 + (k == 4 ? 0.3 : 0), 32.3, 30f, k == 4 ? 14f : 27f));
            step(10, mc -> shot(mc, "72_geo_" + GEO[k] + "_a"));
            step(30, mc -> tp(mc, geoPos(k).getX() - 0.7, Y + 1 + (k == 4 ? 0.3 : 0), 32.3, -30f, k == 4 ? 14f : 27f));
            step(6, mc -> shot(mc, "72_geo_" + GEO[k] + "_b"));
        }
        // animation in steps
        step(30, mc -> tp(mc, geoPos(3).getX() + 0.5, Y + 0.4, 32.2, 0f, 22f));
        for (int i = 0; i < 4; i++) { final int k = i; step(16, mc -> shot(mc, "73_press_" + k)); }
        // idle machines from behind / the side, lamp from below
        step(60, mc -> tp(mc, 9, Y + 3.0, 43.6, 180f, 26f));
        step(10, mc -> shot(mc, "74_geo_idle"));
        step(60, mc -> tp(mc, 13, Y + 0.6, 32.8, -40f, -45f));
        step(10, mc -> shot(mc, "75_geo_lamp"));
        // night
        step(10, mc -> { cmd(mc, "time set 18000"); tp(mc, 13, Y + 3.0, 29.2, 0f, 28f); });
        step(60, mc -> {});
        step(10, mc -> shot(mc, "76_geo_night"));
        step(10, mc -> cmd(mc, "time set 6000"));
        // items: creative tab, first and third person
        step(10, mc -> { mc.options.hideGui = false; cmd(mc, "item replace entity Dev weapon.mainhand with highcraft:chemical_reactor");
            for (int i = 1; i < 9; i++) cmd(mc, "item replace entity Dev hotbar." + i + " with highcraft:" + GEO[i]); });
        step(40, mc -> shot(mc, "77_geo_hand"));
        step(10, mc -> mc.setScreen(new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true)));
        step(10, mc -> {
            if (mc.screen instanceof CreativeModeInventoryScreen cs) {
                try {
                    var m = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
                    m.setAccessible(true);
                    m.invoke(cs, ModCreativeTabs.MAIN.get());
                    cs.mouseScrolled(640, 360, 0, -4);
                } catch (Exception e) { HighCraft.LOGGER.error("selectTab", e); }
            }
        });
        step(30, mc -> shot(mc, "78_geo_items"));
        step(5, mc -> mc.setScreen(null));
        // a tent that lost its upper half (e.g. an explosion) gets it back
        step(60, mc -> mc.getSingleplayerServer().execute(() -> {
            ServerLevel lvl = mc.getSingleplayerServer().overworld();
            lvl.setBlockAndUpdate(geoPos(4).above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            check("tent stays without its upper half", lvl.getBlockEntity(geoPos(4)) instanceof GrowTentBlockEntity, lvl.getBlockState(geoPos(4)));
        }));
        step(10, mc -> mc.getSingleplayerServer().execute(() -> {
            ServerLevel lvl = mc.getSingleplayerServer().overworld();
            check("upper half came back", de.highcraft.block.GrowTentBlock.hasUpperHalf(lvl, geoPos(4)), lvl.getBlockState(geoPos(4).above()));
        }));
        // chunks saved by 1.2.0 have fans and hoods without a block entity
        step(10, mc -> mc.getSingleplayerServer().execute(() -> {
            ServerLevel lvl = mc.getSingleplayerServer().overworld();
            var chunk = lvl.getChunkAt(geoPos(9));
            chunk.removeBlockEntity(geoPos(9));
            boolean before = chunk.getBlockEntities().containsKey(geoPos(9));
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.ChunkEvent.Load(chunk, false));
            check("old chunk: fan gets its block entity", !before && chunk.getBlockEntities().containsKey(geoPos(9)), before);
            for (int i = 0; i < 8; i++) HighCraft.LOGGER.info("[DevTest] {} lit={} out={}", GEO[i],
                    lvl.getBlockState(geoPos(i)).getValue(de.highcraft.block.MachineBlock.LIT), outputs(mc.getSingleplayerServer(), geoPos(i)));
        }));
        step(20, mc -> {});
        step(20, mc -> { HighCraft.LOGGER.info("[DevTest] done"); mc.stop(); });
    }

    // ------------------------------------------------------------------ behaviour checks of 1.4.0
    private static final BlockPos FIX = new BlockPos(20, Y + 1, 36);

    private static void server(Minecraft mc, Consumer<ServerLevel> action) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.overworld()); } catch (Throwable t) { HighCraft.LOGGER.error("[DevTest] FAIL exception", t); }
        });
    }

    private static net.minecraft.server.level.ServerPlayer serverPlayer(ServerLevel level) { return level.getServer().getPlayerList().getPlayers().get(0); }

    private static int grassSeeds(ServerLevel level) {
        int n = 0;
        for (int i = 0; i < 2000; i++)
            for (ItemStack s : net.minecraft.world.level.block.Block.getDrops(net.minecraft.world.level.block.Blocks.SHORT_GRASS.defaultBlockState(), level, FIX, null))
                if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("highcraft")) n++;
        return n;
    }

    private void fixesTest() {
        var hopperLab = FIX; var bong = FIX.east(2); var poppy = FIX.east(4); var cold = FIX.east(6); var tent = FIX.east(8); var direct = FIX.east(11);
        final int[] flips = new int[2], tentProgress = new int[1];
        final boolean[] hopperDone = new boolean[1];
        step(20, mc -> {
            cmd(mc, "effect clear Dev"); cmd(mc, "gamemode creative Dev"); cmd(mc, "highcraft reset Dev");
            cmd(mc, "fill 16 " + Y + " 30 36 " + (Y + 6) + " 40 minecraft:air"); cmd(mc, "fill 16 " + Y + " 30 36 " + Y + " 40 highcraft:lab_tiles");
            cmd(mc, setb(hopperLab.getX(), Y + 1, hopperLab.getZ(), "highcraft:lab_station")); cmd(mc, setb(hopperLab.getX(), Y + 2, hopperLab.getZ(), "minecraft:hopper"));
            cmd(mc, setb(direct.getX(), Y + 1, direct.getZ(), "highcraft:chemical_reactor"));
            cmd(mc, setb(bong.getX(), Y + 1, bong.getZ(), "highcraft:bong[water=true]"));
            cmd(mc, setb(poppy.getX(), Y, poppy.getZ(), "minecraft:farmland[moisture=7]")); cmd(mc, setb(poppy.getX(), Y + 1, poppy.getZ(), "highcraft:poppy_crop[age=7,fertilized=true]"));
            cmd(mc, setb(cold.getX(), Y, cold.getZ(), "minecraft:ice")); cmd(mc, setb(cold.getX(), Y + 1, cold.getZ(), "highcraft:crystallizer"));
            cmd(mc, setb(tent.getX(), Y + 1, tent.getZ(), "highcraft:grow_tent"));
            tp(mc, FIX.getX() + 4, Y + 1, FIX.getZ() - 3, 0f, 20f);
        });
        step(30, mc -> server(mc, l -> {
            // hopper with far more sugar than one slot holds, then the other ingredients
            var hopper = (net.minecraft.world.level.block.entity.HopperBlockEntity) l.getBlockEntity(hopperLab.above());
            hopper.setItem(0, st(net.minecraft.world.item.Items.SUGAR, 64)); hopper.setItem(1, st(net.minecraft.world.item.Items.SUGAR, 64));
            hopper.setItem(2, st(net.minecraft.world.item.Items.GUNPOWDER, 3)); hopper.setItem(3, st(ModItems.REAGENT.get(), 3));
            // the same through the capability, all at once
            var h = l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, direct, Direction.UP);
            var ins = (java.util.function.Function<ItemStack, ItemStack>) s -> net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(h, s, false);
            check("second stack of the same ingredient is refused", ins.apply(st(ModItems.PRECURSOR.get(), 64)).isEmpty() && ins.apply(st(ModItems.PRECURSOR.get(), 64)).getCount() == 64, h.getStackInSlot(1));
            check("matching ingredient is accepted", ins.apply(st(ModItems.CATALYST.get(), 5)).isEmpty(), h.getStackInSlot(1));
            check("ingredient of another recipe is refused", ins.apply(st(ModItems.AROMATIC_OIL.get(), 4)).getCount() == 4, h.getStackInSlot(2));
            check("last ingredient is accepted", ins.apply(st(ModItems.SOLVENT.get(), 4)).isEmpty(), h.getStackInSlot(2));

            // bong
            var p = serverPlayer(l);
            var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(bong), Direction.UP, bong, false);
            int[] duration = new int[2];
            for (int k = 0; k < 2; k++) {
                p.removeAllEffects(); p.getData(de.highcraft.registry.ModAttachments.DRUG_DATA).reset();
                ItemStack weed = de.highcraft.drug.Quality.set(st(ModItems.GROUND_CANNABIS.get(), 1), k * 5);
                l.getBlockState(bong).useItemOn(weed, l, p, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                l.getBlockState(bong).useWithoutItem(l, p, hit);
                var e = p.getEffect(de.highcraft.registry.ModEffects.STONED.getDelegate());
                duration[k] = e == null ? 0 : e.getDuration();
                l.setBlockAndUpdate(bong, l.getBlockState(bong).setValue(de.highcraft.block.BongBlock.WATER, true));
            }
            check("5 star bowl lasts 60 % longer", duration[0] > 0 && Math.abs(duration[1] / (float) duration[0] - 1.6f) < 0.02f, duration[0] + " -> " + duration[1]);
            p.removeAllEffects(); p.getData(de.highcraft.registry.ModAttachments.DRUG_DATA).reset();

            // poppy
            var ph = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(poppy), Direction.UP, poppy, false);
            l.getBlockState(poppy).useItemOn(new ItemStack(ModItems.SCORING_KNIFE.get()), l, p, net.minecraft.world.InteractionHand.MAIN_HAND, ph);
            check("scoring uses up the fertilizer", !l.getBlockState(poppy).getValue(de.highcraft.block.HighCropBlock.FERTILIZED), l.getBlockState(poppy));

            // crystallizer on plain ice
            machineAt(l.getServer(), cold).inventory().setStackInSlot(0, st(ModItems.METH_BATCH.get(), 4));

            // config
            int on = grassSeeds(l);
            de.highcraft.config.HighCraftConfig.GRASS_DROPS_SEEDS.set(false);
            int off = grassSeeds(l);
            de.highcraft.config.HighCraftConfig.GRASS_DROPS_SEEDS.set(true);
            check("grassDropsSeeds works", on > 40 && off == 0, "on=" + on + " off=" + off);

            // tent: water from pipes, no transferable progress
            var fluid = l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, tent.above(), Direction.UP);
            var act = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
            int lava = fluid == null ? -1 : fluid.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 500), act);
            int water = fluid == null ? -1 : fluid.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 9000), act);
            var be = (GrowTentBlockEntity) l.getBlockEntity(tent);
            check("tent takes water through the roof, no lava", lava == 0 && water == 4000 && be.water() == 4000, lava + " / " + water);
            be.inventory().setStackInSlot(0, st(ModItems.TOBACCO_SEEDS.get(), 4));
            for (int i = 0; i < 40; i++) be.energyStorage().receiveEnergy(400, false);
        }));
        // count how often the crystallizer changes between lit and unlit
        step(1, mc -> NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> {
            if (flips[1] < 0) return;
            boolean lit = e.getServer().overworld().getBlockState(cold).getOptionalValue(de.highcraft.block.MachineBlock.LIT).orElse(false);
            if (flips[1] != (lit ? 2 : 1)) { flips[0]++; flips[1] = lit ? 2 : 1; }
        }));
        step(100, mc -> {});
        step(20, mc -> server(mc, l -> {
            int n = flips[0]; flips[1] = -1;
            check("crystallizer stays on in plain cold", n <= 2 && l.getBlockState(cold).getValue(de.highcraft.block.MachineBlock.LIT) && progressOf(l.getBlockEntity(cold)) > 20, "changes=" + n + " progress=" + progressOf(l.getBlockEntity(cold)));
            tentProgress[0] = progressOf(l.getBlockEntity(tent));
            ((GrowTentBlockEntity) l.getBlockEntity(tent)).inventory().setStackInSlot(0, st(ModItems.MUSHROOM_SPORES.get(), 4));
        }));
        step(5, mc -> server(mc, l -> {
            int now = progressOf(l.getBlockEntity(tent));
            check("other seeds start from zero", tentProgress[0] > 100 && now > 0 && now < 100, tentProgress[0] + " -> " + now);
        }));
        // milk
        step(5, mc -> { cmd(mc, "gamemode survival Dev"); cmd(mc, "effect give Dev highcraft:rush 100 1"); });
        step(40, mc -> server(mc, l -> serverPlayer(l).removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.MILK)));
        step(5, mc -> server(mc, l -> {
            var p = serverPlayer(l);
            var crash = de.highcraft.registry.ModEffects.CRASH.getDelegate();
            check("milk ends the rush, the crash still comes", !p.hasEffect(de.highcraft.registry.ModEffects.RUSH.getDelegate()) && p.hasEffect(crash), p.getActiveEffects());
            p.removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.MILK);
            check("milk doesn't cure the crash", p.hasEffect(crash), p.getActiveEffects());
            new ItemStack(ModItems.DETOX_TEA.get()).finishUsingItem(l, p);
            check("detox tea cures the crash", !p.hasEffect(crash), p.getActiveEffects());
        }));
        step(5, mc -> { cmd(mc, "effect clear Dev"); cmd(mc, "gamemode creative Dev"); });
        // villagers
        step(5, mc -> server(mc, l -> {
            var offers = new net.minecraft.world.item.trading.MerchantOffers();
            var cost = net.minecraft.world.item.trading.ItemCost.class;
            offers.add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(ModItems.COCAINE.get(), 1), st(net.minecraft.world.item.Items.EMERALD, 7), 10, 15, 0.05f));
            offers.add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(ModItems.ECSTASY_PILL_PINK.get(), 3), st(net.minecraft.world.item.Items.EMERALD, 6), 10, 15, 0.05f));
            offers.add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(net.minecraft.world.item.Items.EMERALD, 2), st(ModItems.LIGHTER.get(), 1), 10, 15, 0.05f));
            de.highcraft.villager.QualityOffers.addTo(offers);
            int size = offers.size();
            de.highcraft.villager.QualityOffers.addTo(offers);
            StringBuilder sb = new StringBuilder();
            for (int q = 0; q <= 5; q++) {
                var o = offers.getRecipeFor(de.highcraft.drug.Quality.set(st(ModItems.COCAINE.get(), 1), q), ItemStack.EMPTY, 0);
                sb.append(o == null ? "-" : o.getResult().getCount()).append(' ');
            }
            check("price by quality 0-5 stars", sb.toString().equals("7 7 7 7 10 14 "), sb);
            check("offers are added once", size == 7 && offers.size() == 7, size + " " + offers.size());
            var pills = offers.getRecipeFor(st(ModItems.ECSTASY_PILL_PINK.get(), 8), ItemStack.EMPTY, 0);
            check("old ecstasy price is updated", pills != null && pills.getResult().getCount() == 5 && offers.getRecipeFor(st(ModItems.ECSTASY_PILL_PINK.get(), 3), ItemStack.EMPTY, 0) == null, pills == null ? "-" : pills.getResult());
            // wild plants: birch forests only come in through the common tag
            var birch = l.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(net.minecraft.world.level.biome.Biomes.BIRCH_FOREST);
            check("biome tags include common tags", birch.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BIOME, HighCraft.id("spawns_wild_cannabis"))), birch.unwrapKey());
            cmd(mc, "kill @e[type=villager]");
            cmd(mc, "summon minecraft:villager 24 " + (Y + 1) + " 34 {NoAI:1b,Tags:[\"hcdealer\"],VillagerData:{profession:\"highcraft:dealer\",level:5,type:\"minecraft:plains\"},"
                    + "Offers:{Recipes:[{buy:{id:\"highcraft:cocaine\",count:1},sell:{id:\"minecraft:emerald\",count:7},maxUses:10,xp:15,priceMultiplier:0.05f},"
                    + "{buy:{id:\"highcraft:ecstasy_pill_pink\",count:3},sell:{id:\"minecraft:emerald\",count:6},maxUses:10,xp:15,priceMultiplier:0.05f}]}}");
            cmd(mc, "clear Dev"); cmd(mc, "give Dev highcraft:cocaine[highcraft:quality=5] 8"); cmd(mc, "give Dev highcraft:cocaine[highcraft:quality=3] 8");
            cmd(mc, "kill @e[type=item]"); cmd(mc, "time set 6000");
        }));
        step(30, mc -> tp(mc, 24.5, Y + 1, 32.5, 0f, 10f));
        step(20, mc -> mc.level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, mc.player.getBoundingBox().inflate(4)).stream().findFirst()
                .ifPresentOrElse(v -> mc.gameMode.interact(mc.player, v, net.minecraft.world.InteractionHand.MAIN_HAND), () -> HighCraft.LOGGER.warn("[DevTest] FAIL no villager")));
        step(20, mc -> { shot(mc, "97_trades_quality"); mc.player.closeContainer(); });
        // sounds
        step(5, mc -> {
            var missing = new ArrayList<String>();
            for (var s : de.highcraft.registry.ModSounds.SOUNDS.getEntries())
                if (mc.getSoundManager().getSoundEvent(s.getId()) == null) missing.add(s.getId().toString());
            check("all sounds are loaded", missing.isEmpty(), de.highcraft.registry.ModSounds.SOUNDS.getEntries().size() + " events, missing " + missing);
        });
        // hopper result (one item every 8 ticks)
        waitUntil(mc -> {
            server(mc, l -> hopperDone[0] = machineAt(l.getServer(), hopperLab).inventory().getStackInSlot(2).getCount() > 0);
            return hopperDone[0];
        });
        step(5, mc -> server(mc, l -> {
            var inv = machineAt(l.getServer(), hopperLab).inventory();
            check("hopper fills three different slots", inv.getStackInSlot(0).is(net.minecraft.world.item.Items.SUGAR) && inv.getStackInSlot(1).is(net.minecraft.world.item.Items.GUNPOWDER)
                    && inv.getStackInSlot(2).is(ModItems.REAGENT.get()), inv.getStackInSlot(0) + " " + inv.getStackInSlot(1) + " " + inv.getStackInSlot(2));
        }));
        // shaders
        step(10, mc -> { mc.options.hideGui = true; tp(mc, 21.5, Y + 2.0, 26.0, -10f, 16f); });
        step(40, mc -> shot(mc, "98_sober"));
        effectShot("meth_high", de.highcraft.client.DrugVisuals.METH, "98_shader_meth");
        effectShot("euphoria", de.highcraft.client.DrugVisuals.ECSTASY, "98_shader_ecstasy");
        step(20, mc -> { cmd(mc, "effect clear Dev"); HighCraft.LOGGER.info("[DevTest] fixes done"); mc.stop(); });
    }

    // ------------------------------------------------------------------ drug lab test
    private static final BlockPos REACTOR_A = new BlockPos(22, Y + 1, 14), REACTOR_B = new BlockPos(22, Y + 1, 20),
            CRYSTALLIZER = new BlockPos(26, Y + 1, 14), PILL_PRESS = new BlockPos(29, Y + 1, 14);

    private static de.highcraft.block.entity.AbstractMachineBlockEntity machineAt(MinecraftServer server, BlockPos pos) {
        return (de.highcraft.block.entity.AbstractMachineBlockEntity) server.overworld().getBlockEntity(pos);
    }

    private static void fill(MinecraftServer server, BlockPos pos, ItemStack... stacks) {
        var be = machineAt(server, pos);
        for (int i = 0; i < stacks.length; i++) if (!stacks[i].isEmpty()) be.inventory().setStackInSlot(i, stacks[i]);
    }

    private static ItemStack st(net.minecraft.world.level.ItemLike item, int n) { return new ItemStack(item, n); }

    private static String outputs(MinecraftServer server, BlockPos pos) {
        var be = machineAt(server, pos);
        StringBuilder sb = new StringBuilder();
        for (int i = be.machine().firstOutputSlot(); i < be.machine().slotCount(); i++) {
            ItemStack s = be.inventory().getStackInSlot(i);
            if (!s.isEmpty()) sb.append(s).append(" q=").append(de.highcraft.drug.Quality.get(s)).append(' ');
        }
        return sb.length() == 0 ? "(empty)" : sb.toString();
    }

    private void labTest() {
        step(10, mc -> {
            List<String> c = new ArrayList<>();
            c.add("effect clear Dev");
            c.add("fill 16 " + Y + " 10 36 " + Y + " 30 highcraft:lab_tiles");
            c.add(setb(22, Y + 1, 14, "highcraft:chemical_reactor[facing=south]"));
            c.add(setb(22, Y + 1, 20, "highcraft:chemical_reactor[facing=south]"));
            c.add(setb(23, Y + 1, 20, "highcraft:fume_hood[facing=south]"));
            c.add(setb(26, Y, 14, "minecraft:packed_ice"));
            c.add(setb(26, Y + 1, 14, "highcraft:crystallizer[facing=south]"));
            c.add(setb(29, Y + 1, 14, "highcraft:pill_press[facing=south]"));
            // showroom row of all lab blocks
            String[] row = {"highcraft:lab_counter[facing=south]", "highcraft:chemical_barrel", "highcraft:hazard_barrel", "highcraft:gas_cylinder",
                    "highcraft:fume_hood[facing=south]", "highcraft:hazard_stripes", "highcraft:lab_tiles", "highcraft:lab_tile_stairs[facing=west]",
                    "highcraft:lab_tile_slab"};
            for (int i = 0; i < row.length; i++) c.add(setb(18 + i * 2, Y + 1, 26, row[i]));
            c.add("fill 18 " + (Y + 1) + " 27 35 " + (Y + 3) + " 27 minecraft:smooth_quartz");
            c.add(setb(19, Y + 2, 26, "highcraft:glassware_shelf[facing=north]"));
            c.add(setb(25, Y + 2, 26, "highcraft:exhaust_fan[facing=north]"));
            c.add(setb(29, Y + 2, 26, "highcraft:hazard_sign[facing=north]"));
            c.add("fill 33 " + (Y + 1) + " 26 35 " + (Y + 1) + " 26 highcraft:plastic_sheeting");
            c.add(setb(23, Y + 4, 25, "minecraft:smooth_quartz")); c.add(setb(23, Y + 3, 25, "highcraft:lab_light"));
            c.add(setb(31, Y + 1, 24, "highcraft:chemical_barrel"));
            for (String x : c) cmd(mc, x);
        });
        step(10, mc -> {
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                var r = de.highcraft.registry.ModItems.class;
                fill(server, REACTOR_A, st(ModItems.PRECURSOR.get(), 2), st(ModItems.CATALYST.get(), 1), st(ModItems.SOLVENT.get(), 1), st(net.minecraft.world.item.Items.COAL, 4));
                fill(server, REACTOR_B, st(ModItems.PRECURSOR.get(), 2), st(ModItems.CATALYST.get(), 1), st(ModItems.SOLVENT.get(), 1), st(net.minecraft.world.item.Items.COAL, 4));
                fill(server, CRYSTALLIZER, de.highcraft.drug.Quality.set(st(ModItems.METH_BATCH.get(), 1), 3));
                fill(server, PILL_PRESS, st(ModItems.MDMA_POWDER.get(), 1), st(net.minecraft.world.item.Items.SUGAR, 1),
                        st(net.minecraft.world.item.Items.PINK_DYE, 1), st(net.minecraft.world.item.Items.COAL, 2));
                HighCraft.LOGGER.info("[DevTest] lab machines filled");
            });
            cmd(mc, "gamemode survival Dev");
            cmd(mc, "effect give Dev minecraft:resistance 600 4 true");
            tp(mc, 22.5, Y + 1.0, 16.5, 180f, 20f);
        });
        step(160, mc -> {});
        step(5, mc -> HighCraft.LOGGER.info("[DevTest] fumes on player (no mask) = {}", mc.player.hasEffect(de.highcraft.registry.ModEffects.TOXIC_FUMES.getDelegate())));
        step(5, mc -> { cmd(mc, "effect clear Dev highcraft:toxic_fumes"); cmd(mc, "effect clear Dev minecraft:nausea");
            cmd(mc, "item replace entity Dev armor.head with highcraft:gas_mask"); });
        step(120, mc -> {});
        step(5, mc -> HighCraft.LOGGER.info("[DevTest] fumes on player (gas mask) = {}", mc.player.hasEffect(de.highcraft.registry.ModEffects.TOXIC_FUMES.getDelegate())));
        // GUIs (status labels)
        step(10, mc -> { cmd(mc, "gamemode creative Dev"); openBlock(mc, REACTOR_A); });
        step(30, mc -> shot(mc, "80_gui_reactor_unventilated"));
        step(5, mc -> mc.player.closeContainer());
        step(10, mc -> openBlock(mc, REACTOR_B));
        step(30, mc -> shot(mc, "81_gui_reactor_ventilated"));
        step(5, mc -> mc.player.closeContainer());
        step(10, mc -> openBlock(mc, CRYSTALLIZER));
        step(30, mc -> shot(mc, "82_gui_crystallizer"));
        step(5, mc -> mc.player.closeContainer());
        step(10, mc -> tp(mc, 29.5, Y + 1.0, 16.5, 180f, 20f));
        step(10, mc -> openBlock(mc, PILL_PRESS));
        step(30, mc -> shot(mc, "83_gui_pill_press"));
        step(5, mc -> mc.player.closeContainer());
        step(5, mc -> { mc.options.hideGui = true; tp(mc, 25.5, Y + 3.0, 19.5, 160f, 28f); });
        step(40, mc -> shot(mc, "84_lab_machines_running"));
        step(5, mc -> tp(mc, 26.5, Y + 2.4, 21.0, 0f, 15f));
        step(40, mc -> shot(mc, "85_lab_blocks"));
        // results after the batches are done
        step(400, mc -> {});
        step(5, mc -> {
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                HighCraft.LOGGER.info("[DevTest] reactor A (no ventilation): {}", outputs(server, REACTOR_A));
                HighCraft.LOGGER.info("[DevTest] reactor B (fume hood): {}", outputs(server, REACTOR_B));
                HighCraft.LOGGER.info("[DevTest] crystallizer (packed ice): {}", outputs(server, CRYSTALLIZER));
                HighCraft.LOGGER.info("[DevTest] pill press: {}", outputs(server, PILL_PRESS));
            });
        });
        // protective gear (third person)
        step(5, mc -> {
            for (String[] a : new String[][]{{"armor.head", "gas_mask"}, {"armor.chest", "hazmat_suit"}, {"armor.legs", "hazmat_pants"}, {"armor.feet", "hazmat_boots"}})
                cmd(mc, "item replace entity Dev " + a[0] + " with highcraft:" + a[1]);
            tp(mc, 19.5, Y + 1.0, 17.5, 0f, 0f);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        });
        step(40, mc -> shot(mc, "86_hazmat_suit"));
        step(5, mc -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            for (String a : new String[]{"armor.head", "armor.chest", "armor.legs", "armor.feet"}) cmd(mc, "item replace entity Dev " + a + " with minecraft:air"); });
        // effects
        step(10, mc -> { mc.options.hideGui = false; tp(mc, 25.5, Y + 1.0, 20.5, 180f, 12f); cmd(mc, "summon minecraft:villager 25 " + (Y + 1) + " 17 {NoAI:1b}"); });
        effectShot("meth_high", de.highcraft.client.DrugVisuals.METH, "87_effect_meth");
        effectShot("euphoria", de.highcraft.client.DrugVisuals.ECSTASY, "88_effect_ecstasy");
        step(5, mc -> cmd(mc, "effect clear Dev"));
        // village lab template
        step(10, mc -> { mc.options.hideGui = true; cmd(mc, "place template highcraft:village/plains/drug_lab 2 " + Y + " 28"); });
        step(20, mc -> tp(mc, -6.0, Y + 2.0, 33.5, -90f, 8f));
        waitUntil(mc -> mc.level.getBlockState(new BlockPos(10, Y + 2, 35)).is(ModBlocks.CHEMICAL_REACTOR.get()));
        step(60, mc -> shot(mc, "89_village_lab_outside"));
        step(5, mc -> tp(mc, 5.6, Y + 2.0, 33.5, -90f, 12f));
        step(60, mc -> shot(mc, "90_village_lab_inside"));
        // real villages: how often does a lab spawn?
        final int[] found = new int[2];
        final String[] types = {"plains", "desert", "savanna", "snowy", "taiga"};
        final List<BlockPos> labs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            final int k = i;
            final int vx = 3000 + (k % 5) * 400, vz = 3000 + (k / 5) * 400;
            step(220, mc -> cmd(mc, "forceload add " + (vx - 96) + " " + (vz - 96) + " " + (vx + 96) + " " + (vz + 96)));
            step(60, mc -> cmd(mc, "place structure minecraft:village_" + types[k % 5] + " " + vx + " 64 " + vz));
            step(5, mc -> {
                MinecraftServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerLevel lvl = server.overworld();
                    int count = 0, bells = 0;
                    BlockPos first = null;
                    for (int cx = (vx - 112) >> 4; cx <= (vx + 112) >> 4; cx++)
                        for (int cz = (vz - 112) >> 4; cz <= (vz + 112) >> 4; cz++) {
                            var chunk = lvl.getChunk(cx, cz);
                            for (int x = 0; x < 16; x++)
                                for (int z = 0; z < 16; z++) {
                                    int top = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                                    for (int y = top - 9; y <= top + 1; y++) {
                                        BlockPos bp = new BlockPos(cx * 16 + x, y, cz * 16 + z);
                                        var bs = chunk.getBlockState(bp);
                                        if (bs.is(ModBlocks.CHEMICAL_REACTOR.get())) { count++; if (first == null) first = bp; }
                                        else if (bs.is(net.minecraft.world.level.block.Blocks.BELL)) bells++;
                                    }
                                }
                        }
                    found[0]++;
                    if (count > 0) { found[1]++; labs.add(first); }
                    HighCraft.LOGGER.info("[DevTest] village {} ({}) at {} {}: bells={} labs={}{}", k, types[k % 5], vx, vz, bells, count,
                            first != null ? " first at " + first.toShortString() : "");
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                            "forceload remove " + (vx - 96) + " " + (vz - 96) + " " + (vx + 96) + " " + (vz + 96));
                });
            });
        }
        step(10, mc -> HighCraft.LOGGER.info("[DevTest] villages with a drug lab: {} of {}", found[1], found[0]));
        for (int i = 0; i < 3; i++) {
            final int k = i;
            step(10, mc -> {
                if (labs.size() <= k) return;
                BlockPos p = labs.get(k);
                cmd(mc, "gamemode spectator Dev");
                cmd(mc, "forceload add " + (p.getX() - 32) + " " + (p.getZ() - 32) + " " + (p.getX() + 32) + " " + (p.getZ() + 32));
                cmd(mc, "tp Dev " + (p.getX() - 11) + " " + (p.getY() + 11) + " " + (p.getZ() - 11) + " -45 38");
            });
            step(300, mc -> {});
            step(5, mc -> { if (labs.size() > k) shot(mc, (91 + k) + "_village_with_lab"); });
        }
        step(20, mc -> mc.stop());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void showOurs(String uid) {
        var rm = HighCraftJeiPlugin.runtime.getRecipeManager();
        var type = rm.getRecipeType(net.minecraft.resources.ResourceLocation.parse(uid)).orElse(null);
        if (type == null) return;
        mezz.jei.api.recipe.category.IRecipeCategory cat = rm.getRecipeCategory((mezz.jei.api.recipe.RecipeType) type);
        java.util.List list = rm.createRecipeLookup((mezz.jei.api.recipe.RecipeType) type).get()
                .filter(r -> r instanceof net.minecraft.world.item.crafting.RecipeHolder<?> h && h.id().getNamespace().equals("highcraft_create"))
                .toList();
        HighCraftJeiPlugin.runtime.getRecipesGui().showRecipes(cat, list, java.util.List.of());
    }

    private static void showFocus(String role, String id) {
        var rt = HighCraftJeiPlugin.runtime;
        if (rt == null) return;
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id));
        var focus = rt.getJeiHelpers().getFocusFactory().createFocus(
                "INPUT".equals(role) ? mezz.jei.api.recipe.RecipeIngredientRole.INPUT : mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT,
                mezz.jei.api.constants.VanillaTypes.ITEM_STACK, new ItemStack(item));
        rt.getRecipesGui().show(focus);
    }

    private static void check(String what, boolean ok, Object detail) {
        HighCraft.LOGGER.info("[DevTest] {} {} ({})", ok ? "PASS" : "FAIL", what, detail);
    }

    private static int progressOf(Object be) {
        try {
            Field f = de.highcraft.block.entity.AbstractMachineBlockEntity.class.getDeclaredField("progress");
            f.setAccessible(true);
            return f.getInt(be);
        } catch (Exception e) { return -1; }
    }

    private static int countItems(ServerLevel level, BlockPos around, net.minecraft.world.item.Item item) {
        int n = 0;
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(around).inflate(3))) {
            if (e.getItem().is(item)) n += e.getItem().getCount();
        }
        return n;
    }

    /** Effect icons of the 1.2.0 effects (mode "icons") - inventory side panel and HUD, tutorial toast off. */
    private void iconTest() {
        String[] effects = {"meth_high", "euphoria", "comedown", "toxic_fumes"};
        step(10, mc -> {
            mc.options.hideGui = false;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.getToasts().clear();
            cmd(mc, "gamemode creative Dev"); // no fume damage
            tp(mc, 7.5, Y + 1.0, 14.0, 0f, 10f);
            for (String e : effects) cmd(mc, "effect give Dev highcraft:" + e + " 600 0 false");
        });
        step(40, mc -> {
            for (String e : effects) {
                var holder = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(HighCraft.id(e)).orElseThrow();
                var sprite = mc.getMobEffectTextures().get(holder);
                check("effect icon " + e, !sprite.contents().name().equals(
                        net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation()), sprite.contents().name());
            }
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        });
        step(30, mc -> shot(mc, "95_effect_icons_inventory"));
        step(5, mc -> mc.setScreen(null));
        step(30, mc -> shot(mc, "96_effect_icons_hud"));
        step(10, mc -> { HighCraft.LOGGER.info("[DevTest] icon test done - quitting"); mc.stop(); });
    }

    /** Two-block grow tent + machine notification fixes (mode "tent"). */
    private void tentTest() {
        final int z = 32;
        final BlockPos lit = new BlockPos(30, Y + 1, z), dark = new BlockPos(32, Y + 1, z), legacy = new BlockPos(34, Y + 1, z),
                blocked = new BlockPos(36, Y + 1, z), work = new BlockPos(38, Y + 1, z), press = new BlockPos(30, Y + 1, z + 5),
                control = new BlockPos(32, Y + 1, z + 5);
        step(10, mc -> {
            for (String c : new String[]{
                    setb(30, Y + 1, z, "highcraft:grow_tent[facing=north,half=lower,lit=true]"),
                    setb(30, Y + 2, z, "highcraft:grow_tent[facing=north,half=upper,lit=true]"),
                    setb(32, Y + 1, z, "highcraft:grow_tent[facing=north,half=lower,lit=false]"),
                    setb(32, Y + 2, z, "highcraft:grow_tent[facing=north,half=upper,lit=false]"),
                    setb(34, Y + 1, z, "highcraft:grow_tent[facing=north,half=lower,lit=false]"),   // pre-1.2.1 tent: gets its roof
                    setb(36, Y + 2, z, "minecraft:stone"),
                    setb(36, Y + 1, z, "highcraft:grow_tent[facing=north,half=lower,lit=false]"),   // pre-1.2.1 tent without room
                    setb(38, Y + 1, z, "highcraft:grow_tent[facing=north,half=lower,lit=false]"),
                    setb(38, Y + 2, z, "highcraft:grow_tent[facing=north,half=upper,lit=false]"),
                    setb(30, Y + 1, z + 5, "highcraft:press[facing=north,lit=false]"),
                    setb(32, Y + 1, z + 5, "highcraft:press[facing=north,lit=false]")}) cmd(mc, c);
            tp(mc, 31.5, Y + 1, z + 3.0, 0f, 20f); // within reach of the presses, else stillValid closes the menu
        });
        step(40, mc -> mc.getSingleplayerServer().execute(() -> {
            ServerLevel level = mc.getSingleplayerServer().overworld();
            check("legacy tent got its roof", de.highcraft.block.GrowTentBlock.hasUpperHalf(level, legacy), level.getBlockState(legacy.above()));
            check("legacy tent without room survives", level.getBlockState(blocked).is(ModBlocks.GROW_TENT.get())
                    && level.getBlockState(blocked.above()).is(net.minecraft.world.level.block.Blocks.STONE), level.getBlockState(blocked));
            check("upper half has no block entity", level.getBlockEntity(work.above()) == null, level.getBlockEntity(work.above()));
            var items = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, work.above(), Direction.UP);
            var energy = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, work.above(), Direction.UP);
            check("item capability on the roof", items != null, items);
            check("energy capability on the roof", energy != null, energy);
            if (items != null && energy != null) {
                ItemStack rest = items.insertItem(GrowTentBlockEntity.SLOT_SEED, new ItemStack(ModItems.CANNABIS_SEEDS.get(), 4), false);
                items.insertItem(GrowTentBlockEntity.SLOT_WATER, new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET), false);
                for (int i = 0; i < 50; i++) energy.receiveEnergy(400, false);
                check("seeds inserted through the roof", rest.isEmpty(), rest);
            }
            // Press: 1 resin (recipe needs 2), then shift-click more in -> must start (in-place merge notification)
            if (level.getBlockEntity(control) instanceof de.highcraft.block.entity.AbstractMachineBlockEntity c) {
                c.inventory().setStackInSlot(0, new ItemStack(ModItems.CANNABIS_RESIN.get(), 1));
                for (int i = 0; i < 10; i++) c.energyStorage().receiveEnergy(400, false);
            }
            if (level.getBlockEntity(press) instanceof de.highcraft.block.entity.AbstractMachineBlockEntity be) {
                be.inventory().setStackInSlot(0, new ItemStack(ModItems.CANNABIS_RESIN.get(), 1));
                for (int i = 0; i < 10; i++) be.energyStorage().receiveEnergy(400, false);
                var sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                sp.getInventory().setItem(0, new ItemStack(ModItems.CANNABIS_RESIN.get(), 5));
                sp.openMenu(be, buf -> buf.writeBlockPos(press));
            }
        }));
        step(40, mc -> mc.getSingleplayerServer().execute(() -> {
            ServerLevel level = mc.getSingleplayerServer().overworld();
            var tent = level.getBlockEntity(work);
            check("tent grows (powered)", progressOf(tent) > 0, progressOf(tent));
            check("lamp on in the lower half", level.getBlockState(work).getValue(de.highcraft.block.MachineBlock.LIT), level.getBlockState(work));
            check("roof mirrors the lamp", level.getBlockState(work.above()).getValue(de.highcraft.block.MachineBlock.LIT), level.getBlockState(work.above()));
            var pressBe = level.getBlockEntity(press);
            check("press idle with 1 resin", progressOf(pressBe) == 0, progressOf(pressBe));
            var sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            check("press menu open", sp.containerMenu instanceof de.highcraft.menu.MachineMenu, sp.containerMenu);
            if (sp.containerMenu instanceof de.highcraft.menu.MachineMenu menu) {
                menu.quickMoveStack(sp, menu.machineSlotCount() + 27); // hotbar slot 0 -> merges into the input stack
            }
            // Control: the same in-place merge through a plain NeoForge SlotItemHandler (= behaviour before the fix)
            var c = (de.highcraft.block.entity.AbstractMachineBlockEntity) level.getBlockEntity(control);
            var plain = new net.neoforged.neoforge.items.SlotItemHandler(c.inventory(), 0, 0, 0);
            plain.getItem().grow(4);
            plain.setChanged();
        }));
        step(40, mc -> mc.getSingleplayerServer().execute(() -> {
            ServerLevel level = mc.getSingleplayerServer().overworld();
            var pressBe = (de.highcraft.block.entity.AbstractMachineBlockEntity) level.getBlockEntity(press);
            check("press runs after shift-click merge", progressOf(pressBe) > 0,
                    "progress=" + progressOf(pressBe) + " input=" + pressBe.inventory().getStackInSlot(0));
            var c = (de.highcraft.block.entity.AbstractMachineBlockEntity) level.getBlockEntity(control);
            check("control: plain SlotItemHandler merge is not seen (the old bug)", progressOf(c) == 0,
                    "progress=" + progressOf(c) + " input=" + c.inventory().getStackInSlot(0));
            mc.getSingleplayerServer().getPlayerList().getPlayers().get(0).closeContainer();
        }));
        // Screenshots: client side plant display, then front view and close-up
        step(10, mc -> {
            setTent(mc, lit, ModBlocks.CANNABIS_CROP.get(), 0.95f);
            setTent(mc, dark, ModBlocks.TOBACCO_CROP.get(), 0.9f);
            setTent(mc, legacy, ModBlocks.POPPY_CROP.get(), 0.6f);
            mc.options.hideGui = true;
            tp(mc, 34.5, Y + 2.2, z - 6.5, 0f, 6f);
        });
        waitUntil(mc -> mc.player.getZ() > z - 8 && mc.player.getZ() < z - 5);
        step(60, mc -> {});
        step(20, mc -> shot(mc, "70_tents_front"));
        step(30, mc -> tp(mc, 30.5, Y + 1.5, z - 2.4, 0f, 12f));
        step(30, mc -> shot(mc, "71_tent_cannabis_close"));
        step(30, mc -> tp(mc, 27.5, Y + 3.6, z - 3.5, -35f, 30f));
        step(30, mc -> shot(mc, "72_tents_above"));
        // Item: hotbar icon + first person, third person
        step(10, mc -> { mc.options.hideGui = false; tp(mc, 33.5, Y + 1.0, z - 9.0, 0f, 10f);
            cmd(mc, "item replace entity Dev weapon.mainhand with highcraft:grow_tent"); });
        step(40, mc -> shot(mc, "73_tent_item_hand"));
        step(5, mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        step(40, mc -> shot(mc, "74_tent_item_thirdperson"));
        step(5, mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        // Breaking: survival on the roof drops exactly one tent + the contents; creative drops nothing
        step(10, mc -> { cmd(mc, "gamemode survival Dev"); cmd(mc, "kill @e[type=item]"); });
        step(10, mc -> mc.getSingleplayerServer().execute(() -> {
            var sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            sp.gameMode.destroyBlock(work.above());
        }));
        step(10, mc -> mc.getSingleplayerServer().execute(() -> {
            ServerLevel level = mc.getSingleplayerServer().overworld();
            check("survival: both halves gone", level.getBlockState(work).isAir() && level.getBlockState(work.above()).isAir(),
                    level.getBlockState(work) + " / " + level.getBlockState(work.above()));
            int tents = countItems(level, work, ModItems.GROW_TENT.get());
            check("survival: exactly one tent dropped", tents == 1, tents);
            check("survival: contents dropped", countItems(level, work, ModItems.CANNABIS_SEEDS.get()) >= 3,
                    countItems(level, work, ModItems.CANNABIS_SEEDS.get()));
        }));
        step(10, mc -> { cmd(mc, "gamemode creative Dev"); cmd(mc, "kill @e[type=item]"); });
        step(10, mc -> mc.getSingleplayerServer().execute(() -> {
            var sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            sp.gameMode.destroyBlock(dark.above());
        }));
        step(10, mc -> mc.getSingleplayerServer().execute(() -> {
            ServerLevel level = mc.getSingleplayerServer().overworld();
            check("creative: both halves gone", level.getBlockState(dark).isAir() && level.getBlockState(dark.above()).isAir(),
                    level.getBlockState(dark) + " / " + level.getBlockState(dark.above()));
            int tents = countItems(level, dark, ModItems.GROW_TENT.get());
            check("creative: no tent dropped", tents == 0, tents);
        }));
        step(20, mc -> { HighCraft.LOGGER.info("[DevTest] tent test done - quitting"); mc.stop(); });
    }

    // ------------------------------------------------------------------ village lab templates
    /**
     * Places the five village lab templates side by side and screenshots each from outside (front + back) and inside
     * (skipped with {@code templates = false}), then generates real villages and photographs the labs found there.
     */
    private void structureTest(boolean templates) {
        final String[] types = de.highcraft.world.VillageLabs.VILLAGE_TYPES;
        final int gap = 22, x0 = 0, z0 = 0;
        step(5, mc -> { mc.options.hideGui = true; mc.options.fov().set(80); cmd(mc, "gamemode spectator Dev"); });
        if (templates) templateShots(types, gap, x0, z0);
        villageShots(types);
        step(20, mc -> mc.stop());
    }

    private void templateShots(String[] types, int gap, int x0, int z0) {
        step(10, mc -> {
            cmd(mc, "effect clear Dev");
            cmd(mc, "gamemode spectator Dev");
            for (int zs = -12; zs < z0 + gap * types.length + 12; zs += 16) {
                int ze = zs + 15;
                cmd(mc, "fill -24 " + (Y - 3) + " " + zs + " 40 " + (Y - 1) + " " + ze + " minecraft:dirt");
                cmd(mc, "fill -24 " + Y + " " + zs + " 40 " + Y + " " + ze + " minecraft:grass_block");
                cmd(mc, "fill -24 " + (Y + 1) + " " + zs + " 40 " + (Y + 18) + " " + ze + " minecraft:air");
            }
        });
        for (int i = 0; i < types.length; i++) {
            final int zi = z0 + i * gap;
            final String t = types[i];
            // placed like a village piece: known shape (no neighbour updates), jigsaws replaced by their final state
            step(10, mc -> {
                MinecraftServer server = mc.getSingleplayerServer();
                server.execute(() -> server.getStructureManager().get(HighCraft.id("village/" + t + "/drug_lab")).ifPresent(tpl -> {
                    var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setKnownShape(true)
                            .addProcessor(net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor.INSTANCE);
                    BlockPos pos = new BlockPos(x0, Y, zi);
                    tpl.placeInWorld(server.overworld(), pos, pos, settings, server.overworld().getRandom(), 2);
                }));
            });
            // a short dirt path in front of the entrance, like a village street
            step(5, mc -> {
                var size = templateSize(mc, t);
                int door = zi + size.getZ() / 2;
                cmd(mc, "fill " + (x0 - 6) + " " + Y + " " + (door - 1) + " " + (x0 - 1) + " " + Y + " " + (door + 1) + " minecraft:dirt_path");
            });
        }
        step(40, mc -> {
            mc.options.hideGui = true;
            mc.options.fov().set(80);
        });
        for (int i = 0; i < types.length; i++) {
            final int zi = z0 + i * gap;
            final String t = types[i];
            step(5, mc -> {
                var s = templateSize(mc, t);
                HighCraft.LOGGER.info("[DevTest] template {} size {}x{}x{}", t, s.getX(), s.getY(), s.getZ());
                look(mc, x0 - 9.5, Y + 5.5, zi - 7.5, x0 + s.getX() * 0.5, Y + s.getY() * 0.35, zi + s.getZ() * 0.5);
            });
            step(70, mc -> {});
            step(10, mc -> shot(mc, "s_" + t + "_front"));
            step(5, mc -> {
                var s = templateSize(mc, t);
                look(mc, x0 + s.getX() + 7.5, Y + 7.5, zi + s.getZ() + 6.5, x0 + s.getX() * 0.5, Y + s.getY() * 0.35, zi + s.getZ() * 0.5);
            });
            step(50, mc -> {});
            step(10, mc -> shot(mc, "s_" + t + "_back"));
            step(5, mc -> {
                var s = templateSize(mc, t);
                mc.options.fov().set(100);
                look(mc, x0 + 3.3, Y + 3.5, zi + 2.3, x0 + s.getX() - 2.0, Y + 2.6, zi + s.getZ() - 2.5);
            });
            step(50, mc -> {});
            step(10, mc -> shot(mc, "s_" + t + "_inside"));
            step(5, mc -> {
                var s = templateSize(mc, t);
                look(mc, x0 + s.getX() - 3.3, Y + 3.5, zi + s.getZ() - 3.3, x0 + 2.0, Y + 2.4, zi + 2.5);
            });
            step(40, mc -> {});
            step(10, mc -> { shot(mc, "s_" + t + "_inside2"); mc.options.fov().set(80); });
        }
        step(5, mc -> look(mc, -26, Y + 26, -14, 6, Y, z0 + gap * 2 + 6));
        step(80, mc -> {});
        step(10, mc -> shot(mc, "s_overview"));
        // close-up of the chemist in the plains lab (the villager walks around, so look it up right before the shot)
        step(5, mc -> {
            var box = new net.minecraft.world.phys.AABB(x0, Y, z0, x0 + 11, Y + 8, z0 + 11);
            mc.level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, box).stream()
                    .filter(v -> v.getVillagerData().getProfession() == de.highcraft.registry.ModVillagers.CHEMIST.get())
                    .findFirst().ifPresentOrElse(v -> {
                        Vec3 p = v.position();
                        double sx = p.x < x0 + 5 ? 1.8 : -1.8;
                        look(mc, p.x + sx, p.y + 2.2, p.z - 1.0, p.x, p.y + 1.3, p.z);
                    }, () -> HighCraft.LOGGER.warn("[DevTest] no chemist found in the plains lab"));
        });
        step(30, mc -> {});
        step(10, mc -> shot(mc, "s_chemist"));
    }

    private void villageShots(String[] types) {
        // real villages (jigsaw placement): up to 4 villages per type until one contains a lab, photographed from its street side
        final BlockPos[] found = new BlockPos[types.length];
        final Direction[] facing = new Direction[types.length];
        for (int a = 0; a < 4; a++) {
            for (int i = 0; i < types.length; i++) {
                final int k = i;
                final int vx = 4000 + i * 480, vz = 4000 + a * 480;
                step(5, mc -> { if (found[k] == null) cmd(mc, "forceload add " + (vx - 80) + " " + (vz - 80) + " " + (vx + 80) + " " + (vz + 80)); });
                step(200, mc -> { if (found[k] == null) cmd(mc, "place structure minecraft:village_" + types[k] + " " + vx + " 64 " + vz); });
                step(60, mc -> {
                    if (found[k] != null) return;
                    MinecraftServer server = mc.getSingleplayerServer();
                    server.execute(() -> {
                        ServerLevel lvl = server.overworld();
                        BlockPos hit = null;
                        Direction dir = null;
                        for (int cx = (vx - 96) >> 4; cx <= (vx + 96) >> 4 && hit == null; cx++)
                            for (int cz = (vz - 96) >> 4; cz <= (vz + 96) >> 4 && hit == null; cz++) {
                                var chunk = lvl.getChunk(cx, cz);
                                for (int x = 0; x < 16 && hit == null; x++)
                                    for (int z = 0; z < 16 && hit == null; z++) {
                                        int top = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                                        for (int y = top - 12; y <= top; y++) {
                                            BlockPos bp = new BlockPos(cx * 16 + x, y, cz * 16 + z);
                                            var bs = chunk.getBlockState(bp);
                                            if (bs.is(ModBlocks.CHEMICAL_REACTOR.get())) {
                                                hit = bp;
                                                dir = bs.getValue(de.highcraft.block.MachineBlock.FACING);
                                                break;
                                            }
                                        }
                                    }
                            }
                        HighCraft.LOGGER.info("[DevTest] village {} #{} at {} {}: lab {}", types[k], k, vx, vz, hit == null ? "-" : hit.toShortString());
                        if (hit != null) { facing[k] = dir; found[k] = hit; }
                    });
                });
            }
        }
        for (int i = 0; i < types.length; i++) {
            final int k = i;
            step(10, mc -> {
                BlockPos r = found[k];
                if (r == null) return;
                cmd(mc, "forceload add " + (r.getX() - 32) + " " + (r.getZ() - 32) + " " + (r.getX() + 32) + " " + (r.getZ() + 32));
                // the reactor (template 8,2,7) faces the entrance; template z+ is the counter-clockwise side of that direction
                Direction front = facing[k];
                Direction side = front.getCounterClockWise();
                Vec3 c = Vec3.atCenterOf(r).add(front.getStepX() * 3.0 - side.getStepX() * 2.0, 2.0, front.getStepZ() * 3.0 - side.getStepZ() * 2.0);
                look(mc, c.x + front.getStepX() * 15 - side.getStepX() * 11, c.y + 7, c.z + front.getStepZ() * 15 - side.getStepZ() * 11, c.x, c.y, c.z);
            });
            step(300, mc -> {});
            // which villagers live in the lab, and did the chemist claim the reactor as job site?
            step(5, mc -> {
                BlockPos r = found[k];
                if (r == null) return;
                MinecraftServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    for (var v : server.overworld().getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,
                            new net.minecraft.world.phys.AABB(r).inflate(7))) {
                        HighCraft.LOGGER.info("[DevTest] lab {} villager {} job site {}", types[k],
                                net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(v.getVillagerData().getProfession()),
                                v.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE)
                                        .map(g -> g.pos().toShortString()).orElse("-"));
                    }
                });
            });
            step(10, mc -> { if (found[k] != null) shot(mc, "s_village_" + types[k]); });
        }
    }

    private static net.minecraft.core.Vec3i templateSize(Minecraft mc, String type) {
        return mc.getSingleplayerServer().getStructureManager()
                .get(HighCraft.id("village/" + type + "/drug_lab")).map(t -> t.getSize()).orElse(new net.minecraft.core.Vec3i(10, 6, 9));
    }

    /** Teleports the camera to (x,y,z) (eye position) looking at (tx,ty,tz). */
    private static void look(Minecraft mc, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        tp(mc, x, y - 1.62, z, yaw, pitch);
    }

    private void handTest() {
        String[] items = {"minecraft:diamond_sword", "highcraft:cannabis_leaf", "highcraft:joint", "highcraft:cannabis_bud", "highcraft:lighter"};
        step(60, mc -> { mc.options.hideGui = false; tp(mc, 7.5, Y + 1.0, 14.0, 0f, 15f); });
        for (String id : items) {
            step(5, mc -> cmd(mc, "item replace entity Dev weapon.mainhand with " + id));
            step(40, mc -> {
                var r = mc.getEntityRenderDispatcher().getItemInHandRenderer();
                HighCraft.LOGGER.info("[DevTest] hand {} main={} strength={} using={}", id, mc.player.getMainHandItem(), mc.player.getAttackStrengthScale(0f), mc.player.isUsingItem());
                shot(mc, "40_hand_" + id.replace(':', '_'));
            });
        }
        step(20, mc -> mc.stop());
    }

    private void effects() {
        // --- Effects ---
        step(10, mc -> { mc.options.hideGui = false; tp(mc, 7.5, Y + 3.0, -4.0, 0f, 20f); });
        effectShot("trip", de.highcraft.client.DrugVisuals.TRIP, "20_effect_trip");
        effectShot("stoned", de.highcraft.client.DrugVisuals.STONED, "21_effect_stoned");
        effectShot("sedated", de.highcraft.client.DrugVisuals.SEDATED, "22_effect_sedated");
        effectShot("overdose", de.highcraft.client.DrugVisuals.OVERDOSE, "23_effect_overdose");
        effectShot("rush", de.highcraft.client.DrugVisuals.RUSH, "24_effect_rush");
        effectShot("withdrawal", de.highcraft.client.DrugVisuals.WITHDRAWAL, "25_effect_withdrawal");
        effectShot("acid", de.highcraft.client.DrugVisuals.ACID, "26_effect_lsd");
        step(40, mc -> {
            HighCraft.LOGGER.info("[DevTest] done - quitting the game");
            mc.stop();
        });
    }

    private static void openBlock(Minecraft mc, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        mc.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
    }

    private static void showJei(mezz.jei.api.recipe.RecipeType<?> type) {
        if (HighCraftJeiPlugin.runtime != null) {
            HighCraftJeiPlugin.runtime.getRecipesGui().showTypes(List.of(type));
        } else {
            HighCraft.LOGGER.warn("[DevTest] JEI runtime not available");
        }
    }

    private static void setTent(Minecraft mc, BlockPos pos, Block block, float progress) {
        if (mc.level.getBlockEntity(pos) instanceof GrowTentBlockEntity be) {
            try {
                Field f1 = GrowTentBlockEntity.class.getDeclaredField("displayBlock");
                Field f2 = GrowTentBlockEntity.class.getDeclaredField("displayProgress");
                f1.setAccessible(true); f2.setAccessible(true);
                f1.set(be, block); f2.setFloat(be, progress);
            } catch (Exception e) { HighCraft.LOGGER.error("setTent", e); }
        }
    }
}
