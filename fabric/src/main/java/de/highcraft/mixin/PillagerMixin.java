package de.highcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import de.highcraft.item.GunItem;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.illager.Pillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Guards with a Glock hold it out in front of them while they attack. Vanilla would swing it like a sword. */
@Mixin(Pillager.class)
abstract class PillagerMixin {
    @ModifyReturnValue(method = "getArmPose", at = @At("RETURN"))
    private AbstractIllager.IllagerArmPose highcraft$aim(AbstractIllager.IllagerArmPose pose) {
        Pillager self = (Pillager) (Object) this;
        return self.getMainHandItem().getItem() instanceof GunItem && self.isAggressive() ? AbstractIllager.IllagerArmPose.CROSSBOW_HOLD : pose;
    }
}
