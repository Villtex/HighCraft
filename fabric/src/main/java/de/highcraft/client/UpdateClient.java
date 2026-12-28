package de.highcraft.client;

import de.highcraft.HighCraft;
import de.highcraft.client.screen.UpdateScreen;
import de.highcraft.config.HighCraftConfig;
import de.highcraft.update.ModUpdate;
import de.highcraft.update.VersionPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.Optional;

/** Joining a server with a newer version of the mod: leave, load that version, ask for a restart. */
public final class UpdateClient {
    private static final Path MARKER = FabricLoader.getInstance().getConfigDir().resolve("highcraft-replaced-jar.txt");

    public enum State { LOADING, DONE, FAILED }

    /** One update per start of the game. */
    private static volatile State state;
    private static volatile String version = "";
    private static volatile int percent;
    private static volatile Component error = Component.empty();
    /** The disconnect opens the vanilla screen, ours takes its place. */
    private static volatile boolean show;

    private UpdateClient() {}

    public static void register() {
        ModUpdate.ownJar().ifPresent(jar -> ModUpdate.cleanUp(jar, MARKER));
        ClientConfigurationNetworking.registerGlobalReceiver(VersionPayload.TYPE, (payload, context) -> {
            Optional<Path> jar = ModUpdate.ownJar();
            String own = ModUpdate.ownVersion();
            // after a failed update the player may try it with the old version
            if (jar.isEmpty() || state == State.FAILED || !HighCraftConfig.AUTO_UPDATE.get() || !ModUpdate.isNewer(payload.version(), own)) {
                context.responseSender().sendPacket(new VersionPayload(own));
                return;
            }
            if (state == null) start(payload.version(), jar.get());
            show = true;
            context.responseSender().disconnect(Component.translatable("gui.highcraft.update.title"));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (show && mc.gui.screen() instanceof DisconnectedScreen) {
                show = false;
                mc.gui.setScreen(new UpdateScreen());
            }
        });
    }

    private static void start(String wanted, Path jar) {
        state = State.LOADING;
        version = wanted;
        HighCraft.LOGGER.info("The server has HighCraft {}, loading it from {}", wanted, ModUpdate.RELEASES);
        Thread.ofPlatform().name("HighCraft update").daemon().start(() -> {
            try {
                ModUpdate.install(ModUpdate.RELEASES, wanted, jar, MARKER, p -> percent = p);
                state = State.DONE;
                HighCraft.LOGGER.info("HighCraft {} is installed and runs after a restart", wanted);
            } catch (ModUpdate.UpdateException e) {
                fail(Component.translatable("gui.highcraft.update." + e.key, e.detail), e);
            } catch (Exception e) {
                fail(Component.translatable("gui.highcraft.update.failed", String.valueOf(e.getMessage())), e);
            }
        });
    }

    private static void fail(Component reason, Exception e) {
        HighCraft.LOGGER.warn("Update failed", e);
        error = reason;
        state = State.FAILED;
    }

    public static State state() { return state; }

    public static Component message() {
        return switch (state) {
            case LOADING -> Component.translatable("gui.highcraft.update.loading", version, ModUpdate.ownVersion(), percent);
            case DONE -> Component.translatable("gui.highcraft.update.done", version);
            case FAILED -> Component.translatable("gui.highcraft.update.by_hand", version, ModUpdate.ownVersion(), error);
        };
    }

    public static void quit() { Minecraft.getInstance().stop(); }
}
