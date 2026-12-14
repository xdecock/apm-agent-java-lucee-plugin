package org.lucee.apm;

import co.elastic.apm.api.HeaderExtractor;
import co.elastic.apm.api.HeaderInjector;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * The trace headers of a span, kept in a map to continue the trace later, in another place or another thread.
 */
final class Headers {

    private Headers() {
    }

    static HeaderInjector injectorOf(final Map<String, String> headers) {
        return new HeaderInjector() {
            @Override
            public void addHeader(String headerName, String headerValue) {
                headers.put(headerName, headerValue);
            }
        };
    }

    static HeaderExtractor extractorOf(final Map<String, String> headers) {
        return new HeaderExtractor() {
            @Nullable
            @Override
            public String getFirstHeader(String headerName) {
                return headers.get(headerName);
            }
        };
    }
}
