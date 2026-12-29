package de.highcraft.registry;

import de.highcraft.block.BongBlock;
import de.highcraft.block.GrowLampBlock;
import de.highcraft.block.MachineType;
import de.highcraft.block.entity.DryingRackBlockEntity;
import de.highcraft.block.entity.BreedingStationBlockEntity;
import de.highcraft.block.entity.GrowTentBlockEntity;
import de.highcraft.block.entity.LabDeviceBlockEntity;
import de.highcraft.block.entity.ProcessingMachineBlockEntity;
import de.highcraft.block.entity.SnusCansBlockEntity;
import de.highcraft.power.PowerBlockEntity;
import de.highcraft.power.PowerType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

public final class ModBlockEntities {
    public static final Registrar<BlockEntityType<?>> BLOCK_ENTITIES = new Registrar<>(BuiltInRegistries.BLOCK_ENTITY_TYPE);

    public static final Reg<BlockEntityType<DryingRackBlockEntity>> DRYING_RACK = BLOCK_ENTITIES.register("drying_rack",
            () -> new BlockEntityType<>(DryingRackBlockEntity::new, Set.of(ModBlocks.DRYING_RACK.get())));

    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> GRINDER = processing("grinder", MachineType.GRINDER);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> EXTRACTOR = processing("extractor", MachineType.EXTRACTOR);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> LAB_STATION = processing("lab_station", MachineType.LAB);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> PRESS = processing("press", MachineType.PRESS);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> CHEMICAL_REACTOR = processing("chemical_reactor", MachineType.REACTOR);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> CRYSTALLIZER = processing("crystallizer", MachineType.CRYSTALLIZER);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> PILL_PRESS = processing("pill_press", MachineType.PILL_PRESS);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> ROSIN_PRESS = processing("rosin_press", MachineType.ROSIN_PRESS);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> BREW_KETTLE = processing("brew_kettle", MachineType.BREW_KETTLE);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> FERMENTATION_VAT = processing("fermentation_vat", MachineType.VAT);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> POT_STILL = processing("pot_still", MachineType.STILL);
    public static final Reg<BlockEntityType<ProcessingMachineBlockEntity>> OAK_CASK = processing("oak_cask", MachineType.CASK);

    public static final Reg<BlockEntityType<BreedingStationBlockEntity>> BREEDING_STATION = BLOCK_ENTITIES.register("breeding_station",
            () -> new BlockEntityType<>(BreedingStationBlockEntity::new, Set.of(ModBlocks.BREEDING_STATION.get())));

    public static final Reg<BlockEntityType<GrowTentBlockEntity>> GROW_TENT = BLOCK_ENTITIES.register("grow_tent",
            () -> new BlockEntityType<>(GrowTentBlockEntity::new, Set.of(ModBlocks.GROW_TENT.get())));

    public static final Reg<BlockEntityType<GrowLampBlock.GrowLampBlockEntity>> GROW_LAMP = BLOCK_ENTITIES.register("grow_lamp",
            () -> new BlockEntityType<>(GrowLampBlock.GrowLampBlockEntity::new, Set.of(ModBlocks.GROW_LAMP.get())));

    public static final Reg<BlockEntityType<BongBlock.BongBlockEntity>> BONG = BLOCK_ENTITIES.register("bong",
            () -> new BlockEntityType<>(BongBlock.BongBlockEntity::new, Set.of(ModBlocks.BONG.get())));

    private static Reg<BlockEntityType<ProcessingMachineBlockEntity>> processing(String name, MachineType type) {
        // The type is only needed after registration - holder reference via array trick
        @SuppressWarnings("unchecked")
        final Reg<BlockEntityType<ProcessingMachineBlockEntity>>[] self = new Reg[1];
        self[0] = BLOCK_ENTITIES.register(name, () -> new BlockEntityType<ProcessingMachineBlockEntity>(
                (pos, state) -> new ProcessingMachineBlockEntity(self[0].get(), pos, state, type),
                Set.of(switch (type) {
                    case GRINDER -> ModBlocks.GRINDER.get();
                    case EXTRACTOR -> ModBlocks.EXTRACTOR.get();
                    case LAB -> ModBlocks.LAB_STATION.get();
                    case REACTOR -> ModBlocks.CHEMICAL_REACTOR.get();
                    case CRYSTALLIZER -> ModBlocks.CRYSTALLIZER.get();
                    case PILL_PRESS -> ModBlocks.PILL_PRESS.get();
                    case ROSIN_PRESS -> ModBlocks.ROSIN_PRESS.get();
                    case BREW_KETTLE -> ModBlocks.BREW_KETTLE.get();
                    case VAT -> ModBlocks.FERMENTATION_VAT.get();
                    case STILL -> ModBlocks.POT_STILL.get();
                    case CASK -> ModBlocks.OAK_CASK.get();
                    default -> ModBlocks.PRESS.get();
                })));
        return self[0];
    }

    /** Exhaust fan and fume hood (animated model only). */
    public static final Reg<BlockEntityType<LabDeviceBlockEntity>> LAB_DEVICE = BLOCK_ENTITIES.register("lab_device",
            () -> new BlockEntityType<>(LabDeviceBlockEntity::new, Set.of(ModBlocks.EXHAUST_FAN.get(), ModBlocks.FUME_HOOD.get())));

    public static final Reg<BlockEntityType<SnusCansBlockEntity>> SNUS_CANS = BLOCK_ENTITIES.register("snus_cans",
            () -> new BlockEntityType<>(SnusCansBlockEntity::new, Set.of(ModBlocks.SNUS_CANS.get())));

    /** Sources, batteries and the fuse box, named like their block. */
    public static final Map<PowerType, Reg<BlockEntityType<PowerBlockEntity>>> POWER = new EnumMap<>(PowerType.class);

    static {
        for (PowerType type : PowerType.values()) {
            POWER.put(type, BLOCK_ENTITIES.register(type.id, () -> new BlockEntityType<>(type::create, Set.of(ModBlocks.power(type)))));
        }
    }

    private ModBlockEntities() {}
}
