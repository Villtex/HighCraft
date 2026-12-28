package de.highcraft.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.highcraft.HighCraft;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Fetches another version of the mod and puts it next to the running jar. Fabric loads the newest version it finds, and the old jar, which Windows does not
 * let go of while the game runs, is deleted at the next start.
 * <p>
 * A jar is a program, so it never comes from the game server and the server cannot say where it is: only releases of the project itself are loaded.
 */
public final class ModUpdate {
    /** The property is for tests: whoever can set it can start any program anyway. */
    public static final String RELEASES = System.getProperty("highcraft.releases", "https://github.com/Villtex/HighCraft/releases/download");
    /** Becomes part of the address and of a file name, so nothing but numbers. */
    private static final Pattern VERSION = Pattern.compile("\\d{1,4}\\.\\d{1,4}\\.\\d{1,4}");
    private static final long MAX_SIZE = 200L << 20;

    /** The reason is text for the player. */
    public static class UpdateException extends IOException {
        public final String key;
        public final String detail;

        UpdateException(String key, String detail) {
            super(key + ": " + detail);
            this.key = key;
            this.detail = detail;
        }
    }

    private ModUpdate() {}

    public static String ownVersion() { return version(HighCraft.MODID); }

    private static String version(String mod) {
        return FabricLoader.getInstance().getModContainer(mod).orElseThrow().getMetadata().getVersion().getFriendlyString();
    }

    /** Only upwards, or a server could bring back a version with a known hole. */
    public static boolean isNewer(String offered, String own) {
        try {
            return VERSION.matcher(offered).matches() && Version.parse(offered).compareTo(Version.parse(own)) > 0;
        } catch (VersionParsingException e) {
            return false;
        }
    }

    public static String fileName(String version) {
        return HighCraft.MODID + "-fabric-" + version("minecraft") + "-" + version + ".jar";
    }

    /** The jar the mod runs from. Empty in the development environment and inside of another jar. */
    public static Optional<Path> ownJar() {
        ModOrigin origin = FabricLoader.getInstance().getModContainer(HighCraft.MODID).map(ModContainer::getOrigin).orElseThrow();
        if (origin.getKind() != ModOrigin.Kind.PATH || origin.getPaths().size() != 1) return Optional.empty();
        return Optional.of(origin.getPaths().getFirst()).filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".jar"));
    }

    /**
     * Loads the release and puts it into the folder of the old jar. Takes as long as the network needs.
     * @param progress percent, not called when the size is unknown
     */
    public static void install(String releases, String version, Path oldJar, Path marker, IntConsumer progress) throws IOException, InterruptedException {
        Path target = oldJar.resolveSibling(fileName(version));
        Path part = oldJar.resolveSibling(fileName(version) + ".part"); // Fabric only looks at *.jar
        try {
            download(URI.create(releases + "/v" + version + "/" + fileName(version)), part, progress);
            check(part, version);
            Files.writeString(marker, oldJar.getFileName().toString());
            Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(part);
        }
    }

    private static void download(URI from, Path to, IntConsumer progress) throws IOException, InterruptedException {
        try (HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build()) {
            HttpResponse<InputStream> response = http.send(HttpRequest.newBuilder(from).timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(to)) {
                if (response.statusCode() == 404) throw new UpdateException("missing", from.toString());
                if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
                long size = response.headers().firstValueAsLong("Content-Length").orElse(-1), done = 0;
                byte[] buffer = new byte[1 << 16];
                for (int n; (n = in.read(buffer)) > 0; ) {
                    out.write(buffer, 0, n);
                    done += n;
                    if (done > MAX_SIZE) throw new IOException("file too large");
                    if (size > 0) progress.accept((int) (done * 100 / size));
                }
            }
        }
    }

    /** Is it the right mod, and would the game start with it? */
    private static void check(Path jar, String version) throws IOException {
        JsonObject mod;
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry("fabric.mod.json");
            if (entry == null) throw new IOException("not a mod");
            mod = JsonParser.parseReader(new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)).getAsJsonObject();
        }
        if (!mod.get("id").getAsString().equals(HighCraft.MODID) || !mod.get("version").getAsString().equals(version)) throw new IOException("wrong file");
        List<String> missing = missing(mod.getAsJsonObject("depends"));
        if (!missing.isEmpty()) throw new UpdateException("needs", String.join(", ", missing));
    }

    /** What has to be updated by hand first, such as "geckolib >=5.7". */
    public static List<String> missing(JsonObject depends) throws IOException {
        List<String> missing = new ArrayList<>();
        if (depends == null) return missing;
        for (var entry : depends.entrySet()) {
            List<String> wanted = new ArrayList<>();
            if (entry.getValue().isJsonArray()) for (JsonElement e : entry.getValue().getAsJsonArray()) wanted.add(e.getAsString());
            else wanted.add(entry.getValue().getAsString());
            try {
                var installed = FabricLoader.getInstance().getModContainer(entry.getKey());
                var predicates = VersionPredicate.parse(wanted);
                if (installed.isEmpty() || predicates.stream().noneMatch(p -> p.test(installed.get().getMetadata().getVersion()))) {
                    missing.add(entry.getKey() + " " + String.join(" / ", wanted));
                }
            } catch (VersionParsingException e) {
                throw new IOException(e);
            }
        }
        return missing;
    }

    /** At the start: removes the jar that the running one has replaced. */
    public static void cleanUp(Path ownJar, Path marker) {
        try {
            if (!Files.exists(marker)) return;
            Path old = ownJar.resolveSibling(Path.of(Files.readString(marker).strip()).getFileName());
            if (old.equals(ownJar)) return; // the new one was not loaded
            Files.deleteIfExists(old);
            Files.delete(marker);
        } catch (IOException e) {
            HighCraft.LOGGER.warn("The old version of the mod could not be deleted, it does no harm", e);
        }
    }
}
