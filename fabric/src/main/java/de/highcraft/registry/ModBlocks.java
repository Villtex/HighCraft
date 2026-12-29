package de.highcraft.registry;

import de.highcraft.block.*;
import de.highcraft.power.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

public final class ModBlocks {
    public static final Registrar.Blocks BLOCKS = new Registrar.Blocks();

    private static BlockBehaviour.Properties crop() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().randomTicks().instabreak()
                .sound(BlockSoundSets.CROP).pushReaction(PushReaction.POPPED);
    }

    private static BlockBehaviour.Properties wild() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().instabreak()
                .sound(BlockSoundSets.GRASS).offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.POPPED);
    }

    private static BlockBehaviour.Properties machine(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(3.0f, 6.0f).requiresCorrectToolForDrops()
                .sound(BlockSoundSets.METAL).instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                .lightLevel(s -> s.getValue(MachineBlock.LIT) ? 7 : 0);
    }

    // ---------------- Plants ----------------
    public static final Reg<CannabisCropBlock> CANNABIS_CROP = BLOCKS.registerBlock("cannabis_crop", CannabisCropBlock::new,
            crop());
    public static final Reg<TobaccoCropBlock> TOBACCO_CROP = BLOCKS.registerBlock("tobacco_crop", TobaccoCropBlock::new,
            crop());
    public static final Reg<PoppyCropBlock> POPPY_CROP = BLOCKS.registerBlock("poppy_crop", PoppyCropBlock::new,
            crop());
    public static final Reg<CocaBushBlock> COCA_BUSH = BLOCKS.registerBlock("coca_bush", CocaBushBlock::new,
            crop().sound(BlockSoundSets.SWEET_BERRY_BUSH));
    public static final Reg<MagicMushroomBlock> MAGIC_MUSHROOM = BLOCKS.registerBlock("magic_mushroom", MagicMushroomBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).noCollision().randomTicks().instabreak()
                    .sound(BlockSoundSets.FUNGUS).lightLevel(s -> s.getValue(MagicMushroomBlock.AGE) == 2 ? 3 : 1).pushReaction(PushReaction.POPPED));

    // Hops and vines, only in the Fabric version (tools/alcohol.py, tools/plants3d.py)
    public static final Reg<HopCropBlock> HOP_CROP = BLOCKS.registerBlock("hop_crop", HopCropBlock::new, crop());
    public static final Reg<HopTrellisBlock> HOP_TRELLIS = BLOCKS.registerBlock("hop_trellis", HopTrellisBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.3f).sound(BlockSoundSets.WOOD).noCollision().noOcclusion().ignitedByLava().pushReaction(PushReaction.POPPED));
    public static final Reg<GrapeVineBlock> GRAPE_VINE = BLOCKS.registerBlock("grape_vine", GrapeVineBlock::new, crop());
    public static final Reg<WildPlantBlock> WILD_HOPS = BLOCKS.registerBlock("wild_hops", WildPlantBlock::new, wild());
    public static final Reg<WildPlantBlock> WILD_GRAPEVINE = BLOCKS.registerBlock("wild_grapevine", WildPlantBlock::new, wild());

    public static final Reg<WildPlantBlock> WILD_CANNABIS = BLOCKS.registerBlock("wild_cannabis", WildPlantBlock::new,
            wild());
    public static final Reg<WildPlantBlock> WILD_TOBACCO = BLOCKS.registerBlock("wild_tobacco", WildPlantBlock::new,
            wild());
    public static final Reg<WildPlantBlock> WILD_COCA = BLOCKS.registerBlock("wild_coca", WildPlantBlock::new,
            wild());
    public static final Reg<WildPlantBlock> WILD_POPPY = BLOCKS.registerBlock("wild_poppy", WildPlantBlock::new,
            wild());

    // ---------------- Machines & equipment ----------------
    public static final Reg<DryingRackBlock> DRYING_RACK = BLOCKS.registerBlock("drying_rack", DryingRackBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(BlockSoundSets.WOOD).noOcclusion().ignitedByLava());
    public static final Reg<MachineBlock> GRINDER = BLOCKS.registerBlock("grinder", p -> new MachineBlock(p, MachineType.GRINDER),
            machine(MapColor.STONE).sound(BlockSoundSets.STONE).noOcclusion());
    public static final Reg<MachineBlock> EXTRACTOR = BLOCKS.registerBlock("extractor", p -> new MachineBlock(p, MachineType.EXTRACTOR),
            machine(MapColor.METAL).noOcclusion());
    public static final Reg<MachineBlock> LAB_STATION = BLOCKS.registerBlock("lab_station", p -> new MachineBlock(p, MachineType.LAB),
            machine(MapColor.COLOR_LIGHT_GRAY).noOcclusion());
    public static final Reg<MachineBlock> PRESS = BLOCKS.registerBlock("press", p -> new MachineBlock(p, MachineType.PRESS),
            machine(MapColor.METAL).noOcclusion());
    /** Two blocks tall (lower half: block entity, upper half: roof + lamp). */
    public static final Reg<GrowTentBlock> GROW_TENT = BLOCKS.registerBlock("grow_tent", GrowTentBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.0f).pushReaction(PushReaction.IMMOVEABLE)
                    .sound(BlockSoundSets.WOOL).noOcclusion().lightLevel(s -> s.getValue(MachineBlock.LIT) ? 10 : 0));
    public static final Reg<GrowLampBlock> GROW_LAMP = BLOCKS.registerBlock("grow_lamp", GrowLampBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.0f)
                    .sound(BlockSoundSets.LANTERN).lightLevel(s -> s.getValue(GrowLampBlock.LIT) ? 15 : 0).noOcclusion());
    public static final Reg<BongBlock> BONG = BLOCKS.registerBlock("bong", BongBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(0.3f)
                    .sound(BlockSoundSets.GLASS).lightLevel(s -> s.getValue(BongBlock.SMOKE) > 0 && s.getValue(BongBlock.LOAD) != BongBlock.Load.EMPTY ? 5 : 0)
                    .noOcclusion().pushReaction(PushReaction.POPPED));
    public static final Reg<ScaleBlock> PRECISION_SCALE = BLOCKS.registerBlock("precision_scale", ScaleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.0f).sound(BlockSoundSets.METAL).noOcclusion());

    // ---------------- Drug lab ----------------
    private static BlockBehaviour.Properties labMetal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 6.0f).requiresCorrectToolForDrops()
                .sound(BlockSoundSets.METAL).noOcclusion();
    }

    private static double[] b(double x1, double y1, double z1, double x2, double y2, double z2) {
        return new double[]{x1, y1, z1, x2, y2, z2};
    }

    public static final Reg<MachineBlock> CHEMICAL_REACTOR =
            BLOCKS.registerBlock("chemical_reactor", p -> new MachineBlock(p, MachineType.REACTOR),
            machine(MapColor.COLOR_LIGHT_GRAY).noOcclusion());
    public static final Reg<MachineBlock> CRYSTALLIZER =
            BLOCKS.registerBlock("crystallizer", p -> new MachineBlock(p, MachineType.CRYSTALLIZER),
            machine(MapColor.COLOR_LIGHT_BLUE).noOcclusion());
    public static final Reg<MachineBlock> PILL_PRESS = BLOCKS.registerBlock("pill_press", p -> new MachineBlock(p, MachineType.PILL_PRESS),
            machine(MapColor.COLOR_GRAY).noOcclusion());
    /** Only in the Fabric version (tools/fabric_items.py). */
    public static final Reg<MachineBlock> ROSIN_PRESS = BLOCKS.registerBlock("rosin_press", p -> new MachineBlock(p, MachineType.ROSIN_PRESS),
            machine(MapColor.COLOR_GREEN).noOcclusion());
    /** Greenhouse of 3x3x2 blocks that crosses cannabis strains, only in the Fabric version (tools/fabric_items.py). */
    public static final Reg<BreedingStationBlock> BREEDING_STATION = BLOCKS.registerBlock("breeding_station", BreedingStationBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(2.0f).pushReaction(PushReaction.IMMOVEABLE).sound(BlockSoundSets.GLASS).noOcclusion()
                    .lightLevel(s -> s.getValue(MachineBlock.LIT) ? 12 : 0));
    /** The brewery, only in the Fabric version (tools/alcohol.py). Vat and cask give no light: the cask likes it dark. */
    public static final Reg<MachineBlock> BREW_KETTLE = BLOCKS.registerBlock("brew_kettle", p -> new MachineBlock(p, MachineType.BREW_KETTLE),
            machine(MapColor.COLOR_ORANGE).sound(BlockSoundSets.COPPER).noOcclusion());
    public static final Reg<MachineBlock> FERMENTATION_VAT = BLOCKS.registerBlock("fermentation_vat", p -> new MachineBlock(p, MachineType.VAT),
            machine(MapColor.METAL).lightLevel(s -> 0).noOcclusion());
    public static final Reg<MachineBlock> POT_STILL = BLOCKS.registerBlock("pot_still", p -> new MachineBlock(p, MachineType.STILL),
            machine(MapColor.COLOR_ORANGE).sound(BlockSoundSets.COPPER).noOcclusion());
    public static final Reg<MachineBlock> OAK_CASK = BLOCKS.registerBlock("oak_cask", p -> new MachineBlock(p, MachineType.CASK),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(BlockSoundSets.WOOD).noOcclusion().ignitedByLava());

    public static final Reg<LabDeviceBlock> FUME_HOOD =
            BLOCKS.registerBlock("fume_hood", p -> new LabDeviceBlock(p, false, b(0, 0, 0, 16, 16, 16)),
            labMetal());
    public static final Reg<LabDeviceBlock> EXHAUST_FAN =
            BLOCKS.registerBlock("exhaust_fan", p -> new LabDeviceBlock(p, true, b(0, 0, 12, 16, 16, 16)),
            labMetal());
    public static final Reg<Block> LAB_TILES = BLOCKS.registerBlock("lab_tiles", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.5f, 6.0f).requiresCorrectToolForDrops()
                    .sound(BlockSoundSets.STONE));
    public static final Reg<SlabBlock> LAB_TILE_SLAB = BLOCKS.registerBlock("lab_tile_slab", SlabBlock::new,
            BlockBehaviour.Properties.ofFullCopy(LAB_TILES.get()));
    public static final Reg<StairBlock> LAB_TILE_STAIRS =
            BLOCKS.registerBlock("lab_tile_stairs", p -> new StairBlock(LAB_TILES.get().defaultBlockState(), p),
            BlockBehaviour.Properties.ofFullCopy(LAB_TILES.get()));
    public static final Reg<Block> HAZARD_STRIPES = BLOCKS.registerBlock("hazard_stripes", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(1.5f, 6.0f).requiresCorrectToolForDrops()
                    .sound(BlockSoundSets.STONE));
    public static final Reg<LabDecorBlock> LAB_COUNTER =
            BLOCKS.registerBlock("lab_counter", p -> new LabDecorBlock(p, false, b(0, 0, 0, 16, 16, 16)),
            labMetal().noOcclusion());
    public static final Reg<ShapedDecorBlock> CHEMICAL_BARREL =
            BLOCKS.registerBlock("chemical_barrel", p -> new ShapedDecorBlock(p, b(1.5, 0, 1.5, 14.5, 16, 14.5)),
            labMetal());
    public static final Reg<ShapedDecorBlock> HAZARD_BARREL =
            BLOCKS.registerBlock("hazard_barrel", p -> new ShapedDecorBlock(p, b(1.5, 0, 1.5, 14.5, 16, 14.5)),
            labMetal());
    public static final Reg<ShapedDecorBlock> GAS_CYLINDER =
            BLOCKS.registerBlock("gas_cylinder", p -> new ShapedDecorBlock(p, b(4.5, 0, 4.5, 11.5, 15, 11.5), b(6.5, 15, 6.5, 9.5, 17, 9.5)),
            labMetal());
    public static final Reg<LabDecorBlock> GLASSWARE_SHELF =
            BLOCKS.registerBlock("glassware_shelf", p -> new LabDecorBlock(p, true, b(0, 2, 8, 16, 15, 16)),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(BlockSoundSets.WOOD).noOcclusion());
    /** Placed cans and rolls, without an item of its own. */
    public static final Reg<SnusCansBlock> SNUS_CANS = BLOCKS.registerBlock("snus_cans", SnusCansBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(0.2f).sound(BlockSoundSets.WOOD).noOcclusion().dynamicShape().noLootTable().pushReaction(PushReaction.POPPED));
    public static final Reg<IronBarsBlock> PLASTIC_SHEETING = BLOCKS.registerBlock("plastic_sheeting", IronBarsBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(0.4f).sound(BlockSoundSets.WOOL).noOcclusion().ignitedByLava());
    public static final Reg<LabDecorBlock> HAZARD_SIGN =
            BLOCKS.registerBlock("hazard_sign", p -> new LabDecorBlock(p, true, b(1, 1, 15, 15, 15, 16)),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(1.0f)
                    .sound(BlockSoundSets.METAL).noOcclusion().noCollision());
    public static final Reg<ShapedDecorBlock> LAB_LIGHT =
            BLOCKS.registerBlock("lab_light", p -> new ShapedDecorBlock(p, b(1, 14, 3, 15, 16, 13)),
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.6f)
                    .sound(BlockSoundSets.GLASS).lightLevel(s -> 15).noOcclusion());

    // ---------------- Furniture (only in the Fabric version, tools/furniture.py) ----------------
    private static BlockBehaviour.Properties furniture(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(1.0f).sound(BlockSoundSets.WOOD).noOcclusion().ignitedByLava();
    }

    public static final Reg<SeatBlock.Sofa> SOFA = BLOCKS.registerBlock("sofa", p -> new SeatBlock.Sofa(p, 9, b(0, 0, 1, 16, 9, 16), b(0, 9, 11, 16, 15, 16), b(0, 9, 0.5, 3, 12.5, 11)),
            furniture(MapColor.WOOL));
    public static final Reg<SeatBlock.BeanBag> BEAN_BAG = BLOCKS.registerBlock("bean_bag",
            p -> new SeatBlock.BeanBag(p, 6, b(1, 0, 1, 15, 6, 15), b(1.5, 6, 9.5, 14.5, 13, 16)), furniture(MapColor.WOOL).sound(BlockSoundSets.WOOL));
    public static final Reg<SeatBlock.Bench> PARK_BENCH = BLOCKS.registerBlock("park_bench",
            p -> new SeatBlock.Bench(p, 8, b(0, 0, 1.5, 16, 8, 13), b(0, 8, 11.5, 16, 15, 14)), furniture(MapColor.WOOD));
    public static final Reg<LabDecorBlock> PALLET_TABLE = BLOCKS.registerBlock("pallet_table", p -> new LabDecorBlock(p, false, b(0.5, 0, 0.5, 15.5, 8, 15.5)),
            furniture(MapColor.WOOD));
    public static final Reg<SeatBlock> LAB_STOOL = BLOCKS.registerBlock("lab_stool",
            p -> new SeatBlock(p, 11.5, false, b(3, 0, 3, 13, 2, 13), b(6.5, 2, 6.5, 9.5, 9, 9.5), b(3, 9, 3, 13, 11.5, 13)),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0f).sound(BlockSoundSets.METAL).noOcclusion());

    // ---------------- Power (only in the Fabric version, tools/power.py) ----------------
    private static BlockBehaviour.Properties power(MapColor color, float strength) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(strength, 6.0f).sound(BlockSoundSets.METAL).noOcclusion();
    }

    public static final Reg<PowerCableBlock> POWER_CABLE = BLOCKS.registerBlock("power_cable", PowerCableBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(0.2f).sound(BlockSoundSets.WOOL).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final Reg<PowerBlock> GENERATOR = BLOCKS.registerBlock("generator", p -> new PowerBlock(p, PowerType.GENERATOR, b(0.5, 0, 1.5, 15.5, 13, 14.5)),
            power(MapColor.COLOR_RED, 3).requiresCorrectToolForDrops());
    public static final Reg<PowerBlock> BIOGAS_TANK = BLOCKS.registerBlock("biogas_tank", p -> new PowerBlock(p, PowerType.BIOGAS_TANK, b(1, 0, 1, 15, 16, 15)),
            power(MapColor.COLOR_GREEN, 3).requiresCorrectToolForDrops());
    public static final Reg<PowerBlock.Solar> SOLAR_PANEL = BLOCKS.registerBlock("solar_panel", PowerBlock.Solar::new, power(MapColor.COLOR_BLUE, 1.5f));
    public static final Reg<TallPowerBlock> WIND_TURBINE = BLOCKS.registerBlock("wind_turbine",
            p -> new TallPowerBlock(p, PowerType.WIND_TURBINE, Block.box(5.5, 0, 4, 10.5, 15, 12), b(3, 0, 3, 13, 3, 13), b(6, 3, 6, 10, 16, 10)),
            power(MapColor.SNOW, 2).pushReaction(PushReaction.IMMOVEABLE));
    public static final Reg<BikeBlock> EXERCISE_BIKE = BLOCKS.registerBlock("exercise_bike",
            p -> new BikeBlock(p, 11, b(5, 0, 1, 11, 9, 15), b(5.5, 9, 9, 10.5, 12, 14.5), b(3, 9, 1.5, 13, 16, 5)), power(MapColor.COLOR_BLACK, 1.5f));
    public static final Reg<TallPowerBlock> LIGHTNING_CATCHER = BLOCKS.registerBlock("lightning_catcher",
            p -> new TallPowerBlock(p, PowerType.LIGHTNING_CATCHER, Block.box(6, 0, 6, 10, 16, 10), b(4, 0, 4, 12, 1, 12), b(5.5, 1, 5.5, 10.5, 16, 10.5)),
            power(MapColor.COLOR_ORANGE, 3).requiresCorrectToolForDrops().pushReaction(PushReaction.IMMOVEABLE).lightLevel(s -> s.getValue(PowerBlock.LIT) ? 12 : 0));
    public static final Reg<BatteryBlock> BATTERY = BLOCKS.registerBlock("battery", p -> new BatteryBlock(p, PowerType.BATTERY, b(1, 0, 1, 15, 16, 15)),
            power(MapColor.COLOR_GRAY, 3).requiresCorrectToolForDrops());
    public static final Reg<BatteryBlock> CAR_BATTERY = BLOCKS.registerBlock("car_battery", p -> new BatteryBlock(p, PowerType.CAR_BATTERY, b(3, 0, 4.5, 13, 8, 11.5)),
            power(MapColor.COLOR_BLACK, 0.5f));
    public static final Reg<PowerBlock> FUSE_BOX = BLOCKS.registerBlock("fuse_box", p -> new PowerBlock(p, PowerType.FUSE_BOX, b(3, 1.5, 12, 13, 14.5, 16)),
            power(MapColor.METAL, 1.5f));

    /** The block of every {@link PowerType}. */
    public static Block power(PowerType type) {
        return switch (type) {
            case GENERATOR -> GENERATOR.get();
            case BIOGAS_TANK -> BIOGAS_TANK.get();
            case SOLAR_PANEL -> SOLAR_PANEL.get();
            case WIND_TURBINE -> WIND_TURBINE.get();
            case EXERCISE_BIKE -> EXERCISE_BIKE.get();
            case LIGHTNING_CATCHER -> LIGHTNING_CATCHER.get();
            case BATTERY -> BATTERY.get();
            case CAR_BATTERY -> CAR_BATTERY.get();
            case FUSE_BOX -> FUSE_BOX.get();
        };
    }

    private ModBlocks() {}
}
