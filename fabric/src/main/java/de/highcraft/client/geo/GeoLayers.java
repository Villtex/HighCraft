package de.highcraft.client.geo;

import com.geckolib.renderer.GeoBlockRenderer;
import com.geckolib.renderer.GeoItemRenderer;

import java.util.Set;

/** Which of the generated models have glass (all of them have glowing parts). */
final class GeoLayers {
    private static final Set<String> GLASS = Set.of("extractor", "lab_station", "chemical_reactor", "crystallizer", "pill_press", "fume_hood", "biogas_tank", "lightning_catcher",
            "brew_kettle", "fermentation_vat", "pot_still", "oak_cask", "breeding_station");

    private GeoLayers() {}

    static void add(GeoBlockRenderer<?, ?> renderer, String name) {
        renderer.withRenderLayer(r -> new FxLayer<>(r, true));
        if (GLASS.contains(name)) renderer.withRenderLayer(r -> new FxLayer<>(r, false));
    }

    static void add(GeoItemRenderer<?> renderer, String name) {
        if (GLASS.contains(name)) renderer.withRenderLayer(r -> new FxLayer<>(r, false)); // items stand still, nothing glows
    }
}
