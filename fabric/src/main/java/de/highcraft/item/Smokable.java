package de.highcraft.item;

import de.highcraft.config.HighCraftConfig;
import de.highcraft.registry.ModParticles;
import de.highcraft.registry.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The course of smoking something: to the mouth, light it, drag, hold it, exhale. The models change at the same moments (tools/smokables.py). */
public final class Smokable {
    /** Ticks since the beginning: the lighter burns, it glows, the drag, the breath is held, the end. */
    public static final int FLAME = 4, LIT = 12, DRAG = 16, HOLD = 38, END = 48;

    private Smokable() {}

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof SmokingPipeItem || stack.getItem() instanceof DrugItem drug && drug.style() == DrugItem.Style.SMOKE;
    }

    /** Thin smoke from the tip and the sound of the drag. */
    static void tick(Level level, LivingEntity entity, int remaining, float pitch) {
        int age = END - remaining;
        if (!level.isClientSide()) {
            if (age == DRAG) level.playSound(null, entity.blockPosition(), ModSounds.INHALE.get(), SoundSource.PLAYERS, 0.7f, pitch);
            return;
        }
        if (age < LIT || age > HOLD || !HighCraftConfig.ENABLE_PARTICLES.get()) return;
        Vec3 tip = entity.getEyePosition().add(entity.getLookAngle().scale(1.0)).add(entity.getUpVector(1f).scale(-0.17));
        level.addParticle(ModParticles.SMOKE_PUFF.get(), tip.x, tip.y, tip.z, 0, 0.012, 0);
    }
}
