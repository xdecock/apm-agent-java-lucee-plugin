package org.lucee.apm;

import javax.annotation.Nullable;

/**
 * What the {@code cfimage} advice puts in the name of a span of the source of an image.
 */
public final class LuceeSources {

    private LuceeSources() {
    }

    /**
     * The source as a name for a span: a URL keeps its scheme, host, port and path, not the credentials, the query
     * (signatures and tokens) and the fragment; a path or anything else is left as it is.
     */
    public static String describe(@Nullable String source) {
        if (source == null) {
            return "Unknown Image";
        }
        int scheme = source.indexOf("://");
        if (scheme <= 0) {
            return source;
        }
        for (int i = 0; i < scheme; i++) {
            char c = source.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '+' && c != '.' && c != '-') {
                // not a scheme: a path that happens to hold "://"
                return source;
            }
        }
        int end = source.length();
        for (int i = scheme + 3; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '?' || c == '#') {
                end = i;
                break;
            }
        }
        String url = source.substring(0, end);
        int authorityEnd = url.indexOf('/', scheme + 3);
        if (authorityEnd < 0) {
            authorityEnd = url.length();
        }
        int userInfo = url.lastIndexOf('@', authorityEnd - 1);
        if (userInfo > scheme + 2) {
            url = url.substring(0, scheme + 3) + url.substring(userInfo + 1);
        }
        return url;
    }
}
