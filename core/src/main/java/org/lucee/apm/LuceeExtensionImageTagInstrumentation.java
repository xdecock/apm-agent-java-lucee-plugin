package org.lucee.apm;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import javax.annotation.Nullable;
import lucee.commons.io.res.Resource;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

public class LuceeExtensionImageTagInstrumentation extends LuceeInstrumentation {
    // org.lucee.extension.image.tag.Image#doStartTag. The extension for Lucee 7 and later (3.x) has one class for each
    // servlet API: tag.jakarta.Image (the one Lucee 7 uses) and tag.javax.Image. The fields are the same.
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return namedOneOf(
                "org.lucee.extension.image.tag.Image",
                "org.lucee.extension.image.tag.jakarta.Image",
                "org.lucee.extension.image.tag.javax.Image");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("doStartTag");
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "image");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeExtensionImageTagInstrumentation$CfImageAdvice";
    }

    public static class CfImageAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeExecute(
                @Advice.FieldValue(value = "strAction") @Nullable String strAction,
                @Advice.FieldValue(value = "oSource") @Nullable Object oSource,
                @Advice.FieldValue(value = "base64") boolean base64) {

            if (!Tracing.isActive()) {
                return null;
            }
            String str = "Unknown Image";
            if (oSource instanceof CharSequence) {
                if (base64) {
                    // the source is the image itself: keep its content out of the span name
                    str = "base64 data (" + ((CharSequence) oSource).length() + " characters)";
                } else {
                    // a URL may carry credentials or a signature in its query
                    str = LuceeSources.describe(oSource.toString());
                }
            } else if (oSource instanceof Resource) {
                try {
                    str = ((Resource) oSource).getCanonicalPath();
                } catch (Throwable e) {
                    // the name stays what it was: a span without the path is better than no span
                }
            } else if (oSource instanceof File) {
                try {
                    str = ((File) oSource).getCanonicalPath();
                } catch (Throwable e) {
                    // same
                }
            }

            String action = strAction != null ? strAction : "unknown";
            return Tracing.start("app", "internal", "image:" + action, "cfImage " + action + " on " + str);
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(@Advice.Enter @Nullable Object span, @Advice.Thrown @Nullable Throwable t) {
            if (span != null) {
                LuceeErrors.end(span, t);
            }
        }
    }
}
