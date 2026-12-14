package org.lucee.apm;

/**
 * Writes one trace header, in whatever carries the trace to the next hop: a map, an HTTP request, a cfhttp tag.
 * <p>
 * Neutral on purpose: the instrumentations don't know which agent runs them, see {@link Tracing}.
 * </p>
 */
public interface HeaderSetter {

    void set(String name, String value);
}
