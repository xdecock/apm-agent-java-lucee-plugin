package org.lucee.apm;

import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.isPublic;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;

import java.util.Arrays;
import java.util.Collection;
import javax.annotation.Nullable;
import lucee.commons.io.res.Resource;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

public class LuceeResourceInstrumentation extends LuceeInstrumentation {
    // lucee.commons.io.res.Resource#*
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return hasSuperType(named("lucee.commons.io.res.Resource"));
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        // only the operations that may do I/O, not the accessors (getName, getPath, toString, hashCode...)
        return isPublic()
                .and(namedOneOf(
                        "exists",
                        "isFile",
                        "isDirectory",
                        "length",
                        "lastModified",
                        "list",
                        "listResources",
                        "getInputStream",
                        "getOutputStream",
                        "copyTo",
                        "copyFrom",
                        "moveTo",
                        "renameTo",
                        "createFile",
                        "createNewFile",
                        "createDirectory",
                        "mkdir",
                        "mkdirs",
                        "remove",
                        "delete"));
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
                @Advice.This(optional = true) Resource res) {

            if (!Tracing.isActive() || Guards.IN_RESOURCE.get() != null) {
                // what an operation calls on resources (copyTo: exists, getInputStream...) is part of its span
                return null;
            }

            if (res != null) {
                try {
                    if (LuceeErrors.isInternalPath(res.getAbsolutePath())) {
                        return null;
                    }
                } catch (Throwable e) {
                    // the path could not be read: the span is named after the class and the method alone
                }
            }

            int lastDot = className.lastIndexOf('.');
            String baseClass = lastDot >= 0 ? className.substring(lastDot + 1) : className;
            String fileName = "Unknown";
            if (res != null) {
                try {
                    fileName = res.getName();
                } catch (Throwable e) {
                    // stays "Unknown"
                }
            }

            Object span = Tracing.start("app", "resource", baseClass + ":" + methodName, fileName);
            if (span != null) {
                Guards.IN_RESOURCE.set(Boolean.TRUE);
            }
            return span;
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object enter, @Advice.Thrown @Nullable Throwable t) {
            if (enter != null) {
                Guards.IN_RESOURCE.remove();
                try {
                    if (t != null && !LuceeErrors.isNotFound(t)) {
                        LuceeErrors.markFailed(enter, t);
                    }
                } finally {
                    Tracing.close(enter);
                }
            }
        }
    }
}
