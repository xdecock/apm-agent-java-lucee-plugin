package org.lucee.apm;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.context.propagation.TextMapSetter;
import java.net.URL;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.annotation.Nullable;

/**
 * What the instrumentations know of the tracing, for the OpenTelemetry API: any OpenTelemetry SDK or agent receives the spans.
 * <p>
 * OpenTelemetry has no span type, subtype and action: the instrumentations give them as the attributes
 * {@code lucee.span.type}, {@code lucee.span.subtype} and {@code lucee.span.action}. Calls to another service
 * are client spans, the rest internal spans. Same methods as the {@code Tracing} the core is compiled against, see
 * {@code OtelModuleTest}.
 * </p>
 * <p>
 * The handle an enter advice hands to the exit advice is a {@link Handle}. This class is copied next to the
 * instrumented classes, whatever class loader they have, and only refers to the API of OpenTelemetry, which the agent
 * makes visible to them.
 * </p>
 */
public final class Tracing {

    private static final Logger logger = Logger.getLogger("org.lucee.apm");
    private static final String SCOPE = "org.lucee.apm";

    private static final AttributeKey<String> TYPE = AttributeKey.stringKey("lucee.span.type");
    private static final AttributeKey<String> SUBTYPE = AttributeKey.stringKey("lucee.span.subtype");
    private static final AttributeKey<String> ACTION = AttributeKey.stringKey("lucee.span.action");

    private Tracing() {}

    /** Set while a call to an HTTP server has its span: the calls inside are the same call. */
    private static final ThreadLocal<Boolean> IN_HTTP = new ThreadLocal<Boolean>();

    /**
     * The context of the call to an HTTP server, for the threads that the call starts: {@code cfhttp} makes the request on a
     * thread of its own, which inherits it.
     */
    private static final InheritableThreadLocal<Context> HTTP_CONTEXT = new InheritableThreadLocal<Context>();

    /** A started span and the scope that made it the current one. */
    public static final class Handle {
        final Span span;
        final Scope scope;
        final boolean http;
        final boolean adopted;

        Handle(Span span, Scope scope, boolean http, boolean adopted) {
            this.span = span;
            this.scope = scope;
            this.http = http;
            this.adopted = adopted;
        }
    }

    private static Tracer tracer() {
        return GlobalOpenTelemetry.getTracer(SCOPE);
    }

    public static boolean isActive() {
        return Span.current().getSpanContext().isValid();
    }

    @Nullable
    public static Object start(String type, String subtype, @Nullable String action, String name) {
        return startSpan(SpanKind.INTERNAL, type, subtype, action, name);
    }

    @Nullable
    public static Object startExit(String type, String subtype, @Nullable String action, String name) {
        return startSpan(SpanKind.CLIENT, type, subtype, action, name);
    }

    /**
     * Same as the Elastic agent: a call to an HTTP server, with its destination. The status code and the url follow the
     * semantic conventions of HTTP clients.
     */
    @Nullable
    public static Object startHttp(String method, @Nullable URL url, @Nullable String rawUrl) {
        if (IN_HTTP.get() != null) {
            // the span of the call that is being made: same as an exit span, which has no children
            return null;
        }
        String host = url != null ? url.getHost() : null;
        String name =
                method + (host != null && !host.isEmpty() ? " " + host : rawUrl != null ? " (unparseable URL)" : "");
        Handle handle = (Handle) startSpan(SpanKind.CLIENT, "external", "http", null, name);
        if (handle != null) {
            Span span = handle.span;
            try {
                span.setAttribute("http.request.method", method);
                if (host != null && !host.isEmpty()) {
                    setDestination(handle, "http", host, url.getPort() > 0 ? url.getPort() : url.getDefaultPort());
                }
                if (url != null) {
                    span.setAttribute("url.full", sanitized(url));
                }
            } catch (Throwable t) {
                // the exit advice is not called when the enter advice fails: the span would stay current for good
                handle.scope.close();
                span.end();
                throw t;
            }
            // last, nothing can fail between these and the return
            handle = new Handle(handle.span, handle.scope, true, false);
            IN_HTTP.set(Boolean.TRUE);
            HTTP_CONTEXT.set(Context.current());
        }
        return handle;
    }

    public static void setDestination(Object handle, String type, String host, int port) {
        Span span = ((Handle) handle).span;
        span.setAttribute("server.address", host);
        if (port > 0) {
            span.setAttribute("server.port", (long) port);
        }
        span.setAttribute("peer.service", port > 0 ? host + ":" + port : host);
        span.setAttribute("lucee.destination.type", type);
    }

    public static void setHttpStatus(Object handle, int statusCode) {
        Span span = ((Handle) handle).span;
        span.setAttribute("http.response.status_code", (long) statusCode);
        if (statusCode >= 400) {
            span.setAttribute("error.type", Integer.toString(statusCode));
            span.setStatus(StatusCode.ERROR);
        }
    }

