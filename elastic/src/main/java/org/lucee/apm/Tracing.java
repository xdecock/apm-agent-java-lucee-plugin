package org.lucee.apm;

import co.elastic.apm.api.ElasticApm;
import co.elastic.apm.api.HeaderExtractor;
import co.elastic.apm.api.HeaderInjector;
import co.elastic.apm.api.Outcome;
import co.elastic.apm.api.Scope;
import co.elastic.apm.api.Span;
import co.elastic.apm.api.Transaction;

import co.elastic.apm.agent.sdk.logging.Logger;
import co.elastic.apm.agent.sdk.logging.LoggerFactory;

import javax.annotation.Nullable;
import java.net.URL;
import java.util.Map;

/**
 * What the instrumentations know of the tracing: the one place that talks to the agent, here the public API of the
 * Elastic agent.
 * <p>
 * The instrumentations only see this class and {@link HeaderSetter}, never an agent type, so that the same advices can run on
 * another agent by shipping another {@code Tracing} with the same methods.
 * </p>
 * <p>
 * What an enter advice hands to the exit advice is a handle, an opaque {@code Object}: the advices of an
 * instrumentation can't share anything but what they return. Here it is an {@code Object[]{span, scope}}, the scope has
 * to be closed in the exit. A {@code null} handle means that nothing was started.
 * </p>
 */
public final class Tracing {

    private static final Logger logger = LoggerFactory.getLogger(Tracing.class);

    private Tracing() {
    }

    /**
     * Whether a transaction or a span is active: the API returns a noop span, with no id, when none is.
     */
    public static boolean isActive() {
        return !ElasticApm.currentSpan().getId().isEmpty();
    }

    /**
     * A child of the active span or transaction, which is made the active one. {@code null} when nothing is active.
     */
    @Nullable
    public static Object start(String type, String subtype, @Nullable String action, String name) {
        Span parent = ElasticApm.currentSpan();
        if (parent.getId().isEmpty()) {
            return null;
        }
        return activate(parent.startSpan(type, subtype, action), name);
    }

    /**
     * Same, for a call to another service: an exit span has no children.
     */
    @Nullable
    public static Object startExit(String type, String subtype, @Nullable String action, String name) {
        Span parent = ElasticApm.currentSpan();
        if (parent.getId().isEmpty()) {
            return null;
        }
        return activate(parent.startExitSpan(type, subtype, action), name);
    }

    /**
     * An exit span for a call to an HTTP server, with its destination.
     * {@code null} when nothing is active or the call is already inside an exit span.
     */
    @Nullable
    public static Object startHttp(String method, @Nullable URL url, @Nullable String rawUrl) {
        String host = url != null ? url.getHost() : null;
        int port = -1;
        if (url != null) {
            port = url.getPort() > 0 ? url.getPort() : url.getDefaultPort();
        }
        String name = method + (host != null && !host.isEmpty() ? " " + host : rawUrl != null ? " (unparseable URL)" : "");
        Object state = startExit("external", "http", null, name);
        if (state != null && host != null && !host.isEmpty()) {
            setDestination(state, "http", host, port);
        }
        if (state != null && url != null) {
            // the public API has no http context: the url is a label, labels.http_url
            span(state).setLabel("http_url", sanitized(url));
        }
        return state;
    }

    /**
     * Where the exit span goes, which is what the dependencies are made of: the type of service, the host and the port
     * ({@code <= 0} when unknown).
     */
    public static void setDestination(Object handle, String type, String host, int port) {
        Span span = span(handle);
        span.setDestinationAddress(host, port > 0 ? port : 0);
        span.setServiceTarget(type, port > 0 ? host + ":" + port : host);
    }

    /**
     * The status code of the response, as the label labels.http_status_code, and the outcome the agent gives to HTTP calls.
     */
    public static void setHttpStatus(Object state, int statusCode) {
        Span span = span(state);
        // a string: servers before 7.x do not take numeric labels
        span.setLabel("http_status_code", Integer.toString(statusCode));
        span.setOutcome(statusCode >= 400 ? Outcome.FAILURE : Outcome.SUCCESS);
    }

