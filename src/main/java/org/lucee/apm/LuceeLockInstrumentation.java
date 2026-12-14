package org.lucee.apm;

import co.elastic.apm.agent.sdk.ElasticApmInstrumentation;
import co.elastic.apm.api.ElasticApm;
import co.elastic.apm.api.Scope;
import co.elastic.apm.api.Span;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;

import static net.bytebuddy.matcher.ElementMatchers.named;

/**
 * Instruments {@code <cflock>} ({@code lucee.runtime.tag.Lock#doStartTag}): the span ends once the lock is acquired,
 * so its duration is the time spent waiting for it.
 */
public class LuceeLockInstrumentation extends ElasticApmInstrumentation {

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.tag.Lock");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("doStartTag");
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "lock");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeLockInstrumentation$CfLockAdvice";
    }

    public static class CfLockAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object[] onBeforeExecute(@Advice.FieldValue("scope") short scope,
                                               @Advice.FieldValue("name") @Nullable String name,
                                               @Advice.FieldValue("type") short type,
                                               @Advice.FieldValue("id") @Nullable String id) {
            Span parent = ElasticApm.currentSpan();
            String lockName;
            switch (scope) {
                case 1: lockName = "scoped:server"; break;
                case 2: lockName = "scoped:application"; break;
                case 3: lockName = "scoped:session"; break;
                case 4: lockName = "scoped:request"; break;
                default: lockName = name != null ? "named:" + name : "anonymous:id-" + id;
            }
            Span span = parent.startSpan("app", "internal", type == 0 ? "lock-shared" : "lock-exclusive");
            span.setName("CFLock " + lockName);
            return new Object[]{span, span.activate()};
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object[] enter, @Advice.Thrown @Nullable Throwable t) {
            if (enter == null) {
                return;
            }
            Span span = (Span) enter[0];
            try {
                if (t != null) {
                    span.captureException(t);
                }
            } finally {
                ((Scope) enter[1]).close();
                span.end();
            }
        }
    }
}
