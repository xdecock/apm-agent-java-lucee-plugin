package org.lucee.apm.otel;

import org.lucee.apm.LuceeInternalRequestInstrumentation;

public class OtelInternalRequestInstrumentation extends OtelInstrumentation {

    public OtelInternalRequestInstrumentation() {
        super(new LuceeInternalRequestInstrumentation());
    }
}
