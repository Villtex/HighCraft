package de.highcraft.gametest;

import com.sun.net.httpserver.HttpServer;
import de.highcraft.update.ModUpdate;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** The update of the client: which versions it accepts, what lands in the mods folder. The join itself needs two games, see the skill server-tests. */
public class UpdateTests {
    @GameTest
    public void updateOnlyUpwards(GameTestHelper helper) {
        helper.assertTrue(ModUpdate.isNewer("1.10.0", "1.9.3"), "1.10.0 is newer than 1.9.3");
        for (String wrong : List.of("1.5.0", "1.4.9", "", "2", "2.0.0-beta", "2.0.0/../../../../other/mod/releases/download/v2.0.0", "2.0.0?x=1", "٢.0.0")) {
            helper.assertFalse(ModUpdate.isNewer(wrong, "1.5.0"), "accepted " + wrong);
        }
        helper.succeed();
    }

    @GameTest
    public void updateInstallsAndCleansUp(GameTestHelper helper) {
        releases(jar("highcraft", "9.0.0", "\"geckolib\": \">=5\", \"minecraft\": [\"1.0\", \"*\"]"), (url, dir) -> {
            Path old = dir.resolve("old.jar"), marker = dir.resolve("marker.txt"), fresh = dir.resolve(ModUpdate.fileName("9.0.0"));
            ModUpdate.install(url, "9.0.0", old, marker, p -> {});
            helper.assertTrue(files(dir).equals(List.of(fresh.getFileName().toString(), "marker.txt", "old.jar")), "after the update: " + files(dir));
            ModUpdate.cleanUp(old, marker);
            helper.assertTrue(Files.exists(old), "deleted the running jar");
            ModUpdate.cleanUp(fresh, marker);
            helper.assertTrue(files(dir).equals(List.of(fresh.getFileName().toString())), "after the restart: " + files(dir));
        });
        helper.succeed();
    }

    @GameTest
    public void updateRefusesWrongFiles(GameTestHelper helper) {
        refused(helper, jar("highcraft", "9.0.0", "\"geckolib\": \">=99\""), "9.0.0", "needs: geckolib >=99");
        refused(helper, jar("highcraft", "8.0.0", ""), "9.0.0", "wrong file");
        refused(helper, jar("othermod", "9.0.0", ""), "9.0.0", "wrong file");
        refused(helper, "<html>".getBytes(StandardCharsets.UTF_8), "9.0.0", "");
        refused(helper, jar("highcraft", "9.0.0", ""), "9.0.1", "missing");
        helper.succeed();
    }

    private static void refused(GameTestHelper helper, byte[] file, String version, String reason) {
        releases(file, (url, dir) -> {
            String error = null;
            try {
                ModUpdate.install(url, version, dir.resolve("old.jar"), dir.resolve("marker.txt"), p -> {});
            } catch (IOException e) {
                error = String.valueOf(e.getMessage());
            }
            helper.assertTrue(error != null && error.contains(reason), "expected '" + reason + "', got " + error);
            helper.assertTrue(files(dir).equals(List.of("old.jar")), "left behind: " + files(dir));
        });
    }

    private interface Check { void run(String url, Path dir) throws IOException, InterruptedException; }

    /** A release 9.0.0 on a small web server and a mods folder with the old jar. */
    private static void releases(byte[] file, Check check) {
        try {
            Path dir = Files.createTempDirectory("highcraft");
            Files.writeString(dir.resolve("old.jar"), "old");
            HttpServer http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            http.createContext("/", request -> {
                boolean found = request.getRequestURI().getPath().equals("/v9.0.0/" + ModUpdate.fileName("9.0.0"));
                request.sendResponseHeaders(found ? 200 : 404, found ? file.length : -1);
                if (found) request.getResponseBody().write(file);
                request.close();
            });
            http.start();
            try {
                check.run("http://localhost:" + http.getAddress().getPort(), dir);
            } finally {
                http.stop(0);
                for (String name : files(dir)) Files.delete(dir.resolve(name));
                Files.delete(dir);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<String> files(Path dir) throws IOException {
        try (var list = Files.list(dir)) {
            return list.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    private static byte[] jar(String id, String version, String depends) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write(("{\"id\": \"" + id + "\", \"version\": \"" + version + "\", \"depends\": {" + depends + "}}").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }
}
