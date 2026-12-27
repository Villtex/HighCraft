package de.highcraft.client.geo;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import java.util.Set;

/** Which of the generated models have glass (all of them have glowing parts). */
final class GeoLayers {
    private static final Set<String> GLASS = Set.of("extractor", "lab_station", "chemical_reactor", "crystallizer", "pill_press", "fume_hood");

    private GeoLayers() {}

    static <T extends BlockEntity & GeoAnimatable> void add(GeoBlockRenderer<T> renderer, String name) {
        renderer.addRenderLayer(new FxLayer<>(renderer, true));
        if (GLASS.contains(name)) renderer.addRenderLayer(new FxLayer<>(renderer, false));
    }

    static <T extends Item & GeoAnimatable> void add(GeoItemRenderer<T> renderer, String name) {
        renderer.addRenderLayer(new FxLayer<>(renderer, true));
        if (GLASS.contains(name)) renderer.addRenderLayer(new FxLayer<>(renderer, false));
    }
}
