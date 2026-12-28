package de.highcraft.power;

import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.object.PlayState;
import de.highcraft.geo.GeoMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Solar panel and wind turbine: how much they make depends only on place, time and weather. */
public class WeatherBlockEntity extends PowerBlockEntity {
    public static final int SUN = 10, SUN_IN_RAIN = 4, SUN_IN_THUNDER = 2, WIND_MIN = 5, WIND_MAX = 25;

    private int output;
    private long nextLook;

    public WeatherBlockEntity(PowerType type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** FE per tick at this place right now, looked up once a second. The client asks as well, for the speed of the rotor. */
    private int output(Level level) {
        long now = level.getGameTime();
        if (now >= nextLook || nextLook - now > 20) {
            nextLook = now + 20;
            output = type == PowerType.SOLAR_PANEL ? sun(level, worldPosition) : wind(level, worldPosition);
        }
        return output;
    }

    public static int sun(Level level, BlockPos pos) {
        long time = Math.floorMod(level.getDefaultClockTime(), 24000L);
        if (!hasWeather(level) || time > 12500 && time < 23500 || !level.canSeeSky(pos.above())) return 0;
        return level.isThundering() ? SUN_IN_THUNDER : level.isRaining() ? SUN_IN_RAIN : SUN;
    }

    private static boolean hasWeather(Level level) { return level.dimensionType().hasSkyLight() && !level.dimensionType().hasFixedTime(); }

    /** 5 at sea level, 15 from y 200 on; rain adds 5, a thunderstorm 10. */
    public static int wind(Level level, BlockPos pos) {
        if (!hasWeather(level) || !level.canSeeSky(pos.above(2))) return 0;
        int height = Math.clamp((pos.getY() - level.getSeaLevel()) * 10 / 137, 0, 10);
        return Math.min(WIND_MAX, WIND_MIN + height + (level.isThundering() ? 10 : level.isRaining() ? 5 : 0));
    }

    @Override
    protected int produce(ServerLevel level) {
        int made = output(level);
        if (type == PowerType.WIND_TURBINE) setLit(made > 0);
        return made;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<GeoMachine>("main", 4, test -> {
            if (!isRunning()) return PlayState.STOP;
            test.setControllerSpeed(level == null ? 1 : Math.max(WIND_MIN, output(level)) / 10f);
            return test.setAndContinue(RUN);
        }));
    }
}
