package de.highcraft.client.geo;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import de.highcraft.HighCraft;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** Paths of a generated model (tools/geo.py) and the visibility of its lit_* / idle_* bones. */
public class HighGeoModel<T extends GeoAnimatable> extends GeoModel<T> {
    private static final DataTicket<Boolean> RUNNING = DataTicket.create("highcraft_running", Boolean.class);
    private final Identifier model, texture;
    private final Predicate<T> running;

    public HighGeoModel(String name, Predicate<T> running) {
        this.model = HighCraft.id("block/" + name);
        this.texture = HighCraft.id("textures/geo/" + name + ".png");
        this.running = running;
    }

    @Override
    public Identifier getModelResource(GeoRenderState state) { return model; }

    @Override
    public Identifier getTextureResource(GeoRenderState state) { return texture; }

    @Override
    public Identifier getAnimationResource(T animatable) { return model; }

    @Override
    public void addAdditionalStateData(T animatable, @Nullable Object relatedObject, GeoRenderState state) {
        state.addGeckolibData(RUNNING, running.test(animatable));
    }

    static boolean isRunning(GeoRenderState state) { return state.getOrDefaultGeckolibData(RUNNING, false); }

    /** For {@code adjustModelBonesForRender} of the renderers. */
    static void showBones(RenderPassInfo<?> info, BoneSnapshots bones) {
        boolean on = isRunning(info.renderState());
        for (GeoBone bone : info.model().boneLookup().get().values()) {
            String name = bone.name();
            if (name.endsWith(FxLayer.SUFFIX)) continue; // hidden together with their parents
            if (on ? name.startsWith("idle_") : name.startsWith("lit_")) bones.get(bone).skipRender(true).skipChildrenRender(true);
        }
    }
}
