package de.highcraft.registry;

import de.highcraft.block.BreedingStationBlock;
import de.highcraft.block.GrowTentBlock;
import de.highcraft.block.entity.BreedingStationBlockEntity;
import de.highcraft.block.entity.GrowTentBlockEntity;
import de.highcraft.power.FuelBlockEntity;
import de.highcraft.power.PowerType;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;

import java.util.List;

/** Connect hoppers/pipes (items, water) and cables (energy) to all machines. Fabric lets vanilla hoppers use these storages as well. */
public final class ModCapabilities {
    private ModCapabilities() {}

    public static void register() {
        for (var type : List.of(ModBlockEntities.GRINDER, ModBlockEntities.EXTRACTOR, ModBlockEntities.LAB_STATION, ModBlockEntities.PRESS,
                ModBlockEntities.CHEMICAL_REACTOR, ModBlockEntities.CRYSTALLIZER, ModBlockEntities.PILL_PRESS, ModBlockEntities.ROSIN_PRESS, ModBlockEntities.BREW_KETTLE, ModBlockEntities.POT_STILL)) {
            ItemStorage.SIDED.registerForBlockEntity((be, side) -> be.itemStorage(), type.get());
            EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.energyStorage(), type.get());
        }
        for (var type : List.of(ModBlockEntities.FERMENTATION_VAT, ModBlockEntities.OAK_CASK)) ItemStorage.SIDED.registerForBlockEntity((be, side) -> be.itemStorage(), type.get()); // need no power
        ItemStorage.SIDED.registerForBlockEntity((be, side) -> be.itemStorage(), ModBlockEntities.DRYING_RACK.get());
        ItemStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> level.getBlockEntity(BreedingStationBlock.centre(state, pos)) instanceof BreedingStationBlockEntity station
                ? station.itemStorage() : null, ModBlocks.BREEDING_STATION.get());
        EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.energyStorage(), ModBlockEntities.GROW_LAMP.get());
        ModBlockEntities.POWER.forEach((type, be) -> {
            if (type != PowerType.FUSE_BOX) EnergyStorage.SIDED.registerForBlockEntity((power, side) -> power.energyStorage(), be.get());
            if (type.hasFuel()) ItemStorage.SIDED.registerForBlockEntity((power, side) -> ((FuelBlockEntity) power).itemStorage(), be.get());
        });

        // Grow tent: the upper half has no block entity and forwards to the lower one, so hoppers/cables on the roof work too
        ItemStorage.SIDED.registerForBlocks((level, pos, state, be, side) ->
                tent(level, pos, state) instanceof GrowTentBlockEntity tent ? tent.itemStorage() : null, ModBlocks.GROW_TENT.get());
        EnergyStorage.SIDED.registerForBlocks((level, pos, state, be, side) ->
                tent(level, pos, state) instanceof GrowTentBlockEntity tent ? tent.energyStorage() : null, ModBlocks.GROW_TENT.get());
        FluidStorage.SIDED.registerForBlocks((level, pos, state, be, side) ->
                tent(level, pos, state) instanceof GrowTentBlockEntity tent ? tent.waterStorage() : null, ModBlocks.GROW_TENT.get());
    }

    private static GrowTentBlockEntity tent(Level level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(GrowTentBlock.basePos(state, pos)) instanceof GrowTentBlockEntity tent ? tent : null;
    }
}
