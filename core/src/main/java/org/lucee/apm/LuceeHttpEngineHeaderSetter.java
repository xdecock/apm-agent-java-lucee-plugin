package org.lucee.apm;


import org.apache.http.client.methods.HttpUriRequest;

@SuppressWarnings("unused")
public class LuceeHttpEngineHeaderSetter implements HeaderSetter {

    private final HttpUriRequest request;

    public LuceeHttpEngineHeaderSetter(HttpUriRequest request) {
        this.request = request;
    }

    @Override
    public void set(String headerName, String headerValue) {
        request.setHeader(headerName, headerValue);
    }
}
