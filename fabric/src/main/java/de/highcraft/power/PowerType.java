package de.highcraft.power;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Everything that makes, keeps or switches power (only in the Fabric version, models and texts: tools/power.py). */
public enum PowerType {
    GENERATOR("generator", 6_000, FuelBlockEntity::new, true),
    BIOGAS_TANK("biogas_tank", 6_000, FuelBlockEntity::new, true),
    SOLAR_PANEL("solar_panel", 1_000, WeatherBlockEntity::new, false),
    WIND_TURBINE("wind_turbine", 2_000, WeatherBlockEntity::new, true),
    EXERCISE_BIKE("exercise_bike", 1_000, BikeBlockEntity::new, true),
    LIGHTNING_CATCHER("lightning_catcher", 400_000, LightningCatcherBlockEntity::new, true),
    BATTERY("battery", 200_000, BatteryBlockEntity::new, false),
    CAR_BATTERY("car_battery", 50_000, BatteryBlockEntity::new, false),
    FUSE_BOX("fuse_box", 0, FuseBoxBlockEntity::new, false);

    @FunctionalInterface
    interface Factory { PowerBlockEntity create(PowerType type, BlockPos pos, BlockState state); }

    public final String id;
    public final int capacity;
    /** Drawn as a GeckoLib model (tools/geo_machines.py), the others are block models. */
    public final boolean geo;
    private final Factory factory;

    PowerType(String id, int capacity, Factory factory, boolean geo) {
        this.id = id;
        this.capacity = capacity;
        this.factory = factory;
        this.geo = geo;
    }

    public PowerBlockEntity create(BlockPos pos, BlockState state) { return factory.create(this, pos, state); }

    public boolean isBattery() { return this == BATTERY || this == CAR_BATTERY; }
    public boolean hasFuel() { return this == GENERATOR || this == BIOGAS_TANK; }
    public boolean hasMenu() { return hasFuel() || this == FUSE_BOX; }
}
