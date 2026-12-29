package de.highcraft.gametest;

import de.highcraft.drug.DrugDoses;
import de.highcraft.drug.DrugHandler;
import de.highcraft.drug.DrugType;
import de.highcraft.drug.PlayerDrugData;
import de.highcraft.drug.Quality;
import de.highcraft.registry.ModAttachments;
import de.highcraft.registry.ModEffects;
import de.highcraft.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;

/** Behaviour without a player at the screen: one method per feature. Names become highcraft_gametest:server_tests_<method>. */
public class ServerTests {
    @GameTest
    public void modsAreLoaded(GameTestHelper helper) {
        for (String mod : new String[] {"highcraft", "geckolib", "fabric-api", "forgeconfigapiport"}) {
            helper.assertTrue(FabricLoader.getInstance().isModLoaded(mod), mod + " is not loaded");
        }
        helper.succeed();
    }

    /** Same ids as in 1.21.1 (list: tools/port/ids_1211.py) plus the new ones, no others. */
    @GameTest
    public void allIdsExist(GameTestHelper helper) throws IOException {
        Set<String> expected;
        try (var in = ServerTests.class.getResourceAsStream("/ids_1211.txt")) {
            expected = new TreeSet<>(new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
        }
        Set<String> found = new TreeSet<>();
        for (Registry<?> registry : BuiltInRegistries.REGISTRY) {
            for (Identifier id : registry.keySet()) {
                if (id.getNamespace().equals("highcraft")) found.add(registry.key().identifier().getPath() + " " + id);
            }
        }
        Set<String> missing = new TreeSet<>(expected), extra = new TreeSet<>(found);
        missing.removeAll(found);
        extra.removeAll(expected);
        extra.removeAll(FABRIC_ONLY);
        helper.assertTrue(missing.isEmpty() && extra.isEmpty(), "missing: " + missing + ", not expected: " + extra);
        helper.succeed();
    }

    /** What the Fabric version has on top (tools/fabric_items.py, tools/glock.py, tools/strains.py, tools/furniture.py). */
    private static final Set<String> FABRIC_ONLY = Set.of(
            "block highcraft:hop_crop", "block highcraft:hop_trellis", "block highcraft:grape_vine", "block highcraft:wild_hops", "block highcraft:wild_grapevine",
            "block highcraft:brew_kettle", "block highcraft:fermentation_vat", "block highcraft:pot_still", "block highcraft:oak_cask", "item highcraft:hop_rhizome",
            "item highcraft:hop_trellis", "item highcraft:hops", "item highcraft:vine_cutting", "item highcraft:grapes", "item highcraft:yeast", "item highcraft:green_malt",
            "item highcraft:malt", "item highcraft:crushed_malt", "item highcraft:sweet_wort", "item highcraft:hopped_wort", "item highcraft:young_beer", "item highcraft:beer",
            "item highcraft:crushed_grapes", "item highcraft:fermented_grapes", "item highcraft:young_wine", "item highcraft:wine", "item highcraft:potato_mash",
            "item highcraft:fermented_potato_mash", "item highcraft:raw_spirit", "item highcraft:pure_spirit", "item highcraft:vodka", "item highcraft:apple_mash",
            "item highcraft:fermented_apple_mash", "item highcraft:fruit_spirit", "item highcraft:schnapps", "item highcraft:wild_hops", "item highcraft:wild_grapevine",
            "item highcraft:brew_kettle", "item highcraft:fermentation_vat", "item highcraft:pot_still", "item highcraft:oak_cask", "block_entity_type highcraft:brew_kettle",
            "block_entity_type highcraft:fermentation_vat", "block_entity_type highcraft:pot_still", "block_entity_type highcraft:oak_cask", "menu highcraft:brew_kettle",
            "menu highcraft:fermentation_vat", "menu highcraft:pot_still", "menu highcraft:oak_cask", "recipe_type highcraft:brewing", "recipe_type highcraft:fermenting",
            "recipe_type highcraft:distilling", "recipe_type highcraft:aging", "recipe_serializer highcraft:brewing", "recipe_serializer highcraft:fermenting",
            "recipe_serializer highcraft:distilling", "recipe_serializer highcraft:aging", "mob_effect highcraft:drunk", "mob_effect highcraft:hangover",
            "item highcraft:fanny_pack", "item highcraft:dealer_phone", "item highcraft:eye_drops", "item highcraft:charcoal_tablets",
            "item highcraft:mushroom_chocolate", "item highcraft:crack", "item highcraft:nicotine_extract", "item highcraft:nicotine_pouch", "item highcraft:snus_can", "item highcraft:shrink_wrap", "item highcraft:snus_roll", "item highcraft:cigarette_pack",
            "block highcraft:snus_cans", "block_entity_type highcraft:snus_cans",
            "block highcraft:breeding_station", "item highcraft:breeding_station", "block_entity_type highcraft:breeding_station", "menu highcraft:breeding_station",
            "block highcraft:rosin_press", "item highcraft:rosin_press", "block_entity_type highcraft:rosin_press", "menu highcraft:rosin_press",
            "item highcraft:rosin", "item highcraft:rosin_joint", "recipe_type highcraft:rosin_pressing", "recipe_serializer highcraft:rosin_pressing",
            "menu highcraft:fanny_pack", "mob_effect highcraft:clear_eyes", "entity_type highcraft:meeting_villager", "villager_profession highcraft:junkie",
            "block highcraft:sofa", "block highcraft:bean_bag", "block highcraft:park_bench", "block highcraft:pallet_table", "block highcraft:lab_stool",
            "item highcraft:sofa", "item highcraft:bean_bag", "item highcraft:park_bench", "item highcraft:pallet_table", "item highcraft:lab_stool",
            "entity_type highcraft:seat",
            "item highcraft:glock", "item highcraft:glock_switch", "item highcraft:pistol_ammo",
            "data_component_type highcraft:ammo", "data_component_type highcraft:aiming", "data_component_type highcraft:glock_switch", "data_component_type highcraft:last_shot",
            "data_component_type highcraft:reload_start", "sound_event highcraft:glock.shot", "sound_event highcraft:glock.empty",
            "sound_event highcraft:glock.reload", "sound_event highcraft:glock.attach",
            "block highcraft:generator", "item highcraft:generator", "block_entity_type highcraft:generator", "block highcraft:biogas_tank",
            "item highcraft:biogas_tank", "block_entity_type highcraft:biogas_tank", "block highcraft:solar_panel", "item highcraft:solar_panel",
            "block_entity_type highcraft:solar_panel", "block highcraft:wind_turbine", "item highcraft:wind_turbine", "block_entity_type highcraft:wind_turbine",
            "block highcraft:exercise_bike", "item highcraft:exercise_bike", "block_entity_type highcraft:exercise_bike", "block highcraft:lightning_catcher",
            "item highcraft:lightning_catcher", "block_entity_type highcraft:lightning_catcher", "block highcraft:battery", "item highcraft:battery",
            "block_entity_type highcraft:battery", "block highcraft:car_battery", "item highcraft:car_battery", "block_entity_type highcraft:car_battery",
            "block highcraft:fuse_box", "item highcraft:fuse_box", "block_entity_type highcraft:fuse_box", "menu highcraft:generator",
            "menu highcraft:biogas_tank", "menu highcraft:fuse_box", "block highcraft:power_cable", "item highcraft:power_cable",
            "item highcraft:hanging_cable", "entity_type highcraft:hanging_cable", "data_component_type highcraft:stored_energy", "data_component_type highcraft:cable_start",
            "particle_type highcraft:smoke_ring", "recipe_book_category highcraft:machines", "recipe_display highcraft:machine", "data_component_type highcraft:strain", "item highcraft:strain_handbook", "item highcraft:junkie_handbook", "block_entity_type highcraft:bong");

    /** Expected values worked out by hand from DrugDoses and DrugType. Addiction differs from 1.21.1: the first dose counts half. */
    @GameTest
    public void doseMaths(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
        DrugHandler.consume(player, DrugDoses.JOINT.get(), 1f);
        near(helper, data.intoxication(data.strongest()), 18f, "intoxication after one joint");
        near(helper, data.addiction(DrugType.CANNABIS), 4 * 0.45f * 0.5f / 8, "addiction after one joint");
        near(helper, data.tolerance(DrugType.CANNABIS), 0.06f, "tolerance after one joint");
        helper.assertValueEqual(data.doses(DrugType.CANNABIS), 1, "doses");
        effect(helper, player, 3000, 0);

        // second dose: weaker through tolerance, addiction grows faster, effect is topped up; quality 5 = x1.6
        float quality = Quality.multiplier(5);
        near(helper, quality, 1.6f, "multiplier of quality 5");
        DrugHandler.consume(player, DrugDoses.JOINT.get(), quality);
        near(helper, data.intoxication(data.strongest()), 18f + 18f * 1.6f * (1 - 0.06f * 0.6f), "intoxication after two joints");
        near(helper, data.addiction(DrugType.CANNABIS), 0.1125f + 1.8f * 1.001125f * 2 / 8, "addiction after two joints");
        near(helper, data.tolerance(DrugType.CANNABIS), 0.12f, "tolerance after two joints");
        int duration = Math.round(3000 * 1.6f * (1 - 0.06f * 0.6f));
        effect(helper, player, Math.min(9000, 3000 + duration / 2), 1);

        data.setTolerance(DrugType.CANNABIS, 2f);
        data.setAddiction(DrugType.CANNABIS, 200f);
        data.setIntoxication(DrugType.Family.CANNABIS, -1f);
        near(helper, data.tolerance(DrugType.CANNABIS), 0.85f, "highest tolerance");
        near(helper, data.addiction(DrugType.CANNABIS), 100f, "highest addiction");
        near(helper, data.intoxication(data.strongest()), 0f, "lowest intoxication");
        helper.succeed();
    }

    /** Only in the Fabric version: with the highest tolerance it takes twice as much for an overdose. */
    @GameTest
    public void toleranceProtectsFromOverdose(GameTestHelper helper) {
        int[] needed = new int[2];
        for (int i = 0; i < 2; i++) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            while (data.intoxication(data.strongest()) < DrugHandler.OVERDOSE_THRESHOLD) {
                data.setTolerance(DrugType.CANNABIS, i); // none, and as high as it gets
                data.setTolerance(DrugType.METH, 1f);    // another substance does not help
                DrugHandler.consume(player, DrugDoses.JOINT.get(), 1f);
                needed[i]++;
            }
        }
        helper.assertValueEqual(needed[0], 6, "joints for an overdose without tolerance");
        helper.assertValueEqual(needed[1], 12, "joints for an overdose with the highest tolerance");
        helper.succeed();
    }

