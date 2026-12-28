package de.highcraft.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** "Withdrawal": weak, shaky and worn out. The symptoms of each substance come from DrugHandler. */
public class WithdrawalEffect extends DrugEffect {
    public WithdrawalEffect() { super(MobEffectCategory.HARMFUL, 0x5A6A7A); }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 100 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        if (entity instanceof Player p) p.causeFoodExhaustion(0.4f * (amplifier + 1));
        return true;
    }
}
