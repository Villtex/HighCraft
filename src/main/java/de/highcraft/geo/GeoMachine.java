package de.highcraft.geo;

import net.minecraft.world.level.block.entity.BlockEntity;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Block entity that is drawn as a GeckoLib model. Its animation "run" loops while {@link #isRunning()};
 * bones named {@code lit_*} are only visible while it runs. Models: {@code tools/geo_machines.py}.
 */
public interface GeoMachine extends GeoBlockEntity {
    RawAnimation RUN = RawAnimation.begin().thenLoop("run");

    /** Client side: whether the machine is working (animation, glowing parts). */
    boolean isRunning();

    @Override
    default void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> isRunning() ? state.setAndContinue(RUN) : PlayState.STOP));
    }

    /**
     * Bridges short gaps between two batches or fuel items (and machines that only work every other tick), so the
     * animation doesn't restart all the time.
     */
    final class Smoother {
        private static final int HOLD_TICKS = 10;
        private long lastLit = Long.MIN_VALUE;

        public boolean update(BlockEntity be, boolean lit) {
            if (be.getLevel() == null) return lit;
            long now = be.getLevel().getGameTime();
            if (lit) lastLit = now;
            return lit || lastLit != Long.MIN_VALUE && now >= lastLit && now - lastLit < HOLD_TICKS;
        }
    }
}
