package de.highcraft.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;

/** "Meth High": wired and tireless - suppresses hunger, but the heart races (see ClientGameEvents). */
public class MethHighEffect extends DrugEffect {
    public MethHighEffect() { super(MobEffectCategory.BENEFICIAL, 0x7FD6F2); }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 40 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        // Appetite suppression: hunger barely drops while high
        if (entity instanceof Player player) {
            FoodData food = player.getFoodData();
            food.exhaustionLevel = Math.max(0f, food.exhaustionLevel - 0.6f);
        }
        return true;
    }
}
