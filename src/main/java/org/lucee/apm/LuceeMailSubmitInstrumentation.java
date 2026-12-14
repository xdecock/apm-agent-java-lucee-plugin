package org.lucee.apm;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

/**
 * The submission of a mail: {@code <cfmail>} ({@code Mail#doEndTag}), the part of the work that is done in the request.
 * With the spooler enabled (the default) it only queues the mail, and the delivery is traced separately, as a
 * transaction linked to this span, see {@link LuceeMailQueueInstrumentation}, {@link LuceeMailSpoolerInstrumentation}
 * and {@link LuceeMailSendInstrumentation}.
 * <p>
 * The tag is {@code lucee.runtime.tag.Mail} up to Lucee 7.0 and {@code org.lucee.extension.mail.tag.Mail}
 * (Mail extension) from 7.1. Nothing about the mail itself is reported.
 * </p>
 */
public class LuceeMailSubmitInstrumentation extends LuceeBaseInstrumentation {

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return namedOneOf("lucee.runtime.tag.Mail", "org.lucee.extension.mail.tag.Mail");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        return named("doEndTag").and(takesArguments(0));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "mail");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeMailSubmitInstrumentation$MailSubmitAdvice";
    }

    public static class MailSubmitAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeSubmit() {
            if (!Tracing.isActive()) {
                return null;
            }
            return Tracing.start("app", "mailer", "submit", "cfmail");
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterSubmit(@Advice.Enter @Nullable Object span,
                                         @Advice.Thrown @Nullable Throwable t) {
            if (span != null) {
                LuceeErrors.end(span, t);
            }
        }
    }
}
