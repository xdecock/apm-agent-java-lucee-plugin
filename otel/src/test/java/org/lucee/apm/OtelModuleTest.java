package org.lucee.apm;

import static org.assertj.core.api.Assertions.assertThat;

import io.opentelemetry.javaagent.extension.instrumentation.InstrumentationModule;
import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.lucee.apm.otel.Helpers;

class OtelModuleTest {

    /** Every instrumentation of the core has its module. */
    @Test
    void everyInstrumentationIsRegisteredForTheAgent() {
        List<String> adapted = new ArrayList<>();
        for (InstrumentationModule module : ServiceLoader.load(InstrumentationModule.class)) {
            if (module.getClass().getName().startsWith("org.lucee.apm.otel.")) {
                adapted.add(module.instrumentationName());
            }
        }
        // several modules may share a name: disabling the name disables them all
        List<String> expected = new ArrayList<>();
        for (LuceeInstrumentation i : LuceeInstrumentations.all()) {
            List<String> groups = new ArrayList<>(i.getInstrumentationGroupNames());
            String last = groups.get(groups.size() - 1);
            expected.add(last.startsWith("lucee") ? last : "lucee-" + last);
        }
        assertThat(adapted).containsExactlyInAnyOrderElementsOf(expected);
    }

    /** The groups of the instrumentations are the names that enable and disable the modules. */
    @Test
    void modulesAreNamedByTheGroupsOfTheInstrumentations() {
        for (InstrumentationModule module : ServiceLoader.load(InstrumentationModule.class)) {
            if (module.getClass().getName().startsWith("org.lucee.apm.otel.")) {
                assertThat(module.instrumentationName()).startsWith("lucee");
                assertThat(module.typeInstrumentations()).hasSize(1);
            }
        }
    }

    /** The experimental ones are off by default, the others are not left to the default of the module. */
    @Test
    void experimentalModulesAreOffByDefault() {
        int experimental = 0;
        for (InstrumentationModule module : ServiceLoader.load(InstrumentationModule.class)) {
            if (module.getClass().getName().startsWith("org.lucee.apm.otel.")
                    && (module.instrumentationName().equals("lucee-page-load")
                            || module.instrumentationName().equals("lucee-unscoped")
                            || module.instrumentationName().equals("lucee-request-stats"))) {
                experimental++;
                assertThat(module.defaultEnabled(null)).isFalse();
            }
        }
        assertThat(experimental).isEqualTo(3);
    }

    /** The Tracing of this module has what the instrumentations were compiled against, with the same signatures. */
    @Test
    void tracingHasWhatTheInstrumentationsAreCompiledAgainst() throws Exception {
        try (URLClassLoader api = new URLClassLoader(
                new URL[] {
                    new File(System.getProperty("tracing.api.jar")).toURI().toURL()
                },
                null)) {
            Set<String> expected = signatures(api.loadClass("org.lucee.apm.Tracing"));
            assertThat(expected).isNotEmpty();
            // the same, not more: a method that is only here is one that the instrumentations can't call on the other
            // agent
            assertThat(signatures(Tracing.class)).isEqualTo(expected);
        }
    }

    /** All the classes the advices may need are copied next to the instrumented classes, none that they can't. */
    @Test
    void helpersAreEveryClassThatIsNotAnInstrumentation() throws Exception {
        Set<String> classes = new TreeSet<>();
        for (String dir : new String[] {
            System.getProperty("core.classes"),
            System.getProperty("tracing.api.jar"),
            Path.of("target/classes").toString()
        }) {
            Path root = Path.of(dir);
            try (Stream<Path> files = Files.walk(root)) {
                files.filter(p -> p.toString().endsWith(".class"))
                        .map(p -> root.relativize(p)
                                .toString()
                                .replace(File.separatorChar, '.')
                                .replaceAll("\\.class$", ""))
                        .filter(n -> n.startsWith("org.lucee.apm.") && !n.startsWith("org.lucee.apm.otel."))
                        .filter(n -> !n.matches("org\\.lucee\\.apm\\.Lucee\\w*Instrumentation(\\$.*)?"))
                        .filter(n -> !n.equals("org.lucee.apm.LuceeInstrumentations"))
                        // the stub of the tracing api is not shipped, the one of this module is
                        .filter(n -> !dir.equals(System.getProperty("tracing.api.jar"))
                                || n.equals("org.lucee.apm.HeaderSetter"))
                        .forEach(classes::add);
            }
        }
        List<String> helpers = new ArrayList<>(Helpers.names());
        assertThat(classes).containsExactlyInAnyOrderElementsOf(helpers);
    }

    private static Set<String> signatures(Class<?> type) {
        Set<String> signatures = new TreeSet<>();
        for (Method m : type.getDeclaredMethods()) {
            if (Modifier.isPublic(m.getModifiers()) && Modifier.isStatic(m.getModifiers())) {
                signatures.add(m.getReturnType().getName() + " " + m.getName() + "("
                        + java.util.Arrays.stream(m.getParameterTypes())
                                .map(Class::getName)
                                .collect(Collectors.joining(","))
                        + ")");
            }
        }
        return signatures;
    }
}
