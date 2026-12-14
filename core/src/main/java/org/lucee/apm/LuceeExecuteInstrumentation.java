package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * Instruments {@code <cfexecute>} ({@code lucee.runtime.tag.Execute#doEndTag}), which starts an external process and waits
 * for it (up to the {@code timeout} attribute), so the span is the time the request spent waiting for that process.
 * <p>
 * Only the name of the program is reported, never its arguments, as they often carry credentials or user data.
 * The program is the {@code name} attribute, or, when there is none, the first word of the tag body.
 * </p>
 */
public class LuceeExecuteInstrumentation extends LuceeInstrumentation {

    // lucee.runtime.tag.Execute#doEndTag
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.tag.Execute");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("doEndTag").and(takesArguments(0));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "execute");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeExecuteInstrumentation$ExecuteAdvice";
    }

    public static class ExecuteAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute(@Advice.FieldValue("name") @Nullable String name,
                                             @Advice.FieldValue("body") @Nullable String body) {
            if (!Tracing.isActive()) {
                return null;
            }
            return Tracing.start("process", null, "execute", "Execute " + LuceeCommands.programName(name != null ? name : body));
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
