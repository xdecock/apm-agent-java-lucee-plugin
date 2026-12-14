package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import java.util.Arrays;

public class LuceeApplicationInstrumentation extends LuceeBaseInstrumentation {

    // lucee.runtime.listener.ModernAppListener#call
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.listener.ModernAppListener");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("call").
            and(takesArguments(5));
    }

    @Override
    public java.util.Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "application");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeApplicationInstrumentation$CfApplicationAdvice";
    }
    public static class CfApplicationAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute(
                @Advice.Argument(value=2) @Nullable lucee.runtime.type.Collection.Key eventName) {

            if (eventName == null) {
                return null;
            }
            if (!Tracing.isActive()) {
                return null;
            }
            String eventStringName = eventName.getString();
            // Skip, the main "body" event, as it's basically the full request, skip it to use a full span
            if (eventStringName.equals("onRequest")) {
                return null;
            }
            
            return Tracing.start("app", "handler", eventStringName, eventStringName);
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
