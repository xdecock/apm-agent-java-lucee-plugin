package org.lucee.apm;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Assumptions;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Everything the integration tests need to know about the spreadsheet extension of Lucee (cfspreadsheet), which the
 * images do not have. The same file is in the elastic and the otel modules (they share no test code): keep them identical.
 * <p>
 * <b>Which tests run.</b> The test classes named {@code *Spreadsheet*IT} ask for the extension (see {@link #withExtension})
 * and run only the tests tagged {@link #TAG} (they need the extension) or {@link #LOG_TAG} (the check of the logs); every
 * other class skips the tests tagged {@link #TAG}.
 * <p>
 * <b>Skip.</b> {@code -Dlucee.it.spreadsheet.skip=true} skips the spreadsheet classes (no container is started) and the
 * tests tagged {@link #TAG}.
 * <p>
 * <b>Cache.</b> The extension file (.lex) is downloaded once, from the extension provider of Lucee, into a cache directory
 * ({@code -Dlucee.it.extension.cache=<dir>}, default {@code ~/.cache/lucee-apm-it}) and copied into the deploy directory of
 * Lucee, which installs what it finds there when it starts. When the file cannot be fetched, the container installs the
 * extension itself ({@code LUCEE_EXTENSIONS}), which downloads it again.
 */
final class SpreadsheetSupport {
    /** Tag of the tests that need the extension. */
    static final String TAG = "spreadsheet";

    /** Tag of the tests that also run in the spreadsheet classes: the check of the logs. */
    static final String LOG_TAG = "log-check";

    static final String SKIP_PROPERTY = "lucee.it.spreadsheet.skip";
    static final String CACHE_PROPERTY = "lucee.it.extension.cache";

    /** cfspreadsheet, pinned. */
    private static final String ID = "037A27FF-0B80-4CBA-B954BEBD790B460E";

    private static final String VERSION = "3.0.5";
    private static final String DEPLOY_DIR = "/opt/lucee/server/lucee-server/deploy/";

    private SpreadsheetSupport() {}

    static boolean skipped() {
        return Boolean.getBoolean(SKIP_PROPERTY);
    }

    /** Whether a test of the class (with or without the extension) runs, from the tags of the test. */
    static void assumeRuns(boolean classWithExtension, Set<String> tags) {
        boolean needsExtension = tags.contains(TAG);
        if (classWithExtension) {
            Assumptions.assumeTrue(
                    needsExtension || tags.contains(LOG_TAG),
                    "this class has the spreadsheet extension, and only runs what is about it");
        } else {
            Assumptions.assumeFalse(needsExtension, "needs the spreadsheet extension: see the *Spreadsheet*IT classes");
        }
        if (needsExtension) {
            Assumptions.assumeFalse(skipped(), "spreadsheet tests skipped by -D" + SKIP_PROPERTY + "=true");
        }
    }

    /** For the start of a class: no container is started for a spreadsheet class that is skipped. */
    static void assumeClassRuns(boolean classWithExtension) {
        Assumptions.assumeFalse(
                classWithExtension && skipped(), "spreadsheet classes skipped by -D" + SKIP_PROPERTY + "=true");
    }

    /** Gives the extension to the container: the cached file in the deploy directory, else the installation at start. */
    static void withExtension(GenericContainer<?> container) {
        Optional<Path> lex = cachedExtension();
        if (lex.isPresent()) {
            container.withCopyFileToContainer(
                    MountableFile.forHostPath(lex.get()), DEPLOY_DIR + lex.get().getFileName());
        } else {
            container.withEnv(fallbackEnv());
        }
    }

    static Map<String, String> fallbackEnv() {
        return Map.of("LUCEE_EXTENSIONS", ID + ";version=" + VERSION);
    }

    private static Optional<Path> cachedExtension() {
        Path dir =
                Path.of(System.getProperty(CACHE_PROPERTY, System.getProperty("user.home") + "/.cache/lucee-apm-it"));
        Path file = dir.resolve("spreadsheet-extension-" + VERSION + ".lex");
        try {
            if (Files.isRegularFile(file) && Files.size(file) > 0) {
                return Optional.of(file);
            }
            Files.createDirectories(dir);
            Path part = Files.createTempFile(dir, "download-", ".part");
            try {
                HttpResponse<InputStream> response = HttpClient.newBuilder()
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .connectTimeout(Duration.ofSeconds(30))
                        .build()
                        .send(
                                HttpRequest.newBuilder(
                                                URI.create("https://extension.lucee.org/rest/extension/provider/full/"
                                                        + ID + "?version=" + VERSION))
                                        .timeout(Duration.ofMinutes(3))
                                        .build(),
                                HttpResponse.BodyHandlers.ofInputStream());
                if (response.statusCode() != 200) {
                    throw new IOException("HTTP " + response.statusCode());
                }
                try (InputStream in = response.body()) {
                    Files.copy(in, part, StandardCopyOption.REPLACE_EXISTING);
                }
                if (Files.size(part) == 0) {
                    throw new IOException("empty file");
                }
                Files.move(part, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return Optional.of(file);
            } finally {
                Files.deleteIfExists(part);
            }
        } catch (IOException | InterruptedException | RuntimeException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            System.err.println("spreadsheet extension not cached (" + e + "): the container installs it itself");
            return Optional.empty();
        }
    }
}
