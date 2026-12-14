package org.lucee.apm;

import javax.annotation.Nullable;

/**
 * What the {@code JavaObject} advice needs: the class of a Java object created by CFML.
 */
public final class LuceeJavaObjects {

    private LuceeJavaObjects() {}

    /**
     * The name of the class {@code lucee.runtime.java.JavaObject} stands for, a core class that is only reachable by
     * reflection.
     */
    public static String className(@Nullable Object javaObject) {
        try {
            return javaObject == null
                    ? "unknown"
                    : String.valueOf(javaObject.getClass().getMethod("getClazz").invoke(javaObject));
        } catch (Exception e) {
            return "unknown";
        }
    }
}
