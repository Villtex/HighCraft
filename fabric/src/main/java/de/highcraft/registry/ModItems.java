package de.highcraft.registry;

import de.highcraft.block.SeatBlock;
import de.highcraft.power.BatteryBlock;
import de.highcraft.power.HangingCableItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.item.equipment.ArmorType;
import de.highcraft.drug.DrugDose;
import de.highcraft.drug.DrugDoses;
import de.highcraft.geo.GeoBlockItem;
import de.highcraft.item.*;
import de.highcraft.item.DrugItem.Style;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Supplier;

public final class ModItems {
    public static final Registrar.Items ITEMS = new Registrar.Items();


    /** The item tells itself what is in it. */
    private static final TooltipDisplay OWN_CONTENTS = TooltipDisplay.DEFAULT.withHidden(DataComponents.CONTAINER, true);

    private static Reg<Item> tip(String name) {
        return ITEMS.registerItem(name, p -> new TooltipItem(p, name));
    }

    /** A line below the name of block items. */
    private static ItemLore hint(String key) {
        return new ItemLore(List.of(Component.translatable("tooltip.highcraft." + key).withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false))));
    }

    // ---------------- Cannabis ----------------
    public static final Reg<Item> CANNABIS_SEEDS = ITEMS.registerItem("cannabis_seeds", p -> new BlockItem(ModBlocks.CANNABIS_CROP.get(), p));
    public static final Reg<Item> CANNABIS_LEAF = tip("cannabis_leaf");
    public static final Reg<Item> CANNABIS_BUD = tip("cannabis_bud");
    public static final Reg<Item> DRIED_CANNABIS_BUD = tip("dried_cannabis_bud");
    public static final Reg<Item> GROUND_CANNABIS = tip("ground_cannabis");
    public static final Reg<Item> CANNABIS_RESIN = tip("cannabis_resin");
    public static final Reg<Item> HEMP_FIBER = tip("hemp_fiber");
    public static final Reg<Item> ROLLING_PAPER = tip("rolling_paper");
    public static final Reg<Item> HASHISH = ITEMS.registerItem("hashish", p -> new DrugItem(p, DrugDoses.HASHISH, Style.SMOKE));
    /** Only in the Fabric version, like the machine that makes it (tools/fabric_items.py). */
    public static final Reg<Item> ROSIN = ITEMS.registerItem("rosin", p -> new DrugItem(p.rarity(Rarity.UNCOMMON), DrugDoses.ROSIN, Style.SMOKE));
    public static final Reg<Item> ROSIN_JOINT = ITEMS.registerItem("rosin_joint", p -> new DrugItem(p.stacksTo(16).rarity(Rarity.UNCOMMON), DrugDoses.ROSIN_JOINT, Style.SMOKE));
    public static final Reg<Item> JOINT = ITEMS.registerItem("joint", p -> new DrugItem(p.stacksTo(16), DrugDoses.JOINT, Style.SMOKE));
    public static final Reg<Item> SPLIFF = ITEMS.registerItem("spliff", p -> new DrugItem(p.stacksTo(16), DrugDoses.SPLIFF, Style.SMOKE));
    public static final Reg<Item> SPACE_COOKIE = ITEMS.registerItem("space_cookie", p -> new DrugItem(p.food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3f).alwaysEdible().build()),
                    DrugDoses.SPACE_COOKIE, Style.EAT));

    // ---------------- Tobacco ----------------
    public static final Reg<Item> TOBACCO_SEEDS = ITEMS.registerItem("tobacco_seeds", p -> new BlockItem(ModBlocks.TOBACCO_CROP.get(), p));
    public static final Reg<Item> TOBACCO_LEAF = tip("tobacco_leaf");
    public static final Reg<Item> DRIED_TOBACCO = tip("dried_tobacco");
    public static final Reg<Item> CUT_TOBACCO = tip("cut_tobacco");
    public static final Reg<Item> CIGARETTE = ITEMS.registerItem("cigarette", p -> new DrugItem(p.stacksTo(20), DrugDoses.CIGARETTE, Style.SMOKE));
    public static final Reg<Item> CIGAR = ITEMS.registerItem("cigar", p -> new DrugItem(p.stacksTo(16).rarity(Rarity.UNCOMMON), DrugDoses.CIGAR, Style.SMOKE));
    /** Only in the Fabric version (tools/cigarette_pack.py). */
    public static final Reg<Item> CIGARETTE_PACK = ITEMS.registerItem("cigarette_pack", p -> new CigarettePackItem(p.stacksTo(1).component(DataComponents.TOOLTIP_DISPLAY, OWN_CONTENTS)));
    /** From the extractor, goes into the pouches. */
    public static final Reg<Item> NICOTINE_EXTRACT = ITEMS.registerItem("nicotine_extract", p -> new TooltipItem(p.stacksTo(16), "nicotine_extract"));
    /** Loose pouches take a lot of room, the can holds 27 (tools/snus.py). */
    public static final Reg<Item> NICOTINE_POUCH = ITEMS.registerItem("nicotine_pouch", p -> new DrugItem(p.stacksTo(9), DrugDoses.NICOTINE_POUCH, Style.TAB));
    public static final Reg<Item> SNUS_CAN = ITEMS.registerItem("snus_can", p -> new SnusCanItem(p.stacksTo(1).component(DataComponents.TOOLTIP_DISPLAY, OWN_CONTENTS)));
    public static final Reg<Item> SHRINK_WRAP = ITEMS.registerItem("shrink_wrap", SnusRollItem.Wrap::new);
    public static final Reg<Item> SNUS_ROLL = ITEMS.registerItem("snus_roll", p -> new SnusRollItem(p.stacksTo(1).component(DataComponents.TOOLTIP_DISPLAY, OWN_CONTENTS)));

    // ---------------- Coca ----------------
    public static final Reg<Item> COCA_SEEDS = ITEMS.registerItem("coca_seeds", p -> new BlockItem(ModBlocks.COCA_BUSH.get(), p));
    public static final Reg<Item> COCA_LEAVES = tip("coca_leaves");
    public static final Reg<Item> DRIED_COCA_LEAVES = tip("dried_coca_leaves");
    public static final Reg<Item> COCA_PASTE = tip("coca_paste");
    public static final Reg<Item> COCAINE = ITEMS.registerItem("cocaine", p -> new DrugItem(p.rarity(Rarity.UNCOMMON), DrugDoses.COCAINE, Style.SNORT));
    public static final Reg<Item> COCA_TEA = ITEMS.registerItem("coca_tea", p -> new DrugItem(p.stacksTo(16), DrugDoses.COCA_TEA, Style.DRINK, () -> Items.GLASS_BOTTLE));
    public static final Reg<Item> CRACK = ITEMS.registerItem("crack", p -> new TooltipItem(p.rarity(Rarity.UNCOMMON), "crack"));

    // ---------------- Poppy ----------------
    public static final Reg<Item> POPPY_SEEDS = ITEMS.registerItem("poppy_seeds", p -> new BlockItem(ModBlocks.POPPY_CROP.get(), p));
    public static final Reg<Item> POPPY_POD = tip("poppy_pod");
    public static final Reg<Item> RAW_OPIUM = tip("raw_opium");
    public static final Reg<Item> OPIUM = tip("opium");
    public static final Reg<Item> MORPHINE = ITEMS.registerItem("morphine", p -> new TooltipItem(p.rarity(Rarity.UNCOMMON), "morphine"));
    public static final Reg<Item> EMPTY_SYRINGE = tip("empty_syringe");
    public static final Reg<Item> MORPHINE_SYRINGE = ITEMS.registerItem("morphine_syringe", p -> new DrugItem(p.stacksTo(16).rarity(Rarity.UNCOMMON), DrugDoses.MORPHINE, Style.INJECT, EMPTY_SYRINGE));

    // ---------------- Magic mushrooms ----------------
    public static final Reg<Item> MUSHROOM_SPORES = ITEMS.registerItem("mushroom_spores", p -> new BlockItem(ModBlocks.MAGIC_MUSHROOM.get(), p));
    public static final Reg<Item> MAGIC_MUSHROOM = ITEMS.registerItem("magic_mushroom", p -> new DrugItem(p.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1f).alwaysEdible().build()),
                    DrugDoses.MAGIC_MUSHROOM, Style.EAT));
    public static final Reg<Item> DRIED_MAGIC_MUSHROOM = ITEMS.registerItem("dried_magic_mushroom", p -> new DrugItem(p.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1f).alwaysEdible().build(), Consumables.defaultFood().consumeSeconds(0.8f).build()),
                    DrugDoses.DRIED_MAGIC_MUSHROOM, Style.EAT));
    public static final Reg<Item> MUSHROOM_TEA = ITEMS.registerItem("mushroom_tea", p -> new DrugItem(p.stacksTo(16).rarity(Rarity.UNCOMMON), DrugDoses.MUSHROOM_TEA, Style.DRINK, () -> Items.GLASS_BOTTLE));
    public static final Reg<Item> MUSHROOM_CHOCOLATE = ITEMS.registerItem("mushroom_chocolate", p -> new DrugItem(p.food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.3f).alwaysEdible().build()),
                    DrugDoses.MUSHROOM_CHOCOLATE, Style.EAT));

    // ---------------- Beer, wine and spirits (only in the Fabric version, tools/alcohol.py) ----------------
    /** Mash and must in big vessels. */
    private static Reg<Item> batch(String name) {
        return ITEMS.registerItem(name, p -> new TooltipItem(p.stacksTo(16), name));
    }

    /** @param height of the model in tools/bottles.py */
    private static Reg<Item> drink(String name, Supplier<DrugDose> dose, double height) {
        return ITEMS.registerItem(name, p -> new BottleItem(p.stacksTo(16), dose, height));
    }

    public static final Reg<Item> HOP_RHIZOME = ITEMS.registerItem("hop_rhizome", p -> new BlockItem(ModBlocks.HOP_CROP.get(), p));
    public static final Reg<BlockItem> HOP_TRELLIS = ITEMS.registerBlockItem(ModBlocks.HOP_TRELLIS, p -> new BlockItem(ModBlocks.HOP_TRELLIS.get(), p.component(DataComponents.LORE, hint("hop_trellis"))));
    public static final Reg<Item> HOPS = tip("hops");
    public static final Reg<Item> VINE_CUTTING = ITEMS.registerItem("vine_cutting", p -> new BlockItem(ModBlocks.GRAPE_VINE.get(), p));
    public static final Reg<Item> GRAPES = ITEMS.registerItem("grapes", p -> new Item(p.food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3f).build())));
    public static final Reg<Item> YEAST = tip("yeast");
    public static final Reg<Item> GREEN_MALT = tip("green_malt");
    public static final Reg<Item> MALT = tip("malt");
    public static final Reg<Item> CRUSHED_MALT = tip("crushed_malt");
    public static final Reg<Item> SWEET_WORT = batch("sweet_wort");
    public static final Reg<Item> HOPPED_WORT = batch("hopped_wort");
    public static final Reg<Item> YOUNG_BEER = batch("young_beer");
    public static final Reg<Item> BEER = drink("beer", DrugDoses.BEER, 12.4);
    public static final Reg<Item> CRUSHED_GRAPES = batch("crushed_grapes");
    public static final Reg<Item> FERMENTED_GRAPES = batch("fermented_grapes");
    public static final Reg<Item> YOUNG_WINE = batch("young_wine");
    public static final Reg<Item> WINE = drink("wine", DrugDoses.WINE, 13.2);
    public static final Reg<Item> POTATO_MASH = batch("potato_mash");
    public static final Reg<Item> FERMENTED_POTATO_MASH = batch("fermented_potato_mash");
    public static final Reg<Item> RAW_SPIRIT = batch("raw_spirit");
    public static final Reg<Item> PURE_SPIRIT = batch("pure_spirit");
    public static final Reg<Item> VODKA = drink("vodka", DrugDoses.VODKA, 12.6);
    public static final Reg<Item> APPLE_MASH = batch("apple_mash");
    public static final Reg<Item> FERMENTED_APPLE_MASH = batch("fermented_apple_mash");
    public static final Reg<Item> FRUIT_SPIRIT = batch("fruit_spirit");
    public static final Reg<Item> SCHNAPPS = drink("schnapps", DrugDoses.SCHNAPPS, 12);

    // ---------------- LSD ----------------
    public static final Reg<Item> ERGOT = tip("ergot");
    public static final Reg<Item> LSD_SOLUTION = ITEMS.registerItem("lsd_solution", p -> new TooltipItem(p.stacksTo(16).rarity(Rarity.RARE), "lsd_solution"));
    public static final Reg<Item> LSD_BLOTTER = ITEMS.registerItem("lsd_blotter", p -> new DrugItem(p.rarity(Rarity.RARE), DrugDoses.LSD_BLOTTER, Style.TAB));

    // ---------------- Chemistry & tools ----------------
    public static final Reg<Item> SOLVENT = tip("solvent");
    public static final Reg<Item> REAGENT = tip("reagent");
    public static final Reg<Item> FERTILIZER = ITEMS.registerItem("fertilizer", p -> new FertilizerItem(p));
    public static final Reg<Item> SCORING_KNIFE = ITEMS.registerItem("scoring_knife", p -> new ScoringKnifeItem(p.durability(128)));
    public static final Reg<Item> SMOKING_PIPE = ITEMS.registerItem("smoking_pipe", p -> new SmokingPipeItem(p.durability(64)));
    public static final Reg<Item> LIGHTER = ITEMS.registerItem("lighter", p -> new TooltipItem(p.durability(100), "lighter"));
    public static final Reg<Item> DRUG_TEST = ITEMS.registerItem("drug_test", p -> new DrugTestItem(p.stacksTo(1)));
    public static final Reg<Item> DETOX_TEA = ITEMS.registerItem("detox_tea", p -> new DetoxTeaItem(p.stacksTo(16)));

    // ---------------- Everyday helpers (only in the Fabric version, tools/fabric_items.py) ----------------
    public static final Reg<Item> FANNY_PACK = ITEMS.registerItem("fanny_pack", p -> new FannyPackItem(p.stacksTo(1)));
    public static final Reg<Item> DEALER_PHONE = ITEMS.registerItem("dealer_phone", p -> new DealerPhoneItem(p.stacksTo(1)));
    public static final Reg<Item> STRAIN_HANDBOOK = ITEMS.registerItem("strain_handbook", p -> new StrainHandbookItem(p.stacksTo(1)));
    public static final Reg<Item> JUNKIE_HANDBOOK = ITEMS.registerItem("junkie_handbook", p -> new JunkieHandbookItem(p.stacksTo(1)));
    public static final Reg<Item> CHARCOAL_TABLETS = ITEMS.registerItem("charcoal_tablets", CharcoalTabletsItem::new);
    public static final Reg<Item> EYE_DROPS = ITEMS.registerItem("eye_drops", p -> new EyeDropsItem(p.durability(8)));

    // ---------------- Meth & ecstasy ----------------
    public static final Reg<Item> PRECURSOR = tip("precursor");
    public static final Reg<Item> CATALYST = tip("catalyst");
    public static final Reg<Item> AROMATIC_OIL = ITEMS.registerItem("aromatic_oil", p -> new TooltipItem(p.stacksTo(16), "aromatic_oil"));
    public static final Reg<Item> METH_BATCH = ITEMS.registerItem("meth_batch", p -> new TooltipItem(p.stacksTo(16), "meth_batch"));
    public static final Reg<Item> CRYSTAL_METH = ITEMS.registerItem("crystal_meth", p -> new DrugItem(p.rarity(Rarity.UNCOMMON), DrugDoses.CRYSTAL_METH, Style.SNORT));
    public static final Reg<Item> GLASS_PIPE = ITEMS.registerItem("glass_pipe", p -> new SmokingPipeItem(p.durability(48), SmokingPipeItem.GLASS_PIPE_FILLS, "glass_pipe"));
    public static final Reg<Item> MDMA_BATCH = ITEMS.registerItem("mdma_batch", p -> new TooltipItem(p.stacksTo(16), "mdma_batch"));
    public static final Reg<Item> MDMA_CRYSTALS = tip("mdma_crystals");
    public static final Reg<Item> MDMA_POWDER = tip("mdma_powder");
    public static final Reg<Item> ECSTASY_PILL_PINK = pill("ecstasy_pill_pink");
    public static final Reg<Item> ECSTASY_PILL_BLUE = pill("ecstasy_pill_blue");
    public static final Reg<Item> ECSTASY_PILL_YELLOW = pill("ecstasy_pill_yellow");
    public static final Reg<Item> ECSTASY_PILL_PURPLE = pill("ecstasy_pill_purple");

    private static Reg<Item> pill(String name) {
        return ITEMS.registerItem(name, p -> new DrugItem(p.rarity(Rarity.UNCOMMON), DrugDoses.ECSTASY, Style.TAB));
    }

    // ---------------- Protective gear ----------------
    public static final Reg<Item> GAS_MASK = ITEMS.registerItem("gas_mask", p -> new GearItem(ModArmorMaterials.GAS_MASK, ArmorType.HELMET, p, "gas_mask"));
    public static final Reg<Item> HAZMAT_SUIT = ITEMS.registerItem("hazmat_suit", p -> new GearItem(ModArmorMaterials.HAZMAT, ArmorType.CHESTPLATE, p, "hazmat_suit"));
    public static final Reg<Item> HAZMAT_PANTS = ITEMS.registerItem("hazmat_pants", p -> new GearItem(ModArmorMaterials.HAZMAT, ArmorType.LEGGINGS, p, "hazmat_pants"));
    public static final Reg<Item> HAZMAT_BOOTS = ITEMS.registerItem("hazmat_boots", p -> new GearItem(ModArmorMaterials.HAZMAT, ArmorType.BOOTS, p, "hazmat_boots"));

    // ---------------- Glock (tools/glock.py) ----------------
    public static final Reg<Item> GLOCK = ITEMS.registerItem("glock", p -> new GunItem(p.stacksTo(1).rarity(Rarity.UNCOMMON)
            .component(DataComponents.USE_EFFECTS, new UseEffects(true, false, 1f))));
    public static final Reg<Item> GLOCK_SWITCH = ITEMS.registerItem("glock_switch", p -> new TooltipItem(p.stacksTo(16).rarity(Rarity.RARE), "glock_switch"));
    public static final Reg<Item> PISTOL_AMMO = tip("pistol_ammo");

    // ---------------- Block items ----------------
    /** Machines: the item shows the GeckoLib model. */
    private static Reg<GeoBlockItem> geo(Reg<? extends Block> block) {
        return ITEMS.registerBlockItem(block, p -> new GeoBlockItem(block.get(), p));
    }

    public static final Reg<BlockItem> DRYING_RACK = ITEMS.registerSimpleBlockItem(ModBlocks.DRYING_RACK);
    public static final Reg<GeoBlockItem> GRINDER = geo(ModBlocks.GRINDER);
    public static final Reg<GeoBlockItem> EXTRACTOR = geo(ModBlocks.EXTRACTOR);
    public static final Reg<GeoBlockItem> LAB_STATION = geo(ModBlocks.LAB_STATION);
    public static final Reg<GeoBlockItem> PRESS = geo(ModBlocks.PRESS);
    public static final Reg<GeoBlockItem> GROW_TENT = geo(ModBlocks.GROW_TENT);
    public static final Reg<GeoBlockItem> GROW_LAMP = geo(ModBlocks.GROW_LAMP);
    public static final Reg<BlockItem> BONG = ITEMS.registerSimpleBlockItem(ModBlocks.BONG);
    public static final Reg<BlockItem> PRECISION_SCALE = ITEMS.registerSimpleBlockItem(ModBlocks.PRECISION_SCALE);
    public static final Reg<BlockItem> WILD_CANNABIS = ITEMS.registerSimpleBlockItem(ModBlocks.WILD_CANNABIS);
    public static final Reg<BlockItem> WILD_TOBACCO = ITEMS.registerSimpleBlockItem(ModBlocks.WILD_TOBACCO);
    public static final Reg<BlockItem> WILD_COCA = ITEMS.registerSimpleBlockItem(ModBlocks.WILD_COCA);
    public static final Reg<BlockItem> WILD_POPPY = ITEMS.registerSimpleBlockItem(ModBlocks.WILD_POPPY);
    public static final Reg<BlockItem> WILD_HOPS = ITEMS.registerSimpleBlockItem(ModBlocks.WILD_HOPS);
    public static final Reg<BlockItem> WILD_GRAPEVINE = ITEMS.registerSimpleBlockItem(ModBlocks.WILD_GRAPEVINE);
    public static final Reg<GeoBlockItem> CHEMICAL_REACTOR = geo(ModBlocks.CHEMICAL_REACTOR);
    public static final Reg<GeoBlockItem> CRYSTALLIZER = geo(ModBlocks.CRYSTALLIZER);
    public static final Reg<GeoBlockItem> PILL_PRESS = geo(ModBlocks.PILL_PRESS);
    public static final Reg<GeoBlockItem> ROSIN_PRESS = geo(ModBlocks.ROSIN_PRESS);
    public static final Reg<GeoBlockItem> BREEDING_STATION = geo(ModBlocks.BREEDING_STATION);
    public static final Reg<GeoBlockItem> BREW_KETTLE = geo(ModBlocks.BREW_KETTLE);
    public static final Reg<GeoBlockItem> FERMENTATION_VAT = geo(ModBlocks.FERMENTATION_VAT);
    public static final Reg<GeoBlockItem> POT_STILL = geo(ModBlocks.POT_STILL);
    public static final Reg<GeoBlockItem> OAK_CASK = geo(ModBlocks.OAK_CASK);
    public static final Reg<GeoBlockItem> FUME_HOOD = geo(ModBlocks.FUME_HOOD);
    public static final Reg<GeoBlockItem> EXHAUST_FAN = geo(ModBlocks.EXHAUST_FAN);
    public static final Reg<BlockItem> LAB_TILES = ITEMS.registerSimpleBlockItem(ModBlocks.LAB_TILES);
    public static final Reg<BlockItem> LAB_TILE_SLAB = ITEMS.registerSimpleBlockItem(ModBlocks.LAB_TILE_SLAB);
    public static final Reg<BlockItem> LAB_TILE_STAIRS = ITEMS.registerSimpleBlockItem(ModBlocks.LAB_TILE_STAIRS);
    public static final Reg<BlockItem> HAZARD_STRIPES = ITEMS.registerSimpleBlockItem(ModBlocks.HAZARD_STRIPES);
    public static final Reg<BlockItem> LAB_COUNTER = ITEMS.registerSimpleBlockItem(ModBlocks.LAB_COUNTER);
    public static final Reg<BlockItem> CHEMICAL_BARREL = ITEMS.registerSimpleBlockItem(ModBlocks.CHEMICAL_BARREL);
    public static final Reg<BlockItem> HAZARD_BARREL = ITEMS.registerSimpleBlockItem(ModBlocks.HAZARD_BARREL);
    public static final Reg<BlockItem> GAS_CYLINDER = ITEMS.registerSimpleBlockItem(ModBlocks.GAS_CYLINDER);
    public static final Reg<BlockItem> GLASSWARE_SHELF = ITEMS.registerSimpleBlockItem(ModBlocks.GLASSWARE_SHELF);
    public static final Reg<BlockItem> PLASTIC_SHEETING = ITEMS.registerSimpleBlockItem(ModBlocks.PLASTIC_SHEETING);
    public static final Reg<BlockItem> HAZARD_SIGN = ITEMS.registerSimpleBlockItem(ModBlocks.HAZARD_SIGN);
    public static final Reg<BlockItem> LAB_LIGHT = ITEMS.registerSimpleBlockItem(ModBlocks.LAB_LIGHT);

    // ---------------- Furniture (only in the Fabric version, tools/furniture.py) ----------------
    private static Reg<BlockItem> dyeable(Reg<? extends Block> block) {
        return ITEMS.registerBlockItem(block, p -> new BlockItem(block.get(), p.component(DataComponents.BLOCK_STATE, SeatBlock.itemColor(DyeColor.BROWN))
                .component(DataComponents.LORE, hint("dyeable"))));
    }

    public static final Reg<BlockItem> SOFA = dyeable(ModBlocks.SOFA);
    public static final Reg<BlockItem> BEAN_BAG = dyeable(ModBlocks.BEAN_BAG);
    public static final Reg<BlockItem> PARK_BENCH = ITEMS.registerSimpleBlockItem(ModBlocks.PARK_BENCH);
    public static final Reg<BlockItem> PALLET_TABLE = ITEMS.registerSimpleBlockItem(ModBlocks.PALLET_TABLE);
    public static final Reg<BlockItem> LAB_STOOL = ITEMS.registerSimpleBlockItem(ModBlocks.LAB_STOOL);

    // ---------------- Power (only in the Fabric version, tools/power.py) ----------------
    public static final Reg<GeoBlockItem> GENERATOR = geo(ModBlocks.GENERATOR);
    public static final Reg<GeoBlockItem> BIOGAS_TANK = geo(ModBlocks.BIOGAS_TANK);
    public static final Reg<BlockItem> SOLAR_PANEL = ITEMS.registerSimpleBlockItem(ModBlocks.SOLAR_PANEL);
    public static final Reg<GeoBlockItem> WIND_TURBINE = geo(ModBlocks.WIND_TURBINE);
    public static final Reg<GeoBlockItem> EXERCISE_BIKE = geo(ModBlocks.EXERCISE_BIKE);
    public static final Reg<GeoBlockItem> LIGHTNING_CATCHER = geo(ModBlocks.LIGHTNING_CATCHER);
    public static final Reg<BatteryBlock.Item> BATTERY = ITEMS.registerBlockItem(ModBlocks.BATTERY, p -> new BatteryBlock.Item(ModBlocks.BATTERY.get(), p.stacksTo(16)));
    public static final Reg<BatteryBlock.Item> CAR_BATTERY = ITEMS.registerBlockItem(ModBlocks.CAR_BATTERY, p -> new BatteryBlock.Item(ModBlocks.CAR_BATTERY.get(), p.stacksTo(1)));
    public static final Reg<BlockItem> FUSE_BOX = ITEMS.registerSimpleBlockItem(ModBlocks.FUSE_BOX);
    public static final Reg<BlockItem> POWER_CABLE = ITEMS.registerSimpleBlockItem(ModBlocks.POWER_CABLE);
    public static final Reg<Item> HANGING_CABLE = ITEMS.registerItem("hanging_cable", HangingCableItem::new);

    private ModItems() {}
}
