package org.lucee.apm.otel;

import org.lucee.apm.LuceeMailSubmitInstrumentation;

public class OtelMailSubmitInstrumentation extends OtelInstrumentation {

    public OtelMailSubmitInstrumentation() {
        super(new LuceeMailSubmitInstrumentation());
    }
}
