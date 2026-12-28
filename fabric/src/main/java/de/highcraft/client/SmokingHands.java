package de.highcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.highcraft.item.LighterHelper;
import de.highcraft.item.Smokable;
import de.highcraft.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.List;

/** Smoking in the first person: the item goes to the mouth, the other hand brings the lighter, a drag, then it sinks again. */
public final class SmokingHands {
    /** Ticks, then to the middle, up and away in blocks, then tip up, tip to the middle in degrees. */
    private static final float[][] ITEM = {
            {0, 0.05f, 0.05f, 0.1f, 30, 0}, {6, 0.53f, 0.31f, -0.18f, 0, 0}, {14, 0.54f, 0.32f, -0.19f, 0, 0}, {20, 0.54f, 0.33f, -0.21f, 1, 0},
            {36, 0.54f, 0.335f, -0.22f, 2, 0}, {44, 0.10f, 0.14f, 0.1f, 26, 20}, {49, 0.05f, 0.10f, 0.1f, 30, 24}};
    /** The lighter: flame in front of the tip. */
    private static final float[][] LIGHTER = {{0, -0.35f, -0.75f, 0, 0, 0}, {5, 0, 0, 0, 0, 0}, {12, 0, 0.01f, 0, 0, 0}, {18, -0.35f, -0.75f, 0.1f, 0, 0}};

    private static final ItemStackRenderState lighterState = new ItemStackRenderState();

    private SmokingHands() {}

    /** The lighter in the other hand is the one that is used: it must not be there twice. */
    public static boolean hidesOther(ItemStack smoked, ItemStack other, float age) {
        return Smokable.is(smoked) && LighterHelper.isLighter(other) && age < LIGHTER[LIGHTER.length - 1][0];
    }

    /**
     * Called with the pose of an item in the hand, before it is drawn.
     *
     * @param side 1 = right hand, -1 = left hand
     * @param age  ticks since the player began to smoke
     */
    public static void smoke(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, int side, float age, int light) {
        float[] v = Inspect.at(ITEM, Math.min(age, ITEM[ITEM.length - 1][0] - 0.01f));
        if (v == null) return;
        lighter(pose, collector, stack, side, age, light);
        float drag = Math.clamp((age - Smokable.DRAG) / 6f, 0f, 1f) * Math.clamp((Smokable.HOLD - age) / 4f, 0f, 1f);
        pose.translate(-side * v[1], v[2] + drag * 0.004f * Mth.sin(age * 0.9f), -v[3] + drag * 0.02f);
        pose.rotateDegrees(Axis.XP, v[4]);
        pose.rotateDegrees(Axis.YP, side * v[5]);
    }

    private static void lighter(PoseStack pose, SubmitNodeCollector collector, ItemStack smoked, int side, float age, int light) {
        float[] v = Inspect.at(LIGHTER, age);
        if (v == null) return;
        Minecraft mc = Minecraft.getInstance();
        // where the fire has to be: at the tip, over the bowl, below the glass bulb
        float up = 0.01f, away = -0.04f, aside = 0.02f;
        if (smoked.is(ModItems.SMOKING_PIPE.get())) { up = 0.07f; away = -0.14f; aside = 0.06f; }
        if (smoked.is(ModItems.GLASS_PIPE.get())) { up = -0.17f; away = -0.11f; }
        pose.pushPose();
        pose.translate(-side * (0.56f + aside - v[1]), up + v[2], -away - v[3]);
        ItemStack lighter = new ItemStack(ModItems.LIGHTER.get());
        submit(mc, pose, collector, lighter, side, light);
        if (age >= Smokable.FLAME && age < Smokable.LIT + 1) {
            // the model of the flame; its front is lit like something that faces the sky, fire has no dark side
            lighter.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(true), List.of(), List.of()));
            Matrix3f normal = pose.last().normal();
            normal.setColumn(2, normal.getColumn(1, new Vector3f())).setColumn(0, 0, 0, 0);
            submit(mc, pose, collector, lighter, side, light);
        }
        pose.popPose();
    }

    private static void submit(Minecraft mc, PoseStack pose, SubmitNodeCollector collector, ItemStack stack, int side, int light) {
        mc.getItemModelResolver().updateForTopItem(lighterState, stack,
                side > 0 ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, mc.level, mc.player, 0);
        lighterState.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
    }
}
