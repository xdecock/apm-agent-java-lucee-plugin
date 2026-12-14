package org.lucee.apm;

import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import java.util.Collection;

/**
 * What an instrumentation of Lucee is, whatever agent applies it: where it goes, and the advice that goes there.
 * <p>
 * An agent registers one adapter per instrumentation, which only maps these four answers to its own API. The
 * advice class is a nested class of the instrumentation, with nothing in it but what it may use once it is copied
 * into the instrumented class, see {@code AdviceContractTest}.
 * </p>
 */
public abstract class LuceeInstrumentation {

    /** The class to instrument. */
    public abstract ElementMatcher<? super TypeDescription> getTypeMatcher();

    /** The methods of the class to instrument. */
    public abstract ElementMatcher<? super MethodDescription> getMethodMatcher();

    /** The names to enable or disable it by, from the group to the instrumentation itself. */
    public abstract Collection<String> getInstrumentationGroupNames();

    /**
     * The switches that turn it on, when it is off until the user turns it on: an instrumentation that measures
     * rather than traces, to leave off. Each switch is a name, {@code page-load}, which the Elastic plugin reads as
     * {@code -Dlucee.apm.page-load.enabled=true} and the OpenTelemetry extension as
     * {@code otel.instrumentation.lucee-page-load.enabled=true}. It is on when any of its switches is. Empty: always on.
     */
    public Collection<String> getSwitches() {
        return java.util.Collections.emptyList();
    }

    /** The name of the class with the {@code @Advice.OnMethodEnter} and {@code @Advice.OnMethodExit} methods. */
    public abstract String getAdviceClassName();
}
