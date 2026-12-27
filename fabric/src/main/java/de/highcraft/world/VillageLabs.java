package de.highcraft.world;

import com.mojang.datafixers.util.Pair;
import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;

import java.util.ArrayList;
import java.util.List;

/**
 * Adds the drug lab houses ({@code data/highcraft/structure/village/<type>/drug_lab.nbt}) to the vanilla
 * village house pools, so villages sometimes contain a lab. Weight: config {@code villageLabWeight}.
 */
public final class VillageLabs {
    public static final String[] VILLAGE_TYPES = {"plains", "desert", "savanna", "snowy", "taiga"};

    private VillageLabs() {}

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(VillageLabs::addToVillages);
    }

    private static void addToVillages(MinecraftServer server) {
        int weight = HighCraftConfig.VILLAGE_LAB_WEIGHT.get();
        if (weight <= 0) return;
        Registry<StructureTemplatePool> pools = server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        Holder<StructureProcessorList> empty = server.registryAccess().lookupOrThrow(Registries.PROCESSOR_LIST)
                .getOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, Identifier.withDefaultNamespace("empty")));
        int added = 0;
        for (String type : VILLAGE_TYPES) {
            StructureTemplatePool pool = pools.getValue(Identifier.withDefaultNamespace("village/" + type + "/houses"));
            if (pool == null) continue;
            StructurePoolElement element = StructurePoolElement.single(HighCraft.MODID + ":village/" + type + "/drug_lab", empty)
                    .apply(StructureTemplatePool.Projection.RIGID);
            if (addToPool(pool, element, weight)) added++;
        }
        HighCraft.LOGGER.info("Added drug labs to {} village house pools (weight {})", added, weight);
    }

    private static boolean addToPool(StructureTemplatePool pool, StructurePoolElement element, int weight) {
        for (StructurePoolElement e : pool.templates) {
            if (e.toString().equals(element.toString())) return false; // already there
        }
        for (int i = 0; i < weight; i++) pool.templates.add(element);
        List<Pair<StructurePoolElement, Integer>> raw = new ArrayList<>(pool.rawTemplates);
        raw.add(Pair.of(element, weight));
        pool.rawTemplates = raw;
        return true;
    }
}
