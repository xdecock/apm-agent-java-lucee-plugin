// lucee.commons.net.http.httpclient.HTTPEngine4Impl#_invoke
package org.lucee.apm;

import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;

import java.net.URL;
import java.util.Arrays;
import java.util.Collection;
import javax.annotation.Nullable;
import lucee.commons.net.http.HTTPResponse;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;
import org.apache.http.client.methods.HttpUriRequest;

/**
 * Instruments the HTTP helper used by Lucee itself, as opposed to {@code <cfhttp>} (see {@link LuceeHttpInstrumentation}):
 * {@code http://} resources ({@code fileRead}, {@code fileExists}... on a URL), extension and Maven downloads...
 * They all end up in a single private static method that receives the {@code URL} and an Apache HttpClient 4
 * {@code HttpUriRequest}, so the span is an exit span for that call and the trace context is set as headers of the request.
 * <p>
 * Lucee moves this method around: {@code HTTPEngine4Impl._invoke} up to 5.x, {@code HTTPEngine4Impl.invoke} from 6.2
 * and {@code HTTPEngineBasic.invoke} (parent of {@code HTTPEngine}) from 8.0. Only one of them exists in a given
 * release, so a call is never reported twice. If it moves again the span silently disappears,
 * {@code LuceeVersionMatrixTest} is there to notice.
 * </p>
 */
public class LuceeHttpEngineInstrumentation extends LuceeInstrumentation {

    @Override
    public ElementMatcher<? super TypeDescription> getTypeMatcher() {
        // <= 7.x: HTTPEngine4Impl, 8.0+: HTTPEngineBasic (the parent of HTTPEngine)
        return named("lucee.commons.net.http.httpclient.HTTPEngine4Impl")
                .or(named("lucee.commons.net.http.HTTPEngineBasic"));
    }

    @Override
    public ElementMatcher<? super MethodDescription> getMethodMatcher() {
        // _invoke(URL, HttpUriRequest, ...) in 5.x, renamed invoke(...) from 6.2
        return named("_invoke")
                .or(named("invoke"))
                .and(takesArgument(0, URL.class))
                .and(takesArgument(1, hasSuperType(named("org.apache.http.client.methods.HttpUriRequest"))));
    }

    @Override
    public Collection<String> getInstrumentationGroupNames() {
        return Arrays.asList("lucee", "http-client", "lucee-cfhttp");
    }

    @Override
    public String getAdviceClassName() {
        return "org.lucee.apm.LuceeHttpEngineInstrumentation$CfHTTPEngineAdvice";
    }

    public static class CfHTTPEngineAdvice {

        @Advice.OnMethodEnter(suppress = Throwable.class, inline = false)
        public static @Nullable Object onBeforeExecute(
                @Advice.Argument(value = 0) @Nullable URL url,
                @Advice.Argument(value = 1) @Nullable HttpUriRequest request) {

            if (!Tracing.isActive()) {
                return null;
            }

            String method = (request != null) ? request.getMethod() : "UNKNOWN";
            Object span = Tracing.startHttp(method, url, null);
            if (span != null && request != null) {
                try {
                    Tracing.inject(span, new LuceeHttpEngineHeaderSetter(request));
                } catch (Throwable e) {
                    Tracing.debug(
                            "Failed to add the trace headers to the HTTP request, the trace stops at this request", e);
                }
            }
            return span;
        }

        @Advice.OnMethodExit(suppress = Throwable.class, onThrowable = Throwable.class, inline = false)
        public static void onAfterExecute(
                @Advice.Return @Nullable HTTPResponse response,
                @Advice.Enter @Nullable Object span,
                @Advice.Thrown @Nullable Throwable t) {
            if (span != null) {
                try {
                    if (t != null) {
                        LuceeErrors.markFailed(span, t);
                    }
                    // no response when the call failed
                    if (response != null) {
                        Tracing.setHttpStatus(span, response.getStatusCode());
                    }
                } finally {
                    Tracing.close(span);
                }
            }
        }
    }
}
