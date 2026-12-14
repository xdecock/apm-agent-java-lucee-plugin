package org.lucee.apm;

import static net.bytebuddy.matcher.ElementMatchers.named;

import java.util.Arrays;
import java.util.Collection;
import javax.annotation.Nullable;
import lucee.runtime.PageSource;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

public class LuceeCompileInstrumentation extends LuceeInstrumentation {
    // lucee.runtime.compiler.CFMLCompilerImpl#_compile(ConfigImpl config, PageSource ps, SourceCode sc, String
    // className,
    // TagLib[] tld, FunctionLib[] fld, Resource classRootDir, boolean returnValue, boolean ignoreScopes)

    // lucee.runtime.compiler.CFMLCompilerImpl#_compile
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("lucee.runtime.compiler.CFMLCompilerImpl");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("_compile");
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "compilation");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeCompileInstrumentation$CfCompileAdvice";
    }

    public static class CfCompileAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute(
                @Advice.Argument(value = 1) @Nullable PageSource ps,
                @Advice.Argument(value = 3) @Nullable String className) {

            if (!Tracing.isActive()) {
                return null;
            }

            return Tracing.start(
                    "app",
                    "internal",
                    "compile",
                    "Compilation of " + (ps != null ? ps.getRealpathWithVirtual() : "unknown source"));
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object span, @Advice.Thrown @Nullable Throwable t) {
            if (span != null) {
                LuceeErrors.end(span, t);
            }
        }
    }
}
