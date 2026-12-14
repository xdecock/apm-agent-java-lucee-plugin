package org.lucee.apm;

import javax.annotation.Nullable;
import java.net.URL;
import java.util.Map;

/**
 * The signatures of the tracing the instrumentations are written against, to compile them. No agent is here: every
 * jar that ships the instrumentations ships its own {@code Tracing} with these same methods, for its agent, and none
 * ships this one. the module tests ({@code ElasticModuleTest}, {@code OtelModuleTest}) check that each has them all.
 */
public final class Tracing {

    private Tracing() {
    }

    public static boolean isActive() {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static Object start(String type, String subtype, @Nullable String action, String name) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static Object startExit(String type, String subtype, @Nullable String action, String name) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static Object startHttp(String method, @Nullable URL url, @Nullable String rawUrl) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static void setDestination(Object handle, String type, String host, int port) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static void setHttpStatus(Object state, int statusCode) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static void close(Object state) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static void debug(String message, @Nullable Throwable t) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static void inject(Object handle, HeaderSetter setter) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static void injectCurrent(HeaderSetter setter) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static void setFailed(Object handle) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static void captureException(Object handle, Throwable t) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static void captureCurrentException(Throwable t) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    public static Object startTransaction(String name, String type, @Nullable Map<String, String> parent) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    /**
     * For a call that runs on a thread that the instrumented code started, when nothing is active there: makes the
     * trace of the thread that started it the active one, so that what the agent instruments in that call is part of
     * it. {@code null} when there is nothing to continue, or the agent has no need of it.
     */
    public static Object adopt() {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    /** Whether the handle comes from {@link #adopt}: it is released, not ended. */
    public static boolean isAdopted(Object handle) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    /** Ends what {@link #adopt} started. */
    public static void release(Object handle) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    /**
     * A number on what is being traced: the transaction (a label) or the span that is active (an attribute). Nothing
     * happens when nothing is active.
     */
    public static void annotate(String key, long value) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }

    /** Same, for a text. */
    public static void annotateText(String key, String value) {
        throw new UnsupportedOperationException("the Tracing of an agent is needed");
    }
}
