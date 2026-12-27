package de.highcraft.client;

import de.highcraft.phone.Contact;
import de.highcraft.phone.Deal;
import de.highcraft.phone.MeetingVillager;
import de.highcraft.phone.Phone;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Small pin over everybody who waits for the player, with the distance. Drawn on the HUD at the place where he stands on the screen,
 * so nothing in the world covers it. Needs the phone in the inventory.
 */
public final class MeetingMarker {
    private static final int PINK = 0xFFFF3EA5, LIGHT = 0xFFFFA6D6, DARK = 0xC0170F20, TEXT = 0xFFF2EEFF;
    /** Half the width of the pin per row, from the top. */
    private static final int[] PIN = {2, 3, 3, 3, 2, 1, 0};

    /** The villager himself as soon as the client sees him, before that the meeting point. */
    private record Target(BlockPos pos, @Nullable MeetingVillager villager) {
        Vec3 feet(float partialTick) { return villager != null && !villager.isRemoved() ? villager.getPosition(partialTick) : Vec3.atBottomCenterOf(pos); }
    }

    private static List<Target> targets = List.of();

    private MeetingMarker() {}

    /** Looked up a few times per second, not every frame. */
    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            targets = List.of();
            return;
        }
        if (mc.player.tickCount % 5 != 0) return;
        List<Target> found = new ArrayList<>();
        if (mc.level.dimension() == Level.OVERWORLD) {
            for (Contact c : ClientPhone.visible(mc)) {
                c.deal().flatMap(Deal::meet).ifPresent(pos -> found.add(new Target(pos, villager(mc, pos, ClientPhone.name(c)))));
            }
        }
        targets = found.isEmpty() || !Phone.hasPhone(mc.player) ? List.of() : found;
    }

    private static @Nullable MeetingVillager villager(Minecraft mc, BlockPos pos, Component name) {
        return mc.level.getEntitiesOfClass(MeetingVillager.class, new AABB(pos).inflate(32), v -> name.equals(v.getCustomName())).stream().findFirst().orElse(null);
    }

    static void render(GuiGraphicsExtractor g) {
        if (targets.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.mainCamera();
        for (Target target : targets) {
            Vec3 feet = target.feet(g.partialTicks()), head = feet.add(0, 2.75, 0);
            if (head.subtract(camera.position()).dot(new Vec3(camera.forwardVector())) <= 0.1) continue; // behind us
            Vec3 at = mc.gameRenderer.projectPointToScreen(head);
            if (Math.abs(at.x) > 1 || Math.abs(at.y) > 1) continue;
            int x = (int) Math.round((at.x + 1) / 2 * g.guiWidth()), y = (int) Math.round((1 - at.y) / 2 * g.guiHeight());
            pin(g, x, y);
            String distance = Math.round(feet.distanceTo(mc.player.position())) + "m";
            int w = mc.font.width(distance);
            g.fill(x - w / 2 - 2, y - 21, x - w / 2 + w + 1, y - 11, DARK);
            g.text(mc.font, distance, x - w / 2, y - 20, TEXT, false);
        }
    }

    /** Its tip is at x, y. */
    private static void pin(GuiGraphicsExtractor g, int x, int y) {
        int top = y - PIN.length;
        g.fill(x - PIN[0], top - 1, x + PIN[0] + 1, top, DARK);
        for (int i = 0; i < PIN.length; i++) {
            g.fill(x - PIN[i] - 1, top + i, x + PIN[i] + 2, top + i + 1, DARK);
            g.fill(x - PIN[i], top + i, x + PIN[i] + 1, top + i + 1, PINK);
        }
        g.fill(x - 1, top + 1, x + 1, top + 3, LIGHT);
    }
}
