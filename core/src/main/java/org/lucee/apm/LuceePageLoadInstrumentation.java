package org.lucee.apm;

import static net.bytebuddy.matcher.ElementMatchers.isStatic;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.not;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import javax.annotation.Nullable;
import lucee.runtime.PageSource;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

/**
 * What a request spends getting its templates ready: {@code PageSourceImpl#loadPage}, which reads the class of a
 * template that is not loaded yet and compiles it when it changed. A request that includes templates has many loads,
 * most of them cached and instant, so the request reports how many there were, their total time and the slowest page
 * (see {@link RequestStats}), not a span for each. Off until {@code page-load} is switched on.
 * <p>
 * The time is the one spent in the method. Lucee 5.3 declares it {@code synchronized}, and the advice only starts once
 * the lock is held: waiting for the lock is not in it (the later versions don't lock at all).
 * </p>
 */
public class LuceePageLoadInstrumentation extends LuceeInstrumentation {

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.PageSourceImpl");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        // the instance methods: the static overloads have no page source to name the slowest page after
        return not(isStatic()).and(named("loadPage").or(named("loadPageThrowTemplateException")));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "page-load");
    }

    @Override
    public Collection<String> getSwitches() {
        return Collections.singletonList("page-load");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceePageLoadInstrumentation$CfPageLoadAdvice";
    }

    public static class CfPageLoadAdvice {

        /** {@code loadPage} calls {@code loadPageThrowTemplateException}: only the outermost is counted. */
        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute() {
            if (Guards.LOADING_PAGE.get() != null) {
                return null;
            }
            Guards.LOADING_PAGE.set(Boolean.TRUE);
            return Long.valueOf(System.nanoTime());
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.This @Nullable PageSource ps, @Advice.Enter @Nullable Object start) {
            if (start != null) {
                Guards.LOADING_PAGE.remove();
                long nanos = System.nanoTime() - ((Long) start).longValue();
                // the name of the page is only looked up for the slowest
                RequestStats.pageLoad(
                        nanos, RequestStats.isSlowestPage(nanos) && ps != null ? ps.getRealpathWithVirtual() : null);
            }
        }
    }
}
