package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import java.util.Collection;
import java.util.Arrays;

public class LuceeCreateObjectInstrumentation extends LuceeBaseInstrumentation {
// lucee.runtime.compiler.CFMLCompilerImpl#_compile(ConfigImpl config, PageSource ps, SourceCode sc, String className,
// TagLib[] tld, FunctionLib[] fld, Resource classRootDir, boolean returnValue, boolean ignoreScopes)

    // lucee.runtime.compiler.CFMLCompilerImpl#_compile
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.functions.other.JavaProxy");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("call")
            .and(takesArguments(4));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "createobject");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeCreateObjectInstrumentation$CfJavaLoadAdvice";
    }

    public static class CfJavaLoadAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute(
                @Advice.Argument(value=1) @Nullable String className) {

            if (!Tracing.isActive() || className == null) {
                return null;
            }

            
            return Tracing.start("app", "internal", "createObject", className);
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
