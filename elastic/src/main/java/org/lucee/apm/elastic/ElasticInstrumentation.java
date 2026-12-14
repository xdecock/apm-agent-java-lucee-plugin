package org.lucee.apm.elastic;

import co.elastic.apm.agent.sdk.ElasticApmInstrumentation;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;
import org.lucee.apm.LuceeInstrumentation;

import net.bytebuddy.matcher.ElementMatchers;

import java.util.Collection;

/**
 * An instrumentation of Lucee as the Elastic agent wants it. The agent finds the adapters by the service file, one
 * class each: they only name the instrumentation they adapt.
 */
public abstract class ElasticInstrumentation extends ElasticApmInstrumentation {

    private final LuceeInstrumentation instrumentation;

    protected ElasticInstrumentation(LuceeInstrumentation instrumentation) {
        this.instrumentation = instrumentation;
    }

    /**
     * Matches nothing until one of its switches is on, {@code -Dlucee.apm.<switch>.enabled=true}: the agent only has
     * one switch for all of its experimental instrumentations, not one for each, and these are ours.
     */
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        if (!instrumentation.getSwitches().isEmpty() && !anySwitchOn()) {
            return ElementMatchers.none();
        }
        return instrumentation.getTypeMatcher();
    }

    private boolean anySwitchOn() {
        for (String name : instrumentation.getSwitches()) {
            if (Boolean.getBoolean("lucee.apm." + name + ".enabled")) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return instrumentation.getMethodMatcher();
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return instrumentation.getInstrumentationGroupNames();
    }

    @Override
    public String getAdviceClassName() {
        return instrumentation.getAdviceClassName();
    }
}
