package org.lucee.apm;

/**
 * The HTTP method of a {@code cfhttp} tag, from the constant of the tag.
 */
public final class LuceeHttpMethods {

    private LuceeHttpMethods() {
    }

    /**
     * The name of the method, {@code UNKNOWN} for a constant that is not one of the tag.
     */
        public static String name(short methodId) {
                switch (methodId) {
                case 0: /* METHOD_GET */
                    return "GET";

                case 1: /* METHOD_POST */
                    return "POST";

                case 2: /* METHOD_HEAD */
                    return "HEAD";

                case 3: /* METHOD_PUT */
                    return "PUT";

                case 4: /* METHOD_DELETE */
                    return "DELETE";

                case 5: /* METHOD_OPTIONS */
                    return "OPTIONS";

                case 6: /* METHOD_TRACE */
                    return "TRACE";

                case 7: /* METHOD_PATCH */
                    return "PATCH";
            }
            return "UNKNOWN";
        }
}
