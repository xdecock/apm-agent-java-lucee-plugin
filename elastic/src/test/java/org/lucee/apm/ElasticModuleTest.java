package org.lucee.apm;

import static org.assertj.core.api.Assertions.assertThat;

import co.elastic.apm.agent.sdk.ElasticApmInstrumentation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ElasticModuleTest {

    /** Every instrumentation of the core has its adapter, and none is registered twice. */
    @Test
    void everyInstrumentationIsRegisteredForTheAgent() {
        List<String> adapted = new ArrayList<>();
        for (ElasticApmInstrumentation i : ServiceLoader.load(ElasticApmInstrumentation.class)) {
            if (i.getClass().getName().startsWith("org.lucee.apm.")) {
                adapted.add(i.getAdviceClassName());
            }
        }
        List<String> expected = LuceeInstrumentations.all().stream()
                .map(LuceeInstrumentation::getAdviceClassName)
                .collect(Collectors.toList());
        assertThat(adapted).containsExactlyInAnyOrderElementsOf(expected);
    }

    /** The experimental ones match nothing until their own switch is on, and then they match what the core says. */
    @Test
    void experimentalInstrumentationsAreOffUntilTheirOwnSwitch() {
        String name = "lucee.apm.page-load.enabled";
        String other = "lucee.apm.unscoped.enabled";
        try {
            System.clearProperty(name);
            System.clearProperty(other);
            assertThat(find("page-load").getTypeMatcher().toString())
                    .isEqualTo(net.bytebuddy.matcher.ElementMatchers.none().toString());
            assertThat(find("unscoped").getTypeMatcher().toString())
                    .isEqualTo(net.bytebuddy.matcher.ElementMatchers.none().toString());
            assertThat(find("request-stats").getTypeMatcher().toString())
                    .isEqualTo(net.bytebuddy.matcher.ElementMatchers.none().toString());

            System.setProperty(name, "true");
            assertThat(find("page-load").getTypeMatcher().toString()).contains("PageSourceImpl");
            // the other one stays off: one switch for each
            assertThat(find("unscoped").getTypeMatcher().toString())
                    .isEqualTo(net.bytebuddy.matcher.ElementMatchers.none().toString());
            // the end of the request, that reports them, goes on with any of the two
            assertThat(find("request-stats").getTypeMatcher().toString()).contains("PageContextImpl");
        } finally {
            System.clearProperty(name);
            System.clearProperty(other);
        }
    }

    private static ElasticApmInstrumentation find(String group) {
        for (ElasticApmInstrumentation i : ServiceLoader.load(ElasticApmInstrumentation.class)) {
            if (i.getClass().getName().startsWith("org.lucee.apm.")
                    && i.getInstrumentationGroupNames().contains(group)) {
                return i;
            }
        }
        throw new AssertionError("no instrumentation of the group " + group);
    }

    /** The Tracing of this module has what the instrumentations were compiled against, with the same signatures. */
    @Test
    void tracingHasWhatTheInstrumentationsAreCompiledAgainst() throws Exception {
        String stubJar = System.getProperty("tracing.api.jar");
        assertThat(stubJar).as("tracing.api.jar").isNotNull();
        try (URLClassLoader api =
                new URLClassLoader(new URL[] {new java.io.File(stubJar).toURI().toURL()}, null)) {
            Set<String> expected = signatures(api.loadClass("org.lucee.apm.Tracing"));
            Set<String> actual = signatures(Tracing.class);
            assertThat(expected).isNotEmpty();
            // the same, not more: a method that is only here is one that the instrumentations can't call on the other
            // agent
            assertThat(actual).isEqualTo(expected);
        }
    }

    private static Set<String> signatures(Class<?> type) {
        Set<String> signatures = new TreeSet<>();
        for (Method m : type.getDeclaredMethods()) {
            if (Modifier.isPublic(m.getModifiers()) && Modifier.isStatic(m.getModifiers())) {
                StringBuilder sb = new StringBuilder(m.getReturnType().getName())
                        .append(' ')
                        .append(m.getName())
                        .append('(');
                for (Class<?> p : m.getParameterTypes()) {
                    sb.append(p.getName()).append(',');
                }
                signatures.add(sb.append(')').toString());
            }
        }
        return signatures;
    }
}
