package org.lucee.apm;

import javax.annotation.Nullable;

/**
 * What the measuring instrumentations add up during a request, reported once when it ends: a span for each of
 * thousands of variable lookups would say less than their number and their total time.
 * <p>
 * One per thread, the thread that runs the request. It is public, with public members, because the advices that
 * call it may be copied into the instrumented classes.
 * </p>
 */
public final class RequestStats {

    private static final ThreadLocal<RequestStats> CURRENT = new ThreadLocal<RequestStats>();

    private long unscopedCount;
    private long unscopedNanos;

    private long pageLoads;
    private long pageLoadNanos;
    private long slowestPageNanos;
    @Nullable
    private String slowestPage;

    private RequestStats() {
    }

    private static RequestStats current() {
        RequestStats stats = CURRENT.get();
        if (stats == null) {
            stats = new RequestStats();
            CURRENT.set(stats);
        }
        return stats;
    }

    /** One lookup of the undefined scope, that took {@code nanos}. */
    public static void unscoped(long nanos) {
        RequestStats stats = current();
        stats.unscopedCount++;
        stats.unscopedNanos += nanos;
    }

    /** Whether a page load of {@code nanos} is the slowest of the request so far: then the page is worth naming. */
    public static boolean isSlowestPage(long nanos) {
        return nanos > current().slowestPageNanos;
    }

    /** One load of a page, that took {@code nanos}. {@code page} is only needed when {@link #isSlowestPage}. */
    public static void pageLoad(long nanos, @Nullable String page) {
        RequestStats stats = current();
        stats.pageLoads++;
        stats.pageLoadNanos += nanos;
        if (nanos > stats.slowestPageNanos) {
            stats.slowestPageNanos = nanos;
            stats.slowestPage = page;
        }
    }

    /**
     * Puts what was added up on the transaction or the span that is active, and starts over: the thread is the
     * next request's.
     */
    public static void flush() {
        if (Guards.inInternalRequest()) {
            // the page context of an internalRequest(): its lookups and loads are part of the request that makes it
            return;
        }
        RequestStats stats = CURRENT.get();
        if (stats == null) {
            return;
        }
        CURRENT.remove();
        if (!Tracing.isActive()) {
            return;
        }
        if (stats.unscopedCount > 0) {
            Tracing.annotate("lucee.unscoped.lookups", stats.unscopedCount);
            Tracing.annotate("lucee.unscoped.total_us", stats.unscopedNanos / 1000L);
        }
        if (stats.pageLoads > 0) {
            Tracing.annotate("lucee.page_load.count", stats.pageLoads);
            Tracing.annotate("lucee.page_load.total_us", stats.pageLoadNanos / 1000L);
            Tracing.annotate("lucee.page_load.slowest_us", stats.slowestPageNanos / 1000L);
            if (stats.slowestPage != null) {
                Tracing.annotateText("lucee.page_load.slowest", stats.slowestPage);
            }
        }
    }
}
