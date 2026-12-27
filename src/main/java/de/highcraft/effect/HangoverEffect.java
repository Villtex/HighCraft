package de.highcraft.effect;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.common.EffectCures;

import java.util.Set;

/** What follows a high (crash, comedown): milk doesn't help, detox tea does. */
public class HangoverEffect extends DrugEffect {
    public HangoverEffect(int color) { super(MobEffectCategory.HARMFUL, color); }

    @Override
    public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance instance) {
        super.fillEffectCures(cures, instance);
        cures.remove(EffectCures.MILK);
    }
}
