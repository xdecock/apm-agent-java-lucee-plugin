package org.lucee.apm;

import co.elastic.apm.api.HeaderInjector;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Adds a header to a {@code cfhttp} tag by creating a {@code cfhttpparam} of type header.
 * <p>
 * {@code lucee.runtime.tag.Http} and {@code HttpParamBean} are part of the Lucee core, which is not available at
 * compile time (it is only shipped inside the Lucee jar, as an OSGi bundle) and whose class loader differs from
 * the one of the loader API, so they are accessed reflectively using the class loader of the tag.
 * </p>
 */
public class LuceeHttpHeaderSetter implements HeaderInjector {

    private static final int PARAM_TYPE_HEADER = 4;

    private final Object httpTag;

    public LuceeHttpHeaderSetter(Object httpTag) {
        this.httpTag = httpTag;
    }

    @Override
    public void addHeader(String headerName, String headerValue) {
        try {
            ClassLoader cl = httpTag.getClass().getClassLoader();
            Class<?> beanClass = Class.forName("lucee.runtime.tag.HttpParamBean", true, cl);
            Constructor<?> constructor = beanClass.getConstructor();
            Object param = constructor.newInstance();
            beanClass.getMethod("setType", int.class).invoke(param, PARAM_TYPE_HEADER);
            beanClass.getMethod("setName", String.class).invoke(param, headerName);
            beanClass.getMethod("setValue", Object.class).invoke(param, headerValue);
            Method setParam = httpTag.getClass().getMethod("setParam", beanClass);
            setParam.invoke(httpTag, param);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to add header " + headerName + " to the cfhttp tag", e);
        }
    }
}
