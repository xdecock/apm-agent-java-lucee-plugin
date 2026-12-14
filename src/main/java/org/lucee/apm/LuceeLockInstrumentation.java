package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.named;

import java.util.Collection;
import java.util.Arrays;

/**
 * Instruments {@code <cflock>} ({@code lucee.runtime.tag.Lock#doStartTag}), which is where a thread may wait for the lock.
 * The span ends once the lock is acquired, before the body of the tag runs: its duration is the time spent waiting for
 * the lock, which is what shows contention. The time the lock is held is the body, visible through its own spans.
 * <p>
 * The tag attributes are only available as private fields, they are read by the advice before the method runs
 * ({@code scope} and {@code type} are {@code short}s, declaring them as {@code int} makes the advice not apply).
 * {@code scope} is 0 (none), 1 (server), 2 (application), 3 (session) or 4 (request), and a lock without scope is
 * identified by its {@code name} or, for an anonymous one, by the {@code id} Lucee generates for the tag.
 * {@code type} is 0 for a read only (shared) and 1 for an exclusive lock.
 * </p>
 */
public class LuceeLockInstrumentation extends LuceeBaseInstrumentation {
    // lucee.runtime.tag.Lock#doStartTag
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
        public static Object onBeforeExecute(
                @Advice.FieldValue(value="scope") short scope,
                @Advice.FieldValue(value="name") @Nullable String name,
                @Advice.FieldValue(value="type") short type,
                @Advice.FieldValue(value="id") @Nullable String id) {

            if (!Tracing.isActive()) {
                return null;
            }
            String lockName = "unknown";
            switch(scope) {
                case 1: // SCOPE_SERVER
                    lockName = "scoped:server";
                    break;
                case 2: // SCOPE_APPLICATION
                    lockName = "scoped:application";
                    break;
                case 3: // SCOPE_SESSION
                    lockName = "scoped:session";
                    break;
                case 4: // SCOPE_REQUEST
                    lockName = "scoped:request";
                    break;
                default:
                    if (name != null) {
                        lockName = "named:"+name;
                    } else {
                        lockName = "anonymous:id-"+id;
                    }
            }
            
            return Tracing.start("app", "internal", (type==0)?"lock-shared":"lock-exclusive", "CFLock " + lockName);
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object span,
                                          @Advice.Thrown @Nullable Throwable t) {
            if (span != null) {
                LuceeErrors.end(span, t);
            }
        }
    }
}