    public static void close(Object handle) {
        Handle h = (Handle) handle;
        try {
            h.scope.close();
        } finally {
            if (h.http) {
                IN_HTTP.remove();
                HTTP_CONTEXT.remove();
            }
            h.span.end();
        }
    }

    @Nullable
    public static Object adopt() {
        Context context = HTTP_CONTEXT.get();
        if (context == null || isActive()) {
            return null;
        }
        return new Handle(Span.fromContext(context), context.makeCurrent(), false, true);
    }

    public static void release(Object handle) {
        ((Handle) handle).scope.close();
    }

    /** How many failures were logged as warnings: the first ones are seen by default, the rest only when asked for. */
    private static final java.util.concurrent.atomic.AtomicInteger WARNED =
            new java.util.concurrent.atomic.AtomicInteger();

    private static final int WARNINGS = 10;

    /**
     * A failure of the instrumentation that is swallowed, so that it never breaks the application. The first ones are
     * warnings: they are the sign of something that does not work (a Lucee version that is not supported), and the
     * default configuration of the logging hides the finer levels. The logger is {@code org.lucee.apm}.
     */
    public static void debug(String message, @Nullable Throwable t) {
        Level level = WARNED.get() < WARNINGS && WARNED.getAndIncrement() < WARNINGS ? Level.WARNING : Level.FINE;
        logger.log(level, message, t);
    }

    public static void inject(Object handle, HeaderSetter setter) {
        inject(Context.current().with(((Handle) handle).span), setter);
    }

    public static void injectCurrent(HeaderSetter setter) {
        inject(Context.current(), setter);
    }

    public static void setFailed(Object handle) {
        ((Handle) handle).span.setStatus(StatusCode.ERROR);
    }

    public static void captureException(Object handle, Throwable t) {
        ((Handle) handle).span.recordException(t);
    }

    public static void captureCurrentException(Throwable t) {
        Span.current().recordException(t);
    }

    /**
     * A span that stands for a unit of work of its own, made the current one. It continues the trace of {@code parent},
     * the headers of a span saved with {@link #inject}, or starts a new trace without.
     */
    public static Object startTransaction(String name, String type, @Nullable Map<String, String> parent) {
        SpanBuilder builder = tracer().spanBuilder(name)
                .setSpanKind(SpanKind.INTERNAL)
                .setAttribute(TYPE, type)
                .setAttribute("lucee.framework", "Lucee");
        if (parent != null) {
            Context context = GlobalOpenTelemetry.getPropagators()
                    .getTextMapPropagator()
                    .extract(Context.root(), parent, MapGetter.INSTANCE);
            builder.setParent(context);
        } else {
            builder.setNoParent();
        }
        Span span = builder.startSpan();
        return new Handle(span, span.makeCurrent(), false, false);
    }

    @Nullable
    private static Object startSpan(SpanKind kind, String type, String subtype, @Nullable String action, String name) {
        if (!isActive()) {
            return null;
        }
        SpanBuilder builder = tracer().spanBuilder(name)
                .setSpanKind(kind)
                .setAttribute(TYPE, type)
                .setAttribute(SUBTYPE, subtype);
        if (action != null) {
            builder.setAttribute(ACTION, action);
        }
        Span span = builder.startSpan();
        return new Handle(span, span.makeCurrent(), false, false);
    }

    private static void inject(Context context, final HeaderSetter setter) {
        GlobalOpenTelemetry.getPropagators()
                .getTextMapPropagator()
                .inject(context, setter, HeaderSetterAdapter.INSTANCE);
    }

    /** The url without credentials, query and fragment: they may hold secrets. */
    static String sanitized(URL url) {
        StringBuilder sb = new StringBuilder(url.getProtocol()).append("://").append(url.getHost());
        if (url.getPort() > 0) {
            sb.append(':').append(url.getPort());
        }
        return sb.append(url.getPath()).toString();
    }

    private static final class HeaderSetterAdapter implements TextMapSetter<HeaderSetter> {
        static final HeaderSetterAdapter INSTANCE = new HeaderSetterAdapter();

        @Override
        public void set(@Nullable HeaderSetter carrier, String key, String value) {
            if (carrier != null) {
                carrier.set(key, value);
            }
        }
    }

    private static final class MapGetter implements TextMapGetter<Map<String, String>> {
        static final MapGetter INSTANCE = new MapGetter();

        @Override
        public Iterable<String> keys(Map<String, String> carrier) {
            return carrier.keySet();
        }

        @Nullable
        @Override
        public String get(@Nullable Map<String, String> carrier, String key) {
            return carrier == null ? null : carrier.get(key);
        }
    }

    /**
     * A number on what is being traced: the transaction (a label) or the span that is active (an attribute). Nothing
     * happens when nothing is active.
     */
    public static void annotate(String key, long value) {
        Span.current().setAttribute(key, value);
    }

    /** Same, for a text. */
    public static void annotateText(String key, String value) {
        Span.current().setAttribute(key, value);
    }
}
