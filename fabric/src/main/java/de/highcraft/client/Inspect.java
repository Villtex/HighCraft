package de.highcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.highcraft.item.GunItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.joml.Vector3f;

/** Ctrl+F: looking at the Glock or a sword in the own hand. The Glock moves in GunRenderer, swords (all in the tag, also of other mods) here. */
public final class Inspect {
    private static final KeyMapping KEY = new KeyMapping("key.highcraft.inspect", InputConstants.KEY_F, KeyMapping.Category.GAMEPLAY);
    private static final float LONG_AGO = 1e5f;
    private static float start = -LONG_AGO;
    private static int slot;
    private static Item item = Items.AIR;

    /**
     * Milliseconds, then left and up in blocks, then turn around the blade, lean to the left and tip away from the eye in degrees. The flat side comes up
     * (leaning back, towards the light), the blade turns over to its other side and on in the same direction back into its place.
     */
    private static final float[][] SWORD = {
            {0, 0, 0, 0, 0, 0}, {550, 0.10f, 0.05f, 66, 30, 38}, {1450, 0.12f, 0.06f, 84, 36, 44}, {2050, 0.12f, 0.06f, 246, 32, 44},
            {2850, 0.10f, 0.05f, 266, 38, 40}, {3500, 0, 0, 360, 0, 0}};
    /** Handle and direction of the blade in the hand, from the display values of minecraft:item/handheld. */
    private static final float HANDLE_X = 0.07f, HANDLE_Y = -0.14f, HANDLE_Z = -0.05f;
    private static final Vector3f BLADE = new Vector3f(0, 0.94f, 0.34f).normalize();

    private Inspect() {}

    public static void register() {
        KeyMappingHelper.registerKeyMapping(KEY);
        ClientTickEvents.START_CLIENT_TICK.register(Inspect::tick);
    }

    /** Milliseconds since the player began to look at the item. Only the own hand shows it. */
    public static float age() { return Math.max(0, GunClient.now() - start); }

    public static void stop() { start = -LONG_AGO; }

    /** Runs before vanilla looks at its keys: F alone swaps the hands as always. */
    private static void tick(Minecraft mc) {
        boolean pressed = false;
        while (KEY.consumeClick()) pressed = true;
        pressed &= mc.hasControlDown();
        if (mc.player == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        int selected = mc.player.getInventory().getSelectedSlot();
        boolean gun = stack.getItem() instanceof GunItem;
        if (selected != slot || !stack.is(item) || mc.options.keyAttack.isDown() || mc.player.getCurrentSwing() != null || gun && (GunItem.isReloading(stack) || GunItem.isAiming(stack))) stop();
        if (pressed && (gun && !GunItem.isAiming(stack) || stack.is(ItemTags.SWORDS))) {
            if (KEY.same(mc.options.keySwapOffhand)) while (mc.options.keySwapOffhand.consumeClick()) {}
            start = GunClient.now();
        }
        slot = selected;
        item = stack.getItem();
    }

    /** Moves the sword in the main hand (right: 1, left: -1); the handle stays in the fist. */
    public static void sword(PoseStack pose, ItemStack stack, int side) {
        if (!stack.is(ItemTags.SWORDS)) return;
        float[] v = at(SWORD, age());
        if (v == null) return;
        pose.translate(side * (HANDLE_X - v[1]), HANDLE_Y + v[2], HANDLE_Z);
        pose.rotateDegrees(Axis.ZP, side * v[4]);
        pose.rotateDegrees(Axis.XP, -v[5]);
        pose.rotateDegrees(Axis.of(BLADE), side * v[3]);
        pose.translate(-side * HANDLE_X, -HANDLE_Y, -HANDLE_Z);
    }

    /**
     * Values at a time (first column of the keys, milliseconds): a curve through all of them without a stop at each one, that never overshoots. Null when
     * it is over.
     */
    public static float @Nullable [] at(float[][] keys, float age) {
        int k = 1;
        while (k < keys.length && age >= keys[k][0]) k++;
        if (k == keys.length) return null;
        float[] a = keys[k - 1], b = keys[k], v = new float[a.length];
        float length = b[0] - a[0], t = (age - a[0]) / length;
        for (int i = 1; i < v.length; i++) {
            v[i] = Mth.lerp(Mth.smoothstep(t), a[i], b[i]) + length * t * (1 - t) * ((1 - t) * speed(keys, k - 1, i) - t * speed(keys, k, i));
        }
        return v;
    }

    /** Zero at the turning points of the movement. */
    private static float speed(float[][] keys, int k, int i) {
        if (k == 0 || k == keys.length - 1) return 0;
        float[] p = keys[k - 1], q = keys[k], r = keys[k + 1];
        float in = (q[i] - p[i]) / (q[0] - p[0]), out = (r[i] - q[i]) / (r[0] - q[0]);
        return in * out <= 0 ? 0 : 2 * in * out / (in + out);
    }
}