    private static void effect(GameTestHelper helper, Player player, int duration, int amplifier) {
        MobEffectInstance stoned = player.getEffect(ModEffects.STONED.getDelegate());
        helper.assertTrue(stoned != null, "not stoned");
        helper.assertValueEqual(stoned.getDuration(), duration, "duration of stoned");
        helper.assertValueEqual(stoned.getAmplifier(), amplifier, "amplifier of stoned");
    }

    private static void near(GameTestHelper helper, float value, float expected, String name) {
        helper.assertTrue(Math.abs(value - expected) < 0.001f, name + " is " + value + " instead of " + expected);
    }

    @GameTest
    public void drugDataIsSaved(GameTestHelper helper) {
        PlayerDrugData data = new PlayerDrugData();
        data.setAddiction(DrugType.METH, 42f);
        data.setTolerance(DrugType.LSD, 0.5f);
        data.setSober(DrugType.NICOTINE, 1234);
        data.setRelief(99);
        data.setAddiction(DrugType.COCAINE, 60f);
        data.setAddiction(DrugType.COCAINE, 20f);
        data.addDose(DrugType.MDMA);
        data.setIntoxication(DrugType.Family.OPIATE, 77f);
        data.setPendingCrash(2);
        data.setPendingComedown(3);
        data.setPendingHangover(1);
        var tag = PlayerDrugData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        PlayerDrugData copy = PlayerDrugData.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        near(helper, copy.addiction(DrugType.METH), 42f, "addiction");
        near(helper, copy.tolerance(DrugType.LSD), 0.5f, "tolerance");
        helper.assertValueEqual(copy.sober(DrugType.NICOTINE), 1234, "seconds without nicotine");
        helper.assertValueEqual(copy.relief(), 99, "relief of the detox tea");
        near(helper, copy.peak(DrugType.COCAINE), 60f, "highest addiction");
        helper.assertValueEqual(copy.doses(DrugType.MDMA), 1, "doses");
        near(helper, copy.intoxication(copy.strongest()), 77f, "intoxication");
        helper.assertValueEqual(copy.pendingCrash(), 2, "pending crash");
        helper.assertValueEqual(copy.pendingComedown(), 3, "pending comedown");
        helper.assertValueEqual(copy.pendingHangover(), 1, "pending hangover");
        helper.succeed();
    }

