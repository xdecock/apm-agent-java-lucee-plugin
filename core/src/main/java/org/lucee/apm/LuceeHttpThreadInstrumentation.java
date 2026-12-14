package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;

import static net.bytebuddy.matcher.ElementMatchers.named;

/**
 * {@code lucee.runtime.tag.Executor4#run}
 * <p>
 * The {@code cfhttp} tag makes its request on a thread of its own, {@code Executor4}, and waits for it. Nothing is active
 * on that thread: an agent that instruments the HTTP client itself would report the request as the start of a
 * trace of its own, and send that trace to the server. The thread continues the trace of the tag instead, when the agent
 * needs it, see {@link Tracing#adopt()}.
 * </p>
 */
public class LuceeHttpThreadInstrumentation extends LuceeInstrumentation {

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.tag.Executor4");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("run");
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "http-client", "lucee-cfhttp");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeHttpThreadInstrumentation$CfHTTPThreadAdvice";
    }

    public static class CfHTTPThreadAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeRun() {
            return Tracing.adopt();
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterRun(@Advice.Enter @Nullable Object adopted) {
            if (adopted != null) {
                Tracing.release(adopted);
            }
        }
    }
}
