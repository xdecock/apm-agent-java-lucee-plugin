package org.lucee.apm;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Gives access to the real Lucee classes of the release under test ({@code -Dlucee.jar}, see the {@code lucee-X.Y}
 * profiles), loaded in an isolated class loader.
 * <p>
 * The Lucee jar bundles Felix, which installs global URL handlers and therefore can't live on the test class path,
 * and the Lucee core classes are only available inside the jar as {@code core/core.lco}, so nothing needs to be
 * checked in the repository.
 * </p>
 */
final class LuceeRuntime {

    private static File jar;
    private static Path coreLco;

    private LuceeRuntime() {}

    static synchronized File jar() {
        if (jar == null) {
            String path = System.getProperty("lucee.jar");
            assertThat(path)
                    .describedAs("-Dlucee.jar must point to a Lucee jar")
                    .isNotNull();
            jar = new File(path);
            assertThat(jar).exists();
            // guards against silently testing another release than the one selected
            assertThat(jar.getName()).contains(System.getProperty("lucee.version"));
        }
        return jar;
    }

    /**
     * @return the Lucee core implementation, shipped as a zip inside the loader jar
     */
    static synchronized Path coreLco() throws IOException {
        if (coreLco == null) {
            Path lco = Files.createTempFile("lucee-core", ".lco");
            lco.toFile().deleteOnExit();
            try (JarFile loader = new JarFile(jar())) {
                JarEntry core = loader.getJarEntry("core/core.lco");
                assertThat(core).describedAs("core/core.lco in " + jar()).isNotNull();
                try (InputStream in = loader.getInputStream(core)) {
                    Files.copy(in, lco, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            coreLco = lco;
        }
        return coreLco;
    }

    /**
     * @return a new class loader, to inspect Lucee without loading its classes in the shared one, as they must be loaded
     * after the instrumentation has been set up
     */
    static ClassLoader newClassLoader() throws IOException {
        return new URLClassLoader(
                new URL[] {coreLco().toUri().toURL(), jar().toURI().toURL()}, LuceeRuntime.class.getClassLoader());
    }
}
