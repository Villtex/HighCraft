package de.highcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.MapCodec;
import de.highcraft.HighCraft;
import de.highcraft.client.render.GunRenderer;
import de.highcraft.item.GunItem;
import de.highcraft.item.ReloadPayload;
import de.highcraft.registry.ModDataComponents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.Registry;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/** The Glock on the client: reload key, recoil, rounds next to the hotbar and the clock of its animations. */
public final class GunClient {
    private static final KeyMapping RELOAD = new KeyMapping("key.highcraft.reload", InputConstants.KEY_R, KeyMapping.Category.GAMEPLAY);
    private static final float LONG_AGO = 1e5f;
    /** When this client first saw a shot or reload (key: its game time), so that a slow connection does not swallow the animation. */
    private static final Map<Long, Float> SEEN = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Float> eldest) { return size() > 256; }
    };
    private static int ticks;
    private static @Nullable Long lastShot;
    /** How far the pistol is up at the eye, 0 to 1, in this tick and in the last one. */
    private static float aim, aimBefore;

    private GunClient() {}

    public static void register() {
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, HighCraft.id("gun"), (MapCodec<? extends SpecialModelRenderer.Unbaked<?>>) GunRenderer.Unbaked.CODEC);
        KeyMappingHelper.registerKeyMapping(RELOAD);
        ClientTickEvents.END_CLIENT_TICK.register(GunClient::tick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, HighCraft.id("rounds"), GunClient::hud);
        // the sights are the crosshair
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, crosshair -> new HudElement() {
            @Override
            public void update(DeltaTracker delta) { crosshair.update(delta); }

            @Override
            public void extractRenderState(GuiGraphicsExtractor g) {
                if (aim() < 0.5f || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) crosshair.extractRenderState(g);
            }
        });
    }

    /** Milliseconds since the event at this game time; "long ago" for what happened before this client could see it. */
    public static float age(@Nullable Long time, boolean reload) {
        Minecraft mc = Minecraft.getInstance();
        if (time == null || mc.level == null) return LONG_AGO;
        float now = now();
        long key = time * 2 + (reload ? 1 : 0);
        Float start = SEEN.get(key);
        if (start == null) {
            start = Math.abs(mc.level.getGameTime() - time) < 40 ? now : now - LONG_AGO;
            SEEN.put(key, start);
        }
        return Math.max(0, now - start);
    }

    /** 0: the pistol is held as always, 1: the eye looks down the sights. */
    public static float aim() { return Mth.smoothstep(Mth.lerp(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true), aimBefore, aim)); }

    /** Factor for the field of view, vanilla makes the change smooth. */
    public static float zoom() { return 1 - 0.35f * aim; }

    /** The clock of all animations: milliseconds in ticks of this client. */
    static float now() { return (ticks + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true)) * 50; }

    private static void tick(Minecraft mc) {
        if (!mc.isPaused()) ticks++;
        while (RELOAD.consumeClick()) {
            if (mc.player != null && mc.player.getMainHandItem().getItem() instanceof GunItem) ClientPlayNetworking.send(new ReloadPayload());
        }
        aimBefore = aim;
        if (mc.player == null) {
            aim = 0;
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        boolean aiming = stack.getItem() instanceof GunItem && GunItem.isAiming(stack) && !GunItem.isReloading(stack);
        aim = Math.clamp(aim + (aiming ? 0.25f : -0.25f), 0f, 1f);
        Long shot = stack.get(ModDataComponents.LAST_SHOT.get());
        if (shot != null && !shot.equals(lastShot) && age(shot, false) < 100) {
            Inspect.stop();
            var random = mc.player.getRandom();
            float up = GunItem.isAutomatic(stack) ? 0.9f : 1.6f;
            mc.player.turn((random.nextFloat() - 0.5f) * up / 0.15f, -up / 0.15f);
        }
        lastShot = shot;
    }

    private static void hud(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden()) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof GunItem)) return;
        int ammo = GunItem.ammo(stack);
        g.text(mc.font, ammo + " / " + GunItem.MAGAZINE, g.guiWidth() / 2 + 98, g.guiHeight() - 14, ammo == 0 ? 0xFFFF5555 : 0xFFFFFFFF, true);
    }
}
