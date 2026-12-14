package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.isPublic;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;

import java.util.Collection;
import java.util.Arrays;
import lucee.commons.io.res.Resource;

public class LuceeResourceInstrumentation extends LuceeBaseInstrumentation {
    // lucee.commons.io.res.Resource#*
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return hasSuperType(named("lucee.commons.io.res.Resource"));
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        // only the operations that may do I/O, not the accessors (getName, getPath, toString, hashCode...)
        return isPublic().and(namedOneOf(
            "exists", "isFile", "isDirectory", "length", "lastModified",
            "list", "listResources",
            "getInputStream", "getOutputStream", "copyTo", "copyFrom", "moveTo", "renameTo",
            "createFile", "createNewFile", "createDirectory", "mkdir", "mkdirs", "remove", "delete"));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "resource");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeResourceInstrumentation$CfResourceAdvice";
    }
    public static class CfResourceAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute(
                @Advice.Origin("#t") String className,
                @Advice.Origin("#m") String methodName,
                @Advice.This(optional = true) Resource res
            ) {

            if (!Tracing.isActive()) {
                return null;
            }

            if (res != null) {
                try {
                    if (LuceeErrors.isInternalPath(res.getAbsolutePath())) {
                        return null;
                    }
                } catch (Throwable e) {}
            }

            int lastDot = className.lastIndexOf('.');
            String baseClass = lastDot >= 0 ? className.substring(lastDot + 1) : className;
            String fileName = "Unknown";
            if (res != null) {
                try {
                    fileName = res.getName();
                } catch (Throwable e) {}
            }

            
            return Tracing.start("app", "resource", baseClass + ":" + methodName, fileName);
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object enter,
                                          @Advice.Thrown @Nullable Throwable t) {
            if (enter != null) {
                try {
                    if (t != null && !LuceeErrors.isNotFound(t)) {
                        Tracing.captureException(enter, t);
                    }
                } finally {
                    Tracing.close(enter);
                }
            }
        }
    }
}
