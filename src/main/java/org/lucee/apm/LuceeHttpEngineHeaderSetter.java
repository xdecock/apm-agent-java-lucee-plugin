package org.lucee.apm;

import co.elastic.apm.api.HeaderInjector;

import org.apache.http.client.methods.HttpUriRequest;

@SuppressWarnings("unused")
public class LuceeHttpEngineHeaderSetter implements HeaderInjector {

    private final HttpUriRequest request;

    public LuceeHttpEngineHeaderSetter(HttpUriRequest request) {
        this.request = request;
    }

    @Override
    public void addHeader(String headerName, String headerValue) {
        request.setHeader(headerName, headerValue);
    }
}
