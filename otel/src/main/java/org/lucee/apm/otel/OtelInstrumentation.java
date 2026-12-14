package org.lucee.apm.otel;

import io.opentelemetry.javaagent.extension.instrumentation.InstrumentationModule;
import io.opentelemetry.javaagent.extension.instrumentation.TypeInstrumentation;
import io.opentelemetry.javaagent.extension.instrumentation.TypeTransformer;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;
import org.lucee.apm.LuceeInstrumentation;

import io.opentelemetry.sdk.autoconfigure.spi.ConfigProperties;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * An instrumentation of Lucee as the OpenTelemetry Java agent wants it: a module with one type instrumentation. The
 * agent finds the modules by the service file, one class each: they only name the instrumentation they adapt.
 * <p>
 * The module is enabled by {@code otel.instrumentation.<name>.enabled}, for the name of the instrumentation
 * ({@code lucee-lock}) and for each of its groups, {@code lucee} being all of them.
 * </p>
 */
public abstract class OtelInstrumentation extends InstrumentationModule {

    private final LuceeInstrumentation instrumentation;

    protected OtelInstrumentation(LuceeInstrumentation instrumentation) {
        super(mainName(instrumentation), additionalNames(instrumentation));
        this.instrumentation = instrumentation;
    }

    private static String mainName(LuceeInstrumentation instrumentation) {
        List<String> groups = new ArrayList<>(instrumentation.getInstrumentationGroupNames());
        String last = groups.get(groups.size() - 1);
        return last.startsWith("lucee") ? last : "lucee-" + last;
    }

    private static String[] additionalNames(LuceeInstrumentation instrumentation) {
        List<String> names = new ArrayList<>(instrumentation.getInstrumentationGroupNames());
        names.remove(names.size() - 1);
        if (!instrumentation.getSwitches().isEmpty()) {
            // switched on one by one: "lucee" switches on all of the others, and not these (a name that is set turns on
            // every module that has it)
            names.remove("lucee");
        }
        return names.toArray(new String[0]);
    }

    /**
     * Off until one of its switches is on, {@code otel.instrumentation.lucee-<switch>.enabled=true}. The agent reads
     * the property of the module itself too: this is for the module that goes on with any of the switches.
     */
    @Override
    public boolean defaultEnabled() {
        return instrumentation.getSwitches().isEmpty() && super.defaultEnabled();
    }

    @Override
    public boolean defaultEnabled(ConfigProperties config) {
        if (instrumentation.getSwitches().isEmpty()) {
            return super.defaultEnabled(config);
        }
        for (String name : instrumentation.getSwitches()) {
            if (config != null && config.getBoolean("otel.instrumentation.lucee-" + name + ".enabled", false)) {
                return true;
            }
        }
        return false;
    }

    /**
     * What the advices use, copied next to the instrumented classes: the advice is copied there too, it can only
     * refer to these. {@code OtelModuleTest} checks that none is missing.
     */
    @Override
    public List<String> getAdditionalHelperClassNames() {
        return Helpers.names();
    }

    @Override
    public List<TypeInstrumentation> typeInstrumentations() {
        return Collections.<TypeInstrumentation>singletonList(new TypeInstrumentation() {
            @Override
            public ElementMatcher<TypeDescription> typeMatcher() {
                return cast(instrumentation.getTypeMatcher());
            }

            @Override
            public void transform(TypeTransformer transformer) {
                transformer.applyAdviceToMethod(cast(instrumentation.getMethodMatcher()), instrumentation.getAdviceClassName());
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> ElementMatcher<T> cast(ElementMatcher<? super T> matcher) {
        return (ElementMatcher<T>) matcher;
    }
}
