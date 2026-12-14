package org.lucee.apm;

import co.elastic.apm.api.ElasticApm;
import co.elastic.apm.api.Outcome;
import co.elastic.apm.api.Scope;
import co.elastic.apm.api.Span;

import javax.annotation.Nullable;
import java.net.URL;

/**
 * Starts and ends the spans of the instrumentations with the public API of the agent.
 * <p>
 * The state an enter advice hands to the exit advice is an {@code Object[]{span, scope}}: the advices of an
 * instrumentation can't share anything but what they return, and the scope has to be closed in the exit.
 * </p>
 */
final class Spans {

    private Spans() {
    }

    /**
     * Whether a transaction or a span is active: the API returns a noop span, with no id, when none is.
     */
    static boolean isActive() {
        return !ElasticApm.currentSpan().getId().isEmpty();
    }

    /**
     * A child of the active span or transaction, which is made the active one. {@code null} when nothing is active.
     */
    @Nullable
    static Object[] start(String type, String subtype, @Nullable String action, String name) {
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
    static Object[] startExit(String type, String subtype, @Nullable String action, String name) {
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
    static Object[] startHttp(String method, @Nullable URL url, @Nullable String rawUrl) {
        String host = url != null ? url.getHost() : null;
        int port = -1;
        if (url != null) {
            port = url.getPort() > 0 ? url.getPort() : url.getDefaultPort();
        }
        String name = method + (host != null && !host.isEmpty() ? " " + host : rawUrl != null ? " " + rawUrl : "");
        Object[] state = startExit("external", "http", null, name);
        if (state != null && host != null && !host.isEmpty()) {
            Span span = span(state);
            String target = port > 0 ? host + ":" + port : host;
            span.setDestinationAddress(host, port > 0 ? port : 0);
            span.setServiceTarget("http", target);
        }
        if (state != null && url != null) {
            // the public API has no http context: the url is a label, labels.http_url
            span(state).setLabel("http_url", sanitized(url));
        }
        return state;
    }

    /**
     * The status code of the response, as the label labels.http_status_code, and the outcome the agent gives to HTTP calls.
     */
    static void setHttpStatus(Object state, int statusCode) {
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

    static void close(Object state) {
        Object[] s = (Object[]) state;
        try {
            ((Scope) s[1]).close();
        } finally {
            ((Span) s[0]).end();
        }
    }
}
