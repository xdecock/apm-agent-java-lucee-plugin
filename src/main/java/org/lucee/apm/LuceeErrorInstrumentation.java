package org.lucee.apm;

import co.elastic.apm.api.ElasticApm;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;

import static net.bytebuddy.matcher.ElementMatchers.isDeclaredBy;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * Reports the CFML errors that nobody caught.
 * <p>
 * Lucee never lets such an exception out of the request: it hands it to {@code ApplicationListener#onError}, which runs the
 * {@code onError} function of the {@code Application.cfc} or the error template, and the servlet container only sees a
 * response (a 500 with the default settings). So the servlet instrumentation reports nothing, and this is the only
 * place where the error is reported.
 * </p>
 * <p>
 * The listener implementations are not interchangeable: {@code MixedAppListener} calls {@code ModernAppListener#onError}
 * or {@code ClassicAppListener#_onError}, and {@code ClassicAppListener#onError} calls {@code _onError}. The methods
 * instrumented are the ones all paths end in, so an error is reported once.
 * Control flow ({@code cfabort}, {@code cflocation}) is not an error, see {@link LuceeErrors}.
 * </p>
 */
public class LuceeErrorInstrumentation extends LuceeBaseInstrumentation {

    private static final String MODERN = "lucee.runtime.listener.ModernAppListener";
    private static final String CLASSIC = "lucee.runtime.listener.ClassicAppListener";
    private static final String NONE = "lucee.runtime.listener.NoneAppListener";

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return namedOneOf(MODERN, CLASSIC, NONE);
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return takesArguments(2)
            .and(takesArgument(1, named("lucee.runtime.exp.PageException")))
            .and(isDeclaredBy(named(CLASSIC)).and(named("_onError"))
                .or(isDeclaredBy(namedOneOf(MODERN, NONE)).and(named("onError"))));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "error");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeErrorInstrumentation$OnErrorAdvice";
    }

    public static class OnErrorAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static void onError(@Advice.Argument(1) @Nullable Throwable pageException) {
            if (pageException == null || !Spans.isActive()) {
                return;
            }
            Throwable error = LuceeErrors.reportable(pageException);
            if (error != null) {
                ElasticApm.currentSpan().captureException(error);
            }
        }
    }
}
