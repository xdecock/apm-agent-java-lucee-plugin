package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.isPublic;
import static net.bytebuddy.matcher.ElementMatchers.named;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

/**
 * What the variables that have no scope in the CFML ({@code foo} and not {@code variables.foo}) cost: Lucee looks them
 * up in the scopes one after the other. Each lookup takes microseconds, a span for each would say nothing, so they are
 * counted and timed, and the request reports the lookups and their total time (see {@link RequestStats}). Off until
 * {@code unscoped} is switched on.
 */
public class LuceeUnscopedInstrumentation extends LuceeInstrumentation {

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return hasSuperType(named("lucee.runtime.type.util.StructSupport"))
            .and(hasSuperType(named("lucee.runtime.type.scope.Undefined")));
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        // not call() and callWithNamedValues(): they run the function that was found, its time is the function's
        return isPublic().and(named("get")
            .or(named("getCollection"))
            .or(named("set"))
            .or(named("setEl")));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "unscoped");
    }

    @Override
    public Collection<String> getSwitches() {
        return Collections.singletonList("unscoped");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeUnscopedInstrumentation$CfUnscopedAdvice";
    }

    public static class CfUnscopedAdvice {

        /** The lookups call each other: only the outermost is counted, the handle is its start time. */
        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute() {
            if (Guards.UNSCOPED.get() != null) {
                return null;
            }
            Guards.UNSCOPED.set(Boolean.TRUE);
            return Long.valueOf(System.nanoTime());
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object start) {
            if (start != null) {
                Guards.UNSCOPED.remove();
                RequestStats.unscoped(System.nanoTime() - ((Long) start).longValue());
            }
        }
    }
}
