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
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.Registry;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/** The Glock on the client: reload key, recoil, rounds next to the hotbar and the clock of its animations. */
public final class GunClient {
    private static final KeyMapping RELOAD = new KeyMapping("key.highcraft.reload", InputConstants.KEY_R, KeyMapping.Category.GAMEPLAY);
    private static final KeyMapping INSPECT = new KeyMapping("key.highcraft.inspect", InputConstants.KEY_F, KeyMapping.Category.GAMEPLAY);
    private static final float LONG_AGO = 1e5f;
    /** When this client first saw a shot or reload (key: its game time), so that a slow connection does not swallow the animation. */
    private static final Map<Long, Float> SEEN = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Float> eldest) { return size() > 256; }
    };
    private static int ticks;
    private static @Nullable Long lastShot;
    private static float inspectStart = -LONG_AGO;
    private static int inspectSlot;

    private GunClient() {}

    public static void register() {
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, HighCraft.id("gun"), (MapCodec<? extends SpecialModelRenderer.Unbaked<?>>) GunRenderer.Unbaked.CODEC);
        KeyMappingHelper.registerKeyMapping(RELOAD);
        KeyMappingHelper.registerKeyMapping(INSPECT);
        ClientTickEvents.START_CLIENT_TICK.register(GunClient::inspectKey);
        ClientTickEvents.END_CLIENT_TICK.register(GunClient::tick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, HighCraft.id("rounds"), GunClient::hud);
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

    private static float now() { return (ticks + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true)) * 50; }

    /** Milliseconds since the player began to look at the pistol. Only the own hand shows it. */
    public static float inspectAge() { return Math.max(0, now() - inspectStart); }

    /** Ctrl+F. Runs before vanilla looks at its keys: F alone swaps the hands as always. */
    private static void inspectKey(Minecraft mc) {
        boolean pressed = false;
        while (INSPECT.consumeClick()) pressed = true;
        pressed &= mc.hasControlDown();
        if (mc.player == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        int slot = mc.player.getInventory().getSelectedSlot();
        if (!(stack.getItem() instanceof GunItem)) {
            inspectStart = -LONG_AGO;
            return;
        }
        if (pressed && INSPECT.same(mc.options.keySwapOffhand)) while (mc.options.keySwapOffhand.consumeClick()) {}
        if (GunItem.isReloading(stack) || slot != inspectSlot || mc.options.keyAttack.isDown()) inspectStart = -LONG_AGO;
        else if (pressed) inspectStart = now();
        inspectSlot = slot;
    }

    private static void tick(Minecraft mc) {
        if (!mc.isPaused()) ticks++;
        while (RELOAD.consumeClick()) {
            if (mc.player != null && mc.player.getMainHandItem().getItem() instanceof GunItem) ClientPlayNetworking.send(new ReloadPayload());
        }
        if (mc.player == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        Long shot = stack.get(ModDataComponents.LAST_SHOT.get());
        if (shot != null && !shot.equals(lastShot) && age(shot, false) < 100) {
            inspectStart = -LONG_AGO;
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
