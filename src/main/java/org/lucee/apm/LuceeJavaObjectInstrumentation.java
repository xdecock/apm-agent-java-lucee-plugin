package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;

import java.util.Collection;
import java.util.Arrays;


public class LuceeJavaObjectInstrumentation extends LuceeBaseInstrumentation {
// lucee.runtime.compiler.CFMLCompilerImpl#_compile(ConfigImpl config, PageSource ps, SourceCode sc, String className,
// TagLib[] tld, FunctionLib[] fld, Resource classRootDir, boolean returnValue, boolean ignoreScopes)

    // lucee.runtime.compiler.CFMLCompilerImpl#_compile
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.java.JavaObject");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("call")
            .and(takesArguments(3))
            .and(takesArgument(1, String.class));

    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "java-call");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeJavaObjectInstrumentation$CfJavaObjAdvice";
    }
    public static class CfJavaObjAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute(
                @Advice.Argument(value=1) @Nullable String methodName,
                @Advice.This() @Nullable Object obj) {

            if (!Tracing.isActive() || methodName == null || obj == null) {
                return null;
            }

            
            return Tracing.start("app", "internal", "javaCall", getJavaClassName(obj) + "." + methodName + "()");
        }

        // lucee.runtime.java.JavaObject is a core class, only reachable reflectively
        private static String getJavaClassName(Object javaObject) {
            try {
                return String.valueOf(javaObject.getClass().getMethod("getClazz").invoke(javaObject));
            } catch (Exception e) {
                return "unknown";
            }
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
