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

    /** Set while a page is loaded, {@code loadPage} calls {@code loadPageThrowTemplateException}: one span. */
    public static final ThreadLocal<Boolean> LOADING_PAGE = new ThreadLocal<Boolean>();

    /** Set while a lookup of the undefined scope runs, the lookups call each other: one span for the outer one. */
    public static final ThreadLocal<Boolean> UNSCOPED = new ThreadLocal<Boolean>();

    private Guards() {
    }
}
