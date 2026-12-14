package org.lucee.apm;

/**
 * Re-entrancy guards of the advices. They are here and not in the advice classes because an advice may be copied into
 * the instrumented class, where it can't hold state of its own.
 */
public final class Guards {

    /** Set while {@code Duplicate} runs, the nested calls of a deep copy are not spans. */
    public static final ThreadLocal<Boolean> DUPLICATING = new ThreadLocal<Boolean>();

    /** Set while a spreadsheet is written, one span for one export. */
    public static final ThreadLocal<Boolean> WRITING = new ThreadLocal<Boolean>();

    /** Set while an operation of a resource runs: {@code copyTo} calls {@code exists}, {@code listResources} calls {@code list}... one span. */
    public static final ThreadLocal<Boolean> IN_RESOURCE = new ThreadLocal<Boolean>();

    /** Set while a page is loaded, {@code loadPage} calls {@code loadPageThrowTemplateException}: one span. */
    public static final ThreadLocal<Boolean> LOADING_PAGE = new ThreadLocal<Boolean>();

    /** Set while a lookup of the undefined scope runs, the lookups call each other: one span for the outer one. */
    public static final ThreadLocal<Boolean> UNSCOPED = new ThreadLocal<Boolean>();

    /** How many {@code internalRequest} are being made by this thread: their page contexts are released inside the request. */
    private static final ThreadLocal<int[]> INTERNAL_REQUESTS = new ThreadLocal<int[]>();

    public static void enterInternalRequest() {
        int[] depth = INTERNAL_REQUESTS.get();
        if (depth == null) {
            depth = new int[1];
            INTERNAL_REQUESTS.set(depth);
        }
        depth[0]++;
    }

    public static void exitInternalRequest() {
        int[] depth = INTERNAL_REQUESTS.get();
        if (depth != null && --depth[0] <= 0) {
            INTERNAL_REQUESTS.remove();
        }
    }

    /** Whether the thread is inside an {@code internalRequest}: the page context that is released is not the request's. */
    public static boolean inInternalRequest() {
        return INTERNAL_REQUESTS.get() != null;
    }

    private Guards() {}
}