    /** Milk ends everything but the hangover, whose attribute modifiers stay as well; detox tea ends that too. */
    @GameTest
    public void milkDoesNotCureHangover(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        double normal = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        player.addEffect(new MobEffectInstance(ModEffects.CRASH.getDelegate(), 1000));
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 1000));
        double slow = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(slow < normal, "the crash does not slow down");

        drink(player, new ItemStack(Items.MILK_BUCKET));
        helper.assertTrue(!player.hasEffect(MobEffects.POISON), "milk did not cure poison");
        helper.assertTrue(player.hasEffect(ModEffects.CRASH.getDelegate()), "milk cured the crash");
        helper.assertValueEqual(player.getAttributeValue(Attributes.MOVEMENT_SPEED), slow, "speed after milk");

        drink(player, new ItemStack(ModItems.DETOX_TEA.get()));
        helper.assertTrue(!player.hasEffect(ModEffects.CRASH.getDelegate()), "detox tea did not end the crash");
        helper.assertValueEqual(player.getAttributeValue(Attributes.MOVEMENT_SPEED), normal, "speed after detox tea");
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "no empty bottle left");
        helper.succeed();
    }

    static void drink(Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        ItemStack rest = stack.finishUsingItem(player.level(), player);
        player.stopUsingItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, rest);
    }

    @GameTest
    public void pipesUseTheirFill(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
        player.getInventory().setItem(5, Quality.set(new ItemStack(ModItems.CRYSTAL_METH.get(), 2), 3));
        player.getInventory().setItem(6, new ItemStack(ModItems.OPIUM.get(), 2));
        drink(player, new ItemStack(ModItems.GLASS_PIPE.get()));
        near(helper, data.intoxication(data.strongest()), 44f * 1.3f, "intoxication from the glass pipe");
        drink(player, new ItemStack(ModItems.SMOKING_PIPE.get()));
        helper.assertValueEqual(data.doses(DrugType.OPIATES), 1, "doses of opium");
        helper.assertValueEqual(player.getInventory().getItem(5).getCount(), 1, "meth left");
        helper.assertValueEqual(player.getInventory().getItem(6).getCount(), 1, "opium left");
        helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 1, "damage of the pipe");
        helper.succeed();
    }

    /** Only in the Fabric version: both pipes take rosin, what is in the other hand goes before the usual order. */
    @GameTest
    public void pipesSmokeRosin(GameTestHelper helper) {
        for (Item pipe : new Item[] {ModItems.SMOKING_PIPE.get(), ModItems.GLASS_PIPE.get()}) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            player.getInventory().setItem(5, new ItemStack(ModItems.GROUND_CANNABIS.get(), 2));
            player.getInventory().setItem(6, new ItemStack(ModItems.CRYSTAL_METH.get(), 2));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.ROSIN.get(), 2));
            drink(player, new ItemStack(pipe));
            near(helper, data.intoxication(data.strongest()), 44f, "intoxication from rosin in " + pipe);
            helper.assertValueEqual(player.getOffhandItem().getCount(), 1, "rosin left");
            helper.assertValueEqual(player.getInventory().getItem(5).getCount() + player.getInventory().getItem(6).getCount(), 4, "weed and meth left");

            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.getInventory().setItem(5, new ItemStack(ModItems.ROSIN.get()));
            player.getInventory().setItem(6, ItemStack.EMPTY);
            drink(player, new ItemStack(pipe));
            helper.assertValueEqual(data.doses(DrugType.CANNABIS), 2, "doses of cannabis");
            helper.assertTrue(player.getInventory().getItem(5).isEmpty(), "the rosin in the inventory was not used");
        }
        helper.succeed();
    }

    @GameTest
    public void itemValues(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack suit = new ItemStack(ModItems.HAZMAT_SUIT.get());
        helper.assertValueEqual(suit.getMaxDamage(), 192, "durability of the hazmat suit");
        helper.assertValueEqual(new ItemStack(ModItems.GAS_MASK.get()).getMaxDamage(), 132, "durability of the gas mask");
        helper.assertValueEqual(suit.get(DataComponents.EQUIPPABLE).slot(), EquipmentSlot.CHEST, "slot of the hazmat suit");
        helper.assertValueEqual(new ItemStack(ModItems.DRIED_MAGIC_MUSHROOM.get()).getUseDuration(player), 16, "ticks to eat a dried mushroom");
        helper.assertValueEqual(new ItemStack(ModItems.SPACE_COOKIE.get()).getUseDuration(player), 32, "ticks to eat a cookie");
        helper.assertValueEqual(new ItemStack(ModItems.JOINT.get()).getUseDuration(player), 48, "ticks to smoke a joint");
        helper.succeed();
    }
}
