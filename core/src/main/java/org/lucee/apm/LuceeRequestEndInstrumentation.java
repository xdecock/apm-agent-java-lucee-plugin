package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesNoArguments;

import java.util.Arrays;
import java.util.Collection;

/**
 * The end of a request, when Lucee releases its page context: what the measuring instrumentations added up goes on
 * the transaction, which is still active (see {@link RequestStats}). Only on when one of them is.
 */
public class LuceeRequestEndInstrumentation extends LuceeInstrumentation {

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.PageContextImpl");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("release").and(takesNoArguments());
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "request-stats");
    }

    @Override
    public Collection<String> getSwitches() {
        return Arrays.asList("page-load", "unscoped");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeRequestEndInstrumentation$CfRequestEndAdvice";
    }

    public static class CfRequestEndAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static void onBeforeExecute() {
            RequestStats.flush();
        }
    }
}
