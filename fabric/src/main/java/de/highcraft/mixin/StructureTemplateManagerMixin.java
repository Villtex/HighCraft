package de.highcraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.Function;

/**
 * Templates of older versions (ours are written for 1.21.1) are converted while they are loaded. The converter waits for other threads and does their work meanwhile:
 * the next chunk, which may load a template as well. Inside of {@code computeIfAbsent} that is a "Recursive update": the chunk never gets ready and a new world hangs.
 * So the template is loaded first and put into the map afterwards.
 */
@Mixin(StructureTemplateManager.class)
abstract class StructureTemplateManagerMixin {
    @WrapOperation(method = "get", at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
    private <K, V> V highcraft$loadOutsideOfTheMap(Map<K, V> templates, K id, Function<K, V> load, Operation<V> original) {
        V template = templates.get(id);
        if (template != null) return template;
        V loaded = load.apply(id);
        return original.call(templates, id, (Function<K, V>) key -> loaded);
    }
}
