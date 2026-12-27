package de.highcraft.effect;

import net.minecraft.world.effect.MobEffectCategory;

/** What follows a high (crash, comedown): milk doesn't help (see ClearAllStatusEffectsMixin), detox tea does. */
public class HangoverEffect extends DrugEffect {
    public HangoverEffect(int color) { super(MobEffectCategory.HARMFUL, color); }
}
