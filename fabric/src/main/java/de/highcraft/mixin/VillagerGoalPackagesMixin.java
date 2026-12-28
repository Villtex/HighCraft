package de.highcraft.mixin;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.datafixers.util.Pair;
import de.highcraft.registry.ModVillagers;
import de.highcraft.villager.GrowerHarvest;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.VillagerGoalPackages;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Growers pick coca while they work, before (4) they look for something else to do (5). */
@Mixin(VillagerGoalPackages.class)
abstract class VillagerGoalPackagesMixin {
    @ModifyReturnValue(method = "getWorkPackage", at = @At("RETURN"))
    private static ImmutableList<Pair<Integer, ? extends BehaviorControl<? super Villager>>> highcraft$pickCoca(
            ImmutableList<Pair<Integer, ? extends BehaviorControl<? super Villager>>> original, Holder<VillagerProfession> profession, float speed) {
        if (!profession.is(ModVillagers.GROWER.getId())) return original;
        return ImmutableList.<Pair<Integer, ? extends BehaviorControl<? super Villager>>>builder().addAll(original).add(Pair.of(4, new GrowerHarvest(speed))).build();
    }
}
