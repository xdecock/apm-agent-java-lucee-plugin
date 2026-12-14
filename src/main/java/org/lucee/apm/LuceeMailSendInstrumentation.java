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
 * The SMTP conversation of a mail: the span of {@code SMTPClient#_send}, which connects to the server and delivers the
 * message. It is a child of the request when the mail is sent synchronously ({@code spoolenable="false"}), and of the
 * spooler transaction otherwise, see {@link LuceeMailSpoolerInstrumentation}.
 * <p>
 * The class is {@code lucee.runtime.net.smtp.SMTPClient} up to Lucee 7.0 and
 * {@code org.lucee.extension.mail.smtp.SMTPClient} (Mail extension) from 7.1.
 * </p>
 */
public class LuceeMailSendInstrumentation extends LuceeBaseInstrumentation {

    static final String CORE_SPOOLER_TASK = "lucee.runtime.spooler.mail.MailSpoolerTask";
    static final String EXTENSION_SPOOLER_TASK = "org.lucee.extension.mail.spooler.MailSpoolerTask";

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        return namedOneOf("lucee.runtime.net.smtp.SMTPClient", "org.lucee.extension.mail.smtp.SMTPClient");
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        // _send(ConfigWeb, Server[])
        return named("_send").and(takesArguments(2));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "mail");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeMailSendInstrumentation$MailSendAdvice";
    }

    public static class MailSendAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static Object onBeforeSend(@Advice.This Object client,
                                          @Advice.Argument(1) @Nullable Object servers) {
            if (!Spans.isActive()) {
                return null;
            }
            Object[] server = LuceeMailContext.destination(client, servers);
            // an exit span needs its destination: without the server it is a plain span
            Object[] span = server != null
                ? Spans.startExit("app", "mailer", "send", "SMTP send")
                : Spans.start("app", "mailer", "send", "SMTP send");
            if (span != null && server != null) {
                String host = (String) server[0];
                int port = (Integer) server[1];
                Spans.span(span).setDestinationAddress(host, port);
                Spans.span(span).setServiceTarget("smtp", host + ":" + port);
            }
            return span;
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterSend(@Advice.Enter @Nullable Object span,
                                       @Advice.Thrown @Nullable Throwable t) {
            if (span != null) {
                // a failure here reaches the request (synchronous mail) or the spooler transaction, which report it
                LuceeErrors.end(span, t);
            }
        }
    }
}
