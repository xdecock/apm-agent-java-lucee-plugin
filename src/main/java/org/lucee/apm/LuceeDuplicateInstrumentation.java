package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.named;

import java.util.Collection;
import java.util.Arrays;

public class LuceeDuplicateInstrumentation extends LuceeBaseInstrumentation {
    // lucee.runtime.op.Duplicator#duplicate
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.op.Duplicator");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("duplicate");
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "duplicate");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeDuplicateInstrumentation$CfDuplicateAdvice";
    }
    public static class CfDuplicateAdvice {
        private static final ThreadLocal<Boolean> DUPLICATING = new ThreadLocal<>();


        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute() {

            if (!Spans.isActive()) {
                return null;
            }
            if (DUPLICATING.get() != null) {
                // nested duplication, already covered by the outer span
                return null;
            }
            // the flag is set before anything that may fail, and cleared on any failure, as the exit advice
            // is not called when the enter advice fails: it can't be left set
            DUPLICATING.set(Boolean.TRUE);
            try {
                Object[] state = Spans.start("app", "internal", "duplicate", "Duplication");
                if (state == null) {
                    DUPLICATING.remove();
                }
                return state;
            } catch (Throwable t) {
                DUPLICATING.remove();
                throw t;
            }
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object span,
                                          @Advice.Thrown @Nullable Throwable t) {
            if (span != null) {
                try {
                    LuceeErrors.markFailed(Spans.span(span), t);
                } finally {
                    DUPLICATING.remove();
                    Spans.close(span);
                }
            }
        }
    }
}
