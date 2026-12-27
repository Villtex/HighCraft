package de.highcraft.lab;

import de.highcraft.HighCraft;
import de.highcraft.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

// placeholder until part 2: only what the toxic fumes effect needs
public final class LabSafety {
    public static final ResourceKey<DamageType> TOXIC_FUMES = ResourceKey.create(Registries.DAMAGE_TYPE, HighCraft.id("toxic_fumes"));

    private LabSafety() {}

    public static DamageSource fumesSource(ServerLevel level) { return level.damageSources().source(TOXIC_FUMES); }

    public static boolean hasGasMask(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.GAS_MASK.get());
    }
}
