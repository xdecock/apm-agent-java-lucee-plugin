package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.bytebuddy.matcher.ElementMatchers.returns;

import java.util.Collection;
import java.util.HashMap;
import java.util.Arrays;
import java.util.Map;

import lucee.runtime.type.Struct;
import lucee.runtime.PageContext;

public class LuceeInternalRequestInstrumentation extends LuceeInstrumentation {

    private static final String INTERNAL_REQUEST = "internalRequest";
    private static final String GROUP = "internal-request";
    private static final String LUCEE_RUNTIME_TYPE_STRUCT = "lucee.runtime.type.Struct";

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return hasSuperType(named("lucee.runtime.functions.system.InternalRequest"));
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        // 5.3: call(pc, template, method, Struct urls, Struct forms, Struct cookies, Struct headers, Object body,
        //       String charset, boolean addToken)
        // 5.4: call(pc, template, method, Object urls, Object forms, Struct cookies, Struct headers, Object body,
        //       String charset, boolean addToken, boolean throwonerror)
        return named("call")
            .and(takesArguments(10).or(takesArguments(11)))
            .and(takesArgument(0, named("lucee.runtime.PageContext")))
            .and(takesArgument(1, String.class))
            .and(takesArgument(2, String.class))
            .and(takesArgument(7, Object.class))
            .and(takesArgument(8, String.class))
            .and(takesArgument(9, boolean.class))
            .and(returns(named(LUCEE_RUNTIME_TYPE_STRUCT)));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", GROUP);
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeInternalRequestInstrumentation$CfInternalRequestAdvice";
    }

    public static class CfInternalRequestAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute(
            @Advice.Argument(value=0) @Nullable PageContext pc,
            @Advice.Argument(value=1) @Nullable String template,
            @Advice.Argument(value=2) @Nullable String method
            ) {

            if (!Tracing.isActive() || pc == null || template == null || method == null) {
                return null;
            }

            Object span = Tracing.start("app", "internal", INTERNAL_REQUEST, "internalRequest " + method + " " + template);
            if (span == null) {
                return null;
            }

            try {
                Map<String, String> headersMap = new HashMap<>();
                Tracing.inject(span, headersMap::put);

                // the child transaction is activated on top of the span, whatever is below it in the stack,
                // and the exit advice unwinds in the reverse order
                Object child = Tracing.startTransaction(method + " " + template, INTERNAL_REQUEST, headersMap);
                // the page context of the request is released inside this call, what the request added up is not for it
                Guards.enterInternalRequest();
                return new Object[]{span, child};
            } catch (Throwable t) {
                // the exit advice is not called when this one fails: the span would stay active for good
                Tracing.close(span);
                throw t;
            }
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object enter,
                                          @Advice.Thrown @Nullable Throwable t) {
            if (enter == null) {
                return;
            }
            Object[] state = (Object[]) enter;
            Object child = state[1];
            Guards.exitInternalRequest();
            try {
                if (child != null) {
                    LuceeErrors.markFailed(child, t);
                }
            } finally {
                try {
                    if (child != null) {
                        Tracing.close(child);
                    }
                } finally {
                    LuceeErrors.end(state[0], t);
                }
            }
        }
    }
}
