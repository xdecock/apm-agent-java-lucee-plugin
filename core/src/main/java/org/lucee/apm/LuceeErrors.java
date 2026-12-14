package org.lucee.apm;

import java.lang.reflect.Method;
import javax.annotation.Nullable;

/**
 * What Lucee throws, and what is worth reporting as an error.
 * <p>
 * {@code cfabort}, {@code cflocation}, {@code cfcontent}... end a request by throwing {@code lucee.runtime.exp.Abort}.
 * That is control flow, Lucee itself ignores it ({@code Abort.isSilentAbort}), and so do we.
 * A request timeout is also an {@code Abort}, but it is a real error.
 * </p>
 * <p>
 * An exception is reported once, where Lucee gives up on the request ({@link LuceeErrorInstrumentation}).
 * An exception passing through one of our spans only marks the span as failed: it may well be caught by a
 * {@code try/catch} in the CFML code, and when it is not it is reported at the end of the request anyway.
 * </p>
 */
public final class LuceeErrors {

    private static final String ABORT = "lucee.runtime.exp.Abort";
    private static final String REQUEST_TIMEOUT = "lucee.runtime.exp.RequestTimeoutException";

    private LuceeErrors() {}

    /**
     * Lucee wraps exceptions raised while calling an {@code Application.cfc} event, and boxes them when they have to cross
     * code that doesn't declare them. The wrapper's stack trace points at Lucee, the wrapped one at the CFML code.
     */
    public static Throwable unwrap(Throwable t) {
        for (int i = 0; i < 5 && t != null; i++) {
            String name = t.getClass().getName();
            if (!name.endsWith("ModernAppListenerException") && !name.endsWith("PageExceptionBox")) {
                break;
            }
            Throwable inner = null;
            try {
                Method m = t.getClass().getMethod("getPageException");
                inner = (Throwable) m.invoke(t);
            } catch (Throwable e) {
                // keep what we have: the error is reported wrapped, a Lucee change is the likely cause
                Tracing.debug(
                        "Failed to unwrap the Lucee exception " + t.getClass().getName(), e);
            }
            if (inner == null || inner == t) {
                break;
            }
            t = inner;
        }
        return t;
    }

    /**
     * Same decision as {@code Abort.isSilentAbort}, without the dependency on a Lucee core class.
     */
    public static boolean isSilentAbort(@Nullable Throwable t) {
        t = unwrap(t);
        boolean abort = false;
        for (Class<?> c = t == null ? null : t.getClass(); c != null; c = c.getSuperclass()) {
            String name = c.getName();
            if (name.equals(REQUEST_TIMEOUT)) {
                return false;
            }
            abort |= name.equals(ABORT);
        }
        return abort;
    }

    /**
     * Exception to report for something thrown through one of our spans: nothing for control flow.
     */
    @Nullable
    public static Throwable reportable(@Nullable Throwable t) {
        return t == null || isSilentAbort(t) ? null : unwrap(t);
    }

    /**
     * The span failed, the error itself is reported at the end of the request if nobody handles it.
     */
    public static void markFailed(Object span, @Nullable Throwable t) {
        if (reportable(t) != null) {
            Tracing.setFailed(span);
        }
    }

    /**
     * Ends the span started by {@link Tracing#start}, for which the failure itself is not reported as an error.
     */
    public static void end(@Nullable Object state, @Nullable Throwable t) {
        if (state == null) {
            return;
        }
        try {
            markFailed(state, t);
        } finally {
            Tracing.close(state);
        }
    }

    /**
     * A file that is not there is an answer, not a failure: Lucee looks for the compiled class of a template before
     * compiling it, and checks that a file exists by opening it.
     */
    public static boolean isNotFound(@Nullable Throwable t) {
        return t instanceof java.io.FileNotFoundException || t instanceof java.nio.file.NoSuchFileException;
    }

    /**
     * Lucee's own files, not the application's: the compiled classes of the templates ({@code cfclasses}), and what
     * Lucee keeps in the context of the server ({@code lucee-server/context}): the admin and its compilation (Lucee 6
     * compiles the whole admin into {@code temp/compress} the first time an error page needs it, hundreds of file
     * operations in the request that happened to trigger it), the extensions, the deployments.
     */
    public static boolean isInternalPath(@Nullable String path) {
        if (path == null) {
            return false;
        }
        String normalized = path.indexOf('\\') >= 0 ? path.replace('\\', '/') : path;
        return normalized.contains("/cfclasses/") || normalized.contains("/lucee-server/context/");
    }
}
