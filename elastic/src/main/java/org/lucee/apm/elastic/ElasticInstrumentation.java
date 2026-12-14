package org.lucee.apm.elastic;

import co.elastic.apm.agent.sdk.ElasticApmInstrumentation;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;
import org.lucee.apm.LuceeInstrumentation;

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

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return instrumentation.getTypeMatcher();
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