    /**
     * The url without credentials, query and fragment: they may hold secrets, and the path is what tells the calls apart.
     */
    static String sanitized(URL url) {
        StringBuilder sb = new StringBuilder(url.getProtocol()).append("://").append(url.getHost());
        if (url.getPort() > 0) {
            sb.append(':').append(url.getPort());
        }
        return sb.append(url.getPath()).toString();
    }

    @Nullable
    private static Object[] activate(Span span, String name) {
        if (span.getId().isEmpty()) {
            // noop: the span limit is reached, or an exit span is active
            return null;
        }
        span.setName(name);
        return new Object[]{span, span.activate()};
    }

    static Span span(Object state) {
        return (Span) ((Object[]) state)[0];
    }

    public static void close(Object state) {
        Object[] s = (Object[]) state;
        try {
            ((Scope) s[1]).close();
        } finally {
            ((Span) s[0]).end();
        }
    }

    /**
     * A diagnostic of the instrumentation itself, for the log of the agent at debug level.
     */
    public static void debug(String message, @Nullable Throwable t) {
        logger.debug(message, t);
    }

    /**
     * Writes the headers that continue the trace from this span.
     */
    public static void inject(Object handle, HeaderSetter setter) {
        span(handle).injectTraceHeaders(injector(setter));
    }

    /**
     * Same for the active span or transaction.
     */
    public static void injectCurrent(HeaderSetter setter) {
        ElasticApm.currentSpan().injectTraceHeaders(injector(setter));
    }

    /**
     * The outcome of the span is a failure, the error itself is reported elsewhere.
     */
    public static void setFailed(Object handle) {
        span(handle).setOutcome(Outcome.FAILURE);
    }

    /**
     * Reports the error with this span or transaction.
     */
    public static void captureException(Object handle, Throwable t) {
        span(handle).captureException(t);
    }

    /**
     * Reports the error with the active span or transaction.
     */
    public static void captureCurrentException(Throwable t) {
        ElasticApm.currentSpan().captureException(t);
    }

    /**
     * A transaction of the Lucee framework, made the active one. It continues the trace of {@code parent}, the headers
     * of a span saved with {@link #inject}, or is a new trace without.
     */
    public static Object startTransaction(String name, String type, @Nullable Map<String, String> parent) {
        Transaction transaction = parent != null
            ? ElasticApm.startTransactionWithRemoteParent(new HeaderExtractor() {
                @Nullable
                @Override
                public String getFirstHeader(String headerName) {
                    return parent.get(headerName);
                }
            })
            : ElasticApm.startTransaction();
        transaction.setName(name);
        transaction.setType(type);
        transaction.setFrameworkName("Lucee");
        return new Object[]{transaction, transaction.activate()};
    }

    private static HeaderInjector injector(HeaderSetter setter) {
        return new HeaderInjector() {
            @Override
            public void addHeader(String headerName, String headerValue) {
                setter.set(headerName, headerValue);
            }
        };
    }

    /**
     * For a call that runs on a thread that the instrumented code started, when nothing is active there: makes the
     * trace of the thread that started it the active one, so that what the agent instruments in that call is part of
     * it. {@code null} when there is nothing to continue, or the agent has no need of it.
     */
    @Nullable
    public static Object adopt() {
        // the Elastic agent doesn't instrument that call: the headers of the tag carry the trace
        return null;
    }

    /** Whether the handle comes from {@link #adopt}: it is released, not ended. */
    public static boolean isAdopted(Object handle) {
        return false;
    }

    /** Ends what {@link #adopt} started. */
    public static void release(Object handle) {
        // nothing was adopted
    }

    /**
     * A number on what is being traced: the transaction (a label) or the span that is active (an attribute). Nothing
     * happens when nothing is active.
     */
    public static void annotate(String key, long value) {
        // the labels of the agent have no '.' in their names
        ElasticApm.currentTransaction().setLabel(key.replace('.', '_'), value);
    }

    /** Same, for a text. */
    public static void annotateText(String key, String value) {
        ElasticApm.currentTransaction().setLabel(key.replace('.', '_'), value);
    }
}
