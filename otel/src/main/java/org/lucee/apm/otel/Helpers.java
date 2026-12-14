package org.lucee.apm.otel;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The classes that go next to the instrumented classes, everything the advices refer to.
 */
public final class Helpers {

    private static final List<String> NAMES = Collections.unmodifiableList(Arrays.asList(
            "org.lucee.apm.Tracing",
            "org.lucee.apm.Tracing$Handle",
            "org.lucee.apm.Tracing$HeaderSetterAdapter",
            "org.lucee.apm.Tracing$MapGetter",
            "org.lucee.apm.HeaderSetter",
            "org.lucee.apm.Guards",
            "org.lucee.apm.RequestStats",
            "org.lucee.apm.LuceeErrors",
            "org.lucee.apm.LuceeMailContext",
            "org.lucee.apm.LuceeMailContext$1",
            "org.lucee.apm.LuceeHttpMethods",
            "org.lucee.apm.LuceeCommands",
            "org.lucee.apm.LuceeSources",
            "org.lucee.apm.LuceeJavaObjects",
            "org.lucee.apm.LuceeHttpHeaderSetter",
            "org.lucee.apm.LuceeHttpEngineHeaderSetter"));

    public static List<String> names() {
        return NAMES;
    }

    private Helpers() {}
}
