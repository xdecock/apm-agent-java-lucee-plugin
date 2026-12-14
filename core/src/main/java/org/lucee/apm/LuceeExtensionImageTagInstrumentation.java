package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;

import static net.bytebuddy.matcher.ElementMatchers.named;

import java.util.Collection;
import java.util.Arrays;
import lucee.commons.io.res.Resource;
import java.io.File;

public class LuceeExtensionImageTagInstrumentation extends LuceeInstrumentation {
    //org.lucee.extension.image.tag.Image#doStartTag
    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return named("org.lucee.extension.image.tag.Image");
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
                @Advice.FieldValue(value="strAction") @Nullable String strAction,
                @Advice.FieldValue(value="oSource") @Nullable Object oSource,
                @Advice.FieldValue(value="base64") boolean base64) {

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
                    str = ((Resource)oSource).getCanonicalPath();
                } catch (Throwable e) {
                    // the name stays what it was: a span without the path is better than no span
                }
            } else if (oSource instanceof File) {
                try {
                    str = ((File)oSource).getCanonicalPath();
                } catch (Throwable e) {
                    // same
                }
            }
            
            String action = strAction != null ? strAction : "unknown";
            return Tracing.start("app", "internal", "image:" + action, "cfImage " + action + " on " + str);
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
